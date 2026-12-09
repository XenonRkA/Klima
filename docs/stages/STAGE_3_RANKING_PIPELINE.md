# Stage 3: Unified Accuracy Ranking Pipeline (GitHub Actions) — 2 Phases

## Objective
Polish two minor Stage 2 details, build the $0 automated ranking backend using Python + GitHub Actions for Santa Rosa, Doblas, and Macachín, and integrate the live accuracy ranking into the Android app.

> **Execution Rule (2-Phase Gate):** Stage 3 MUST be executed in **two sequential phases** (`Stage 3 — Phase 1` and `Stage 3 — Phase 2`). You MUST **HARD STOP** at the end of Phase 1, update `docs/PROGRESS.md`, report in Spanish, and wait for explicit user approval before starting Phase 2.

---

## Stage 3 — Phase 1: Stage 2 Minor Polish + Python Ranking Pipeline & GitHub Actions

### Tasks
1. **Stage 2 Minor Polish (Android)**
   - **Manual Refresh Cooldown (`HomeViewModel.kt`):** Enforce a short cooldown (e.g., 3–5 minutes) on manual pull-to-refresh so repeated refreshes do not burn free API quotas (WeatherAPI / MET Norway). If triggered within cooldown, keep current fresh data without hitting the network (and optionally surface a brief non-intrusive notice or silent no-op). Add a unit test for cooldown behavior.
   - **24 h Chart Start Alignment (`TemperatureChart.kt`):** Update `buildSeries` so the current rounded hour (e.g., `16:00` when `now` is `16:12`) is not dropped by `point.time.isBefore(now)` (e.g., include the latest point at or up to 1 hour before `now` clamped to `x = 0f`), ensuring curves start cleanly at `"Ahora"` instead of leaving a gap on the left. Add/update a unit test if applicable.
2. **Ranking Pipeline Structure (`ranking-pipeline/`)**
   - Create a self-contained Python 3.12 project (`requirements.txt`, `config.py`, `fetch_forecasts.py`, `evaluate_accuracy.py`, `run_daily.py`) using only free libraries (`requests`, standard library).
   - Configure the 3 La Pampa locations with their tracking strategy:
     - **Santa Rosa:** `STATION_REALTIME` (evaluate `D-1` against observed station/METAR data; fallback gracefully if a daily reading is missing).
     - **Doblas & Macachín:** `REANALYSIS_LAGGED` (evaluate `D-5` against Open-Meteo Historical API using exact coordinates to respect the 3–5 day reanalysis consolidation lag).
3. **Scoring Formula (`evaluate_accuracy.py`)**
   - Compare each source's `D+1` forecast against ground truth:
     - Max temperature error (`|pred_max - actual_max|`)
     - Min temperature error (`|pred_min - actual_min|`)
     - Rain event hit/miss using the documented Rain Signal Rule (`rainProbabilityPct >= 40` OR `precipitationMm >= 0.5`) vs actual precipitation `>= 0.5 mm`.
   - Normalize into a 0–100 daily accuracy score per source and compute a **rolling 30-day average** (plus sample count `daysEvaluated` and last-updated timestamp).
   - Write unit tests (`pytest` or `unittest`) verifying the scoring math, rain rule, and lag handling.
4. **Static Data Artifacts & GitHub Actions Workflow**
   - Store append-only daily logs in `ranking-pipeline/data/history/` and publish the aggregated summary to `ranking-pipeline/data/ranking.json`.
   - Create `.github/workflows/update-ranking.yml` scheduled daily (e.g., 08:00 ART / 11:00 UTC) plus `workflow_dispatch` for manual runs. Read optional `WEATHER_API_KEY` from GitHub Secrets.

### Phase 1 Acceptance Criteria & HARD STOP Gate
- Android build & tests pass with the two Stage 2 polish fixes (`.\gradlew.bat testDebugUnitTest assembleDebug`).
- Python unit tests and a local dry-run of `run_daily.py` succeed and produce a valid `ranking-pipeline/data/ranking.json`.
- Update `docs/PROGRESS.md` (Latest Handoff Checkpoint + Phase 1 checklist, status `AWAITING USER APPROVAL FOR STAGE 3 — PHASE 2`).
- **HARD STOP:** Report Phase 1 completion in Spanish and wait for explicit user approval before starting Phase 2.

---

## Stage 3 — Phase 2: Android Ranking Integration & Final Verification

### Tasks
1. **Ranking Data Layer (`data/remote/`, `data/local/`, `data/repository/RankingRepository.kt`)**
   - Fetch `ranking.json` from the configured raw GitHub / GitHub Pages URL (keep URL configurable via a clean constant/BuildConfig field so the user can point it to their repo).
   - Cache `ranking.json` locally in Room/DataStore so the Ranking screen works offline and handles empty/warming-up states gracefully while initial days accumulate.
   - Add unit tests for `ranking.json` parsing, empty/warming-up states, and cache fallback.
2. **Ranking Screen (`ui/ranking/RankingScreen.kt`) & Navigation**
   - Add clean Material 3 navigation (e.g., bottom navigation bar with **Clima** and **Ranking**) without cluttering the Home screen.
   - Display overall & per-city leaderboard (Santa Rosa, Doblas, Macachín) with:
     - Accuracy percentage (0–100%), average temperature error (°C), rain hit rate, and `daysEvaluated`.
     - Clear tracking badge: *"Estación real"* (Santa Rosa) vs *"Reanálisis (5 días de margen)"* (Doblas / Macachín).
     - Friendly Spanish warming-up state if `daysEvaluated == 0`.
3. **Home Screen Ranking Badges**
   - Display a subtle accuracy/rank badge next to each source name on the main comparison screen when ranking data is available.

### Phase 2 Acceptance Criteria & Final Stage 3 Gate
- `.\gradlew.bat testDebugUnitTest assembleDebug` succeeds with zero errors and all unit tests pass.
- Update `docs/PROGRESS.md` marking Stage 3 (Phases 1 & 2) complete.
- **STOP:** Present the final Stage 3 summary and exact GitHub repository / Secrets setup instructions in Spanish.
