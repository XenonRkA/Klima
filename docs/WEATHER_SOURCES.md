# Weather Sources & Free-Tier Strategy

## 1. Selected 4 Free Sources
To guarantee real analytical contrast (comparing distinct meteorological models) at **$0 cost**, Klima uses these 4 providers:

1. **Open-Meteo (ECMWF Model)** — `open_meteo_ecmwf`
   - **Cost / Auth:** 100% free for non-commercial use, no API key required.
   - **Value:** Uses the European ECMWF model (same core model behind Meteored/Tiempo.com).
   - **API:** Open-Meteo Forecast API (`api.open-meteo.com`, path `/v1/forecast`, selecting the ECMWF model e.g. `models=ecmwf_ifs025`).

2. **MET Norway (Yr.no Locationforecast 2.0)** — `met_norway`
   - **Cost / Auth:** 100% free, no API key required.
   - **Requirement:** MUST send a unique, descriptive `User-Agent` HTTP header (e.g., `KlimaAndroidApp/1.0 (klima-beta-app)`) and respect `If-Modified-Since` / local caching.
   - **API:** MET Norway Locationforecast 2.0 compact endpoint (`api.met.no`, path `/weatherapi/locationforecast/2.0/compact`).
   - **Adapter Derivations (Important):**
     - **Feels Like (`feelsLikeC`):** MET Norway does not expose a direct feels-like field, so `MetNorwayAdapter` MUST compute `feelsLikeC` locally using the **Steadman Apparent Temperature** formula from `air_temperature` (°C), `relative_humidity` (%), and `wind_speed` (m/s) provided in `instant.details`.
     - **Rain (`precipitationMm` vs `%`):** The `/compact` endpoint does not include `rainProbabilityPct` (leave as `null`). Populate `precipitationMm` from `next_1_hours.details.precipitation_amount` / `next_6_hours.details.precipitation_amount` and map `symbol_code` accurately into `WeatherCondition`.

3. **WeatherAPI.com** — `weather_api`
   - **Cost / Auth:** Generous free tier; requires a free API key.
   - **Key Handling:** Read `WEATHER_API_KEY` from `local.properties` -> `BuildConfig`. If blank/missing, the adapter MUST fail gracefully with a clear "API Key not configured" state rather than crashing the app.
   - **API:** WeatherAPI Forecast endpoint (`api.weatherapi.com`, path `/v1/forecast.json`).

4. **SMN Argentina (Datos Abiertos) OR Open-Meteo (GFS / NOAA Model)** — `smn_argentina` / `open_meteo_gfs`
   - **Primary Preference:** If a stable, unauthenticated public SMN JSON endpoint is reliably reachable for La Pampa coordinates/stations, integrate SMN.
   - **Approved Zero-Cost Fallback:** If SMN endpoints prove unstable or undocumented during Stage 1 testing, use **Open-Meteo with the NOAA GFS model** (`models=gfs_seamless`). This provides a strong US-vs-Europe meteorological model contrast alongside MET Norway and WeatherAPI. Document the final choice in `docs/PROGRESS.md`.

## 2. Normalized Metrics Required per Source
Each adapter should populate as many of these fields as the source provides:
- `currentTempC: Double?`, `feelsLikeC: Double?`, `todayMaxC: Double?`, `todayMinC: Double?`
- `rainProbabilityPct: Int?` (0–100), `precipitationMm: Double?`, `windSpeedKmh: Double?`
- `condition: WeatherCondition`
- `hourlyForecast: List<HourlyPoint>` (next 24h: timestamp, tempC, rainProbabilityPct, condition)
- `dailyForecast: List<DailyPoint>` (next 3–5 days: date, maxC, minC, rainProbabilityPct, condition)

### Rain Signal Rule (Consensus Engine & Ranking)
Because not all free sources expose a numeric rain probability percentage (e.g., MET Norway `/compact`), treat a source as predicting rain whenever **any** of the following holds:
- `rainProbabilityPct >= 40`, OR
- `precipitationMm >= 0.5`, OR
- `condition` is `DRIZZLE`, `RAIN`, or `STORM` (when numeric rain fields are unavailable).
