package com.kevdev.klima.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [CachedForecastEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class KlimaDatabase : RoomDatabase() {
    abstract fun forecastDao(): ForecastDao

    companion object {
        const val NAME = "klima.db"
    }
}
