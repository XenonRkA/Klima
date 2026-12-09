package com.kevdev.klima.data.local

import com.kevdev.klima.core.DefaultJson
import com.kevdev.klima.domain.model.SourceForecast
import kotlinx.serialization.json.Json

data class CachedForecast(
    val displayName: String,
    val forecast: SourceForecast,
    val fetchedAtMillis: Long,
)

interface ForecastCacheStore {
    suspend fun read(locationId: String, sourceId: String): CachedForecast?

    suspend fun write(forecast: SourceForecast, displayName: String)

    suspend fun clearLocation(locationId: String)
}

class RoomForecastCache(
    private val dao: ForecastDao,
    private val json: Json = DefaultJson.instance,
) : ForecastCacheStore {

    override suspend fun read(locationId: String, sourceId: String): CachedForecast? {
        val entity = dao.find(locationId, sourceId) ?: return null
        val forecast = ForecastCacheCodec.decode(entity.payloadJson, json) ?: return null
        return CachedForecast(
            displayName = entity.displayName,
            forecast = forecast,
            fetchedAtMillis = entity.fetchedAtMillis,
        )
    }

    override suspend fun write(forecast: SourceForecast, displayName: String) {
        dao.upsert(
            CachedForecastEntity(
                locationId = forecast.locationId,
                sourceId = forecast.sourceId,
                displayName = displayName,
                payloadJson = ForecastCacheCodec.encode(forecast, json),
                fetchedAtMillis = forecast.fetchedAt.toEpochMilli(),
            ),
        )
    }

    override suspend fun clearLocation(locationId: String) {
        dao.deleteByLocation(locationId)
    }
}
