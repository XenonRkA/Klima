package com.kevdev.klima.domain.model

import java.time.Instant

/**
 * Normalized forecast for a single provider. Missing values are represented as `null`
 * because not every free provider exposes every metric.
 */
data class SourceForecast(
    val sourceId: String,
    val locationId: String,
    val currentTempC: Double?,
    val feelsLikeC: Double?,
    val todayMaxC: Double?,
    val todayMinC: Double?,
    val rainProbabilityPct: Int?,
    val precipitationMm: Double?,
    val windSpeedKmh: Double?,
    val condition: WeatherCondition,
    val hourly: List<HourlyPoint>,
    val daily: List<DailyPoint>,
    val fetchedAt: Instant,
) {
    val currentHourProbabilityPct: Int?
        get() = rainProbabilityPct ?: hourly.firstOrNull { it.time.isAfter(fetchedAt) }?.rainProbabilityPct
}
