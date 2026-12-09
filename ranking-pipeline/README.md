# Klima Accuracy Ranking Pipeline

`$0` daily backend that measures how well each free weather source predicts La
Pampa weather, then publishes `data/ranking.json` for the Android app.

## How it works

1. **Capture (daily, D+1):** `fetch_forecasts.py` asks the four free providers
   for tomorrow's daily max/min, rain probability and precipitation for Santa
   Rosa, Doblas and Macachín. Every response is appended to
   `data/history/forecasts/YYYY-MM-DD.json`. A failing provider never blocks the
   rest of the run.
2. **Evaluate (when truth is ripe):**
   - **Santa Rosa — `STATION_REALTIME`:** daily max/min from SAZR METAR reports
     24 h later. A missing reading is skipped, never fatal.
   - **Doblas / Macachín — `REANALYSIS_LAGGED`:** Open-Meteo Historical API at
     the exact city coordinates, waiting five days for reanalysis consolidation.
   - Scores are written to `data/history/evaluations/YYYY-MM-DD.json` (never
     rewritten on later days).
3. **Aggregate:** rolling 30-day average per source and city, plus an overall
   leaderboard, into `data/ranking.json`.

## Scoring

| Component | Rule |
| --- | --- |
| Temperature | `100 - 10 × mean(|max error|, |min error|)`, clamped at 0 |
| Rain signal | rain if `probability >= 40%` **or** `precipitation >= 0.5 mm` |
| Observed rain | `precipitation >= 0.5 mm`, or a METAR rain present-weather group |
| Daily score | `0.75 × temperature + 0.25 × rain hit` (rain misses score 0) |
| Leaderboard | mean daily score over the last 30 days, with `daysEvaluated` |

If a source exposes neither rain probability nor precipitation, the rain signal
is unknown and the daily score falls back to pure temperature accuracy.

## Local usage

```bash
cd ranking-pipeline
python -m venv .venv
# Windows: .venv\Scripts\activate    macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt

# Full run: capture tomorrow + evaluate ripe days + publish ranking
python run_daily.py

# Skip tomorrow's capture, but still evaluate ripe history and republish
python run_daily.py --skip-fetch

# Tests
python -m unittest discover -s tests -v
```

`WEATHER_API_KEY` is optional (WeatherAPI.com free tier). The script reads it
from the environment first and falls back to the repo-root `local.properties`
for local development. Without a key, WeatherAPI is simply skipped.

## GitHub Actions

`.github/workflows/update-ranking.yml` runs daily at **11:00 UTC (08:00 ART)**
and on manual `workflow_dispatch`. It installs the dependencies, runs the Python
tests, executes `run_daily.py`, and commits `data/` back to the repository. Add
an optional `WEATHER_API_KEY` repository secret to include WeatherAPI.com.

## `ranking.json` shape (schema version 1)

```json
{
  "schemaVersion": 1,
  "generatedAt": "2026-12-09T11:00:00Z",
  "windowDays": 30,
  "rainThresholds": { "probabilityPct": 40, "millimetres": 0.5 },
  "overall": [
    {
      "sourceId": "open_meteo_ecmwf",
      "displayName": "Open-Meteo (ECMWF)",
      "accuracyPct": 91.4,
      "avgTempErrorC": 0.86,
      "rainHitRatePct": 80.0,
      "daysEvaluated": 12,
      "lastEvaluatedDate": "2026-12-08",
      "rank": 1
    }
  ],
  "locations": [
    {
      "id": "santa_rosa",
      "name": "Santa Rosa",
      "latitude": -36.6167,
      "longitude": -64.2833,
      "tracking": "STATION_REALTIME",
      "lagDays": 1,
      "stationId": "SAZR",
      "sources": []
    }
  ]
}
```

While history accumulates, `daysEvaluated` is `0`, `accuracyPct` is `null` and
`rank` is `null`; the app shows its warming-up state.
