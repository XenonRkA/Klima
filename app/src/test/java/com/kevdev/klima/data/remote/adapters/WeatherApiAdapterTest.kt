package com.kevdev.klima.data.remote.adapters

import com.kevdev.klima.data.remote.network.MissingApiKeyException
import com.kevdev.klima.domain.model.DefaultLocations
import com.kevdev.klima.domain.model.WeatherCondition
import com.kevdev.klima.testing.FakeHttpFetcher
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherApiAdapterTest {

    private val location = DefaultLocations.SANTA_ROSA
    private val now = Instant.parse("2026-12-09T15:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    @Test
    fun `parses current hourly and daily data`() = runTest {
        val fetcher = FakeHttpFetcher { weatherApiJson(now.epochSecond) }
        val adapter = WeatherApiAdapter(fetcher, apiKey = "test-key", clock = clock)

        val forecast = adapter.fetchForecast(location).getOrThrow()

        assertEquals("weather_api", forecast.sourceId)
        assertEquals(22.3, forecast.currentTempC!!, 0.001)
        assertEquals(21.0, forecast.feelsLikeC!!, 0.001)
        assertEquals(15.0, forecast.windSpeedKmh!!, 0.001)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, forecast.condition)
        assertEquals(28.0, forecast.todayMaxC!!, 0.001)
        assertEquals(14.0, forecast.todayMinC!!, 0.001)
        assertEquals(24, forecast.hourly.size)
        assertEquals(2, forecast.daily.size)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, forecast.daily.first().condition)
    }

    @Test
    fun `includes the api key and coordinates in the request`() = runTest {
        val fetcher = FakeHttpFetcher { weatherApiJson(now.epochSecond) }
        WeatherApiAdapter(fetcher, apiKey = "secret-key", clock = clock).fetchForecast(location)

        val url = fetcher.requestedUrls.single()
        assertTrue(url.contains("key=secret-key"))
        assertTrue(url.contains("q=-36.6167%2C-64.2833"))
        assertTrue(url.contains("days=5"))
    }

    @Test
    fun `fails gracefully without calling the network when the key is missing`() = runTest {
        val fetcher = FakeHttpFetcher { error("Network must not be used without an API key") }
        val adapter = WeatherApiAdapter(fetcher, apiKey = "   ", clock = clock)

        val result = adapter.fetchForecast(location)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is MissingApiKeyException)
        assertTrue(fetcher.requestedUrls.isEmpty())
    }

    @Test
    fun `surfaces provider error payloads as failures`() = runTest {
        val fetcher = FakeHttpFetcher {
            """{"error":{"code":2006,"message":"API key is invalid."}}"""
        }
        val result = WeatherApiAdapter(fetcher, apiKey = "bad-key", clock = clock).fetchForecast(location)

        assertTrue(result.isFailure)
        assertEquals("API key is invalid.", result.exceptionOrNull()?.message)
    }

    private fun weatherApiJson(nowEpoch: Long): String {
        val firstDayStart = nowEpoch - 3 * 3_600L
        val firstDay = dayJson(
            date = "2026-12-09",
            startEpoch = firstDayStart,
            maxC = 28.0,
            minC = 14.0,
            baseTemperature = 23.0,
        )
        val secondDay = dayJson(
            date = "2026-12-10",
            startEpoch = firstDayStart + 24 * 3_600L,
            maxC = 30.0,
            minC = 16.0,
            baseTemperature = 24.0,
        )

        return """
        {
          "location": {"name": "Santa Rosa"},
          "current": {
            "temp_c": 22.3,
            "feelslike_c": 21.0,
            "wind_kph": 15.0,
            "precip_mm": 0.0,
            "condition": {"text": "Parcialmente nublado", "code": 1003}
          },
          "forecast": {
            "forecastday": [$firstDay, $secondDay]
          }
        }
        """.trimIndent()
    }

    private fun dayJson(
        date: String,
        startEpoch: Long,
        maxC: Double,
        minC: Double,
        baseTemperature: Double,
    ): String {
        val hours = (0 until 24).map { index ->
            """
            {
              "time_epoch": ${startEpoch + index * 3_600L},
              "temp_c": ${baseTemperature + index * 0.1},
              "chance_of_rain": ${15 + index % 10},
              "condition": {"text": "Parcialmente nublado", "code": 1003}
            }
            """.trimIndent()
        }

        return """
        {
          "date": "$date",
          "day": {
            "maxtemp_c": $maxC,
            "mintemp_c": $minC,
            "daily_chance_of_rain": 20,
            "totalprecip_mm": 0.0,
            "condition": {"text": "Parcialmente nublado", "code": 1003}
          },
          "hour": [${hours.joinToString(",")}]
        }
        """.trimIndent()
    }
}
