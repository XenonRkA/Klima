package com.kevdev.klima.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kevdev.klima.R
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.ui.format.formatDayLabel
import com.kevdev.klima.ui.format.formatTemperature
import com.kevdev.klima.ui.theme.SourceColors
import com.kevdev.klima.ui.theme.sourceShortName
import java.time.LocalDate

private data class DayEntry(
    val sourceId: String,
    val label: String,
    val color: Color,
    val maxC: Double?,
    val minC: Double?,
)

private data class DayColumn(
    val date: LocalDate,
    val entries: List<DayEntry>,
)

/**
 * Horizontal strip with the next 3–5 days, showing each source's max/min per day.
 */
@Composable
fun DailyComparison(
    successes: List<SourceForecastResult.Success>,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val columns = buildDayColumns(successes)
    if (columns.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.daily_title),
            style = MaterialTheme.typography.titleMedium,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(columns, key = { column -> column.date.toString() }) { column ->
                DayCard(column = column, today = today)
            }
        }
    }
}

@Composable
private fun DayCard(column: DayColumn, today: LocalDate) {
    ElevatedCard(modifier = Modifier.width(196.dp)) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = formatDayLabel(column.date, today),
                style = MaterialTheme.typography.titleSmall,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            column.entries.forEach { entry ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(entry.color),
                    )
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp),
                    )
                    Text(
                        text = "${formatTemperature(entry.maxC)} / ${formatTemperature(entry.minC)}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

private fun buildDayColumns(
    successes: List<SourceForecastResult.Success>,
): List<DayColumn> {
    val dates = successes
        .flatMap { success -> success.forecast.daily.map { it.date } }
        .distinct()
        .sorted()
        .take(5)

    return dates.mapNotNull { date ->
        val entries = successes.mapNotNull { success ->
            val day = success.forecast.daily.firstOrNull { it.date == date }
                ?: return@mapNotNull null
            DayEntry(
                sourceId = success.sourceId,
                label = sourceShortName(success.sourceId, success.displayName),
                color = SourceColors.of(success.sourceId),
                maxC = day.maxC,
                minC = day.minC,
            )
        }
        if (entries.isEmpty()) null else DayColumn(date = date, entries = entries)
    }
}
