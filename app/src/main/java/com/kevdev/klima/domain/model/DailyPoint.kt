package com.kevdev.klima.domain.model

import java.time.LocalDate

data class DailyPoint(
    val date: LocalDate,
    val maxC: Double?,
    val minC: Double?,
    val rainProbabilityPct: Int?,
    val precipitationMm: Double?,
    val condition: WeatherCondition,
)
