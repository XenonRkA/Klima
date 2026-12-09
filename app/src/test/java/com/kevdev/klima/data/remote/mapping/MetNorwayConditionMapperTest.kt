package com.kevdev.klima.data.remote.mapping

import com.kevdev.klima.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Test

class MetNorwayConditionMapperTest {

    @Test
    fun `strips day and night suffixes`() {
        assertEquals(WeatherCondition.CLEAR, MetNorwayConditionMapper.map("clearsky_day"))
        assertEquals(WeatherCondition.CLEAR, MetNorwayConditionMapper.map("fair_night"))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, MetNorwayConditionMapper.map("partlycloudy_day"))
        assertEquals(WeatherCondition.CLOUDY, MetNorwayConditionMapper.map("cloudy"))
    }

    @Test
    fun `maps precipitation variants`() {
        assertEquals(WeatherCondition.DRIZZLE, MetNorwayConditionMapper.map("lightdrizzle"))
        assertEquals(WeatherCondition.RAIN, MetNorwayConditionMapper.map("lightrain"))
        assertEquals(WeatherCondition.RAIN, MetNorwayConditionMapper.map("heavyrainshowers_night"))
        assertEquals(WeatherCondition.SNOW, MetNorwayConditionMapper.map("heavysnowshowers_day"))
        assertEquals(WeatherCondition.SNOW, MetNorwayConditionMapper.map("lightsnow"))
        assertEquals(WeatherCondition.STORM, MetNorwayConditionMapper.map("rainandthunder"))
        assertEquals(WeatherCondition.STORM, MetNorwayConditionMapper.map("heavyrainandthunder"))
    }

    @Test
    fun `maps fog and unknown symbols`() {
        assertEquals(WeatherCondition.FOG, MetNorwayConditionMapper.map("fog"))
        assertEquals(WeatherCondition.UNKNOWN, MetNorwayConditionMapper.map(null))
        assertEquals(WeatherCondition.UNKNOWN, MetNorwayConditionMapper.map(""))
        assertEquals(WeatherCondition.UNKNOWN, MetNorwayConditionMapper.map("something-else_day"))
    }
}
