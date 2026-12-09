package com.kevdev.klima.data.remote.mapping

import com.kevdev.klima.domain.model.WeatherCondition
import com.kevdev.klima.domain.model.WeatherCondition.CLEAR
import com.kevdev.klima.domain.model.WeatherCondition.CLOUDY
import com.kevdev.klima.domain.model.WeatherCondition.DRIZZLE
import com.kevdev.klima.domain.model.WeatherCondition.FOG
import com.kevdev.klima.domain.model.WeatherCondition.PARTLY_CLOUDY
import com.kevdev.klima.domain.model.WeatherCondition.RAIN
import com.kevdev.klima.domain.model.WeatherCondition.SNOW
import com.kevdev.klima.domain.model.WeatherCondition.STORM
import com.kevdev.klima.domain.model.WeatherCondition.UNKNOWN
import com.kevdev.klima.domain.model.WeatherCondition.WINDY

/**
 * Maps MET Norway `symbol_code` values (e.g. `lightrainshowers_day`) to [WeatherCondition].
 * Day/night and polar variants are stripped before matching.
 */
object MetNorwayConditionMapper {
    fun map(symbolCode: String?): WeatherCondition {
        val symbol = symbolCode
            ?.lowercase()
            ?.substringBefore('_')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return UNKNOWN

        return when {
            "thunder" in symbol -> STORM
            "sleet" in symbol -> RAIN
            "snow" in symbol -> SNOW
            "drizzle" in symbol -> DRIZZLE
            "rain" in symbol -> RAIN
            symbol == "fog" -> FOG
            "partlycloudy" in symbol -> PARTLY_CLOUDY
            "cloudy" in symbol -> CLOUDY
            symbol == "clearsky" || symbol == "fair" -> CLEAR
            symbol == "windy" -> WINDY
            else -> UNKNOWN
        }
    }
}
