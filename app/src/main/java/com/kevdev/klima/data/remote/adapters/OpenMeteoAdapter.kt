package com.kevdev.klima.data.remote.adapters

import com.kevdev.klima.core.DefaultJson
import com.kevdev.klima.core.safeResult
import com.kevdev.klima.data.remote.dto.OpenMeteoDaily
import com.kevdev.klima.data.remote.dto.OpenMeteoHourly
import com.kevdev.klima.data.remote.dto.OpenMeteoResponse
import com.kevdev.klima.data.remote.mapping.WmoConditionMapper
import com.kevdev.klima.data.remote.network.HttpFetcher
import com.kevdev.klima.domain.adapter.WeatherSourceAdapter
import com.kevdev.klima.domain.model.DailyPoint
import com.kevdev.klima.domain.model.HourlyPoint
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.WeatherCondition
import java.net.URLEncoder
import java.time.Clock
import java.time.Instant
import kotlinx.serialization.json.Json

/**
 * Open-Meteo adapter, parameterized by model so the same parser serves the ECMWF and
 * NOAA GFS sources without duplicating normalization logic.
 */
open class OpenMeteoAdapter(
    override val sourceId: String,
    override val displayName: String,
    private val model: String,
    private val http: HttpFetcher,
    private val clock: Clock = Clock.systemUTC(),
    private val json: Json = DefaultJson.instance,
) : WeatherSourceAdapter {

    override suspend fun fetchForecast(location: Location): Result<SourceForecast> = safeResult {
        val body = http.get(buildUrl(location))
        val response = json.decodeFromString<OpenMeteoResponse>(body)
        toDomain(response, location, clock.instant())
    }

    internal fun buildUrl(location: Location): String {
        val params = listOf(
            "latitude" to location.latitude.toString(),
            "longitude" to location.longitude.toString(),
            "current" to "temperature_2m,apparent_temperature,weather_code,wind_speed_10m,precipitation",
            "hourly" to "temperature_2m,precipitation_probability,weather_code",
            "daily" to "weather_code,temperature_2m_max,temperature_2m_min," +
                "precipitation_probability_max,precipitation_sum",
            "timezone" to location.zoneId.id,
            "timeformat" to "unixtime",
            "wind_speed_unit" to "kmh",
            "forecast_days" to FORECAST_DAYS.toString(),
            "models" to model,
        )
        val query = params.joinToString("&") { (key, value) ->
            "$key=${URLEncoder.encode(value, Charsets.UTF_8.name())}"
        }
        return "$BASE_URL?$query"
    }

    private fun toDomain(
        response: OpenMeteoResponse,
        location: Location,
        fetchedAt: Instant,
    ): SourceForecast {
        val current = response.current
        val hourly = buildHourly(response.hourly, location, fetchedAt)
        val daily = buildDaily(response.daily, location)
        val currentCondition = current?.weatherCode
            ?.let(WmoConditionMapper::map)
            ?: hourly.firstOrNull()?.condition
            ?: WeatherCondition.UNKNOWN

        return SourceForecast(
            sourceId = sourceId,
            locationId = location.id,
            currentTempC = current?.temperature ?: hourly.firstOrNull()?.temperatureC,
            feelsLikeC = current?.apparentTemperature,
            todayMaxC = daily.firstOrNull()?.maxC,
            todayMinC = daily.firstOrNull()?.minC,
            rainProbabilityPct = hourly.firstOrNull()?.rainProbabilityPct
                ?: daily.firstOrNull()?.rainProbabilityPct,
            precipitationMm = current?.precipitation,
            windSpeedKmh = current?.windSpeed,
            condition = currentCondition,
            hourly = hourly,
            daily = daily,
            fetchedAt = fetchedAt,
        )
    }

    private fun buildHourly(
        hourly: OpenMeteoHourly?,
        location: Location,
        fetchedAt: Instant,
    ): List<HourlyPoint> {
        if (hourly == null || hourly.time.isEmpty()) return emptyList()
        val nowEpochSecond = fetchedAt.epochSecond
        val indices = hourly.time.indices
            .filter { index -> hourly.time[index] + ONE_HOUR_SECONDS >= nowEpochSecond }
            .take(HOURS_TO_KEEP)

        return indices.map { index ->
            HourlyPoint(
                time = Instant.ofEpochSecond(hourly.time[index]),
                temperatureC = hourly.temperature.getOrNull(index),
                rainProbabilityPct = hourly.precipitationProbability.getOrNull(index),
                condition = WmoConditionMapper.map(hourly.weatherCode.getOrNull(index)),
            )
        }
    }

    private fun buildDaily(daily: OpenMeteoDaily?, location: Location): List<DailyPoint> {
        if (daily == null) return emptyList()
        return daily.time.take(DAYS_TO_KEEP).mapIndexed { index, epochSecond ->
            DailyPoint(
                date = Instant.ofEpochSecond(epochSecond).atZone(location.zoneId).toLocalDate(),
                maxC = daily.temperatureMax.getOrNull(index),
                minC = daily.temperatureMin.getOrNull(index),
                rainProbabilityPct = daily.precipitationProbabilityMax.getOrNull(index),
                precipitationMm = daily.precipitationSum.getOrNull(index),
                condition = WmoConditionMapper.map(daily.weatherCode.getOrNull(index)),
            )
        }
    }

    companion object {
        private const val BASE_URL = "https://api.open-meteo.com/v1/forecast"
        private const val FORECAST_DAYS = 5
        private const val HOURS_TO_KEEP = 24
        private const val DAYS_TO_KEEP = 5
        private const val ONE_HOUR_SECONDS = 3_600L
    }
}

/**
 * European ECMWF model (`ecmwf_ifs025`), the same core model used by several commercial apps.
 */
class OpenMeteoEcmwfAdapter(
    http: HttpFetcher,
    clock: Clock = Clock.systemUTC(),
    json: Json = DefaultJson.instance,
) : OpenMeteoAdapter(
    sourceId = SOURCE_ID,
    displayName = DISPLAY_NAME,
    model = MODEL,
    http = http,
    clock = clock,
    json = json,
) {
    companion object {
        const val SOURCE_ID = "open_meteo_ecmwf"
        const val DISPLAY_NAME = "Open-Meteo (ECMWF)"
        const val MODEL = "ecmwf_ifs025"
    }
}

/**
 * NOAA GFS model (`gfs_seamless`). Used as the approved zero-cost fallback for SMN Argentina,
 * which has no stable unauthenticated public JSON endpoint (see docs/WEATHER_SOURCES.md).
 */
class OpenMeteoGfsAdapter(
    http: HttpFetcher,
    clock: Clock = Clock.systemUTC(),
    json: Json = DefaultJson.instance,
) : OpenMeteoAdapter(
    sourceId = SOURCE_ID,
    displayName = DISPLAY_NAME,
    model = MODEL,
    http = http,
    clock = clock,
    json = json,
) {
    companion object {
        const val SOURCE_ID = "open_meteo_gfs"
        const val DISPLAY_NAME = "Open-Meteo (GFS)"
        const val MODEL = "gfs_seamless"
    }
}
