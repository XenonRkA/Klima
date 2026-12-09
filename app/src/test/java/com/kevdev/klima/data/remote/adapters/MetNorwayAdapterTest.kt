package com.kevdev.klima.data.remote.adapters

import com.kevdev.klima.domain.model.DefaultLocations
import com.kevdev.klima.domain.model.WeatherCondition
import com.kevdev.klima.testing.FakeHttpFetcher
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetNorwayAdapterTest {

    private val location = DefaultLocations.SANTA_ROSA
    private val now = Instant.parse("2026-12-09T15:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    @Test
    fun `parses MET Norway timeseries into normalized forecast`() = runTest {
        val fetcher = FakeHttpFetcher { metNorwayJson(now.epochSecond) }
        val adapter = MetNorwayAdapter(fetcher, clock)

        val forecast = adapter.fetchForecast(location).getOrThrow()

        assertEquals("met_norway", forecast.sourceId)
        assertEquals(24.9, forecast.currentTempC!!, 0.001)
        assertEquals(13.68, forecast.windSpeedKmh!!, 0.01)
        assertEquals(1.2, forecast.precipitationMm!!, 0.001)
        assertEquals(23.368, forecast.feelsLikeC!!, 0.01)
        assertEquals(WeatherCondition.CLOUDY, forecast.condition)
        assertNull(forecast.rainProbabilityPct)

        assertEquals(24, forecast.hourly.size)
        assertNotNull(forecast.todayMaxC)
        assertNotNull(forecast.todayMinC)
        assertTrue(forecast.daily.isNotEmpty())
        assertTrue(forecast.daily.first().maxC!! >= forecast.daily.first().minC!!)
    }

    @Test
    fun `sends latitude and longitude to the compact endpoint`() = runTest {
        val fetcher = FakeHttpFetcher { metNorwayJson(now.epochSecond) }
        MetNorwayAdapter(fetcher, clock).fetchForecast(location)

        val url = fetcher.requestedUrls.single()
        assertTrue(url.startsWith("https://api.met.no/weatherapi/locationforecast/2.0/compact"))
        assertTrue(url.contains("lat=-36.6167"))
        assertTrue(url.contains("lon=-64.2833"))
    }

    @Test
    fun `sends the descriptive user agent required by MET Norway`() = runTest {
        val fetcher = FakeHttpFetcher { metNorwayJson(now.epochSecond) }
        MetNorwayAdapter(fetcher, clock).fetchForecast(location)

        val headers = fetcher.requests.single().headers
        assertEquals(com.kevdev.klima.data.remote.network.HttpFetcher.DEFAULT_USER_AGENT, headers["User-Agent"])
        assertTrue(headers.getValue("User-Agent").startsWith("KlimaAndroidApp/"))
    }

    @Test
    fun `returns failure when provider returns no timeseries`() = runTest {
        val fetcher = FakeHttpFetcher { """{"type":"Feature","properties":{"timeseries":[]}}""" }
        val result = MetNorwayAdapter(fetcher, clock).fetchForecast(location)

        assertTrue(result.isFailure)
    }

    private fun metNorwayJson(nowEpoch: Long): String {
        val start = nowEpoch - nowEpoch % 3_600
        val entries = (0 until 30).map { index ->
            val time = Instant.ofEpochSecond(start + index * 3_600L)
            val temperature = if (index == 0) 24.9 else 20.0 + index * 0.1
            val symbol = when {
                index == 0 -> "cloudy"
                index % 2 == 0 -> "rain"
                else -> "partlycloudy_day"
            }
            val precipitation = if (index % 2 == 0) 1.2 else 0.0
            """
            {
              "time": "$time",
              "data": {
                "instant": {"details": {"air_temperature": $temperature, "relative_humidity": 49.5, "wind_speed": 3.8}},
                "next_1_hours": {
                  "summary": {"symbol_code": "$symbol"},
                  "details": {"precipitation_amount": $precipitation}
                },
                "next_12_hours": {
                  "summary": {"symbol_code": "$symbol"},
                  "details": {}
                }
              }
            }
            """.trimIndent()
        }

        return """
        {
          "type": "Feature",
          "properties": {
            "meta": {"updated_at": "${Instant.ofEpochSecond(nowEpoch)}"},
            "timeseries": [${entries.joinToString(",")}]
          }
        }
        """.trimIndent()
    }
}
