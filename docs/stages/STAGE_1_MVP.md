# Stage 1: Foundation, Data Layer & MVP

## Objective
Build a clean, compiling Android MVP that fetches weather data from the 4 free sources concurrently, normalizes them into a unified domain model, caches them locally, and renders basic cards for La Pampa locations.

## Tasks
1. **Gradle & Dependencies (`gradle/libs.versions.toml` & `app/build.gradle.kts`)**
   - Add networking (Ktor Client or Retrofit + OkHttp), `kotlinx.serialization`, Coroutines, Lifecycle/ViewModel Compose, Room (with KSP), DataStore, and Material Icons Extended.
   - Enable `BuildConfig` and wire optional `WEATHER_API_KEY` from `local.properties` safely (default to empty string if absent).
   - Add `INTERNET` permission in `AndroidManifest.xml`.
2. **Domain Layer (`domain/`)**
   - Define `Location`, `WeatherCondition`, `SourceForecast`, `HourlyPoint`, `DailyPoint`, and `WeatherSourceAdapter`.
   - Seed the 3 default La Pampa locations: **Santa Rosa** (`-36.6167, -64.2833`), **Doblas** (`-37.1500, -64.0167`), and **Macachín** (`-37.1333, -63.6667`).
3. **4 Weather Source Adapters (`data/remote/adapters/`)**
   - Implement `OpenMeteoEcmwfAdapter`, `MetNorwayAdapter` (with proper `User-Agent`), `WeatherApiAdapter` (graceful handling if key is missing), and `SmnOrGfsAdapter` (SMN if stable, otherwise Open-Meteo GFS fallback).
   - Normalize all provider condition codes into `WeatherCondition`.
4. **Local Cache & Repository (`data/local/`, `data/repository/`)**
   - Implement Room entity/DAO to cache `SourceForecast` per `(locationId, sourceId)` with a 30-minute TTL.
   - Implement `ForecastRepository` using parallel coroutines (`async`/`awaitAll`) with per-source fault isolation and pull-to-refresh support.
5. **Basic MVP Screen (`ui/`)**
   - Create a simple Material 3 screen showing the active city switcher (Santa Rosa / Doblas / Macachín), refresh button, last-updated timestamp, and 4 basic cards displaying each source's current temp, min/max, rain probability, wind, and status/error state.
6. **Unit Tests**
   - Write unit tests for condition mapping, JSON parsing for at least 2 adapters, and cache TTL logic.

## Acceptance Criteria & Stage Gate
- `.\gradlew.bat testDebugUnitTest assembleDebug` succeeds with zero errors.
- App launches cleanly and displays data from all free no-key sources (and graceful state or live data for WeatherAPI).
- Update `docs/PROGRESS.md` and **STOP** to report in Spanish to the user before Stage 2.
