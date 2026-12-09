"""Fetch tomorrow's daily forecast from every free Klima source.

The pipeline captures D+1 forecasts once per run and stores them as history, so
they can be scored later against station observations (Santa Rosa) or the
lagged reanalysis (Doblas / Macachín). Failures are isolated per source: one
provider being down never blocks the rest of the run.
"""

from __future__ import annotations

import logging
from datetime import date, datetime, timedelta
from typing import Any, Callable
from zoneinfo import ZoneInfo

import requests

import config
from models import ForecastRecord

LOGGER = logging.getLogger("klima.fetch")


class SourceFetchError(RuntimeError):
    """Raised when a provider payload cannot be turned into a forecast."""


def _get_json(
    session: requests.Session,
    url: str,
    params: dict[str, Any],
    log: logging.Logger = LOGGER,
) -> dict[str, Any]:
    headers = {"User-Agent": config.USER_AGENT, "Accept": "application/json"}
    response = session.get(
        url,
        params=params,
        headers=headers,
        timeout=config.REQUEST_TIMEOUT_SECONDS,
    )
    if response.status_code != 200:
        log.warning("%s returned HTTP %s: %s", url, response.status_code, response.text[:200])
        raise SourceFetchError(f"HTTP {response.status_code} from {url}")
    return response.json()


# --- Open-Meteo (ECMWF & GFS) ----------------------------------------------


def fetch_open_meteo(
    session: requests.Session,
    location: config.LocationConfig,
    model: str,
    target_date: date,
    captured_at: datetime,
    log: logging.Logger = LOGGER,
) -> ForecastRecord:
    source_id = "open_meteo_ecmwf" if model.startswith("ecmwf") else "open_meteo_gfs"
    payload = _get_json(
        session,
        config.OPEN_METEO_FORECAST_URL,
        {
            "latitude": location.latitude,
            "longitude": location.longitude,
            "daily": "temperature_2m_max,temperature_2m_min,"
            "precipitation_sum,precipitation_probability_max",
            "models": model,
            "timezone": config.TIMEZONE,
            "forecast_days": 2,
        },
        log,
    )
    record = parse_open_meteo(payload, source_id, location.id, target_date, captured_at)
    log.info("%s %s: max %s / min %s", source_id, location.id, record.max_temp_c, record.min_temp_c)
    return record


def parse_open_meteo(
    payload: dict[str, Any],
    source_id: str,
    location_id: str,
    target_date: date,
    captured_at: datetime,
) -> ForecastRecord:
    daily = payload.get("daily") or {}
    dates = daily.get("time") or []
    if target_date.isoformat() not in dates:
        raise SourceFetchError(f"{source_id} has no daily entry for {target_date}")
    index = dates.index(target_date.isoformat())

    def value(key: str) -> Any:
        values = daily.get(key) or []
        return values[index] if index < len(values) else None

    return ForecastRecord(
        source_id=source_id,
        location_id=location_id,
        target_date=target_date,
        max_temp_c=_as_float(value("temperature_2m_max")),
        min_temp_c=_as_float(value("temperature_2m_min")),
        rain_probability_pct=_as_int(value("precipitation_probability_max")),
        precipitation_mm=_as_precipitation(value("precipitation_sum")),
        captured_at=captured_at,
    )


# --- MET Norway -------------------------------------------------------------


def fetch_met_norway(
    session: requests.Session,
    location: config.LocationConfig,
    target_date: date,
    captured_at: datetime,
    log: logging.Logger = LOGGER,
) -> ForecastRecord:
    payload = _get_json(
        session,
        config.MET_NORWAY_URL,
        {"lat": location.latitude, "lon": location.longitude},
        log,
    )
    record = parse_met_norway(payload, location.id, target_date, captured_at)
    log.info("met_norway %s: max %s / min %s", location.id, record.max_temp_c, record.min_temp_c)
    return record


def parse_met_norway(
    payload: dict[str, Any],
    location_id: str,
    target_date: date,
    captured_at: datetime,
) -> ForecastRecord:
    zone = ZoneInfo(config.TIMEZONE)
    temperatures: list[float] = []
    precipitation_mm = 0.0

    for entry in payload.get("properties", {}).get("timeseries", []):
        timestamp = datetime.fromisoformat(entry["time"].replace("Z", "+00:00"))
        if timestamp.astimezone(zone).date() != target_date:
            continue

        details = entry.get("data", {}).get("instant", {}).get("details", {})
        temperature = _as_float(details.get("air_temperature"))
        if temperature is not None:
            temperatures.append(temperature)

        next_data = entry.get("data", {}).get("next_1_hours")
        if next_data is None:
            next_data = entry.get("data", {}).get("next_6_hours")
        amount = _as_float(
            (next_data or {}).get("details", {}).get("precipitation_amount")
        )
        if amount is not None:
            precipitation_mm += amount

    if not temperatures:
        raise SourceFetchError(f"met_norway has no temperatures for {target_date}")

    return ForecastRecord(
        source_id="met_norway",
        location_id=location_id,
        target_date=target_date,
        max_temp_c=max(temperatures),
        min_temp_c=min(temperatures),
        # The /compact endpoint exposes no rain probability.
        rain_probability_pct=None,
        precipitation_mm=round(precipitation_mm, 2),
        captured_at=captured_at,
    )


# --- WeatherAPI.com ---------------------------------------------------------


def fetch_weatherapi(
    session: requests.Session,
    location: config.LocationConfig,
    target_date: date,
    captured_at: datetime,
    api_key: str,
    log: logging.Logger = LOGGER,
) -> ForecastRecord:
    if not api_key:
        raise SourceFetchError("WEATHER_API_KEY is not configured")

    payload = _get_json(
        session,
        config.WEATHER_API_URL,
        {
            "key": api_key,
            "q": f"{location.latitude},{location.longitude}",
            "days": 2,
            "lang": "es",
        },
        log,
    )
    record = parse_weatherapi(payload, location.id, target_date, captured_at)
    log.info("weather_api %s: max %s / min %s", location.id, record.max_temp_c, record.min_temp_c)
    return record


def parse_weatherapi(
    payload: dict[str, Any],
    location_id: str,
    target_date: date,
    captured_at: datetime,
) -> ForecastRecord:
    forecast_days = (payload.get("forecast") or {}).get("forecastday") or []
    for entry in forecast_days:
        if entry.get("date") != target_date.isoformat():
            continue
        day = entry.get("day") or {}
        return ForecastRecord(
            source_id="weather_api",
            location_id=location_id,
            target_date=target_date,
            max_temp_c=_as_float(day.get("maxtemp_c")),
            min_temp_c=_as_float(day.get("mintemp_c")),
            rain_probability_pct=_as_int(day.get("daily_chance_of_rain")),
            precipitation_mm=_as_precipitation(day.get("totalprecip_mm")),
            captured_at=captured_at,
        )
    raise SourceFetchError(f"weather_api has no daily entry for {target_date}")


# --- Orchestration ----------------------------------------------------------


def fetch_all_forecasts(
    session: requests.Session,
    target_date: date,
    api_key: str | None,
    captured_at: datetime,
    log: logging.Logger = LOGGER,
) -> list[ForecastRecord]:
    """Fetch D+1 from all four sources, isolating per-source failures."""
    records: list[ForecastRecord] = []

    def attempt(source_id: str, fetcher: Callable[[], ForecastRecord]) -> None:
        try:
            records.append(fetcher())
        except Exception as error:  # noqa: BLE001 - fault isolation is the point
            log.warning("%s failed: %s", source_id, error)

    for location in config.LOCATIONS:
        attempt(
            "open_meteo_ecmwf",
            lambda location=location: fetch_open_meteo(
                session, location, "ecmwf_ifs025", target_date, captured_at, log
            ),
        )
        attempt(
            "open_meteo_gfs",
            lambda location=location: fetch_open_meteo(
                session, location, "gfs_seamless", target_date, captured_at, log
            ),
        )
        attempt(
            "met_norway",
            lambda location=location: fetch_met_norway(
                session, location, target_date, captured_at, log
            ),
        )
        if api_key:
            attempt(
                "weather_api",
                lambda location=location: fetch_weatherapi(
                    session, location, target_date, captured_at, api_key, log
                ),
            )
        else:
            log.warning("weather_api skipped for %s: no API key", location.id)

    return records


def tomorrow_in_location_timezone(now: datetime | None = None) -> date:
    now = now or datetime.now(tz=ZoneInfo(config.TIMEZONE))
    return now.astimezone(ZoneInfo(config.TIMEZONE)).date() + timedelta(days=1)


def _as_float(value: Any) -> float | None:
    if value is None or value == "":
        return None
    try:
        return float(value)
    except (TypeError, ValueError):
        return None


def _as_precipitation(value: Any) -> float | None:
    """Interpolated reanalysis can return tiny negatives; accumulation cannot."""
    amount = _as_float(value)
    return None if amount is None else max(0.0, amount)


def _as_int(value: Any) -> int | None:
    if value is None or value == "":
        return None
    try:
        return int(round(float(value)))
    except (TypeError, ValueError):
        return None
