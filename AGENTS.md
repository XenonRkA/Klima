# Agent Operating Instructions — Klima

## 1. Language Policy (Strict)
- **Inputs & Technical Artifacts (English):** All documentation, plans, code, comments, identifiers, test names, and commit messages MUST be written in English.
- **User Communication (Spanish):** All chat responses, summaries, questions, and stage completion reports addressed to the user MUST be written in natural Spanish (Argentinian/Rioplatense tone is welcome, clear and direct).
- **App User Interface (Spanish):** All user-facing strings in the Android app (`strings.xml`) MUST be written in natural Argentinian Spanish.

## 2. Autonomy & Stage-Gate Protocol (Critical)
This project is structured into **3 sequential stages**. You operate with **bounded autonomy**:
1. **Before coding:** Read `docs/PROGRESS.md` (especially the **Latest Handoff Checkpoint**) and the active stage document under `docs/stages/` to confirm the current stage, last completed step, and pending tasks.
2. **During an active stage:** Work autonomously. Add dependencies via `gradle/libs.versions.toml`, implement features, write unit tests, and verify compilation using Gradle (`.\gradlew.bat testDebugUnitTest assembleDebug` on Windows). Fix build or test errors on your own without asking for permission on minor technical details.
3. **Update progress continuously:** Update `docs/PROGRESS.md` (both the checklist and the **Latest Handoff Checkpoint**) after every completed task or logical milestone—not just at the end of a stage.
4. **HARD STOP at Stage Completion:** When all acceptance criteria for the current stage are met and the build/tests pass:
   - **DO NOT** start the next stage automatically.
   - Update `docs/PROGRESS.md` with the final stage checkpoint and set status to `AWAITING USER APPROVAL FOR NEXT STAGE`.
   - Present a clear summary in **Spanish** covering: what was built, how to verify/run it, any pending manual setup (e.g., free API keys), and ask for explicit authorization to proceed to the next stage.
5. **Escalation:** Only pause mid-stage if a requirement is contradictory, an external API is completely unreachable/requires paid access, or a destructive action is needed.

## 3. Cross-Session Continuity & Handoff Protocol
Assume any new session may start with **zero prior chat memory** (e.g., after a context reset or switching coding environments). `docs/PROGRESS.md` is the **single source of truth** for continuity:
- **On Session Start:** Always read `docs/PROGRESS.md` first and inspect modified files (`git status` if Git is initialized, or the relevant source directories) to verify the actual workspace state before writing code. Never re-do already completed tasks.
- **On Every Milestone / Before Stopping:** Always overwrite the **Latest Handoff Checkpoint** block in `docs/PROGRESS.md` with:
  - Last completed task and exact files created/modified.
  - Current build & unit test status (`PASS` / `FAIL` + brief note).
  - Exact next immediate step to pick up from.
  - Any known issues, partial work, or pending user actions.

## 4. Project Context & Environment
- **App Name:** Klima (`com.kevdev.klima`)
- **Platform:** Android — Kotlin `2.2.10`, Gradle `9.6.0` (Kotlin DSL), AGP `9.4.1`, Jetpack Compose + Material 3, `minSdk = 26`, `targetSdk = 37`, Java `11`.
- **Budget Constraint:** Strictly **$0 / Free-tier only**. Never introduce paid APIs, paid cloud hosting, or services requiring a credit card.
- **Documentation Map:**
  - `docs/PROJECT_SPEC.md` — Product vision, target locations (La Pampa, Argentina), tracking strategy.
  - `docs/ARCHITECTURE.md` — Clean/MVVM architecture, Adapter pattern, caching, and ranking pipeline.
  - `docs/WEATHER_SOURCES.md` — The 4 free weather providers, limits, and normalization rules.
  - `docs/ROADMAP.md` — 3-stage overview and gating criteria.
  - `docs/stages/STAGE_1_MVP.md` — Stage 1 tasks & acceptance criteria.
  - `docs/stages/STAGE_2_COMPARISON_UI.md` — Stage 2 tasks & acceptance criteria.
  - `docs/stages/STAGE_3_RANKING_PIPELINE.md` — Stage 3 tasks & acceptance criteria.
  - `docs/PROGRESS.md` — Current stage tracker and task checklist.

## 5. Engineering Standards
- Use `gradle/libs.versions.toml` for all new dependencies.
- Keep secrets/API keys out of Git: read optional keys (e.g., WeatherAPI) from `local.properties` via `BuildConfig`, and provide safe fallback behavior if a key is not yet configured.
- Design weather providers behind a clean `WeatherSourceAdapter` interface so future versions can dynamically add/remove user-configured sources without refactoring the UI or domain layer.
- Fetch all 4 sources concurrently using Kotlin Coroutines (`async` / `awaitAll`) with per-source fault isolation (if 1 source fails, the other 3 still render).
