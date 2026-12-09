package com.kevdev.klima.domain.adapter

import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceForecast

/**
 * Contract implemented by every weather provider. Adding a new provider later must only
 * require a new implementation and registration in the DI container.
 */
interface WeatherSourceAdapter {
    /** Stable identifier, e.g. `open_meteo_ecmwf`, also used as the cache key. */
    val sourceId: String

    /** Human-readable name shown in the UI. */
    val displayName: String

    suspend fun fetchForecast(location: Location): Result<SourceForecast>
}
