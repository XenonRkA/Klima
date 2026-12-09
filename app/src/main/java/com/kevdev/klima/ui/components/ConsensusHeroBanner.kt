package com.kevdev.klima.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kevdev.klima.R
import com.kevdev.klima.domain.usecase.ConsensusConfidence
import com.kevdev.klima.domain.usecase.ConsensusResult
import com.kevdev.klima.domain.usecase.RainConsensus
import com.kevdev.klima.domain.usecase.RainOutcome
import com.kevdev.klima.ui.format.formatTemperature

/**
 * Hero banner summarizing where the sources agree and where they diverge.
 */
@Composable
fun ConsensusHeroBanner(
    consensus: ConsensusResult,
    modifier: Modifier = Modifier,
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(gradient)
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.consensus_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                ConfidenceBadge(consensus.confidence)
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = stringResource(
                        R.string.consensus_temperature_range,
                        formatTemperature(consensus.temperature.minC),
                        formatTemperature(consensus.temperature.maxC),
                    ),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(
                        R.string.consensus_average,
                        formatTemperature(consensus.temperature.averageC),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            Text(
                text = rainTakeaway(consensus.rain),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )

            if (consensus.failedSources > 0) {
                Text(
                    text = stringResource(
                        R.string.consensus_partial_coverage,
                        consensus.availableSources,
                        consensus.availableSources + consensus.failedSources,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
private fun rainTakeaway(rain: RainConsensus): String = when (rain.outcome) {
    RainOutcome.ALL_RAIN -> stringResource(
        R.string.consensus_all_rain,
        rain.totalSources,
    )

    RainOutcome.ALL_DRY -> stringResource(
        R.string.consensus_all_dry,
        rain.totalSources,
    )

    RainOutcome.MAJORITY_RAIN -> stringResource(
        R.string.consensus_majority_rain,
        rain.rainSources,
        rain.totalSources,
    )

    RainOutcome.MAJORITY_DRY -> stringResource(
        R.string.consensus_majority_dry,
        rain.drySources,
        rain.totalSources,
    )

    RainOutcome.SPLIT -> stringResource(
        R.string.consensus_rain_split,
        rain.rainSources,
        rain.drySources,
    )
}

@Composable
private fun ConfidenceBadge(confidence: ConsensusConfidence) {
    val labelRes: Int
    val container: Color
    val content: Color

    when (confidence) {
        ConsensusConfidence.HIGH -> {
            labelRes = R.string.consensus_confidence_high
            container = MaterialTheme.colorScheme.secondaryContainer
            content = MaterialTheme.colorScheme.onSecondaryContainer
        }

        ConsensusConfidence.MEDIUM -> {
            labelRes = R.string.consensus_confidence_medium
            container = MaterialTheme.colorScheme.tertiaryContainer
            content = MaterialTheme.colorScheme.onTertiaryContainer
        }

        ConsensusConfidence.LOW -> {
            labelRes = R.string.consensus_confidence_low
            container = MaterialTheme.colorScheme.errorContainer
            content = MaterialTheme.colorScheme.onErrorContainer
        }
    }

    Surface(
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
