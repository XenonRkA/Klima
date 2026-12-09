"""Static configuration for the Klima accuracy ranking pipeline.

Everything here must stay aligned with the Android app: source ids are the same
strings used by the adapters, and the coordinates mirror `DefaultLocations`.
"""

from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path

# --- Paths -----------------------------------------------------------------

BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = BASE_DIR / "data"
HISTORY_DIR = DATA_DIR / "history"
FORECAST_HISTORY_DIR = HISTORY_DIR / "forecasts"
EVALUATION_HISTORY_DIR = HISTORY_DIR / "evaluations"
RANKING_PATH = DATA_DIR / "ranking.json"
LOCAL_PROPERTIES_PATH = BASE_DIR.parent / "local.properties"

# --- Time & network --------------------------------------------------------

TIMEZONE = "America/Argentina/Salta"
USER_AGENT = "KlimaRankingPipeline/1.0 (Klima Android weather app; free-tier ranking)"
REQUEST_TIMEOUT_SECONDS = 40

# --- Scoring ---------------------------------------------------------------

ROLLING_WINDOW_DAYS = 30
RAIN_PROBABILITY_THRESHOLD_PCT = 40
RAIN_MM_THRESHOLD = 0.5
# A daily average temperature error of 10 C or worse scores 0 on temperature.
ACCURACY_LOSS_PER_DEGREE = 10.0
TEMPERATURE_WEIGHT = 0.75
RAIN_WEIGHT = 0.25

# --- Sources ---------------------------------------------------------------

SOURCE_DISPLAY_NAMES: dict[str, str] = {
    "open_meteo_ecmwf": "Open-Meteo (ECMWF)",
    "open_meteo_gfs": "Open-Meteo (GFS)",
    "met_norway": "MET Norway (Yr)",
    "weather_api": "WeatherAPI.com",
}

OPEN_METEO_FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
OPEN_METEO_ARCHIVE_URL = "https://archive-api.open-meteo.com/v1/archive"
MET_NORWAY_URL = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
WEATHER_API_URL = "https://api.weatherapi.com/v1/forecast.json"
STATION_OBSERVATIONS_URL = "https://aviationweather.gov/api/data/metar"


# --- Locations -------------------------------------------------------------

STATION_REALTIME = "STATION_REALTIME"
REANALYSIS_LAGGED = "REANALYSIS_LAGGED"


@dataclass(frozen=True)
class LocationConfig:
    """One tracked city and the ground-truth strategy used to score it."""

    id: str
    name: str
    latitude: float
    longitude: float
    strategy: str
    lag_days: int
    station_id: str | None = None


LOCATIONS: tuple[LocationConfig, ...] = (
    LocationConfig(
        id="santa_rosa",
        name="Santa Rosa",
        latitude=-36.6167,
        longitude=-64.2833,
        strategy=STATION_REALTIME,
        # Observations for day D are complete the following day.
        lag_days=1,
        station_id="SAZR",
    ),
    LocationConfig(
        id="doblas",
        name="Doblas",
        latitude=-37.1500,
        longitude=-64.0167,
        strategy=REANALYSIS_LAGGED,
        # Open-Meteo reanalysis consolidates the daily reading after ~5 days.
        lag_days=5,
    ),
    LocationConfig(
        id="macachin",
        name="Macachín",
        latitude=-37.1333,
        longitude=-63.6667,
        strategy=REANALYSIS_LAGGED,
        lag_days=5,
    ),
)

LOCATIONS_BY_ID: dict[str, LocationConfig] = {location.id: location for location in LOCATIONS}


def station_for(location_id: str) -> str | None:
    location = LOCATIONS_BY_ID.get(location_id)
    return location.station_id if location else None


def lag_days_for(location_id: str) -> int:
    location = LOCATIONS_BY_ID.get(location_id)
    if location is None:
        raise KeyError(f"Unknown location id: {location_id}")
    return location.lag_days
