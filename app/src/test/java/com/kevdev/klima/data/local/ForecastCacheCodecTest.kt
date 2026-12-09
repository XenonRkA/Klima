package com.kevdev.klima.data.local

import com.kevdev.klima.domain.model.DailyPoint
import com.kevdev.klima.domain.model.HourlyPoint
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.WeatherCondition
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForecastCacheCodecTest {

    private val forecast = SourceForecast(
        sourceId = "open_meteo_ecmwf",
        locationId = "santa_rosa",
        currentTempC = 24.7,
        feelsLikeC = 25.0,
        todayMaxC = 30.2,
        todayMinC = 16.4,
        rainProbabilityPct = 35,
        precipitationMm = 0.4,
        windSpeedKmh = 12.3,
        condition = WeatherCondition.PARTLY_CLOUDY,
        hourly = listOf(
            HourlyPoint(
                time = Instant.parse("2026-12-09T15:00:00Z"),
                temperatureC = 24.7,
                rainProbabilityPct = 35,
                condition = WeatherCondition.PARTLY_CLOUDY,
            ),
            HourlyPoint(
                time = Instant.parse("2026-12-09T16:00:00Z"),
                temperatureC = null,
                rainProbabilityPct = null,
                condition = WeatherCondition.UNKNOWN,
            ),
        ),
        daily = listOf(
            DailyPoint(
                date = LocalDate.of(2026, 12, 9),
                maxC = 30.2,
                minC = 16.4,
                rainProbabilityPct = 35,
                precipitationMm = 0.4,
                condition = WeatherCondition.PARTLY_CLOUDY,
            ),
        ),
        fetchedAt = Instant.parse("2026-12-09T15:02:00Z"),
    )

    @Test
    fun `round trips a normalized forecast`() {
        val decoded = ForecastCacheCodec.decode(ForecastCacheCodec.encode(forecast))

        assertEquals(forecast, decoded)
    }

    @Test
    fun `preserves null metrics`() {
        val decoded = ForecastCacheCodec.decode(ForecastCacheCodec.encode(forecast))

        assertNull(decoded!!.hourly[1].temperatureC)
        assertNull(decoded.hourly[1].rainProbabilityPct)
        assertEquals(WeatherCondition.UNKNOWN, decoded.hourly[1].condition)
    }

    @Test
    fun `returns null for corrupted payloads`() {
        assertNull(ForecastCacheCodec.decode("{not-json"))
    }
}
