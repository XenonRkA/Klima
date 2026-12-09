package com.kevdev.klima.domain.model

sealed interface SourceForecastResult {
    val sourceId: String
    val displayName: String

    data class Success(
        override val sourceId: String,
        override val displayName: String,
        val forecast: SourceForecast,
        val fromCache: Boolean,
        val isStale: Boolean = false,
    ) : SourceForecastResult

    data class Failure(
        override val sourceId: String,
        override val displayName: String,
        val error: SourceError,
        val technicalMessage: String? = null,
    ) : SourceForecastResult
}
