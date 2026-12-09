"""Storage, lag gating and end-to-end orchestration tests (no network)."""

from __future__ import annotations

import json
import tempfile
import unittest
from datetime import date, datetime, timezone
from pathlib import Path
from unittest import mock

import evaluate_accuracy
import run_daily
from models import EvaluationRecord, ForecastRecord, GroundTruth

TODAY = date(2026, 12, 9)
NOW = datetime(2026, 12, 9, 11, 0, tzinfo=timezone.utc)


def forecast(
    source_id: str,
    location_id: str,
    target_date: date,
    max_temp_c: float,
    min_temp_c: float,
    rain_probability_pct: int | None,
    precipitation_mm: float | None,
) -> ForecastRecord:
    return ForecastRecord(
        source_id=source_id,
        location_id=location_id,
        target_date=target_date,
        max_temp_c=max_temp_c,
        min_temp_c=min_temp_c,
        rain_probability_pct=rain_probability_pct,
        precipitation_mm=precipitation_mm,
        captured_at=NOW,
    )


class StorageTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temporary_directory = tempfile.TemporaryDirectory()
        self.history = Path(self.temporary_directory.name) / "history"

    def tearDown(self) -> None:
        self.temporary_directory.cleanup()

    def test_forecast_history_is_deduplicated_by_key(self) -> None:
        first = forecast("open_meteo_ecmwf", "santa_rosa", date(2026, 12, 8), 30, 15, 10, 0)
        replaced = forecast("open_meteo_ecmwf", "santa_rosa", date(2026, 12, 8), 31, 14, 20, 0)
        other = forecast("open_meteo_gfs", "santa_rosa", date(2026, 12, 8), 29, 16, 5, 0)

        run_daily.save_daily_forecasts(self.history, date(2026, 12, 7), [first, other])
        run_daily.save_daily_forecasts(self.history, date(2026, 12, 7), [replaced])

        loaded = run_daily.load_forecast_history(self.history)
        self.assertEqual(2, len(loaded))
        ecmwf = next(record for record in loaded if record.source_id == "open_meteo_ecmwf")
        self.assertAlmostEqual(31.0, ecmwf.max_temp_c)

    def test_evaluation_history_round_trips(self) -> None:
        record = EvaluationRecord(
            source_id="open_meteo_ecmwf",
            location_id="santa_rosa",
            target_date=date(2026, 12, 8),
            max_error_c=1.0,
            min_error_c=1.0,
            temp_error_c=1.0,
            predicted_rain=False,
            observed_rain=False,
            rain_match=True,
            daily_score=92.5,
            ground_truth_origin="station",
            evaluated_at=NOW,
        )

        run_daily.save_daily_evaluations(self.history, TODAY, [record])
        run_daily.save_daily_evaluations(self.history, TODAY, [record])

        loaded = run_daily.load_evaluations(self.history)
        self.assertEqual(1, len(loaded))
        self.assertEqual(record.key, loaded[0].key)
        self.assertAlmostEqual(92.5, loaded[0].daily_score)


class PendingTest(unittest.TestCase):
    def test_station_location_waits_one_day(self) -> None:
        ripe = forecast("open_meteo_ecmwf", "santa_rosa", date(2026, 12, 8), 30, 15, 10, 0)
        same_day = forecast("open_meteo_ecmwf", "santa_rosa", date(2026, 12, 9), 30, 15, 10, 0)

        self.assertTrue(run_daily.is_pending(ripe, TODAY, set()))
        self.assertFalse(run_daily.is_pending(same_day, TODAY, set()))

    def test_reanalysis_locations_wait_five_days(self) -> None:
        four_days = forecast("open_meteo_gfs", "doblas", date(2026, 12, 5), 30, 15, 10, 0)
        five_days = forecast("open_meteo_gfs", "doblas", date(2026, 12, 4), 30, 15, 10, 0)

        self.assertFalse(run_daily.is_pending(four_days, TODAY, set()))
        self.assertTrue(run_daily.is_pending(five_days, TODAY, set()))

    def test_already_scored_forecast_is_not_pending(self) -> None:
        ripe = forecast("open_meteo_ecmwf", "santa_rosa", date(2026, 12, 8), 30, 15, 10, 0)
        scored = {ripe.key}

        self.assertFalse(run_daily.is_pending(ripe, TODAY, scored))


class EndToEndTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temporary_directory = tempfile.TemporaryDirectory()
        self.root = Path(self.temporary_directory.name)
        self.history = self.root / "history"
        self.ranking_path = self.root / "ranking.json"

        self.forecasts = [
            forecast("open_meteo_ecmwf", "santa_rosa", date(2026, 12, 8), 31, 14, 10, 0),
            forecast("open_meteo_gfs", "santa_rosa", date(2026, 12, 8), 30, 16, 50, 0),
            forecast("met_norway", "santa_rosa", date(2026, 12, 8), 29, 15, None, 0),
            forecast("weather_api", "santa_rosa", date(2026, 12, 8), 31, 15, 30, 0.6),
            forecast("open_meteo_ecmwf", "doblas", date(2026, 12, 4), 32, 14, 5, 0),
        ]
        run_daily.save_daily_forecasts(self.history, date(2026, 12, 7), self.forecasts)

        self.station_truth = {
            date(2026, 12, 8): GroundTruth(
                location_id="santa_rosa",
                target_date=date(2026, 12, 8),
                max_temp_c=30.0,
                min_temp_c=15.0,
                precipitation_mm=None,
                rain_observed=False,
                origin="station",
            )
        }
        self.reanalysis_truth = {
            date(2026, 12, 4): GroundTruth(
                location_id="doblas",
                target_date=date(2026, 12, 4),
                max_temp_c=31.6,
                min_temp_c=13.8,
                precipitation_mm=0.0,
                rain_observed=False,
                origin="reanalysis",
            )
        }

    def tearDown(self) -> None:
        self.temporary_directory.cleanup()

    def _run(self) -> dict:
        with mock.patch.object(
            evaluate_accuracy,
            "fetch_station_ground_truth",
            return_value=self.station_truth,
        ), mock.patch.object(
            evaluate_accuracy,
            "fetch_reanalysis_ground_truth",
            return_value=self.reanalysis_truth,
        ):
            return run_daily.run_pipeline(
                today=TODAY,
                session=object(),
                api_key="",
                history_dir=self.history,
                ranking_path=self.ranking_path,
                now_utc=NOW,
                capture_forecasts=False,
            )

    def test_pipeline_scores_every_ripe_source_and_writes_ranking(self) -> None:
        ranking = self._run()

        self.assertTrue(self.ranking_path.exists())
        on_disk = json.loads(self.ranking_path.read_text(encoding="utf-8"))
        self.assertEqual(ranking, on_disk)

        santa_rosa = ranking["locations"][0]
        sources = {source["sourceId"]: source for source in santa_rosa["sources"]}
        self.assertEqual(1, sources["open_meteo_ecmwf"]["daysEvaluated"])
        self.assertAlmostEqual(92.5, sources["open_meteo_ecmwf"]["accuracyPct"])
        self.assertAlmostEqual(96.3, sources["met_norway"]["accuracyPct"])
        self.assertAlmostEqual(71.3, sources["open_meteo_gfs"]["accuracyPct"])
        self.assertEqual(1, sources["met_norway"]["rank"])

        doblas = ranking["locations"][1]
        doblas_sources = {source["sourceId"]: source for source in doblas["sources"]}
        self.assertAlmostEqual(97.8, doblas_sources["open_meteo_ecmwf"]["accuracyPct"])
        self.assertEqual("REANALYSIS_LAGGED", doblas["tracking"])

        overall = {source["sourceId"]: source for source in ranking["overall"]}
        self.assertEqual(2, overall["open_meteo_ecmwf"]["daysEvaluated"])
        self.assertAlmostEqual(95.1, overall["open_meteo_ecmwf"]["accuracyPct"])

        evaluations = run_daily.load_evaluations(self.history)
        self.assertEqual(5, len(evaluations))

    def test_second_run_for_the_same_day_is_idempotent(self) -> None:
        first = self._run()
        second = self._run()

        self.assertEqual(first, second)
        self.assertEqual(5, len(run_daily.load_evaluations(self.history)))
        evaluation_files = list((self.history / "evaluations").glob("*.json"))
        self.assertEqual(1, len(evaluation_files))


if __name__ == "__main__":
    unittest.main()
