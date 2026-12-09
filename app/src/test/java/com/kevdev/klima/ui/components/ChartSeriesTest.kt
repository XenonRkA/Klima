package com.kevdev.klima.ui.components

import com.kevdev.klima.domain.model.HourlyPoint
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.domain.model.WeatherCondition
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartSeriesTest {

    /** `now` is 16:12, so the chart must start at the 16:00 rounded hour. */
    private val now: Instant = Instant.parse("2026-12-09T16:12:00Z")

    @Test
    fun `curve starts at zero using the latest reading at or before the rounded hour`() {
        val source = success(
            "open_meteo_ecmwf",
            at(14, 20.0),
            at(15, 21.0),
            at(16, 22.0),
            at(17, 23.0),
            at(18, 24.0),
        )

        val series = buildChartSeries(listOf(source), now).single()

        assertEquals(3, series.points.size)
        assertEquals(0f, series.points.first().hoursFromStart, 0.001f)
        assertEquals(22.0, series.points.first().temperatureC, 0.001)
        assertEquals(1f, series.points[1].hoursFromStart, 0.001f)
    }

    @Test
    fun `readings older than one hour before the rounded hour are dropped`() {
        val source = success(
            "open_meteo_ecmwf",
            at(14, 18.0),
            at(15, 19.0),
            at(17, 23.0),
            at(18, 24.0),
        )

        val series = buildChartSeries(listOf(source), now).single()

        assertEquals(3, series.points.size)
        assertEquals(0f, series.points.first().hoursFromStart, 0.001f)
        assertEquals(19.0, series.points.first().temperatureC, 0.001)
    }

    @Test
    fun `window ends twenty four hours after the rounded hour`() {
        val source = success(
            "open_meteo_ecmwf",
            at(16, 22.0),
            at(17, 23.0),
            at(40, 26.0),
            at(41, 27.0),
        )

        val series = buildChartSeries(listOf(source), now).single()

        assertEquals(3, series.points.size)
        assertEquals(24f, series.points.last().hoursFromStart, 0.001f)
        assertEquals(26.0, series.points.last().temperatureC, 0.001)
    }

    @Test
    fun `providers with fewer than two points are skipped`() {
        val single = success("open_meteo_ecmwf", at(16, 22.0))

        assertTrue(buildChartSeries(listOf(single), now).isEmpty())
    }

    @Test
    fun `missing temperatures do not break the curve`() {
        val source = success(
            "met_norway",
            at(16, null),
            at(17, 23.0),
            at(18, 24.0),
        )

        val series = buildChartSeries(listOf(source), now).single()

        assertEquals(2, series.points.size)
    }

    private fun at(hour: Int, temperatureC: Double?): Pair<Instant, Double?> {
        val start = Instant.parse("2026-12-09T00:00:00Z")
        return start.plusSeconds(hour * 3_600L) to temperatureC
    }

    private fun success(
        sourceId: String,
        vararg points: Pair<Instant, Double?>,
    ): SourceForecastResult.Success {
        val hourly = points.map { (time, temperature) ->
            HourlyPoint(
                time = time,
                temperatureC = temperature,
                rainProbabilityPct = null,
                condition = WeatherCondition.CLEAR,
            )
        }

        return SourceForecastResult.Success(
            sourceId = sourceId,
            displayName = sourceId,
            forecast = SourceForecast(
                sourceId = sourceId,
                locationId = "santa_rosa",
                currentTempC = 22.0,
                feelsLikeC = 22.0,
                todayMaxC = 30.0,
                todayMinC = 14.0,
                rainProbabilityPct = null,
                precipitationMm = 0.0,
                windSpeedKmh = 10.0,
                condition = WeatherCondition.CLEAR,
                hourly = hourly,
                daily = emptyList(),
                fetchedAt = now,
            ),
            fromCache = false,
        )
    }
}
