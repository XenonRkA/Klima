"""Unit tests for the scoring math, rain rule, lag gates and leaderboard."""

from __future__ import annotations

import unittest
from datetime import date, datetime, timezone

import evaluate_accuracy
from models import EvaluationRecord, ForecastRecord, GroundTruth

TODAY = date(2026, 12, 9)
EVALUATED_AT = datetime(2026, 12, 9, 11, 0, tzinfo=timezone.utc)


def forecast(
    *,
    source_id: str = "open_meteo_ecmwf",
    location_id: str = "santa_rosa",
    target_date: date = date(2026, 12, 8),
    max_temp_c: float | None = 30.0,
    min_temp_c: float | None = 15.0,
    rain_probability_pct: int | None = 10,
    precipitation_mm: float | None = 0.0,
) -> ForecastRecord:
    return ForecastRecord(
        source_id=source_id,
        location_id=location_id,
        target_date=target_date,
        max_temp_c=max_temp_c,
        min_temp_c=min_temp_c,
        rain_probability_pct=rain_probability_pct,
        precipitation_mm=precipitation_mm,
        captured_at=datetime(2026, 12, 7, 23, 0, tzinfo=timezone.utc),
    )


def truth(
    *,
    location_id: str = "santa_rosa",
    target_date: date = date(2026, 12, 8),
    max_temp_c: float | None = 32.0,
    min_temp_c: float | None = 13.0,
    precipitation_mm: float | None = 0.0,
    rain_observed: bool | None = False,
    origin: str = "station",
) -> GroundTruth:
    return GroundTruth(
        location_id=location_id,
        target_date=target_date,
        max_temp_c=max_temp_c,
        min_temp_c=min_temp_c,
        precipitation_mm=precipitation_mm,
        rain_observed=rain_observed,
        origin=origin,
    )


def evaluation(
    *,
    source_id: str,
    daily_score: float,
    temp_error_c: float = 1.0,
    rain_match: bool | None = True,
    location_id: str = "santa_rosa",
    target_date: date = date(2026, 12, 8),
) -> EvaluationRecord:
    return EvaluationRecord(
        source_id=source_id,
        location_id=location_id,
        target_date=target_date,
        max_error_c=temp_error_c,
        min_error_c=temp_error_c,
        temp_error_c=temp_error_c,
        predicted_rain=None,
        observed_rain=rain_match,
        rain_match=rain_match,
        daily_score=daily_score,
        ground_truth_origin="station",
        evaluated_at=EVALUATED_AT,
    )


class RainRuleTest(unittest.TestCase):
    def test_probability_at_threshold_predicts_rain(self) -> None:
        self.assertTrue(evaluate_accuracy.rain_signal(40, 0.0))

    def test_probability_below_threshold_with_dry_millimetres_is_dry(self) -> None:
        self.assertFalse(evaluate_accuracy.rain_signal(39, 0.4))

    def test_millimetres_at_threshold_predict_rain(self) -> None:
        self.assertTrue(evaluate_accuracy.rain_signal(0, 0.5))

    def test_met_norway_style_signal_uses_millimetres_only(self) -> None:
        self.assertTrue(evaluate_accuracy.rain_signal(None, 1.2))
        self.assertFalse(evaluate_accuracy.rain_signal(None, 0.0))

    def test_both_missing_means_unknown(self) -> None:
        self.assertIsNone(evaluate_accuracy.rain_signal(None, None))


class TemperatureScoreTest(unittest.TestCase):
    def test_perfect_forecast_scores_one_hundred(self) -> None:
        self.assertEqual(100.0, evaluate_accuracy.temperature_score(0.0))

    def test_every_degree_costs_ten_points(self) -> None:
        self.assertEqual(80.0, evaluate_accuracy.temperature_score(2.0))
        self.assertEqual(46.5, evaluate_accuracy.temperature_score(5.35))

    def test_large_error_never_goes_negative(self) -> None:
        self.assertEqual(0.0, evaluate_accuracy.temperature_score(15.0))


class EvaluateForecastTest(unittest.TestCase):
    def test_daily_score_combines_temperature_and_rain_hit(self) -> None:
        record = forecast(max_temp_c=31.0, min_temp_c=14.0, rain_probability_pct=10)
        result = evaluate_accuracy.evaluate_forecast(record, truth(), EVALUATED_AT)

        self.assertIsNotNone(result)
        assert result is not None
        self.assertAlmostEqual(1.0, result.max_error_c, places=2)
        self.assertAlmostEqual(1.0, result.min_error_c, places=2)
        self.assertAlmostEqual(1.0, result.temp_error_c, places=2)
        self.assertAlmostEqual(92.5, result.daily_score, places=2)
        self.assertTrue(result.rain_match)

    def test_rain_miss_zeros_the_rain_component(self) -> None:
        record = forecast(
            max_temp_c=31.0,
            min_temp_c=14.0,
            rain_probability_pct=40,
            precipitation_mm=0.0,
        )
        result = evaluate_accuracy.evaluate_forecast(record, truth(), EVALUATED_AT)

        assert result is not None
        self.assertTrue(result.predicted_rain)
        self.assertFalse(result.observed_rain)
        self.assertFalse(result.rain_match)
        self.assertAlmostEqual(67.5, result.daily_score, places=2)

    def test_unknown_rain_signal_falls_back_to_temperature_only(self) -> None:
        record = forecast(rain_probability_pct=None, precipitation_mm=None)
        result = evaluate_accuracy.evaluate_forecast(record, truth(), EVALUATED_AT)

        assert result is not None
        self.assertIsNone(result.predicted_rain)
        self.assertIsNone(result.rain_match)
        self.assertAlmostEqual(80.0, result.daily_score, places=2)

    def test_station_truth_uses_reported_rain_event(self) -> None:
        record = forecast(
            max_temp_c=32.0,
            min_temp_c=13.0,
            rain_probability_pct=None,
            precipitation_mm=2.0,
        )
        station_truth = truth(precipitation_mm=None, rain_observed=True)
        result = evaluate_accuracy.evaluate_forecast(record, station_truth, EVALUATED_AT)

        assert result is not None
        self.assertTrue(result.observed_rain)
        self.assertTrue(result.rain_match)
        self.assertAlmostEqual(100.0, result.daily_score, places=2)

    def test_missing_temperature_on_either_side_skips_the_day(self) -> None:
        incomplete_forecast = forecast(max_temp_c=None)
        incomplete_truth = truth(min_temp_c=None)

        self.assertIsNone(
            evaluate_accuracy.evaluate_forecast(incomplete_forecast, truth(), EVALUATED_AT)
        )
        self.assertIsNone(
            evaluate_accuracy.evaluate_forecast(forecast(), incomplete_truth, EVALUATED_AT)
        )


class LagTest(unittest.TestCase):
    def test_santa_rosa_waits_one_day(self) -> None:
        self.assertTrue(evaluate_accuracy.is_evaluable(date(2026, 12, 8), TODAY, 1))
        self.assertFalse(evaluate_accuracy.is_evaluable(date(2026, 12, 9), TODAY, 1))

    def test_reanalysis_waits_five_days(self) -> None:
        self.assertFalse(evaluate_accuracy.is_evaluable(date(2026, 12, 5), TODAY, 5))
        self.assertTrue(evaluate_accuracy.is_evaluable(date(2026, 12, 4), TODAY, 5))


class AggregateRankingTest(unittest.TestCase):
    def test_ranking_averages_scores_and_orders_by_accuracy(self) -> None:
        evaluations = [
            evaluation(source_id="open_meteo_ecmwf", daily_score=90.0, temp_error_c=1.0),
            evaluation(source_id="open_meteo_gfs", daily_score=95.0, temp_error_c=0.5),
            evaluation(source_id="met_norway", daily_score=70.0, temp_error_c=3.0),
        ]

        ranking = evaluate_accuracy.aggregate_ranking(evaluations, TODAY, EVALUATED_AT)

        santa_rosa = ranking["locations"][0]
        sources = {source["sourceId"]: source for source in santa_rosa["sources"]}
        self.assertEqual(1, sources["open_meteo_gfs"]["rank"])
        self.assertEqual(2, sources["open_meteo_ecmwf"]["rank"])
        self.assertEqual(3, sources["met_norway"]["rank"])
        self.assertEqual(1, sources["open_meteo_gfs"]["daysEvaluated"])
        self.assertEqual(95.0, sources["open_meteo_gfs"]["accuracyPct"])
        # Configured sources with no data are still present but unranked.
        self.assertIsNone(sources["weather_api"]["accuracyPct"])
        self.assertIsNone(sources["weather_api"]["rank"])
        self.assertEqual(0, sources["weather_api"]["daysEvaluated"])

    def test_rolling_window_excludes_old_days(self) -> None:
        recent = evaluation(
            source_id="open_meteo_ecmwf",
            daily_score=90.0,
            target_date=date(2026, 11, 10),
        )
        too_old = evaluation(
            source_id="open_meteo_ecmwf",
            daily_score=10.0,
            target_date=date(2026, 11, 9),
        )
        second_recent = evaluation(
            source_id="open_meteo_ecmwf",
            daily_score=80.0,
            target_date=date(2026, 12, 1),
        )

        ranking = evaluate_accuracy.aggregate_ranking(
            [recent, too_old, second_recent], TODAY, EVALUATED_AT
        )

        source = ranking["locations"][0]["sources"][0]
        self.assertEqual(2, source["daysEvaluated"])
        self.assertEqual(85.0, source["accuracyPct"])

    def test_rain_hit_rate_and_overall_leaderboard(self) -> None:
        evaluations = [
            evaluation(
                source_id="open_meteo_ecmwf",
                daily_score=90.0,
                rain_match=True,
                location_id="santa_rosa",
            ),
            evaluation(
                source_id="open_meteo_ecmwf",
                daily_score=80.0,
                rain_match=False,
                location_id="santa_rosa",
                target_date=date(2026, 12, 7),
            ),
            evaluation(
                source_id="open_meteo_ecmwf",
                daily_score=100.0,
                rain_match=True,
                location_id="doblas",
                target_date=date(2026, 12, 4),
            ),
        ]

        ranking = evaluate_accuracy.aggregate_ranking(evaluations, TODAY, EVALUATED_AT)

        santa_rosa = ranking["locations"][0]["sources"][0]
        self.assertEqual(50.0, santa_rosa["rainHitRatePct"])
        overall = {source["sourceId"]: source for source in ranking["overall"]}
        self.assertEqual(3, overall["open_meteo_ecmwf"]["daysEvaluated"])
        self.assertEqual(90.0, overall["open_meteo_ecmwf"]["accuracyPct"])
        self.assertEqual(1, overall["open_meteo_ecmwf"]["rank"])

    def test_empty_history_is_a_valid_warming_up_payload(self) -> None:
        ranking = evaluate_accuracy.aggregate_ranking([], TODAY, EVALUATED_AT)

        self.assertEqual(1, ranking["schemaVersion"])
        self.assertEqual(30, ranking["windowDays"])
        self.assertEqual(3, len(ranking["locations"]))
        for source in ranking["overall"]:
            self.assertEqual(0, source["daysEvaluated"])
            self.assertIsNone(source["accuracyPct"])
            self.assertIsNone(source["rank"])


if __name__ == "__main__":
    unittest.main()
