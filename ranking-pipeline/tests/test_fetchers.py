"""Provider parsing, fault isolation and ground-truth summarization tests."""

from __future__ import annotations

import unittest
from datetime import date, datetime, timezone
from unittest import mock

import evaluate_accuracy
import fetch_forecasts
from config import LOCATIONS_BY_ID
from models import ForecastRecord

CAPTURED_AT = datetime(2026, 12, 9, 11, 0, tzinfo=timezone.utc)
TARGET = date(2026, 12, 10)


class FakeResponse:
    def __init__(self, payload: object, status_code: int = 200) -> None:
        self._payload = payload
        self.status_code = status_code
        self.text = ""

    def json(self) -> object:
        return self._payload


class FakeSession:
    def __init__(self, payload: object, status_code: int = 200) -> None:
        self.payload = payload
        self.status_code = status_code
        self.calls: list[tuple[str, dict]] = []

    def get(self, url, params=None, headers=None, timeout=None):  # noqa: ANN001
        self.calls.append((url, params or {}))
        return FakeResponse(self.payload, self.status_code)


class OpenMeteoParsingTest(unittest.TestCase):
    def test_picks_the_target_day_from_the_daily_arrays(self) -> None:
        payload = {
            "daily": {
                "time": ["2026-12-09", "2026-12-10"],
                "temperature_2m_max": [30.0, 32.4],
                "temperature_2m_min": [15.0, 16.1],
                "precipitation_sum": [0.0, 1.2],
                "precipitation_probability_max": [10, 60],
            }
        }

        record = fetch_forecasts.parse_open_meteo(
            payload, "open_meteo_ecmwf", "doblas", TARGET, CAPTURED_AT
        )

        self.assertEqual("open_meteo_ecmwf", record.source_id)
        self.assertEqual("doblas", record.location_id)
        self.assertEqual(TARGET, record.target_date)
        self.assertAlmostEqual(32.4, record.max_temp_c)
        self.assertAlmostEqual(16.1, record.min_temp_c)
        self.assertAlmostEqual(1.2, record.precipitation_mm)
        self.assertEqual(60, record.rain_probability_pct)

    def test_missing_target_day_raises(self) -> None:
        with self.assertRaises(fetch_forecasts.SourceFetchError):
            fetch_forecasts.parse_open_meteo(
                {"daily": {"time": ["2026-12-09"]}},
                "open_meteo_gfs",
                "doblas",
                TARGET,
                CAPTURED_AT,
            )

    def test_negative_interpolated_precipitation_is_clamped(self) -> None:
        payload = {
            "daily": {
                "time": ["2026-12-10"],
                "temperature_2m_max": [30.0],
                "temperature_2m_min": [15.0],
                "precipitation_sum": [-0.1],
                "precipitation_probability_max": [10],
            }
        }

        record = fetch_forecasts.parse_open_meteo(
            payload, "open_meteo_ecmwf", "doblas", TARGET, CAPTURED_AT
        )

        self.assertEqual(0.0, record.precipitation_mm)


class MetNorwayParsingTest(unittest.TestCase):
    def test_aggregates_the_local_day_and_keeps_probability_empty(self) -> None:
        payload = {
            "properties": {
                "timeseries": [
                    {
                        "time": "2026-12-10T02:00:00Z",  # local 2026-12-09 23:00
                        "data": {
                            "instant": {"details": {"air_temperature": 99.0}},
                            "next_1_hours": {"details": {"precipitation_amount": 99.0}},
                        },
                    },
                    {
                        "time": "2026-12-10T03:00:00Z",
                        "data": {
                            "instant": {"details": {"air_temperature": 18.0}},
                            "next_1_hours": {"details": {"precipitation_amount": 0.0}},
                        },
                    },
                    {
                        "time": "2026-12-10T18:00:00Z",
                        "data": {
                            "instant": {"details": {"air_temperature": 31.0}},
                            "next_1_hours": {"details": {"precipitation_amount": 2.5}},
                        },
                    },
                    {
                        "time": "2026-12-11T00:00:00Z",
                        "data": {
                            "instant": {"details": {"air_temperature": 20.0}},
                            "next_6_hours": {"details": {"precipitation_amount": 1.0}},
                        },
                    },
                ]
            }
        }

        record = fetch_forecasts.parse_met_norway(
            payload, "doblas", TARGET, CAPTURED_AT
        )

        self.assertAlmostEqual(31.0, record.max_temp_c)
        self.assertAlmostEqual(18.0, record.min_temp_c)
        self.assertAlmostEqual(3.5, record.precipitation_mm)
        self.assertIsNone(record.rain_probability_pct)

    def test_day_without_temperatures_raises(self) -> None:
        with self.assertRaises(fetch_forecasts.SourceFetchError):
            fetch_forecasts.parse_met_norway(
                {"properties": {"timeseries": []}}, "doblas", TARGET, CAPTURED_AT
            )


class WeatherApiParsingTest(unittest.TestCase):
    def test_reads_the_target_day(self) -> None:
        payload = {
            "forecast": {
                "forecastday": [
                    {"date": "2026-12-09", "day": {"maxtemp_c": 29.0, "mintemp_c": 14.0}},
                    {
                        "date": "2026-12-10",
                        "day": {
                            "maxtemp_c": 33.0,
                            "mintemp_c": 17.0,
                            "daily_chance_of_rain": 75,
                            "totalprecip_mm": 4.3,
                        },
                    },
                ]
            }
        }

        record = fetch_forecasts.parse_weatherapi(
            payload, "macachin", TARGET, CAPTURED_AT
        )

        self.assertEqual("weather_api", record.source_id)
        self.assertAlmostEqual(33.0, record.max_temp_c)
        self.assertAlmostEqual(17.0, record.min_temp_c)
        self.assertEqual(75, record.rain_probability_pct)
        self.assertAlmostEqual(4.3, record.precipitation_mm)


class FaultIsolationTest(unittest.TestCase):
    def test_one_failing_source_does_not_block_the_others(self) -> None:
        def make(source_id: str, location_id: str) -> ForecastRecord:
            return ForecastRecord(
                source_id=source_id,
                location_id=location_id,
                target_date=TARGET,
                max_temp_c=30.0,
                min_temp_c=15.0,
                rain_probability_pct=10,
                precipitation_mm=0.0,
                captured_at=CAPTURED_AT,
            )

        def fake_open_meteo(session, location, model, target_date, captured_at, log):  # noqa: ANN001
            if model.startswith("ecmwf"):
                raise RuntimeError("ECMWF is down")
            return make("open_meteo_gfs", location.id)

        def fake_met_norway(session, location, target_date, captured_at, log):  # noqa: ANN001
            return make("met_norway", location.id)

        def fake_weatherapi(session, location, target_date, captured_at, api_key, log):  # noqa: ANN001
            return make("weather_api", location.id)

        with mock.patch.object(fetch_forecasts, "fetch_open_meteo", fake_open_meteo), \
                mock.patch.object(fetch_forecasts, "fetch_met_norway", fake_met_norway), \
                mock.patch.object(fetch_forecasts, "fetch_weatherapi", fake_weatherapi):
            records = fetch_forecasts.fetch_all_forecasts(
                FakeSession({}), TARGET, api_key="secret", captured_at=CAPTURED_AT
            )

        source_ids = {record.source_id for record in records}
        self.assertEqual({"open_meteo_gfs", "met_norway", "weather_api"}, source_ids)
        self.assertEqual(9, len(records))
        self.assertEqual(3, len({record.location_id for record in records}))


class StationGroundTruthTest(unittest.TestCase):
    def test_summarizes_metar_reports_into_local_days(self) -> None:
        payload = [
            {
                "obsTime": "2026-12-08T23:00:00.000Z",
                "temp": 30,
                "wxString": None,
                "rawOb": "METAR SAZR 082300Z 24003KT 9999 FEW035 30/14 Q1006",
            },
            {
                "obsTime": "2026-12-09T02:00:00.000Z",
                "temp": 24,
                "wxString": None,
                "rawOb": "METAR SAZR 090200Z 24003KT 9999 FEW035 24/14 Q1006",
            },
            {
                "obsTime": "2026-12-09T12:00:00.000Z",
                "temp": 28,
                "wxString": None,
                "rawOb": "METAR SAZR 091200Z 24003KT 9999 FEW035 28/14 Q1006",
            },
            {
                "obsTime": "2026-12-09T15:00:00.000Z",
                "temp": 31,
                "wxString": "SHRA",
                "rawOb": "METAR SAZR 091500Z 24003KT 5000 SHRA SCT020 31/18 Q1004",
            },
        ]

        truth = evaluate_accuracy.fetch_station_ground_truth(
            FakeSession(payload), "SAZR", "santa_rosa", hours=240
        )

        first = truth[date(2026, 12, 8)]
        self.assertAlmostEqual(30.0, first.max_temp_c)
        self.assertAlmostEqual(24.0, first.min_temp_c)
        self.assertFalse(first.rain_observed)
        self.assertEqual("station", first.origin)

        second = truth[date(2026, 12, 9)]
        self.assertAlmostEqual(31.0, second.max_temp_c)
        self.assertAlmostEqual(28.0, second.min_temp_c)
        self.assertTrue(second.rain_observed)


class ReanalysisGroundTruthTest(unittest.TestCase):
    def test_builds_daily_truth_and_applies_the_rain_threshold(self) -> None:
        payload = {
            "daily": {
                "time": ["2026-12-03", "2026-12-04"],
                "temperature_2m_max": [29.9, 31.6],
                "temperature_2m_min": [14.2, 13.8],
                "precipitation_sum": [0.0, 0.7],
            }
        }
        location = LOCATIONS_BY_ID["doblas"]

        truth = evaluate_accuracy.fetch_reanalysis_ground_truth(
            FakeSession(payload),
            location,
            start_date=date(2026, 12, 3),
            end_date=date(2026, 12, 4),
        )

        self.assertFalse(truth[date(2026, 12, 3)].rain_observed)
        self.assertTrue(truth[date(2026, 12, 4)].rain_observed)
        self.assertAlmostEqual(31.6, truth[date(2026, 12, 4)].max_temp_c)
        self.assertEqual("reanalysis", truth[date(2026, 12, 4)].origin)


if __name__ == "__main__":
    unittest.main()
