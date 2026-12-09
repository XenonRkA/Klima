package com.kevdev.klima.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevdev.klima.R
import com.kevdev.klima.domain.model.SourceError
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.domain.model.WeatherCondition
import com.kevdev.klima.ui.format.formatRainValue
import com.kevdev.klima.ui.format.formatTemperature
import com.kevdev.klima.ui.format.formatWind

@Composable
fun SourceForecastCard(
    result: SourceForecastResult,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = result.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                StatusBadge(result)
            }

            when (result) {
                is SourceForecastResult.Success -> ForecastBody(result.forecast)
                is SourceForecastResult.Failure -> FailureBody(result.error)
            }
        }
    }
}

@Composable
private fun StatusBadge(result: SourceForecastResult) {
    val labelRes: Int
    val container: Color
    val content: Color

    when (result) {
        is SourceForecastResult.Failure -> {
            labelRes = R.string.status_error
            container = MaterialTheme.colorScheme.errorContainer
            content = MaterialTheme.colorScheme.onErrorContainer
        }
        is SourceForecastResult.Success -> when {
            result.isStale -> {
                labelRes = R.string.status_stale
                container = MaterialTheme.colorScheme.tertiaryContainer
                content = MaterialTheme.colorScheme.onTertiaryContainer
            }
            result.fromCache -> {
                labelRes = R.string.status_cached
                container = MaterialTheme.colorScheme.surfaceVariant
                content = MaterialTheme.colorScheme.onSurfaceVariant
            }
            else -> {
                labelRes = R.string.status_live
                container = MaterialTheme.colorScheme.primaryContainer
                content = MaterialTheme.colorScheme.onPrimaryContainer
            }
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ForecastBody(forecast: SourceForecast) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = conditionEmoji(forecast.condition), fontSize = 38.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatTemperature(forecast.currentTempC),
                style = MaterialTheme.typography.displaySmall,
            )
            Text(
                text = stringResource(conditionLabelRes(forecast.condition)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${stringResource(R.string.label_max)} ${formatTemperature(forecast.todayMaxC)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "${stringResource(R.string.label_min)} ${formatTemperature(forecast.todayMinC)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        MetricItem(
            icon = Icons.Outlined.WaterDrop,
            label = stringResource(R.string.label_rain),
            value = formatRainValue(
                probabilityPct = forecast.rainProbabilityPct,
                precipitationMm = forecast.precipitationMm,
            ),
            modifier = Modifier.weight(1f),
        )
        MetricItem(
            icon = Icons.Outlined.Air,
            label = stringResource(R.string.label_wind),
            value = formatWind(forecast.windSpeedKmh),
            modifier = Modifier.weight(1f),
        )
        MetricItem(
            icon = Icons.Outlined.Thermostat,
            label = stringResource(R.string.label_sensation),
            value = formatTemperature(forecast.feelsLikeC),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MetricItem(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FailureBody(error: SourceError) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(error.messageRes()),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(R.string.error_retry_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun SourceError.messageRes(): Int = when (this) {
    SourceError.MISSING_API_KEY -> R.string.error_missing_key
    SourceError.NETWORK -> R.string.error_network
    SourceError.SERVER -> R.string.error_server
    SourceError.UNKNOWN -> R.string.error_unknown
}

private fun conditionLabelRes(condition: WeatherCondition): Int = when (condition) {
    WeatherCondition.CLEAR -> R.string.weather_clear
    WeatherCondition.PARTLY_CLOUDY -> R.string.weather_partly_cloudy
    WeatherCondition.CLOUDY -> R.string.weather_cloudy
    WeatherCondition.FOG -> R.string.weather_fog
    WeatherCondition.DRIZZLE -> R.string.weather_drizzle
    WeatherCondition.RAIN -> R.string.weather_rain
    WeatherCondition.STORM -> R.string.weather_storm
    WeatherCondition.WINDY -> R.string.weather_windy
    WeatherCondition.SNOW -> R.string.weather_snow
    WeatherCondition.UNKNOWN -> R.string.weather_unknown
}

private fun conditionEmoji(condition: WeatherCondition): String = when (condition) {
    WeatherCondition.CLEAR -> "☀️"
    WeatherCondition.PARTLY_CLOUDY -> "⛅"
    WeatherCondition.CLOUDY -> "☁️"
    WeatherCondition.FOG -> "🌫️"
    WeatherCondition.DRIZZLE -> "🌦️"
    WeatherCondition.RAIN -> "🌧️"
    WeatherCondition.STORM -> "⛈️"
    WeatherCondition.WINDY -> "💨"
    WeatherCondition.SNOW -> "❄️"
    WeatherCondition.UNKNOWN -> "🌡️"
}
