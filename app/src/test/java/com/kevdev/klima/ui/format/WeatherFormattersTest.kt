package com.kevdev.klima.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherFormattersTest {

    @Test
    fun `rain cell prefers the probability when available`() {
        assertEquals("35%", formatRainValue(probabilityPct = 35, precipitationMm = 0.0))
        assertEquals("0%", formatRainValue(probabilityPct = 0, precipitationMm = 4.2))
    }

    @Test
    fun `rain cell falls back to precipitation in millimetres`() {
        assertEquals("0,0 mm", formatRainValue(probabilityPct = null, precipitationMm = 0.0))
        assertEquals("12,3 mm", formatRainValue(probabilityPct = null, precipitationMm = 12.34))
    }

    @Test
    fun `rain cell shows a placeholder when both signals are missing`() {
        assertEquals(PLACEHOLDER, formatRainValue(probabilityPct = null, precipitationMm = null))
    }

    @Test
    fun `temperature and wind hide missing values`() {
        assertEquals("24°", formatTemperature(24.4))
        assertEquals(PLACEHOLDER, formatTemperature(null))
        assertEquals("14 km/h", formatWind(14.2))
        assertEquals(PLACEHOLDER, formatWind(null))
    }

    @Test
    fun `precipitation uses a comma decimal separator`() {
        assertEquals("0,0 mm", formatPrecipitationMm(0.0))
        assertEquals("1,5 mm", formatPrecipitationMm(1.45))
    }
}
