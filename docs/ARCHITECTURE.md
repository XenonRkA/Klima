# Technical Architecture — Klima

## 1. Android App Stack
- **Language:** Kotlin (`2.2.10`), Coroutines + Flow.
- **UI:** Jetpack Compose + Material 3 (Dynamic/Dark theme ready, clean modern cards).
- **Build System:** Gradle Kotlin DSL (`build.gradle.kts`) with Version Catalog (`gradle/libs.versions.toml`).
- **Networking:** Ktor Client (or Retrofit + OkHttp) + `kotlinx.serialization` for JSON parsing.
- **Local Persistence / Cache:** Room (for cached forecasts and locations) + DataStore Preferences (for settings and last-selected city).
- **Architecture Pattern:** Clean Architecture + MVVM (`ui` -> `domain` -> `data`).

## 2. Package Structure (`com.kevdev.klima`)
```text
com.kevdev.klima
├── data
│   ├── local          # Room DB, DAOs, entities, DataStore
│   ├── remote         # HTTP client setup, DTOs, API clients
│   │   └── adapters   # WeatherSourceAdapter implementations (1 per provider)
│   └── repository     # ForecastRepository, RankingRepository
├── domain
│   ├── model          # Unified WeatherForecast, WeatherCondition, ConsensusSummary, SourceRanking
│   ├── adapter        # WeatherSourceAdapter interface
│   └── usecase        # FetchAllForecastsUseCase, ComputeConsensusUseCase
└── ui
    ├── theme          # Material 3 color scheme, typography, shapes
    ├── components     # Reusable cards, consensus banner, overlaid temp chart
    └── screens        # HomeComparisonScreen, LocationSelectorScreen, RankingScreen
```

## 3. Unified Domain Model & Adapter Pattern
Each weather provider formats conditions, units, and timestamps differently. Every provider MUST implement:
```kotlin
interface WeatherSourceAdapter {
    val sourceId: String          // e.g., "open_meteo_ecmwf", "met_norway", "weather_api", "smn_or_gfs"
    val displayName: String       // Human-readable name shown in UI
    suspend fun fetchForecast(lat: Double, lon: Double): Result<SourceForecast>
}
```
- **Fault Isolation:** `FetchAllForecastsUseCase` executes all registered adapters concurrently (`async` / `awaitAll`). A failure in one adapter returns a partial error state for that source without blocking the remaining sources.
- **Condition Normalization:** Map every provider's weather code/text into a unified `WeatherCondition` enum (e.g., `CLEAR`, `PARTLY_CLOUDY`, `CLOUDY`, `FOG`, `DRIZZLE`, `RAIN`, `STORM`, `WINDY`, `SNOW`, `UNKNOWN`).

## 4. Caching Strategy (Zero-Server Mode)
- Cache responses locally per `(locationId, sourceId)` with a `fetchedAtMillis` timestamp.
- **TTL:** 30–60 minutes (configurable constant). On app launch, show cached data immediately if fresh; support manual pull-to-refresh with a short cooldown (e.g., 5 minutes) to protect free API quotas.

## 5. Unified Accuracy Ranking Pipeline (Stage 3)
- Lives in the same repository under `ranking-pipeline/` and `.github/workflows/update-ranking.yml`.
- A scheduled Python script runs daily via GitHub Actions (free tier):
  1. Fetches next-day forecasts from the 4 sources for Santa Rosa, Doblas, and Macachín and appends them to a historical JSON/JSONL log.
  2. Fetches ground truth: real station observations for Santa Rosa (`D-1`), and Open-Meteo Historical API for Doblas and Macachín (`D-5` lag).
  3. Computes rolling 30-day accuracy scores and writes a clean `data/ranking.json`.
  4. Commits updated data to the repo so the Android app fetches `ranking.json` via raw GitHub URL or GitHub Pages at $0 cost.
