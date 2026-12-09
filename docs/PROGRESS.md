# Project Progress — Klima

## Current Status
- **Active Stage:** `STAGE 3 — Unified Accuracy Ranking Pipeline` (2 gated phases)
- **State:** `PHASE 1 COMPLETED — AWAITING USER APPROVAL FOR STAGE 3 — PHASE 2`
- **Authorization:** Stage 3 Phase 1 is implemented, tested and published to `ranking-pipeline/data/ranking.json`. **DO NOT start Phase 2 until the user explicitly approves it.**
- **Previous Stages:** `STAGE 1` → `APPROVED (2026-12-09)`; `STAGE 2` → `APPROVED (2026-12-09)`

## Latest Handoff Checkpoint (Single Source of Truth)
*(Agents: overwrite this section after every completed milestone and before ending any session so a fresh session can resume without losing context.)*
- **Last Completed Action:** Stage 3 Phase 1 complete. (1) Added the 3-minute manual-refresh cooldown with a non-intrusive Spanish snackbar and aligned the 24 h chart to the rounded current hour. (2) Built the complete standalone Python ranking pipeline under `ranking-pipeline/` with per-source fault isolation, D-1 METAR ground truth for Santa Rosa, D-5 Open-Meteo reanalysis truth for Doblas/Macachín, the 30-day scoring window and append-only history. (3) Added the daily GitHub Actions workflow and published a valid warming-up `ranking.json` from a real dry run.
- **Files Recently Created/Modified:**
  - Android polish: `domain/usecase/RefreshCooldown.kt`, `ui/home/HomeEvent.kt`, `ui/home/HomeViewModel.kt`, `ui/home/HomeScreen.kt`, `MainActivity.kt`, `ui/components/ChartSeries.kt`, `ui/components/TemperatureChart.kt`, `res/values/strings.xml`
  - Android tests: `app/src/test/java/com/kevdev/klima/domain/usecase/RefreshCooldownTest.kt` (6 tests), `app/src/test/java/com/kevdev/klima/ui/components/ChartSeriesTest.kt` (5 tests)
  - Pipeline: `ranking-pipeline/{config,models,fetch_forecasts,evaluate_accuracy,run_daily}.py`, `requirements.txt`, `README.md`, `.gitignore`
  - Pipeline tests: `ranking-pipeline/tests/{test_scoring,test_fetchers,test_run_daily}.py` (35 tests total)
  - Data: `ranking-pipeline/data/ranking.json`, `ranking-pipeline/data/history/forecasts/2026-12-09.json`, `.gitkeep` files for the history folders
  - CI: `.github/workflows/update-ranking.yml`
- **Build & Test Status:** `PASS`
  - Android: `.\gradlew.bat testDebugUnitTest assembleDebug` → `BUILD SUCCESSFUL`; **68/68 tests across 15 suites**, 0 failures.
  - Python: `python -m unittest discover -s tests -q` → **35/35 tests**, 0 failures.
  - Dry run: `python run_daily.py` → exit 0; captured **12 forecasts** (4 sources × 3 cities) for 2026-12-10 and wrote a schema-valid `ranking.json` in the warming-up state (`daysEvaluated = 0`, `accuracyPct = null`).
- **Next Immediate Step:** Wait for explicit user approval. On approval, start Stage 3 Phase 2 Task 1: add `RankingRepository` + `ranking.json` parsing, Room/DataStore cache and parsing/cache unit tests; then navigation, `RankingScreen` and Home rank badges.
- **Open Blockers / Notes:**
  - The physical device rejected the new APK with `INSTALL_FAILED_USER_RESTRICTED` (MIUI "Install via USB" restriction). Both polish fixes are covered by unit tests and the build passes; the Stage 2 device smoke test remains the last visual baseline.
  - The ranking is intentionally warming up: Santa Rosa needs 1 day of history, Doblas/Macachín need 5 days. No fake accuracy data is ever written.
  - `WEATHER_API_KEY` is optional for the pipeline (env var first, repo `local.properties` fallback); without it WeatherAPI is skipped and the other three sources still run.
  - Python on Windows needs the `tzdata` package for `America/Argentina/Salta`; it is pinned in `requirements.txt`.
  - Phase 2 needs the final GitHub raw URL for `ranking.json` and, if available, a free `WEATHER_API_KEY` repository secret.

---

## Stage 1 Checklist (`docs/stages/STAGE_1_MVP.md`)
- [x] Configure Gradle dependencies (`libs.versions.toml` + `app/build.gradle.kts`) & `INTERNET` permission
- [x] Implement domain models (`Location`, `WeatherCondition`, `SourceForecast`, `WeatherSourceAdapter`)
- [x] Implement 4 free weather adapters (Open-Meteo ECMWF, MET Norway, WeatherAPI, SMN / Open-Meteo GFS)
- [x] Implement Room local cache (30-min TTL) & concurrent `ForecastRepository`
- [x] Build basic Material 3 MVP screen with Santa Rosa / Doblas / Macachín selector
- [x] Pass unit tests & `.\gradlew.bat testDebugUnitTest assembleDebug`
- [x] **Stage 1 Gate:** Report summary in Spanish & await user approval → **APPROVED by user on 2026-12-09**

## Stage 2 Checklist (`docs/stages/STAGE_2_COMPARISON_UI.md`) — **COMPLETED**
- [x] Implement `ComputeConsensusUseCase` + unit tests
- [x] Design Material 3 theme (Light/Dark) & Consensus Hero Banner
- [x] Build 24h overlaid temperature comparison chart
- [x] Build comparative metrics table & 3–5 day forecast comparison
- [x] Add DataStore default/favorite location & offline cache UX indicators
- [x] Pass unit tests & `.\gradlew.bat testDebugUnitTest assembleDebug`
- [x] **Stage 2 Gate:** Report summary in Spanish & await user approval

## Stage 3 Checklist (`docs/stages/STAGE_3_RANKING_PIPELINE.md` — 2 Gated Phases)
### Stage 3 — Phase 1 (Stage 2 Polish + Python Pipeline & GitHub Actions) — **COMPLETED**
- [x] Add manual pull-to-refresh cooldown (3–5 min) in `HomeViewModel` + unit test
- [x] Fix 24 h chart start alignment at `"Ahora"` in `TemperatureChart.kt`
- [x] Build Python daily forecast fetcher & ground-truth evaluator (`ranking-pipeline/`)
- [x] Implement Santa Rosa real-time station tracking & Doblas/Macachín 5-day reanalysis lag
- [x] Implement 30-day rolling accuracy scoring formula + Python unit tests & dry-run
- [x] Create `.github/workflows/update-ranking.yml` & `ranking-pipeline/data/ranking.json`
- [x] **Stage 3 — Phase 1 Gate (HARD STOP):** Pass Android + Python tests, update checkpoint, report in Spanish & await user approval

### Stage 3 — Phase 2 (Android Ranking Integration)
- [ ] Implement `RankingRepository`, `ranking.json` parser, local cache & unit tests
- [ ] Build Material 3 `RankingScreen` (overall + per-city leaderboard, tracking badges, warming-up state) & bottom nav
- [ ] Add subtle source accuracy/rank badges on the main comparison screen
- [ ] Pass `.\gradlew.bat testDebugUnitTest assembleDebug`
- [ ] **Stage 3 — Phase 2 Gate (Final):** Report final summary & GitHub Secrets setup in Spanish

---

## Technical Decisions Log
- **Networking:** OkHttp + `kotlinx.serialization` instead of Retrofit/Ktor. Adapters build their own URLs and parse typed DTOs; `HttpFetcher` keeps them unit-testable with a fake and centralizes the descriptive `User-Agent` required by MET Norway.
- **SMN fallback:** SMN Argentina has no stable unauthenticated public JSON endpoint, so the 4th source is **Open-Meteo GFS** (`models=gfs_seamless`, `sourceId = open_meteo_gfs`), as approved in `docs/WEATHER_SOURCES.md`.
- **MET Norway derivations:** `feelsLikeC` is computed locally with the Steadman apparent temperature formula (`Ta + 0.33e − 0.70ws − 4.00`, `e` from temperature and relative humidity) because the `/compact` endpoint has no feels-like field. `rainProbabilityPct` stays `null`; `precipitationMm` comes from `next_1_hours` then `next_6_hours`; `symbol_code` maps into `WeatherCondition`. The descriptive `User-Agent` is sent on every request and local caching (30-min TTL) is applied by the repository.
- **Open-Meteo requests:** `timeformat=unixtime`, `wind_speed_unit=kmh`, `timezone=America/Argentina/Salta`, `forecast_days=5`; ECMWF uses `ecmwf_ifs025`.
- **Cache storage:** Room table `cached_forecasts` keyed by `(locationId, sourceId)`, storing the normalized forecast as JSON (`ForecastCacheCodec`) plus `fetchedAtMillis`. Keeps the schema stable as provider metrics evolve.
- **TTL & fault isolation:** 30-minute TTL (`ForecastTtl`), manual refresh bypasses it. All adapters run concurrently (`async` + `awaitAll`). On failure, a stale cached entry is served with `isStale = true`; otherwise the source returns a typed `SourceError` (`MISSING_API_KEY`, `NETWORK`, `SERVER`, `UNKNOWN`) mapped to Spanish strings in the UI.
- **Consensus engine:** `ComputeConsensusUseCase` aggregates only `SourceForecastResult.Success` entries. Temperature consensus = min/max/average/spread of `currentTempC`. Rain vote uses the documented rule (`rainProbabilityPct >= 40`, or `precipitationMm >= 0.5`, or a wet condition only when both numeric fields are `null`). Confidence starts from the temperature sample (HIGH: ≥3 sources and spread ≤3 °C; MEDIUM: ≥2 sources and spread ≤6 °C; otherwise LOW) and is capped at MEDIUM on a rain majority, forced to LOW on a 2-vs-2 tie. Insights are typed; Spanish copy is resolved in the UI.
- **Rain cell fallback:** `formatRainValue` shows the probability when present and `precipitationMm` with one decimal otherwise, so providers without a probability (MET Norway) never render an empty cell.
- **Favorites:** DataStore stores `favoriteLocationIds` as a string set next to the selected city id; the location sheet and the header star both toggle the same flow, so the state survives process death.
- **Theme:** Custom sky-blue/slate/sun palette with explicit `surfaceContainer*`, `surfaceDim` and `surfaceBright` values for both light and dark schemes (dynamic color off) so cards stay in-brand instead of falling back to the Material baseline purple. Source colors are stable per provider across chart, legend and matrix.
- **API key handling:** `WEATHER_API_KEY` is read from `local.properties` at build time into `BuildConfig`; blank is safe (adapter fails with `MissingApiKeyException` before any network call).
- **Settings:** DataStore Preferences stores the last selected city; restored on app start and survives process death.
- **Toolchain quirk:** AGP 9.4.1's built-in Kotlin rejects KSP source-set registration unless `android.disallowKotlinSourceSets=false` is set.
- **Refresh cooldown:** `RefreshCooldown` is an injectable 3-minute gate (`tryAcquire`) used only by manual pull-to-refresh; the initial load and city switches bypass it. A rejected refresh keeps the current data and emits a one-shot `HomeEvent.RefreshCoolingDown` rendered as a snackbar, so `HomeUiState` stays free of transient UI events.
- **Chart alignment:** `buildChartSeries` starts at `now.truncatedTo(HOURS)`, includes readings up to one hour before that boundary clamped to `x = 0`, keeps the latest reading when several collapse onto the same hour, and ends 24 h after the rounded hour. `TemperatureChart` only maps that pure series to colors/labels, so the math stays unit-testable.
- **Ranking pipeline shape:** A daily run captures D+1 forecasts for all four sources and all three cities, then scores only forecasts whose ground truth is ripe. This keeps the free API usage at 1 forecast call per source/city/day and never invents historical data. Forecasts and scores are stored under `data/history/forecasts/YYYY-MM-DD.json` and `data/history/evaluations/YYYY-MM-DD.json`; re-runs merge by `(sourceId, locationId, targetDate)` and never mutate previous days.
- **Ground truth:** Santa Rosa uses AWC METAR reports for `SAZR` (D-1, daily max/min from all reports, rain from present-weather groups) and degrades gracefully when a day is missing. Doblas and Macachín use the Open-Meteo Historical API at the exact app coordinates after the 5-day reanalysis consolidation lag.
- **Pipeline scoring:** temperature accuracy = `100 - 10 × mean(|max error|, |min error|)` clamped at 0; rain hit = 100 when the documented rain signal (`prob >= 40%` or `mm >= 0.5`) matches observed rain, otherwise 0; daily score = 75% temperature + 25% rain (temperature-only when the rain signal is unknown). The leaderboard averages the last 30 calendar days per source/city, plus an overall leaderboard, with `daysEvaluated`, `lastEvaluatedDate` and half-up rounding.
- **Python dependencies:** only `requests` plus the standard library; `tzdata` is included for Windows because `zoneinfo` has no bundled IANA database there. Tests use `unittest` and fake sessions, so they never touch the network.
- **Ranking publication:** `data/ranking.json` is schema version 1 (`overall`, `locations`, `tracking` = `STATION_REALTIME`/`REANALYSIS_LAGGED`, `lagDays`, source stats with nullable accuracy while warming up). The workflow runs daily at 11:00 UTC with `workflow_dispatch`, runs the Python tests, executes `run_daily.py`, and commits `data/` with the default `GITHUB_TOKEN` (`contents: write`).
