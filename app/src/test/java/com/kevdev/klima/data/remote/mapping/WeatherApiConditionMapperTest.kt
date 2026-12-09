package com.kevdev.klima.data.remote.mapping

import com.kevdev.klima.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherApiConditionMapperTest {

    @Test
    fun `maps common condition codes`() {
        assertEquals(WeatherCondition.CLEAR, WeatherApiConditionMapper.map(1000))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherApiConditionMapper.map(1003))
        assertEquals(WeatherCondition.CLOUDY, WeatherApiConditionMapper.map(1006))
        assertEquals(WeatherCondition.CLOUDY, WeatherApiConditionMapper.map(1009))
        assertEquals(WeatherCondition.FOG, WeatherApiConditionMapper.map(1135))
        assertEquals(WeatherCondition.DRIZZLE, WeatherApiConditionMapper.map(1153))
        assertEquals(WeatherCondition.RAIN, WeatherApiConditionMapper.map(1183))
        assertEquals(WeatherCondition.RAIN, WeatherApiConditionMapper.map(1243))
        assertEquals(WeatherCondition.SNOW, WeatherApiConditionMapper.map(1219))
        assertEquals(WeatherCondition.STORM, WeatherApiConditionMapper.map(1276))
        assertEquals(WeatherCondition.WINDY, WeatherApiConditionMapper.map(1027))
    }

    @Test
    fun `falls back to condition text for unknown codes`() {
        assertEquals(WeatherCondition.RAIN, WeatherApiConditionMapper.map(9999, "Lluvia moderada"))
        assertEquals(WeatherCondition.STORM, WeatherApiConditionMapper.map(null, "Tormenta eléctrica"))
        assertEquals(WeatherCondition.SNOW, WeatherApiConditionMapper.map(null, "Nieve"))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherApiConditionMapper.map(null, "Parcialmente nublado"))
        assertEquals(WeatherCondition.UNKNOWN, WeatherApiConditionMapper.map(null, "Sin descripción"))
        assertEquals(WeatherCondition.UNKNOWN, WeatherApiConditionMapper.map(null, null))
    }
}
