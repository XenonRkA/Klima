package com.kevdev.klima.data.remote.mapping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SteadmanApparentTemperatureTest {

    @Test
    fun `computes apparent temperature with the Steadman formula`() {
        assertEquals(
            23.368,
            SteadmanApparentTemperature.compute(
                temperatureC = 24.9,
                relativeHumidityPct = 49.5,
                windSpeedMs = 3.8,
            )!!,
            0.001,
        )
        assertEquals(
            30.877,
            SteadmanApparentTemperature.compute(
                temperatureC = 30.0,
                relativeHumidityPct = 50.0,
                windSpeedMs = 3.0,
            )!!,
            0.001,
        )
        assertEquals(
            5.737,
            SteadmanApparentTemperature.compute(
                temperatureC = 10.0,
                relativeHumidityPct = 80.0,
                windSpeedMs = 5.0,
            )!!,
            0.001,
        )
    }

    @Test
    fun `wind chill lowers and humidity raises the apparent temperature`() {
        val calm = SteadmanApparentTemperature.compute(20.0, 50.0, 0.0)!!
        val windy = SteadmanApparentTemperature.compute(20.0, 50.0, 10.0)!!
        val humid = SteadmanApparentTemperature.compute(20.0, 100.0, 0.0)!!

        assertEquals(calm - 7.0, windy, 0.001)
        assertTrue(humid > calm)
    }

    @Test
    fun `returns null when any input is missing`() {
        assertNull(SteadmanApparentTemperature.compute(null, 50.0, 3.0))
        assertNull(SteadmanApparentTemperature.compute(20.0, null, 3.0))
        assertNull(SteadmanApparentTemperature.compute(20.0, 50.0, null))
    }

    @Test
    fun `clamps out-of-range humidity and negative wind`() {
        val clamped = SteadmanApparentTemperature.compute(20.0, 150.0, -5.0)!!
        val full = SteadmanApparentTemperature.compute(20.0, 100.0, 0.0)!!

        assertEquals(full, clamped, 0.001)
    }
}
