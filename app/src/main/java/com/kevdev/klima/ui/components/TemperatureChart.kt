package com.kevdev.klima.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kevdev.klima.R
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.ui.format.formatTemperature
import com.kevdev.klima.ui.theme.SourceColors
import com.kevdev.klima.ui.theme.sourceShortName
import java.time.Instant

private data class ChartUiSeries(
    val sourceId: String,
    val label: String,
    val color: Color,
    val points: List<ChartPoint>,
)

private const val CHART_HOURS = 24f

/**
 * Overlaid 24 h temperature curves, drawn with a plain Compose Canvas.
 * Every source keeps its own color, and the legend doubles as a visibility toggle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemperatureChart(
    successes: List<SourceForecastResult.Success>,
    hiddenSourceIds: Set<String>,
    onToggleSource: (String) -> Unit,
    now: Instant,
    modifier: Modifier = Modifier,
) {
    val series = remember(successes, now) {
        buildChartSeries(successes, now).map { item ->
            ChartUiSeries(
                sourceId = item.sourceId,
                label = sourceShortName(item.sourceId, item.displayName),
                color = SourceColors.of(item.sourceId),
                points = item.points,
            )
        }
    }
    if (series.isEmpty()) return

    val visible = series.filter { it.sourceId !in hiddenSourceIds }
    val temperatures = visible.flatMap { item -> item.points.map { it.temperatureC.toFloat() } }
    val minTemp = temperatures.minOrNull() ?: 0f
    val maxTemp = temperatures.maxOrNull() ?: 1f

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.chart_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.chart_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (visible.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.chart_range,
                            formatTemperature(minTemp.toDouble()),
                            formatTemperature(maxTemp.toDouble()),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                series.forEach { item ->
                    val isVisible = item.sourceId !in hiddenSourceIds
                    FilterChip(
                        selected = isVisible,
                        onClick = { onToggleSource(item.sourceId) },
                        label = { Text(item.label) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(item.color),
                            )
                        },
                    )
                }
            }

            if (visible.isEmpty()) {
                Text(
                    text = stringResource(R.string.chart_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val gridColor = MaterialTheme.colorScheme.outlineVariant

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                ) {
                    val left = 6.dp.toPx()
                    val right = size.width - 6.dp.toPx()
                    val top = 10.dp.toPx()
                    val bottom = size.height - 10.dp.toPx()
                    val chartWidth = right - left
                    val chartHeight = bottom - top
                    val span = (maxTemp - minTemp).coerceAtLeast(1f)

                    fun x(hours: Float): Float = left + chartWidth * (hours / CHART_HOURS)
                    fun y(temp: Float): Float =
                        bottom - chartHeight * ((temp - minTemp) / span)

                    repeat(4) { index ->
                        val lineY = top + chartHeight * index / 3f
                        drawLine(
                            color = gridColor,
                            start = Offset(left, lineY),
                            end = Offset(right, lineY),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    visible.forEach { item ->
                        val path = Path()
                        item.points.forEachIndexed { index, point ->
                            val px = x(point.hoursFromStart)
                            val py = y(point.temperatureC.toFloat())
                            if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        drawPath(
                            path = path,
                            color = item.color,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                        item.points.forEach { point ->
                            drawCircle(
                                color = item.color,
                                radius = 2.5.dp.toPx(),
                                center = Offset(x(point.hoursFromStart), y(point.temperatureC.toFloat())),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.chart_axis_now),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    listOf(6, 12, 18, 24).forEach { hour ->
                        Text(
                            text = stringResource(R.string.chart_axis_hours, hour),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
