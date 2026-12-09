package com.kevdev.klima.ui.home

import com.kevdev.klima.domain.model.DefaultLocations
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.domain.usecase.ConsensusResult
import java.time.Instant

data class HomeUiState(
    val locations: List<Location> = DefaultLocations.ALL,
    val selectedLocation: Location = DefaultLocations.SANTA_ROSA,
    val results: List<SourceForecastResult> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val lastUpdated: Instant? = null,
    val consensus: ConsensusResult? = null,
    val favoriteLocationIds: Set<String> = emptySet(),
    val hiddenSourceIds: Set<String> = emptySet(),
) {
    val showFullScreenLoader: Boolean
        get() = isLoading && results.isEmpty()

    val successes: List<SourceForecastResult.Success>
        get() = results.filterIsInstance<SourceForecastResult.Success>()

    /** True when at least one card is showing cached data because a provider failed. */
    val showsOfflineData: Boolean
        get() = successes.any { it.isStale }

    /** True when every rendered forecast comes from the local cache. */
    val allFromCache: Boolean
        get() = successes.isNotEmpty() && successes.all { it.fromCache }

    fun isSourceVisible(sourceId: String): Boolean = sourceId !in hiddenSourceIds
}
