package com.kevdev.klima.data.local

import androidx.room.Entity

/**
 * One cache row per (location, source). The normalized forecast is stored as JSON so the
 * schema stays stable while provider metrics evolve.
 */
@Entity(tableName = "cached_forecasts", primaryKeys = ["locationId", "sourceId"])
data class CachedForecastEntity(
    val locationId: String,
    val sourceId: String,
    val displayName: String,
    val payloadJson: String,
    val fetchedAtMillis: Long,
)
