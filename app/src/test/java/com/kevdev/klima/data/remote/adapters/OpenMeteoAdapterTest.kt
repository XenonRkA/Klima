package com.kevdev.klima.data.remote.adapters

import com.kevdev.klima.domain.model.DefaultLocations
import com.kevdev.klima.domain.model.WeatherCondition
import com.kevdev.klima.testing.FakeHttpFetcher
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoAdapterTest {

    private val location = DefaultLocations.SANTA_ROSA
    private val now = Instant.parse("2026-12-09T15:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    @Test
    fun `parses current hourly and daily forecast from ECMWF`() = runTest {
        val fetcher = FakeHttpFetcher { openMeteoJson(now.epochSecond, location.zoneId) }
        val adapter = OpenMeteoEcmwfAdapter(fetcher, clock)

        val forecast = adapter.fetchForecast(location).getOrThrow()

        assertEquals("open_meteo_ecmwf", forecast.sourceId)
        assertEquals(location.id, forecast.locationId)
        assertEquals(24.7, forecast.currentTempC!!, 0.001)
        assertEquals(25.0, forecast.feelsLikeC!!, 0.001)
        assertEquals(25.8, forecast.todayMaxC!!, 0.001)
        assertEquals(17.8, forecast.todayMinC!!, 0.001)
        assertEquals(10.9, forecast.windSpeedKmh!!, 0.001)
        assertEquals(0.03, forecast.precipitationMm!!, 0.001)
        assertEquals(WeatherCondition.DRIZZLE, forecast.condition)
        assertEquals(now, forecast.fetchedAt)
        assertNotNull(forecast.rainProbabilityPct)

        assertEquals(24, forecast.hourly.size)
        assertEquals(Instant.ofEpochSecond(now.epochSecond - 3_600), forecast.hourly.first().time)
        assertEquals(WeatherCondition.DRIZZLE, forecast.hourly.first().condition)

        val today = now.atZone(location.zoneId).toLocalDate()
        assertEquals(5, forecast.daily.size)
        assertEquals(today, forecast.daily.first().date)
        assertEquals(WeatherCondition.RAIN, forecast.daily.first().condition)
    }

    @Test
    fun `requests the ECMWF model and the location timezone`() = runTest {
        val fetcher = FakeHttpFetcher { openMeteoJson(now.epochSecond, location.zoneId) }
        OpenMeteoEcmwfAdapter(fetcher, clock).fetchForecast(location)

        val url = fetcher.requestedUrls.single()
        assertTrue(url.contains("models=ecmwf_ifs025"))
        assertTrue(url.contains("timezone=America%2FArgentina%2FSalta"))
        assertTrue(url.contains("timeformat=unixtime"))
        assertTrue(url.contains("wind_speed_unit=kmh"))
    }

    @Test
    fun `GFS adapter requests the NOAA model`() = runTest {
        val fetcher = FakeHttpFetcher { openMeteoJson(now.epochSecond, location.zoneId) }
        val forecast = OpenMeteoGfsAdapter(fetcher, clock).fetchForecast(location).getOrThrow()

        assertEquals("open_meteo_gfs", forecast.sourceId)
        assertTrue(fetcher.requestedUrls.single().contains("models=gfs_seamless"))
    }

    @Test
    fun `returns failure when the provider responds with invalid json`() = runTest {
        val fetcher = FakeHttpFetcher { "<html>not json</html>" }
        val result = OpenMeteoEcmwfAdapter(fetcher, clock).fetchForecast(location)

        assertTrue(result.isFailure)
    }

    private fun openMeteoJson(nowEpoch: Long, zone: ZoneId): String {
        val oneHour = 3_600L
        val times = (0 until 30).map { nowEpoch - 2 * oneHour + it * oneHour }
        val temperatures = times.indices.map { 20.0 + it * 0.1 }
        val probabilities = times.indices.map { (it * 3) % 100 }
        val codes = times.indices.map { if (it % 2 == 0) 3 else 51 }
        val today = Instant.ofEpochSecond(nowEpoch).atZone(zone).toLocalDate()
        val dayStarts = (0 until 5).map { today.plusDays(it.toLong()).atStartOfDay(zone).toEpochSecond() }

        return """
        {
          "latitude": -36.5,
          "longitude": -64.25,
          "utc_offset_seconds": -10800,
          "timezone": "America/Argentina/Salta",
          "current": {
            "time": $nowEpoch,
            "temperature_2m": 24.7,
            "apparent_temperature": 25.0,
            "weather_code": 51,
            "wind_speed_10m": 10.9,
            "precipitation": 0.03
          },
          "hourly": {
            "time": [${times.joinToString(",")}],
            "temperature_2m": [${temperatures.joinToString(",")}],
            "precipitation_probability": [${probabilities.joinToString(",")}],
            "weather_code": [${codes.joinToString(",")}]
          },
          "daily": {
            "time": [${dayStarts.joinToString(",")}],
            "weather_code": [61, 3, 0, 80, 2],
            "temperature_2m_max": [25.8, 29.2, 30.1, 24.4, 25.6],
            "temperature_2m_min": [17.8, 16.1, 18.6, 16.9, 15.3],
            "precipitation_probability_max": [100, 10, 0, 70, 20],
            "precipitation_sum": [13.0, 0.0, 0.0, 7.1, 0.2]
          }
        }
        """.trimIndent()
    }
}
