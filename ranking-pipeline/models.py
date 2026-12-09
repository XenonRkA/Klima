"""Typed records exchanged between the fetcher, evaluator and aggregator."""

from __future__ import annotations

from dataclasses import dataclass
from datetime import date, datetime
from typing import Any


def _iso_date(value: date) -> str:
    return value.isoformat()


def _parse_date(value: str) -> date:
    return date.fromisoformat(value)


def _iso_timestamp(value: datetime) -> str:
    return value.isoformat(timespec="seconds").replace("+00:00", "Z")


def _parse_timestamp(value: str) -> datetime:
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


@dataclass(frozen=True)
class ForecastRecord:
    """A source D+1 forecast captured the day before the target date."""

    source_id: str
    location_id: str
    target_date: date
    max_temp_c: float | None
    min_temp_c: float | None
    rain_probability_pct: int | None
    precipitation_mm: float | None
    captured_at: datetime

    @property
    def key(self) -> tuple[str, str, date]:
        return (self.source_id, self.location_id, self.target_date)

    def to_dict(self) -> dict[str, Any]:
        return {
            "sourceId": self.source_id,
            "locationId": self.location_id,
            "targetDate": _iso_date(self.target_date),
            "maxTempC": self.max_temp_c,
            "minTempC": self.min_temp_c,
            "rainProbabilityPct": self.rain_probability_pct,
            "precipitationMm": self.precipitation_mm,
            "capturedAt": _iso_timestamp(self.captured_at),
        }

    @classmethod
    def from_dict(cls, payload: dict[str, Any]) -> "ForecastRecord":
        return cls(
            source_id=payload["sourceId"],
            location_id=payload["locationId"],
            target_date=_parse_date(payload["targetDate"]),
            max_temp_c=payload.get("maxTempC"),
            min_temp_c=payload.get("minTempC"),
            rain_probability_pct=payload.get("rainProbabilityPct"),
            precipitation_mm=payload.get("precipitationMm"),
            captured_at=_parse_timestamp(payload["capturedAt"]),
        )


@dataclass(frozen=True)
class GroundTruth:
    """Observed daily values used to score a forecast."""

    location_id: str
    target_date: date
    max_temp_c: float | None
    min_temp_c: float | None
    precipitation_mm: float | None
    rain_observed: bool | None
    origin: str  # "station" | "reanalysis"

    @property
    def has_temperature(self) -> bool:
        return self.max_temp_c is not None and self.min_temp_c is not None


@dataclass(frozen=True)
class EvaluationRecord:
    """One source scored against one day of ground truth."""

    source_id: str
    location_id: str
    target_date: date
    max_error_c: float
    min_error_c: float
    temp_error_c: float
    predicted_rain: bool | None
    observed_rain: bool | None
    rain_match: bool | None
    daily_score: float
    ground_truth_origin: str
    evaluated_at: datetime

    @property
    def key(self) -> tuple[str, str, date]:
        return (self.source_id, self.location_id, self.target_date)

    def to_dict(self) -> dict[str, Any]:
        return {
            "sourceId": self.source_id,
            "locationId": self.location_id,
            "targetDate": _iso_date(self.target_date),
            "maxErrorC": self.max_error_c,
            "minErrorC": self.min_error_c,
            "tempErrorC": self.temp_error_c,
            "predictedRain": self.predicted_rain,
            "observedRain": self.observed_rain,
            "rainMatch": self.rain_match,
            "dailyScore": self.daily_score,
            "groundTruthOrigin": self.ground_truth_origin,
            "evaluatedAt": _iso_timestamp(self.evaluated_at),
        }

    @classmethod
    def from_dict(cls, payload: dict[str, Any]) -> "EvaluationRecord":
        return cls(
            source_id=payload["sourceId"],
            location_id=payload["locationId"],
            target_date=_parse_date(payload["targetDate"]),
            max_error_c=payload["maxErrorC"],
            min_error_c=payload["minErrorC"],
            temp_error_c=payload["tempErrorC"],
            predicted_rain=payload.get("predictedRain"),
            observed_rain=payload.get("observedRain"),
            rain_match=payload.get("rainMatch"),
            daily_score=payload["dailyScore"],
            ground_truth_origin=payload.get("groundTruthOrigin", "unknown"),
            evaluated_at=_parse_timestamp(payload["evaluatedAt"]),
        )
