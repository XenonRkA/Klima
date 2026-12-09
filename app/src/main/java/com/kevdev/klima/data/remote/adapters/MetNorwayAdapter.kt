package com.kevdev.klima.data.remote.adapters

import com.kevdev.klima.core.DefaultJson
import com.kevdev.klima.core.safeResult
import com.kevdev.klima.data.remote.dto.MetNorwayEntry
import com.kevdev.klima.data.remote.dto.MetNorwayResponse
import com.kevdev.klima.data.remote.mapping.MetNorwayConditionMapper
import com.kevdev.klima.data.remote.mapping.SteadmanApparentTemperature
import com.kevdev.klima.data.remote.network.HttpFetcher
import com.kevdev.klima.domain.adapter.WeatherSourceAdapter
import com.kevdev.klima.domain.model.DailyPoint
import com.kevdev.klima.domain.model.HourlyPoint
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.WeatherCondition
import java.time.Clock
import java.time.Instant
import kotlinx.serialization.json.Json

/**
 * MET Norway (Yr) Locationforecast 2.0 compact adapter.
 * The descriptive User-Agent is injected by the HTTP client; MET Norway rejects anonymous clients.
 * Per docs/WEATHER_SOURCES.md, the compact endpoint has no feels-like field, so it is derived
 * locally with [SteadmanApparentTemperature], and rain probability stays `null` while
 * precipitation comes from `next_1_hours` / `next_6_hours`.
 */
class MetNorwayAdapter(
    private val http: HttpFetcher,
    private val clock: Clock = Clock.systemUTC(),
    private val json: Json = DefaultJson.instance,
) : WeatherSourceAdapter {

    override val sourceId: String = SOURCE_ID
    override val displayName: String = DISPLAY_NAME

    override suspend fun fetchForecast(location: Location): Result<SourceForecast> = safeResult {
        val body = http.get(
            url = buildUrl(location),
            headers = mapOf(USER_AGENT_HEADER to HttpFetcher.DEFAULT_USER_AGENT),
        )
        val response = json.decodeFromString<MetNorwayResponse>(body)
        toDomain(response, location, clock.instant())
    }

    internal fun buildUrl(location: Location): String = "$BASE_URL?lat=${location.latitude}&lon=${location.longitude}"

    private fun toDomain(
        response: MetNorwayResponse,
        location: Location,
        fetchedAt: Instant,
    ): SourceForecast {
        val entries = response.properties?.timeseries.orEmpty()
            .mapNotNull { entry ->
                val time = entry.time?.let { runCatching { Instant.parse(it) }.getOrNull() }
                time?.let { TimedEntry(it, entry) }
            }

        check(entries.isNotEmpty()) { "MET Norway returned no usable timeseries" }

        val first = entries.first()
        val hourly = entries
            .filter { it.time.plusSeconds(ONE_HOUR_SECONDS) >= fetchedAt }
            .take(HOURS_TO_KEEP)
            .ifEmpty { entries.take(HOURS_TO_KEEP) }
            .map { timed ->
                HourlyPoint(
                    time = timed.time,
                    temperatureC = timed.entry.temperature(),
                    rainProbabilityPct = timed.entry.rainProbability(),
                    condition = timed.entry.condition(),
                )
            }

        val daily = entries
            .groupBy { it.time.atZone(location.zoneId).toLocalDate() }
            .entries
            .take(DAYS_TO_KEEP)
            .map { (date, dayEntries) ->
                val temperatures = dayEntries.mapNotNull { it.entry.temperature() }
                val representative = dayEntries.firstOrNull {
                    it.time.atZone(location.zoneId).hour in 12..16
                } ?: dayEntries.first()
                DailyPoint(
                    date = date,
                    maxC = temperatures.maxOrNull(),
                    minC = temperatures.minOrNull(),
                    rainProbabilityPct = dayEntries.mapNotNull { it.entry.rainProbability() }.maxOrNull(),
                    precipitationMm = dayEntries.sumOf { it.entry.precipitationMm() ?: 0.0 },
                    condition = representative.entry.condition(),
                )
            }

        return SourceForecast(
            sourceId = sourceId,
            locationId = location.id,
            currentTempC = first.entry.temperature() ?: hourly.firstOrNull()?.temperatureC,
            feelsLikeC = first.entry.apparentTemperatureC(),
            todayMaxC = daily.firstOrNull()?.maxC,
            todayMinC = daily.firstOrNull()?.minC,
            rainProbabilityPct = first.entry.rainProbability() ?: daily.firstOrNull()?.rainProbabilityPct,
            precipitationMm = first.entry.precipitationMm(),
            windSpeedKmh = first.entry.data.instant?.details?.windSpeed?.times(METERS_PER_SECOND_TO_KMH),
            condition = first.entry.condition(),
            hourly = hourly,
            daily = daily,
            fetchedAt = fetchedAt,
        )
    }

    private data class TimedEntry(val time: Instant, val entry: MetNorwayEntry)

    private fun MetNorwayEntry.temperature(): Double? = data.instant?.details?.airTemperature

    private fun MetNorwayEntry.apparentTemperatureC(): Double? {
        val details = data.instant?.details ?: return null
        return SteadmanApparentTemperature.compute(
            temperatureC = details.airTemperature,
            relativeHumidityPct = details.relativeHumidity,
            windSpeedMs = details.windSpeed,
        )
    }

    private fun MetNorwayEntry.precipitationMm(): Double? =
        data.next1Hours?.details?.precipitationAmount
            ?: data.next6Hours?.details?.precipitationAmount

    private fun MetNorwayEntry.rainProbability(): Int? =
        (
            data.next1Hours?.details?.probabilityOfPrecipitation
                ?: data.next6Hours?.details?.probabilityOfPrecipitation
                ?: data.next12Hours?.details?.probabilityOfPrecipitation
            )?.toInt()?.coerceIn(0, 100)

    private fun MetNorwayEntry.condition(): WeatherCondition = MetNorwayConditionMapper.map(
        data.next1Hours?.summary?.symbolCode
            ?: data.next6Hours?.summary?.symbolCode
            ?: data.next12Hours?.summary?.symbolCode,
    )

    companion object {
        const val SOURCE_ID = "met_norway"
        const val DISPLAY_NAME = "MET Norway (Yr)"
        private const val BASE_URL = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
        private const val USER_AGENT_HEADER = "User-Agent"
        private const val HOURS_TO_KEEP = 24
        private const val DAYS_TO_KEEP = 5
        private const val ONE_HOUR_SECONDS = 3_600L
        private const val METERS_PER_SECOND_TO_KMH = 3.6
    }
}
