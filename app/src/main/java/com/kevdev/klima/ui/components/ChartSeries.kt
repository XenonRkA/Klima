package com.kevdev.klima.ui.components

import com.kevdev.klima.domain.model.SourceForecastResult
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

/** A single point of the 24 h chart, in hours from the chart start. */
internal data class ChartPoint(
    val hoursFromStart: Float,
    val temperatureC: Double,
)

/** One source curve for the chart. */
internal data class ChartSeries(
    val sourceId: String,
    val displayName: String,
    val points: List<ChartPoint>,
)

/**
 * Builds the 24 h series starting at the current rounded hour.
 *
 * Points between one hour before that rounded hour and the window start are clamped to `x = 0`,
 * keeping only the newest one so a provider whose last reading was 15:00 still draws from
 * "Ahora" when the clock reads 16:12. The window always ends 24 hours after the rounded hour.
 */
internal fun buildChartSeries(
    successes: List<SourceForecastResult.Success>,
    now: Instant,
): List<ChartSeries> {
    val windowStart = now.truncatedTo(ChronoUnit.HOURS)
    val earliestAllowed = windowStart.minus(Duration.ofHours(1))
    val windowEnd = windowStart.plus(Duration.ofHours(24))

    return successes.mapNotNull { success ->
        val pointsByHour = LinkedHashMap<Float, ChartPoint>()

        success.forecast.hourly
            .asSequence()
            .filter { point ->
                !point.time.isBefore(earliestAllowed) && !point.time.isAfter(windowEnd)
            }
            .sortedBy { point -> point.time }
            .forEach { point ->
                val temperature = point.temperatureC ?: return@forEach
                val hours = Duration.between(windowStart, point.time).toMinutes() / 60f
                val x = hours.coerceAtLeast(0f)
                // Later timestamps win when two readings collapse onto x = 0.
                pointsByHour[x] = ChartPoint(
                    hoursFromStart = x,
                    temperatureC = temperature,
                )
            }

        if (pointsByHour.size < 2) return@mapNotNull null

        ChartSeries(
            sourceId = success.sourceId,
            displayName = success.displayName,
            points = pointsByHour.values.sortedBy { it.hoursFromStart },
        )
    }
}
