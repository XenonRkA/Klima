package com.kevdev.klima.domain.model

import java.time.Instant

data class HourlyPoint(
    val time: Instant,
    val temperatureC: Double?,
    val rainProbabilityPct: Int?,
    val condition: WeatherCondition,
)
