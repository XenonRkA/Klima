package com.kevdev.klima.data.remote.mapping

import kotlin.math.exp

/**
 * Steadman apparent temperature (Australian BoM formula), in degrees Celsius.
 *
 * `AT = Ta + 0.33 * e - 0.70 * ws - 4.00`
 *
 * where `e` is the water vapour pressure in hPa:
 * `e = (rh / 100) * 6.105 * exp(17.27 * Ta / (237.7 + Ta))`
 *
 * MET Norway's compact endpoint does not expose a feels-like value, so `MetNorwayAdapter`
 * derives it from air temperature (°C), relative humidity (%) and wind speed (m/s).
 */
object SteadmanApparentTemperature {

    fun compute(
        temperatureC: Double?,
        relativeHumidityPct: Double?,
        windSpeedMs: Double?,
    ): Double? {
        if (temperatureC == null || relativeHumidityPct == null || windSpeedMs == null) return null

        val humidity = relativeHumidityPct.coerceIn(0.0, 100.0)
        val wind = windSpeedMs.coerceAtLeast(0.0)
        val vapourPressureHpa = (humidity / 100.0) * 6.105 *
            exp(17.27 * temperatureC / (237.7 + temperatureC))

        return temperatureC + 0.33 * vapourPressureHpa - 0.70 * wind - VAPOUR_PRESSURE_OFFSET
    }

    private const val VAPOUR_PRESSURE_OFFSET = 4.00
}
