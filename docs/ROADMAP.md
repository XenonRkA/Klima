# Development Roadmap — Klima (3 Stages)

## Overview
Klima is built in **3 sequential stages**. Each stage produces a working, verifiable deliverable.

| Stage | Focus | Deliverable |
| :--- | :--- | :--- |
| **Stage 1** | Foundation, 4 Free APIs & Local Cache | Working Android MVP fetching & caching 4 weather sources concurrently for Santa Rosa, Doblas, and Macachín. |
| **Stage 2** | Modern Comparative UI & Consensus Engine | Polished Material 3 interface with Consensus Banner, overlaid temperature chart, comparison table, and location favorites. |
| **Stage 3 (Phase 1)** | Stage 2 Polish + Python Ranking Pipeline & GitHub Actions | Refresh cooldown + chart start fix, automated daily Python + GitHub Actions pipeline (real-time station for Santa Rosa, 5-day reanalysis lag for Doblas & Macachín) generating `ranking.json`. |
| **Stage 3 (Phase 2)** | Android Ranking UI Integration | `RankingRepository` with offline cache, Material 3 Ranking screen with per-city leaderboards & tracking badges, plus subtle accuracy badges on Home. |

## Stage Gate Protocol (Mandatory)
1. Complete all checklist items and acceptance criteria of the active stage.
2. Run Gradle verification (`.\gradlew.bat testDebugUnitTest assembleDebug`) and ensure zero errors.
3. Update `docs/PROGRESS.md` with completed items and technical notes.
4. **STOP.** Report completion in **Spanish** to the user and wait for explicit approval before beginning the next stage.

## Post-Stage 3 Backlog (Future Enhancements — Out of Scope for Stages 1–3)
- **Live Satellite & Radar Map:** Free NOAA GOES-19 (`ssa` sector) satellite loops & optional interactive radar layer (see `docs/FUTURE_SATELLITE_MAP.md`).
- **Custom Weather Sources UI:** Allow users to enable/disable or manually add new weather providers using the existing `WeatherSourceAdapter` architecture.
