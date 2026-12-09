# Stage 2: Modern Comparative UI & Consensus Engine

## Objective
Transform the MVP into a polished, modern Material 3 weather comparison app that lets users instantly contrast the 4 sources and understand where they agree or diverge.

## Tasks
1. **Consensus Engine (`domain/usecase/ComputeConsensusUseCase.kt`)**
   - Calculate temperature spread (`min`, `max`, `average`, and dispersion across the 4 sources).
   - Calculate rain consensus (e.g., "4 de 4 coinciden en lluvia", "Discrepancia: 2 prevén lluvia y 2 despejado", using a clear probability threshold like >= 40%).
   - Assign a consensus confidence level (`HIGH`, `MEDIUM`, `LOW`) and generate localized Spanish summary insights.
   - Write comprehensive unit tests for consensus edge cases (full agreement, split 2-vs-2, partial source failure).
2. **Material 3 Visual Polish (`ui/theme/`, `ui/components/`)**
   - Craft a refined, modern design system with full Dark Mode & Light Mode support, clean typography hierarchy, smooth card layouts, and expressive weather condition icons.
   - Add a **Consensus Hero Banner** at the top showing the consensus temperature range, agreement badge, and plain-Spanish takeaway.
3. **Overlaid Temperature Comparison Chart**
   - Build a clean Compose Canvas (or lightweight Compose chart) plotting the next 24 hours of temperature curves for all 4 sources overlaid on the same axis, with distinct color-coded legend chips and tap/toggle visibility per source.
4. **Side-by-Side Comparison Matrix & Daily View**
   - Compact comparative table/cards contrasting Rain %, Wind (km/h), Feels Like, and Max/Min across all 4 sources.
   - Multi-day (3–5 day) comparison strip.
5. **Locations & UX Polish**
   - Clean location selector screen/sheet for Santa Rosa, Doblas, Macachín (plus ability to save favorite/default location in DataStore).
   - Pull-to-refresh, shimmer/skeleton loading states, offline cache indicator ("Mostrando datos guardados hace X min").

## Acceptance Criteria & Stage Gate
- `.\gradlew.bat testDebugUnitTest assembleDebug` succeeds with zero errors.
- Consensus unit tests pass and UI looks cohesive in both Dark and Light modes.
- Update `docs/PROGRESS.md` and **STOP** to report in Spanish to the user before Stage 3.
