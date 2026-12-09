package com.kevdev.klima.domain.model

/**
 * Provider-independent weather condition. Every adapter maps its own codes into this enum.
 */
enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    STORM,
    WINDY,
    SNOW,
    UNKNOWN,
    ;

    val isWet: Boolean
        get() = this == DRIZZLE || this == RAIN || this == STORM || this == SNOW
}
