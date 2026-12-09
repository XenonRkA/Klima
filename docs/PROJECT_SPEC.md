# Project Specification — Klima

## 1. Vision & Core Value
**Klima** is a modern Android weather comparison app tailored for Argentina. Instead of forcing users to check multiple weather apps or websites one by one, Klima aggregates **4 reliable free weather sources** into a single, cohesive interface so users can:
1. Contrast forecasts side by side (temperature, rain probability, wind, condition).
2. Quickly see where sources agree or disagree (**Consensus Engine**).
3. Consult an objective, periodically updated **Accuracy Ranking** showing which source has been most accurate recently for their area.

## 2. Scope & Constraints (Current Phase)
- **Distribution:** Closed beta for family and friends (direct APK distribution before any public Play Store launch).
- **Cost:** Strictly **$0**. All weather APIs must be free-tier without credit card requirements. No paid backend server for now.
- **Sources:** Fixed set of 4 high-quality free sources initially, architected with an extensible adapter pattern so future releases can let users customize or manually add sources.

## 3. Target Locations (Initial Focus: La Pampa, Argentina)
The initial user base is located in La Pampa, Argentina. Default built-in locations:

| Location | Coordinates (Lat, Lon) | Ground-Truth Tracking Mode |
| :--- | :--- | :--- |
| **Santa Rosa** | `-36.6167, -64.2833` | **Direct Real-Time Station** (SMN / Airport METAR `SAZR`) |
| **Doblas** | `-37.1500, -64.0167` | **Gridded Reanalysis Offset** (3–5 day lag via Open-Meteo Historical API) |
| **Macachín** | `-37.1333, -63.6667` | **Gridded Reanalysis Offset** (3–5 day lag via Open-Meteo Historical API) |

### Ground-Truth Tracking Policy
- Locations with official weather/airport stations (like **Santa Rosa**) are evaluated against real observed station measurements as soon as the day closes.
- Smaller towns without dedicated public stations (like **Doblas** and **Macachín**) are evaluated using coordinate-exact gridded reanalysis data (Open-Meteo Historical API) with an intentional **3 to 5 day evaluation lag** so the reanalysis dataset is consolidated before scoring.
- Future locations added to the app must declare which tracking mode applies (`STATION_REALTIME` vs `REANALYSIS_LAGGED`).

## 4. Non-Goals for Initial 3 Stages
- No user accounts, login, or cloud sync.
- No custom user-added weather APIs in the UI yet (architecture must support it, UI comes later).
- No paid server infrastructure; Stage 3 uses GitHub Actions + static JSON hosting.
