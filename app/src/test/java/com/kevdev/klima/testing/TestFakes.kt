package com.kevdev.klima.testing

import com.kevdev.klima.data.local.CachedForecast
import com.kevdev.klima.data.local.ForecastCacheStore
import com.kevdev.klima.data.remote.network.HttpFetcher
import com.kevdev.klima.domain.adapter.WeatherSourceAdapter
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceForecast

class FakeHttpFetcher(
    private val handler: suspend (String) -> String,
) : HttpFetcher {

    data class RecordedRequest(val url: String, val headers: Map<String, String>)

    val requests = mutableListOf<RecordedRequest>()

    val requestedUrls: List<String>
        get() = requests.map { it.url }

    override suspend fun get(url: String, headers: Map<String, String>): String {
        requests += RecordedRequest(url, headers)
        return handler(url)
    }
}

class FakeCache : ForecastCacheStore {

    private val entries = mutableMapOf<Pair<String, String>, CachedForecast>()

    var writes: Int = 0
        private set

    override suspend fun read(locationId: String, sourceId: String): CachedForecast? =
        entries[locationId to sourceId]

    override suspend fun write(forecast: SourceForecast, displayName: String) {
        writes++
        entries[forecast.locationId to forecast.sourceId] = CachedForecast(
            displayName = displayName,
            forecast = forecast,
            fetchedAtMillis = forecast.fetchedAt.toEpochMilli(),
        )
    }

    override suspend fun clearLocation(locationId: String) {
        entries.keys.removeAll { (cachedLocationId, _) -> cachedLocationId == locationId }
    }

    fun seed(forecast: SourceForecast, displayName: String, fetchedAtMillis: Long) {
        entries[forecast.locationId to forecast.sourceId] = CachedForecast(
            displayName = displayName,
            forecast = forecast,
            fetchedAtMillis = fetchedAtMillis,
        )
    }
}

class FakeAdapter(
    override val sourceId: String,
    override val displayName: String = sourceId,
    private val resultProvider: suspend () -> Result<SourceForecast>,
) : WeatherSourceAdapter {

    var calls: Int = 0
        private set

    override suspend fun fetchForecast(location: Location): Result<SourceForecast> {
        calls++
        return resultProvider()
    }
}
