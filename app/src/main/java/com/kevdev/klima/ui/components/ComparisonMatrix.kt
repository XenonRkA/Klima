package com.kevdev.klima.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kevdev.klima.R
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.ui.format.formatRainValue
import com.kevdev.klima.ui.format.formatTemperature
import com.kevdev.klima.ui.format.formatWind
import com.kevdev.klima.ui.theme.SourceColors
import com.kevdev.klima.ui.theme.sourceShortName

/**
 * Compact side-by-side table contrasting the metrics of every source.
 *
 * Rain uses the provider's probability when available and falls back to accumulated
 * precipitation in millimetres otherwise (MET Norway's `/compact` endpoint has no probability).
 */
@Composable
fun ComparisonMatrix(
    successes: List<SourceForecastResult.Success>,
    modifier: Modifier = Modifier,
) {
    if (successes.isEmpty()) return

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.matrix_title),
                style = MaterialTheme.typography.titleMedium,
            )

            HeaderRow(successes)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            MetricRow(
                label = stringResource(R.string.matrix_rain),
                values = successes.map { result ->
                    formatRainValue(
                        probabilityPct = result.forecast.rainProbabilityPct,
                        precipitationMm = result.forecast.precipitationMm,
                    )
                },
            )
            MetricRow(
                label = stringResource(R.string.matrix_wind),
                values = successes.map { result -> formatWind(result.forecast.windSpeedKmh) },
            )
            MetricRow(
                label = stringResource(R.string.matrix_feels),
                values = successes.map { result ->
                    formatTemperature(result.forecast.feelsLikeC)
                },
            )
            MetricRow(
                label = stringResource(R.string.matrix_max),
                values = successes.map { result ->
                    formatTemperature(result.forecast.todayMaxC)
                },
            )
            MetricRow(
                label = stringResource(R.string.matrix_min),
                values = successes.map { result ->
                    formatTemperature(result.forecast.todayMinC)
                },
            )

            Text(
                text = stringResource(R.string.matrix_rain_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HeaderRow(successes: List<SourceForecastResult.Success>) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(
            text = stringResource(R.string.matrix_metric),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f),
        )
        successes.forEach { result ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SourceColors.of(result.sourceId)),
                )
                Text(
                    text = sourceShortName(result.sourceId, result.displayName),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, values: List<String>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f),
        )
        values.forEach { value ->
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
