"""Ground truth retrieval, accuracy scoring and rolling aggregation.

Scoring rules (documented in docs/WEATHER_SOURCES.md):

* Temperature: mean of the absolute max and min errors. Every degree of average
  error costs 10 points, so an error of 10 C or more scores 0.
* Rain: a source predicts rain when `rainProbabilityPct >= 40` OR
  `precipitationMm >= 0.5`; the observed day had rain when precipitation was
  `>= 0.5 mm` (or a METAR reported a rain present-weather group).
* Daily score: 75% temperature + 25% rain. When the rain signal is unknown on
  either side the daily score falls back to pure temperature accuracy.
* The leaderboard uses a rolling 30-day average per source and city.
"""

from __future__ import annotations

import logging
import re
from collections import defaultdict
from datetime import date, datetime, timedelta, timezone
from decimal import ROUND_HALF_UP, Decimal
from typing import Any
from zoneinfo import ZoneInfo

import requests

import config
from models import EvaluationRecord, ForecastRecord, GroundTruth

LOGGER = logging.getLogger("klima.evaluate")

_RAIN_PRESENT_WEATHER = re.compile(r"\b(?:RA|SHRA|TSRA|DZ|SN|GR|GS|SG|PL)\b")


# --- Ground truth: Open-Meteo reanalysis (Doblas / Macachín) ----------------


def fetch_reanalysis_ground_truth(
    session: requests.Session,
    location: config.LocationConfig,
    start_date: date,
    end_date: date,
    log: logging.Logger = LOGGER,
) -> dict[date, GroundTruth]:
    """Fetch consolidated daily observations for a date range.

    Open-Meteo's archive consolidates the reanalysis after roughly five days,
    which is why Doblas and Macachín wait for `lag_days = 5`.
    """
    response = session.get(
        config.OPEN_METEO_ARCHIVE_URL,
        params={
            "latitude": location.latitude,
            "longitude": location.longitude,
            "start_date": start_date.isoformat(),
            "end_date": end_date.isoformat(),
            "daily": "temperature_2m_max,temperature_2m_min,precipitation_sum",
            "timezone": config.TIMEZONE,
        },
        headers={"User-Agent": config.USER_AGENT, "Accept": "application/json"},
        timeout=config.REQUEST_TIMEOUT_SECONDS,
    )
    if response.status_code != 200:
        log.warning(
            "reanalysis %s returned HTTP %s: %s",
            location.id,
            response.status_code,
            response.text[:200],
        )
        return {}

    daily = response.json().get("daily") or {}
    dates = daily.get("time") or []
    maxima = daily.get("temperature_2m_max") or []
    minima = daily.get("temperature_2m_min") or []
    precipitation = daily.get("precipitation_sum") or []

    truth: dict[date, GroundTruth] = {}
    for index, iso_date in enumerate(dates):
        target = date.fromisoformat(iso_date)
        max_temp = _value_at(maxima, index)
        min_temp = _value_at(minima, index)
        precipitation_mm = _value_at(precipitation, index)
        if precipitation_mm is not None:
            precipitation_mm = max(0.0, precipitation_mm)
        if max_temp is None or min_temp is None:
            continue
        truth[target] = GroundTruth(
            location_id=location.id,
            target_date=target,
            max_temp_c=max_temp,
            min_temp_c=min_temp,
            precipitation_mm=precipitation_mm,
            rain_observed=(
                None
                if precipitation_mm is None
                else precipitation_mm >= config.RAIN_MM_THRESHOLD
            ),
            origin="reanalysis",
        )
    return truth


# --- Ground truth: METAR station (Santa Rosa) -------------------------------


def fetch_station_ground_truth(
    session: requests.Session,
    station_id: str,
    location_id: str,
    hours: int = 240,
    log: logging.Logger = LOGGER,
) -> dict[date, GroundTruth]:
    """Summarize recent METAR reports into daily max/min and rain events.

    AWC exposes up to ten days of reports. A missing day is skipped gracefully:
    the evaluator simply waits for the next run instead of failing.
    """
    response = session.get(
        config.STATION_OBSERVATIONS_URL,
        params={"ids": station_id, "format": "json", "hours": hours},
        headers={"User-Agent": config.USER_AGENT, "Accept": "application/json"},
        timeout=config.REQUEST_TIMEOUT_SECONDS,
    )
    if response.status_code != 200:
        log.warning(
            "METAR %s returned HTTP %s: %s",
            station_id,
            response.status_code,
            response.text[:200],
        )
        return {}

    try:
        reports = response.json()
    except ValueError:
        log.warning("METAR %s returned a non-JSON body", station_id)
        return {}

    zone = ZoneInfo(config.TIMEZONE)
    temperatures: dict[date, list[float]] = defaultdict(list)
    rain_days: dict[date, bool] = defaultdict(bool)

    for report in reports:
        observed_at = report.get("obsTime")
        if not observed_at:
            continue
        try:
            timestamp = datetime.fromisoformat(str(observed_at).replace("Z", "+00:00"))
        except ValueError:
            continue
        local_date = timestamp.astimezone(zone).date()

        temperature = _as_float(report.get("temp"))
        if temperature is not None:
            temperatures[local_date].append(temperature)

        present_weather = " ".join(
            str(part) for part in (report.get("wxString"), report.get("rawOb")) if part
        )
        if _RAIN_PRESENT_WEATHER.search(present_weather.upper()):
            rain_days[local_date] = True

    truth: dict[date, GroundTruth] = {}
    for local_date, values in temperatures.items():
        truth[local_date] = GroundTruth(
            location_id=location_id,
            target_date=local_date,
            max_temp_c=max(values),
            min_temp_c=min(values),
            # METAR does not expose an exact daily accumulation.
            precipitation_mm=None,
            rain_observed=rain_days.get(local_date, False),
            origin="station",
        )
    return truth


# --- Scoring ----------------------------------------------------------------


def rain_signal(
    rain_probability_pct: int | None,
    precipitation_mm: float | None,
) -> bool | None:
    """Apply the documented rain signal rule. `None` means not enough data."""
    if rain_probability_pct is None and precipitation_mm is None:
        return None
    probability = rain_probability_pct or 0
    precipitation = precipitation_mm or 0.0
    return (
        probability >= config.RAIN_PROBABILITY_THRESHOLD_PCT
        or precipitation >= config.RAIN_MM_THRESHOLD
    )


def temperature_score(error_c: float) -> float:
    """0-100 temperature accuracy: 100 - 10 points per average degree of error."""
    score = 100.0 - max(0.0, error_c) * config.ACCURACY_LOSS_PER_DEGREE
    return round(max(0.0, score), 2)


def is_evaluable(target_date: date, today: date, lag_days: int) -> bool:
    """A target day can only be scored once its ground truth is consolidated."""
    return target_date <= today - timedelta(days=lag_days)


def evaluate_forecast(
    forecast: ForecastRecord,
    truth: GroundTruth,
    evaluated_at: datetime | None = None,
) -> EvaluationRecord | None:
    """Score one forecast against one day of truth, or return `None` if incomplete."""
    if not truth.has_temperature:
        return None
    if forecast.max_temp_c is None or forecast.min_temp_c is None:
        return None

    max_error = abs(forecast.max_temp_c - truth.max_temp_c)  # type: ignore[arg-type]
    min_error = abs(forecast.min_temp_c - truth.min_temp_c)  # type: ignore[arg-type]
    temp_error = (max_error + min_error) / 2.0
    temp_score = temperature_score(temp_error)

    predicted_rain = rain_signal(
        forecast.rain_probability_pct, forecast.precipitation_mm
    )
    observed_rain = truth.rain_observed
    if observed_rain is None and truth.precipitation_mm is not None:
        observed_rain = truth.precipitation_mm >= config.RAIN_MM_THRESHOLD

    rain_match: bool | None
    if predicted_rain is None or observed_rain is None:
        rain_match = None
        daily_score = temp_score
    else:
        rain_match = predicted_rain == observed_rain
        rain_score = 100.0 if rain_match else 0.0
        daily_score = (
            temp_score * config.TEMPERATURE_WEIGHT
            + rain_score * config.RAIN_WEIGHT
        )

    return EvaluationRecord(
        source_id=forecast.source_id,
        location_id=forecast.location_id,
        target_date=forecast.target_date,
        max_error_c=round(max_error, 2),
        min_error_c=round(min_error, 2),
        temp_error_c=round(temp_error, 2),
        predicted_rain=predicted_rain,
        observed_rain=observed_rain,
        rain_match=rain_match,
        daily_score=round(daily_score, 2),
        ground_truth_origin=truth.origin,
        evaluated_at=evaluated_at or datetime.now(tz=timezone.utc),
    )


# --- Rolling 30-day leaderboard --------------------------------------------


def aggregate_ranking(
    evaluations: list[EvaluationRecord],
    today: date,
    generated_at: datetime,
    window_days: int = config.ROLLING_WINDOW_DAYS,
) -> dict[str, Any]:
    """Build the `ranking.json` payload from the rolling window of evaluations."""
    window_start = today - timedelta(days=window_days - 1)
    windowed = [
        evaluation
        for evaluation in evaluations
        if window_start <= evaluation.target_date <= today
    ]

    def source_stats(entries: list[EvaluationRecord]) -> dict[str, Any]:
        days = len(entries)
        if days == 0:
            return {
                "accuracyPct": None,
                "avgTempErrorC": None,
                "rainHitRatePct": None,
                "daysEvaluated": 0,
                "lastEvaluatedDate": None,
                "rank": None,
            }

        avg_accuracy = sum(entry.daily_score for entry in entries) / days
        avg_temp_error = sum(entry.temp_error_c for entry in entries) / days
        rain_entries = [
            entry for entry in entries if entry.rain_match is not None
        ]
        rain_hit_rate = (
            _round_half_up(
                100.0
                * sum(1 for entry in rain_entries if entry.rain_match)
                / len(rain_entries),
                1,
            )
            if rain_entries
            else None
        )
        return {
            "accuracyPct": _round_half_up(avg_accuracy, 1),
            "avgTempErrorC": _round_half_up(avg_temp_error, 2),
            "rainHitRatePct": rain_hit_rate,
            "daysEvaluated": days,
            "lastEvaluatedDate": max(entry.target_date for entry in entries).isoformat(),
            "rank": None,
        }

    def rank_sources(sources: list[dict[str, Any]]) -> None:
        ranked = sorted(
            (source for source in sources if source["daysEvaluated"] > 0),
            key=lambda source: (-source["accuracyPct"], source["avgTempErrorC"]),
        )
        for position, source in enumerate(ranked, start=1):
            source["rank"] = position

    by_location_source: dict[tuple[str, str], list[EvaluationRecord]] = defaultdict(list)
    by_source: dict[str, list[EvaluationRecord]] = defaultdict(list)
    for evaluation in windowed:
        by_location_source[(evaluation.location_id, evaluation.source_id)].append(evaluation)
        by_source[evaluation.source_id].append(evaluation)

    location_payloads: list[dict[str, Any]] = []
    for location in config.LOCATIONS:
        sources: list[dict[str, Any]] = []
        for source_id, display_name in config.SOURCE_DISPLAY_NAMES.items():
            stats = source_stats(by_location_source.get((location.id, source_id), []))
            sources.append({"sourceId": source_id, "displayName": display_name, **stats})
        rank_sources(sources)
        location_payloads.append(
            {
                "id": location.id,
                "name": location.name,
                "latitude": location.latitude,
                "longitude": location.longitude,
                "tracking": location.strategy,
                "lagDays": location.lag_days,
                "stationId": location.station_id,
                "sources": sources,
            }
        )

    overall_sources: list[dict[str, Any]] = []
    for source_id, display_name in config.SOURCE_DISPLAY_NAMES.items():
        stats = source_stats(by_source.get(source_id, []))
        overall_sources.append({"sourceId": source_id, "displayName": display_name, **stats})
    rank_sources(overall_sources)

    return {
        "schemaVersion": 1,
        "generatedAt": _iso_timestamp(generated_at),
        "windowDays": window_days,
        "rainThresholds": {
            "probabilityPct": config.RAIN_PROBABILITY_THRESHOLD_PCT,
            "millimetres": config.RAIN_MM_THRESHOLD,
        },
        "overall": overall_sources,
        "locations": location_payloads,
    }


def _iso_timestamp(value: datetime) -> str:
    return value.astimezone(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")


def _round_half_up(value: float, digits: int) -> float:
    """Conventional rounding (2.25 -> 2.3) instead of Python's banker rounding."""
    quantizer = Decimal(1).scaleb(-digits)
    return float(Decimal(str(value)).quantize(quantizer, rounding=ROUND_HALF_UP))


def _value_at(values: list[Any], index: int) -> float | None:
    if index >= len(values):
        return None
    return _as_float(values[index])


def _as_float(value: Any) -> float | None:
    if value is None or value == "":
        return None
    try:
        return float(value)
    except (TypeError, ValueError):
        return None
