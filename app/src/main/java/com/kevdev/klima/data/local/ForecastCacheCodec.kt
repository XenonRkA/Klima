package com.kevdev.klima.data.local

import com.kevdev.klima.core.DefaultJson
import com.kevdev.klima.domain.model.DailyPoint
import com.kevdev.klima.domain.model.HourlyPoint
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.WeatherCondition
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class CachedForecastDto(
    val sourceId: String,
    val locationId: String,
    val currentTempC: Double? = null,
    val feelsLikeC: Double? = null,
    val todayMaxC: Double? = null,
    val todayMinC: Double? = null,
    val rainProbabilityPct: Int? = null,
    val precipitationMm: Double? = null,
    val windSpeedKmh: Double? = null,
    val condition: String = WeatherCondition.UNKNOWN.name,
    val hourly: List<CachedHourlyDto> = emptyList(),
    val daily: List<CachedDailyDto> = emptyList(),
    val fetchedAtMillis: Long = 0L,
)

@Serializable
internal data class CachedHourlyDto(
    val timeMillis: Long,
    val temperatureC: Double? = null,
    val rainProbabilityPct: Int? = null,
    val condition: String = WeatherCondition.UNKNOWN.name,
)

@Serializable
internal data class CachedDailyDto(
    val date: String,
    val maxC: Double? = null,
    val minC: Double? = null,
    val rainProbabilityPct: Int? = null,
    val precipitationMm: Double? = null,
    val condition: String = WeatherCondition.UNKNOWN.name,
)

/**
 * Pure serializer used by the Room cache. Kept separate from the DAO for testability.
 */
internal object ForecastCacheCodec {

    fun encode(forecast: SourceForecast, json: Json = DefaultJson.instance): String =
        json.encodeToString(CachedForecastDto.serializer(), forecast.toCachedDto())

    fun decode(payload: String, json: Json = DefaultJson.instance): SourceForecast? = try {
        json.decodeFromString(CachedForecastDto.serializer(), payload).toDomain()
    } catch (serialization: Exception) {
        null
    }
}

private fun SourceForecast.toCachedDto(): CachedForecastDto = CachedForecastDto(
    sourceId = sourceId,
    locationId = locationId,
    currentTempC = currentTempC,
    feelsLikeC = feelsLikeC,
    todayMaxC = todayMaxC,
    todayMinC = todayMinC,
    rainProbabilityPct = rainProbabilityPct,
    precipitationMm = precipitationMm,
    windSpeedKmh = windSpeedKmh,
    condition = condition.name,
    hourly = hourly.map { point ->
        CachedHourlyDto(
            timeMillis = point.time.toEpochMilli(),
            temperatureC = point.temperatureC,
            rainProbabilityPct = point.rainProbabilityPct,
            condition = point.condition.name,
        )
    },
    daily = daily.map { point ->
        CachedDailyDto(
            date = point.date.toString(),
            maxC = point.maxC,
            minC = point.minC,
            rainProbabilityPct = point.rainProbabilityPct,
            precipitationMm = point.precipitationMm,
            condition = point.condition.name,
        )
    },
    fetchedAtMillis = fetchedAt.toEpochMilli(),
)

private fun CachedForecastDto.toDomain(): SourceForecast = SourceForecast(
    sourceId = sourceId,
    locationId = locationId,
    currentTempC = currentTempC,
    feelsLikeC = feelsLikeC,
    todayMaxC = todayMaxC,
    todayMinC = todayMinC,
    rainProbabilityPct = rainProbabilityPct,
    precipitationMm = precipitationMm,
    windSpeedKmh = windSpeedKmh,
    condition = condition.toWeatherCondition(),
    hourly = hourly.map { point ->
        HourlyPoint(
            time = Instant.ofEpochMilli(point.timeMillis),
            temperatureC = point.temperatureC,
            rainProbabilityPct = point.rainProbabilityPct,
            condition = point.condition.toWeatherCondition(),
        )
    },
    daily = daily.mapNotNull { point ->
        val date = runCatching { LocalDate.parse(point.date) }.getOrNull() ?: return@mapNotNull null
        DailyPoint(
            date = date,
            maxC = point.maxC,
            minC = point.minC,
            rainProbabilityPct = point.rainProbabilityPct,
            precipitationMm = point.precipitationMm,
            condition = point.condition.toWeatherCondition(),
        )
    },
    fetchedAt = Instant.ofEpochMilli(fetchedAtMillis),
)

private fun String.toWeatherCondition(): WeatherCondition =
    runCatching { WeatherCondition.valueOf(this) }.getOrDefault(WeatherCondition.UNKNOWN)
