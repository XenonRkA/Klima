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

/**
 * WMO weather interpretation codes used by Open-Meteo.
 * See https://open-meteo.com/en/docs
 */
object WmoConditionMapper {
    fun map(code: Int?): WeatherCondition = when (code) {
        null -> UNKNOWN
        0, 1 -> CLEAR
        2 -> PARTLY_CLOUDY
        3 -> CLOUDY
        45, 48 -> FOG
        51, 53, 55, 56, 57 -> DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
        71, 73, 75, 77, 85, 86 -> SNOW
        95, 96, 99 -> STORM
        else -> UNKNOWN
    }
}
