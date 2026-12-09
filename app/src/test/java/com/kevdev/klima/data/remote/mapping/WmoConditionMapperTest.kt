package com.kevdev.klima.data.remote.mapping

import com.kevdev.klima.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Test

class WmoConditionMapperTest {

    @Test
    fun `maps clear and cloudy codes`() {
        assertEquals(WeatherCondition.CLEAR, WmoConditionMapper.map(0))
        assertEquals(WeatherCondition.CLEAR, WmoConditionMapper.map(1))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WmoConditionMapper.map(2))
        assertEquals(WeatherCondition.CLOUDY, WmoConditionMapper.map(3))
    }

    @Test
    fun `maps fog drizzle rain snow and storms`() {
        assertEquals(WeatherCondition.FOG, WmoConditionMapper.map(45))
        assertEquals(WeatherCondition.FOG, WmoConditionMapper.map(48))
        assertEquals(WeatherCondition.DRIZZLE, WmoConditionMapper.map(51))
        assertEquals(WeatherCondition.DRIZZLE, WmoConditionMapper.map(57))
        assertEquals(WeatherCondition.RAIN, WmoConditionMapper.map(61))
        assertEquals(WeatherCondition.RAIN, WmoConditionMapper.map(82))
        assertEquals(WeatherCondition.SNOW, WmoConditionMapper.map(75))
        assertEquals(WeatherCondition.SNOW, WmoConditionMapper.map(86))
        assertEquals(WeatherCondition.STORM, WmoConditionMapper.map(95))
        assertEquals(WeatherCondition.STORM, WmoConditionMapper.map(99))
    }

    @Test
    fun `maps unknown and null codes to UNKNOWN`() {
        assertEquals(WeatherCondition.UNKNOWN, WmoConditionMapper.map(null))
        assertEquals(WeatherCondition.UNKNOWN, WmoConditionMapper.map(1234))
    }
}
