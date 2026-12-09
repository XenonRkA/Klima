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
 * Maps WeatherAPI.com condition codes to [WeatherCondition].
 * Reference: https://www.weatherapi.com/docs/weather_conditions.json
 */
object WeatherApiConditionMapper {
    fun map(code: Int?, text: String? = null): WeatherCondition {
        val mapped = when (code) {
            1000 -> CLEAR
            1003 -> PARTLY_CLOUDY
            1006, 1009 -> CLOUDY
            1012, 1015, 1018, 1030, 1033, 1036, 1039, 1042, 1045, 1048 -> FOG
            1021, 1024, 1027 -> WINDY
            1063, 1069, 1180, 1183, 1186, 1189, 1192, 1195, 1198, 1201,
            1204, 1207, 1240, 1243, 1246, 1249, 1252,
            -> RAIN
            1066, 1114, 1117, 1210, 1213, 1216, 1219, 1222, 1225, 1237,
            1255, 1258, 1261, 1264,
            -> SNOW
            1072, 1150, 1153, 1168, 1171 -> DRIZZLE
            1087, 1273, 1276, 1279, 1282 -> STORM
            1135, 1147 -> FOG
            else -> null
        }
        return mapped ?: mapText(text)
    }

    private fun mapText(text: String?): WeatherCondition {
        val normalized = text?.lowercase()?.trim().orEmpty()
        if (normalized.isEmpty()) return UNKNOWN

        return when {
            "tormenta" in normalized || "thunder" in normalized -> STORM
            "nieve" in normalized || "snow" in normalized -> SNOW
            "granizo" in normalized || "ice pellet" in normalized -> SNOW
            "llovizna" in normalized || "drizzle" in normalized -> DRIZZLE
            "lluvia" in normalized || "rain" in normalized || "chubasco" in normalized -> RAIN
            "niebla" in normalized || "fog" in normalized || "neblina" in normalized || "mist" in normalized -> FOG
            "ventoso" in normalized || "wind" in normalized || "arena" in normalized || "polvo" in normalized -> WINDY
            "parcialmente" in normalized || "partly" in normalized -> PARTLY_CLOUDY
            "nublado" in normalized || "cloudy" in normalized || "overcast" in normalized -> CLOUDY
            "despejado" in normalized || "soleado" in normalized || "sunny" in normalized || "clear" in normalized -> CLEAR
            else -> UNKNOWN
        }
    }
}
