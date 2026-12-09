"""Daily orchestrator: capture D+1 forecasts, score ripe days, publish ranking.

Run locally with:

    python run_daily.py

It writes append-only history under `data/history/` and the aggregated
`data/ranking.json`. The GitHub Actions workflow runs the same entry point every
day at 11:00 UTC (08:00 ART).
"""

from __future__ import annotations

import argparse
import json
import logging
import os
import tempfile
from datetime import date, datetime, timedelta, timezone
from pathlib import Path
from typing import Any
from zoneinfo import ZoneInfo

import requests

import config
import evaluate_accuracy
import fetch_forecasts
from models import EvaluationRecord, ForecastRecord

LOGGER = logging.getLogger("klima.run")

EVALUATION_FILENAME_PATTERN = "*.json"


# --- Storage ----------------------------------------------------------------


def _read_json(path: Path, default: Any) -> Any:
    if not path.exists():
        return default
    with path.open("r", encoding="utf-8") as handle:
        return json.load(handle)


def _write_json_atomic(path: Path, payload: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    file_descriptor, temporary_name = tempfile.mkstemp(
        dir=path.parent, prefix=f".{path.stem}-", suffix=".tmp"
    )
    try:
        with os.fdopen(file_descriptor, "w", encoding="utf-8") as handle:
            json.dump(payload, handle, ensure_ascii=False, indent=2)
            handle.write("\n")
        os.replace(temporary_name, path)
    except BaseException:
        if os.path.exists(temporary_name):
            os.unlink(temporary_name)
        raise


def save_daily_forecasts(
    history_dir: Path,
    capture_date: date,
    records: list[ForecastRecord],
) -> Path:
    """Merge one day's capture, deduplicated by (source, city, target).

    Re-running the pipeline on the same day must not drop a source that is
    temporarily failing, so existing entries for that day are preserved.
    """
    path = history_dir / "forecasts" / f"{capture_date.isoformat()}.json"
    unique: dict[tuple[str, str, date], ForecastRecord] = {}
    for payload in _read_json(path, []):
        existing = ForecastRecord.from_dict(payload)
        unique[existing.key] = existing
    for record in records:
        unique[record.key] = record

    _write_json_atomic(path, [record.to_dict() for record in unique.values()])
    return path


def load_forecast_history(history_dir: Path) -> list[ForecastRecord]:
    unique: dict[tuple[str, str, date], ForecastRecord] = {}
    for path in sorted((history_dir / "forecasts").glob(EVALUATION_FILENAME_PATTERN)):
        for payload in _read_json(path, []):
            record = ForecastRecord.from_dict(payload)
            unique[(record.source_id, record.location_id, record.target_date)] = record
    return list(unique.values())


def load_evaluations(history_dir: Path) -> list[EvaluationRecord]:
    unique: dict[tuple[str, str, date], EvaluationRecord] = {}
    for path in sorted((history_dir / "evaluations").glob(EVALUATION_FILENAME_PATTERN)):
        for payload in _read_json(path, []):
            evaluation = EvaluationRecord.from_dict(payload)
            unique[evaluation.key] = evaluation
    return list(unique.values())


def save_daily_evaluations(
    history_dir: Path,
    run_date: date,
    records: list[EvaluationRecord],
) -> Path:
    """Append new scores to the run-day log without mutating previous days."""
    path = history_dir / "evaluations" / f"{run_date.isoformat()}.json"
    unique: dict[tuple[str, str, date], EvaluationRecord] = {}
    for payload in _read_json(path, []):
        existing = EvaluationRecord.from_dict(payload)
        unique[existing.key] = existing
    for record in records:
        unique[record.key] = record
    _write_json_atomic(path, [record.to_dict() for record in unique.values()])
    return path


# --- API key ----------------------------------------------------------------


def read_weather_api_key() -> str | None:
    """Read the optional free WeatherAPI key from the environment or local dev file."""
    from_environment = os.environ.get("WEATHER_API_KEY", "").strip()
    if from_environment:
        return from_environment
    if not config.LOCAL_PROPERTIES_PATH.exists():
        return None
    with config.LOCAL_PROPERTIES_PATH.open("r", encoding="utf-8") as handle:
        for line in handle:
            if line.startswith("WEATHER_API_KEY="):
                value = line.split("=", 1)[1].strip()
                return value or None
    return None


# --- Pipeline ---------------------------------------------------------------


def run_pipeline(
    today: date | None = None,
    session: requests.Session | None = None,
    api_key: str | None = None,
    history_dir: Path = config.HISTORY_DIR,
    ranking_path: Path = config.RANKING_PATH,
    now_utc: datetime | None = None,
    capture_forecasts: bool = True,
    log: logging.Logger = LOGGER,
) -> dict[str, Any]:
    zone = ZoneInfo(config.TIMEZONE)
    now_utc = now_utc or datetime.now(tz=timezone.utc)
    today = today or now_utc.astimezone(zone).date()
    session = session or requests.Session()
    api_key = api_key if api_key is not None else read_weather_api_key()

    # 1) Capture tomorrow's forecast from every configured source.
    if capture_forecasts:
        target_date = today + timedelta(days=1)
        forecasts = fetch_forecasts.fetch_all_forecasts(
            session, target_date, api_key, now_utc, log
        )
        path = save_daily_forecasts(history_dir, today, forecasts)
        log.info("Stored %s forecasts for %s in %s", len(forecasts), target_date, path)

    # 2) Find forecasts whose ground truth is now available and not scored yet.
    existing = load_evaluations(history_dir)
    scored_keys = {evaluation.key for evaluation in existing}
    pending = [
        forecast
        for forecast in load_forecast_history(history_dir)
        if is_pending(forecast, today, scored_keys)
    ]
    log.info("Evaluating %s pending forecasts", len(pending))

    truth_by_location = _load_ground_truth(session, pending, log)

    new_evaluations: list[EvaluationRecord] = []
    for forecast in pending:
        truth = truth_by_location.get(forecast.location_id, {}).get(forecast.target_date)
        if truth is None:
            log.warning(
                "No ground truth yet for %s %s on %s",
                forecast.source_id,
                forecast.location_id,
                forecast.target_date,
            )
            continue
        evaluation = evaluate_accuracy.evaluate_forecast(forecast, truth, now_utc)
        if evaluation is not None:
            new_evaluations.append(evaluation)

    if new_evaluations:
        path = save_daily_evaluations(history_dir, today, new_evaluations)
        log.info("Stored %s new evaluations in %s", len(new_evaluations), path)

    # 3) Publish the rolling leaderboard.
    ranking = evaluate_accuracy.aggregate_ranking(
        existing + new_evaluations,
        today=today,
        generated_at=now_utc,
        window_days=config.ROLLING_WINDOW_DAYS,
    )
    _write_json_atomic(ranking_path, ranking)
    log.info("Wrote ranking for %s locations to %s", len(ranking["locations"]), ranking_path)
    return ranking


def is_pending(
    forecast: ForecastRecord,
    today: date,
    scored_keys: set[tuple[str, str, date]],
) -> bool:
    """Eligible, not yet scored, and with usable temperatures."""
    if forecast.max_temp_c is None or forecast.min_temp_c is None:
        return False
    try:
        lag_days = config.lag_days_for(forecast.location_id)
    except KeyError:
        LOGGER.warning("Skipping unknown location %s", forecast.location_id)
        return False
    return (
        forecast.key not in scored_keys
        and evaluate_accuracy.is_evaluable(forecast.target_date, today, lag_days)
    )


def _load_ground_truth(
    session: requests.Session,
    pending: list[ForecastRecord],
    log: logging.Logger,
) -> dict[str, dict[date, Any]]:
    pending_by_location: dict[str, list[ForecastRecord]] = {}
    for forecast in pending:
        pending_by_location.setdefault(forecast.location_id, []).append(forecast)

    truth: dict[str, dict[date, Any]] = {}
    for location_id, forecasts in pending_by_location.items():
        location = config.LOCATIONS_BY_ID.get(location_id)
        if location is None:
            continue
        dates = [forecast.target_date for forecast in forecasts]

        if location.strategy == config.STATION_REALTIME and location.station_id:
            truth[location_id] = evaluate_accuracy.fetch_station_ground_truth(
                session,
                location.station_id,
                location.id,
                hours=240,
                log=log,
            )
            continue

        truth[location_id] = evaluate_accuracy.fetch_reanalysis_ground_truth(
            session,
            location,
            start_date=min(dates),
            end_date=max(dates),
            log=log,
        )
    return truth


# --- CLI --------------------------------------------------------------------


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Run the Klima daily ranking pipeline.")
    parser.add_argument(
        "--skip-fetch",
        action="store_true",
        help="Do not capture new forecasts; only evaluate stored history and publish.",
    )
    parser.add_argument(
        "--log-level",
        default="INFO",
        choices=["DEBUG", "INFO", "WARNING", "ERROR"],
        help="Logging verbosity (default: INFO).",
    )
    arguments = parser.parse_args(argv)

    logging.basicConfig(
        level=getattr(logging, arguments.log_level),
        format="%(asctime)s %(levelname)s %(name)s: %(message)s",
    )

    ranking = run_pipeline(capture_forecasts=not arguments.skip_fetch)
    _print_summary(ranking)
    return 0


def _print_summary(ranking: dict[str, Any]) -> None:
    print(f"Generated: {ranking['generatedAt']} | window: {ranking['windowDays']} days")
    for location in ranking["locations"]:
        ranked = [source for source in location["sources"] if source["daysEvaluated"] > 0]
        if not ranked:
            print(f"- {location['name']}: warming up (0 evaluated days)")
            continue
        leader = ranked[0]
        print(
            f"- {location['name']}: {leader['displayName']} "
            f"{leader['accuracyPct']}% ({leader['daysEvaluated']} days)"
        )


if __name__ == "__main__":
    raise SystemExit(main())
