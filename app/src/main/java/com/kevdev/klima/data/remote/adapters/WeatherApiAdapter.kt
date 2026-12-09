package com.kevdev.klima.data.remote.adapters

import com.kevdev.klima.core.DefaultJson
import com.kevdev.klima.core.safeResult
import com.kevdev.klima.data.remote.dto.WeatherApiResponse
import com.kevdev.klima.data.remote.mapping.WeatherApiConditionMapper
import com.kevdev.klima.data.remote.network.HttpFetcher
import com.kevdev.klima.data.remote.network.MissingApiKeyException
import com.kevdev.klima.domain.adapter.WeatherSourceAdapter
import com.kevdev.klima.domain.model.DailyPoint
import com.kevdev.klima.domain.model.HourlyPoint
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceForecast
import java.net.URLEncoder
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.json.Json

/**
 * WeatherAPI.com adapter. Requires a free API key (WEATHER_API_KEY in local.properties).
 * When the key is missing the adapter fails gracefully instead of crashing the app.
 */
class WeatherApiAdapter(
    private val http: HttpFetcher,
    apiKey: String,
    private val clock: Clock = Clock.systemUTC(),
    private val json: Json = DefaultJson.instance,
) : WeatherSourceAdapter {

    private val apiKey: String = apiKey.trim()

    override val sourceId: String = SOURCE_ID
    override val displayName: String = DISPLAY_NAME

    override suspend fun fetchForecast(location: Location): Result<SourceForecast> {
        if (apiKey.isBlank()) {
            return Result.failure(MissingApiKeyException(DISPLAY_NAME))
        }
        return safeResult {
            val body = http.get(buildUrl(location))
            val response = json.decodeFromString<WeatherApiResponse>(body)
            response.error?.message?.let { throw IllegalStateException(it) }
            toDomain(response, location, clock.instant())
        }
    }

    internal fun buildUrl(location: Location): String {
        val query = listOf(
            "key" to apiKey,
            "q" to "${location.latitude},${location.longitude}",
            "days" to FORECAST_DAYS.toString(),
            "aqi" to "no",
            "alerts" to "no",
            "lang" to "es",
        ).joinToString("&") { (key, value) ->
            "$key=${URLEncoder.encode(value, Charsets.UTF_8.name())}"
        }
        return "$BASE_URL?$query"
    }

    private fun toDomain(
        response: WeatherApiResponse,
        location: Location,
        fetchedAt: Instant,
    ): SourceForecast {
        val current = response.current
        val days = response.forecast?.days.orEmpty()
        val nextHours = days
            .flatMap { it.hour }
            .filter { (it.timeEpoch ?: 0L) + ONE_HOUR_SECONDS >= fetchedAt.epochSecond }
            .take(HOURS_TO_KEEP)
            .ifEmpty { days.flatMap { it.hour }.take(HOURS_TO_KEEP) }

        val hourly = nextHours.map { hour ->
            HourlyPoint(
                time = Instant.ofEpochSecond(hour.timeEpoch ?: fetchedAt.epochSecond),
                temperatureC = hour.temperature,
                rainProbabilityPct = hour.chanceOfRain?.coerceIn(0, 100),
                condition = WeatherApiConditionMapper.map(hour.condition?.code, hour.condition?.text),
            )
        }

        val daily = days.take(DAYS_TO_KEEP).mapNotNull { day ->
            val date = day.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: return@mapNotNull null
            DailyPoint(
                date = date,
                maxC = day.day?.maxC,
                minC = day.day?.minC,
                rainProbabilityPct = day.day?.chanceOfRain?.coerceIn(0, 100),
                precipitationMm = day.day?.totalPrecipitationMm,
                condition = WeatherApiConditionMapper.map(
                    day.day?.condition?.code,
                    day.day?.condition?.text,
                ),
            )
        }

        return SourceForecast(
            sourceId = sourceId,
            locationId = location.id,
            currentTempC = current?.temperature ?: hourly.firstOrNull()?.temperatureC,
            feelsLikeC = current?.feelsLike,
            todayMaxC = daily.firstOrNull()?.maxC,
            todayMinC = daily.firstOrNull()?.minC,
            rainProbabilityPct = hourly.firstOrNull()?.rainProbabilityPct
                ?: daily.firstOrNull()?.rainProbabilityPct,
            precipitationMm = current?.precipitationMm,
            windSpeedKmh = current?.windKph,
            condition = WeatherApiConditionMapper.map(
                current?.condition?.code,
                current?.condition?.text,
            ),
            hourly = hourly,
            daily = daily,
            fetchedAt = fetchedAt,
        )
    }

    companion object {
        const val SOURCE_ID = "weather_api"
        const val DISPLAY_NAME = "WeatherAPI.com"
        private const val BASE_URL = "https://api.weatherapi.com/v1/forecast.json"
        private const val FORECAST_DAYS = 5
        private const val HOURS_TO_KEEP = 24
        private const val DAYS_TO_KEEP = 5
        private const val ONE_HOUR_SECONDS = 3_600L
    }
}
