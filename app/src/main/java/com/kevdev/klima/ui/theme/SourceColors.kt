package com.kevdev.klima.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * One stable color per weather source so the chart, legend and matrix always match.
 * Mid-tone values were chosen to stay legible on both the light and dark surfaces.
 */
object SourceColors {
    val Ecmwf = Color(0xFF2F80ED)
    val MetNorway = Color(0xFF1F9D55)
    val WeatherApi = Color(0xFFE05252)
    val Gfs = Color(0xFF9B51E0)
    val Unknown = Color(0xFF6B7A86)

    fun of(sourceId: String): Color = when (sourceId) {
        "open_meteo_ecmwf" -> Ecmwf
        "met_norway" -> MetNorway
        "weather_api" -> WeatherApi
        "open_meteo_gfs" -> Gfs
        else -> Unknown
    }
}

/** Compact label used in the chart legend and the comparison matrix. */
fun sourceShortName(sourceId: String, displayName: String): String = when (sourceId) {
    "open_meteo_ecmwf" -> "ECMWF"
    "met_norway" -> "MET"
    "weather_api" -> "WeatherAPI"
    "open_meteo_gfs" -> "GFS"
    else -> displayName
}
