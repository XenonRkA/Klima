package com.kevdev.klima.data.repository

import com.kevdev.klima.data.local.CachedForecast
import com.kevdev.klima.data.local.ForecastCacheStore
import com.kevdev.klima.data.local.ForecastTtl
import com.kevdev.klima.data.remote.network.HttpStatusException
import com.kevdev.klima.data.remote.network.MissingApiKeyException
import com.kevdev.klima.domain.adapter.WeatherSourceAdapter
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceError
import com.kevdev.klima.domain.model.SourceForecastResult
import java.io.IOException
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Fetches every registered source concurrently with per-source fault isolation.
 * Fresh cache entries are served without hitting the network; when a provider fails, a stale
 * entry (if any) is returned instead of an error so the UI keeps showing useful data.
 */
class ForecastRepository(
    private val adapters: List<WeatherSourceAdapter>,
    private val cache: ForecastCacheStore,
    private val clock: Clock = Clock.systemUTC(),
    private val ttlMillis: Long = ForecastTtl.DEFAULT_TTL_MILLIS,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun getForecasts(
        location: Location,
        forceRefresh: Boolean = false,
    ): List<SourceForecastResult> = coroutineScope {
        adapters
            .map { adapter ->
                async(dispatcher) { loadSource(adapter, location, forceRefresh) }
            }
            .awaitAll()
    }

    private suspend fun loadSource(
        adapter: WeatherSourceAdapter,
        location: Location,
        forceRefresh: Boolean,
    ): SourceForecastResult {
        val nowMillis = clock.millis()

        if (!forceRefresh) {
            val cached = readCache(adapter, location)
            if (cached != null && ForecastTtl.isFresh(cached.fetchedAtMillis, nowMillis, ttlMillis)) {
                return SourceForecastResult.Success(
                    sourceId = adapter.sourceId,
                    displayName = adapter.displayName,
                    forecast = cached.forecast,
                    fromCache = true,
                )
            }
        }

        return adapter.fetchForecast(location).fold(
            onSuccess = { forecast ->
                try {
                    cache.write(forecast, adapter.displayName)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // Cache persistence is best effort; a failed write must not hide fresh data.
                }
                SourceForecastResult.Success(
                    sourceId = adapter.sourceId,
                    displayName = adapter.displayName,
                    forecast = forecast,
                    fromCache = false,
                )
            },
            onFailure = { throwable ->
                val stale = readCache(adapter, location)
                if (stale != null) {
                    SourceForecastResult.Success(
                        sourceId = adapter.sourceId,
                        displayName = adapter.displayName,
                        forecast = stale.forecast,
                        fromCache = true,
                        isStale = true,
                    )
                } else {
                    SourceForecastResult.Failure(
                        sourceId = adapter.sourceId,
                        displayName = adapter.displayName,
                        error = throwable.toSourceError(),
                        technicalMessage = throwable.message,
                    )
                }
            },
        )
    }

    private suspend fun readCache(
        adapter: WeatherSourceAdapter,
        location: Location,
    ): CachedForecast? = try {
        cache.read(location.id, adapter.sourceId)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        null
    }
}

private fun Throwable.toSourceError(): SourceError = when (this) {
    is MissingApiKeyException -> SourceError.MISSING_API_KEY
    is HttpStatusException -> SourceError.SERVER
    is IOException -> SourceError.NETWORK
    else -> SourceError.UNKNOWN
}
