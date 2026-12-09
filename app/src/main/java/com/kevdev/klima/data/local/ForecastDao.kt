package com.kevdev.klima.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface ForecastDao {

    @Query("SELECT * FROM cached_forecasts WHERE locationId = :locationId AND sourceId = :sourceId LIMIT 1")
    suspend fun find(locationId: String, sourceId: String): CachedForecastEntity?

    @Query("SELECT * FROM cached_forecasts WHERE locationId = :locationId")
    suspend fun findByLocation(locationId: String): List<CachedForecastEntity>

    @Upsert
    suspend fun upsert(entity: CachedForecastEntity)

    @Query("DELETE FROM cached_forecasts WHERE locationId = :locationId")
    suspend fun deleteByLocation(locationId: String)

    @Query("DELETE FROM cached_forecasts WHERE fetchedAtMillis < :oldestMillis")
    suspend fun deleteOlderThan(oldestMillis: Long)
}
