package com.kevdev.klima.data.repository

import com.kevdev.klima.data.local.ForecastCacheStore
import com.kevdev.klima.domain.adapter.WeatherSourceAdapter
import com.kevdev.klima.domain.model.DefaultLocations
import com.kevdev.klima.domain.model.DailyPoint
import com.kevdev.klima.domain.model.HourlyPoint
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceError
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.domain.model.WeatherCondition
import com.kevdev.klima.testing.FakeAdapter
import com.kevdev.klima.testing.FakeCache
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForecastRepositoryTest {

    private val location = DefaultLocations.SANTA_ROSA
    private val now = Instant.parse("2026-12-09T15:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val cache = FakeCache()

    @Test
    fun `serves a fresh cache entry without calling the adapter`() = runTest {
        val cachedAt = now.minusSeconds(10 * 60)
        cache.seed(
            forecast = forecast(sourceId = "cached", fetchedAt = cachedAt),
            displayName = "Cached source",
            fetchedAtMillis = cachedAt.toEpochMilli(),
        )
        val adapter = FakeAdapter("cached", "Cached source") {
            error("Adapter must not be called when the cache is fresh")
        }

        val result = newRepository(listOf(adapter)).getForecasts(location).single()

        val success = result as SourceForecastResult.Success
        assertTrue(success.fromCache)
        assertFalse(success.isStale)
        assertEquals(0, adapter.calls)
    }

    @Test
    fun `isolates the failure of one source from the others`() = runTest {
        val healthy = FakeAdapter("healthy", "Healthy") {
            Result.success(forecast(sourceId = "healthy"))
        }
        val broken = FakeAdapter("broken", "Broken") {
            Result.failure(IOException("network down"))
        }

        val results = newRepository(listOf(healthy, broken)).getForecasts(location)

        assertEquals(2, results.size)
        assertTrue(results[0] is SourceForecastResult.Success)
        val failure = results[1] as SourceForecastResult.Failure
        assertEquals(SourceError.NETWORK, failure.error)
        assertEquals(1, healthy.calls)
        assertEquals(1, broken.calls)
    }

    @Test
    fun `serves stale cache when the provider fails`() = runTest {
        val cachedAt = now.minusSeconds(3 * 60 * 60)
        cache.seed(
            forecast = forecast(sourceId = "broken", fetchedAt = cachedAt),
            displayName = "Broken",
            fetchedAtMillis = cachedAt.toEpochMilli(),
        )
        val broken = FakeAdapter("broken", "Broken") {
            Result.failure(IOException("timeout"))
        }

        val result = newRepository(listOf(broken)).getForecasts(location).single()

        val success = result as SourceForecastResult.Success
        assertTrue(success.fromCache)
        assertTrue(success.isStale)
        assertEquals(1, broken.calls)
    }

    @Test
    fun `expired cache triggers a network fetch and stores the new data`() = runTest {
        val cachedAt = now.minusSeconds(31 * 60)
        cache.seed(
            forecast = forecast(sourceId = "live", fetchedAt = cachedAt, temperature = 18.0),
            displayName = "Live",
            fetchedAtMillis = cachedAt.toEpochMilli(),
        )
        val live = FakeAdapter("live", "Live") {
            Result.success(forecast(sourceId = "live", temperature = 26.0))
        }

        val result = newRepository(listOf(live)).getForecasts(location).single()

        val success = result as SourceForecastResult.Success
        assertFalse(success.fromCache)
        assertEquals(26.0, success.forecast.currentTempC!!, 0.001)
        assertEquals(1, live.calls)
        assertEquals(1, cache.writes)
    }

    @Test
    fun `force refresh bypasses a fresh cache entry`() = runTest {
        val cachedAt = now.minusSeconds(60)
        cache.seed(
            forecast = forecast(sourceId = "live", fetchedAt = cachedAt, temperature = 18.0),
            displayName = "Live",
            fetchedAtMillis = cachedAt.toEpochMilli(),
        )
        val live = FakeAdapter("live", "Live") {
            Result.success(forecast(sourceId = "live", temperature = 30.0))
        }

        val result = newRepository(listOf(live))
            .getForecasts(location, forceRefresh = true)
            .single()

        val success = result as SourceForecastResult.Success
        assertFalse(success.fromCache)
        assertEquals(30.0, success.forecast.currentTempC!!, 0.001)
        assertEquals(1, live.calls)
    }

    @Test
    fun `maps a missing api key to a dedicated error`() = runTest {
        val adapter = FakeAdapter("weather_api", "WeatherAPI.com") {
            Result.failure(
                com.kevdev.klima.data.remote.network.MissingApiKeyException("WeatherAPI.com"),
            )
        }

        val result = newRepository(listOf(adapter)).getForecasts(location).single()

        val failure = result as SourceForecastResult.Failure
        assertEquals(SourceError.MISSING_API_KEY, failure.error)
    }

    private fun kotlinx.coroutines.test.TestScope.newRepository(
        adapters: List<WeatherSourceAdapter>,
    ): ForecastRepository = ForecastRepository(
        adapters = adapters,
        cache = cache,
        clock = clock,
        dispatcher = UnconfinedTestDispatcher(testScheduler),
    )

    private fun forecast(
        sourceId: String,
        fetchedAt: Instant = now,
        temperature: Double = 20.0,
    ): SourceForecast = SourceForecast(
        sourceId = sourceId,
        locationId = location.id,
        currentTempC = temperature,
        feelsLikeC = temperature,
        todayMaxC = temperature + 5,
        todayMinC = temperature - 5,
        rainProbabilityPct = 10,
        precipitationMm = 0.0,
        windSpeedKmh = 10.0,
        condition = WeatherCondition.CLEAR,
        hourly = listOf(
            HourlyPoint(
                time = fetchedAt,
                temperatureC = temperature,
                rainProbabilityPct = 10,
                condition = WeatherCondition.CLEAR,
            ),
        ),
        daily = listOf(
            DailyPoint(
                date = LocalDate.of(2026, 12, 9),
                maxC = temperature + 5,
                minC = temperature - 5,
                rainProbabilityPct = 10,
                precipitationMm = 0.0,
                condition = WeatherCondition.CLEAR,
            ),
        ),
        fetchedAt = fetchedAt,
    )
}
