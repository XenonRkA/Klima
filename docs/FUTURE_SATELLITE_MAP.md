# Future Enhancement: Live Satellite & Radar Map (Post-Stage 3)

> **Status:** BACKLOG — **DO NOT implement during Stages 1, 2, or 3.**
> Keep this as a planned post-MVP feature once the core 3 stages are complete and validated.

## 1. Objective
Add a dedicated **Satellite / Radar** tab in Klima so users in Argentina (and La Pampa) can visually inspect approaching storm systems, cloud tops, and rainfall loops directly inside the app at **$0 cost**.

## 2. Recommended Free Data Sources ($0, No API Key)
Instead of scraping unstable local websites, pull directly from official/open meteorological imagery sources:

1. **NOAA NESDIS / STAR — GOES-19 (GOES-East), South America Southern (`ssa`) Sector**
   - **Coverage:** Full coverage of Argentina, including La Pampa, updated every ~10 minutes.
   - **Useful Channels:**
     - **GeoColor:** True-color daytime imagery + multispectral infrared nighttime imagery (best default view).
     - **Band 13 (Clean IR Longwave):** Highlights cold cloud tops to spot severe storms and convective cells.
     - **Water Vapor (Band 08/09/10):** Shows upper-level moisture and frontal systems.
     - **GLM (Geostationary Lightning Mapper):** Live lightning overlay when available.
   - **Integration:** Public static imagery and animation frames from NOAA STAR CDN (`cdn.star.nesdis.noaa.gov`, GOES-19 `ABI/SECTOR/ssa/...`). Load and loop frames directly in Jetpack Compose (e.g., using Coil) with client-side caching—no backend server required.

2. **RainViewer (Optional Interactive Map Layer)**
   - **Coverage:** Global radar/satellite map tiles suitable for zoomable maps (OpenStreetMap / MapLibre) if an interactive pan-and-zoom map is desired later.
   - **Cost:** Free tier for non-commercial / personal apps (verify current free-tier terms before integrating).

## 3. Suggested UI Scope (When Scheduled)
- Channel selector chips: *GeoColor*, *Tormentas (IR)*, *Vapor de agua*.
- Play/Pause loop of the last 6–12 frames (~1 to 2 hours) with a timestamp indicator in ART (`UTC-3`).
- Pinch-to-zoom viewport centered by default on central Argentina / La Pampa.
