package com.kevdev.klima.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kevdev.klima.R
import com.kevdev.klima.domain.model.DefaultLocations
import com.kevdev.klima.domain.model.HourlyPoint
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceError
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.domain.model.WeatherCondition
import com.kevdev.klima.domain.usecase.ComputeConsensusUseCase
import com.kevdev.klima.ui.components.CachedDataBanner
import com.kevdev.klima.ui.components.ComparisonMatrix
import com.kevdev.klima.ui.components.ConsensusHeroBanner
import com.kevdev.klima.ui.components.DailyComparison
import com.kevdev.klima.ui.components.HomeSkeleton
import com.kevdev.klima.ui.components.TemperatureChart
import com.kevdev.klima.ui.theme.KlimaTheme
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onLocationSelected: (Location) -> Unit,
    onRefresh: () -> Unit,
    onToggleSource: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    events: Flow<HomeEvent> = emptyFlow(),
    modifier: Modifier = Modifier,
) {
    var showLocationSheet by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val refreshCooldownMessage = stringResource(R.string.refresh_cooldown)

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                HomeEvent.RefreshCoolingDown ->
                    snackbarHostState.showSnackbar(refreshCooldownMessage)
            }
        }
    }

    if (showLocationSheet) {
        LocationSheet(
            locations = state.locations,
            selectedLocation = state.selectedLocation,
            favoriteLocationIds = state.favoriteLocationIds,
            onLocationSelected = onLocationSelected,
            onToggleFavorite = onToggleFavorite,
            onDismiss = { showLocationSheet = false },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showLocationSheet = true }) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = stringResource(R.string.home_city_selector),
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !state.isRefreshing,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            if (state.isRefreshing || (state.isLoading && !state.showFullScreenLoader)) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (state.showFullScreenLoader) {
                HomeSkeleton(modifier = Modifier.fillMaxSize())
            } else {
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ForecastContent(
                        state = state,
                        onToggleSource = onToggleSource,
                        onToggleFavorite = onToggleFavorite,
                    )
                }
            }
        }
    }
}

@Composable
private fun ForecastContent(
    state: HomeUiState,
    onToggleSource: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val zoneId = state.selectedLocation.zoneId
    val today = LocalDate.now(zoneId)
    val chartNow = state.lastUpdated ?: Instant.now()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LocationHeader(
                state = state,
                onToggleFavorite = onToggleFavorite,
            )
        }

        if (state.showsOfflineData) {
            item {
                CachedDataBanner(
                    lastUpdated = state.lastUpdated,
                    zoneId = zoneId,
                )
            }
        }

        state.consensus?.let { consensus ->
            item { ConsensusHeroBanner(consensus = consensus) }
        }

        if (state.successes.isNotEmpty()) {
            item {
                TemperatureChart(
                    successes = state.successes,
                    hiddenSourceIds = state.hiddenSourceIds,
                    onToggleSource = onToggleSource,
                    now = chartNow,
                )
            }
            item { ComparisonMatrix(successes = state.successes) }
            item { DailyComparison(successes = state.successes, today = today) }
            item {
                Text(
                    text = stringResource(R.string.label_sources_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        items(state.results, key = { result -> result.sourceId }) { result ->
            SourceForecastCard(result = result)
        }
    }
}

@Composable
private fun LocationHeader(
    state: HomeUiState,
    onToggleFavorite: (String) -> Unit,
) {
    val isFavorite = state.selectedLocation.id in state.favoriteLocationIds

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.selectedLocation.name,
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = state.lastUpdated
                    ?.let { updated ->
                        stringResource(
                            R.string.label_updated_at,
                            formatTime(updated, state.selectedLocation.zoneId),
                        )
                    }
                    ?: stringResource(R.string.label_never_updated),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { onToggleFavorite(state.selectedLocation.id) }) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.action_unfavorite else R.string.action_favorite,
                ),
                tint = if (isFavorite) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

private fun formatTime(instant: Instant, zoneId: ZoneId): String =
    instant.atZone(zoneId).format(HOUR_FORMATTER)

private val HOUR_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Preview(showBackground = true, heightDp = 1600)
@Composable
private fun HomeScreenPreview() {
    val results = listOf(
        previewSuccess("open_meteo_ecmwf", "Open-Meteo (ECMWF)", 25.4, WeatherCondition.PARTLY_CLOUDY),
        previewSuccess("met_norway", "MET Norway (Yr)", 24.1, WeatherCondition.RAIN, rainProbability = null),
        previewFailure("weather_api", "WeatherAPI.com", SourceError.MISSING_API_KEY),
        previewSuccess("open_meteo_gfs", "Open-Meteo (GFS)", 26.0, WeatherCondition.CLEAR),
    )

    KlimaTheme(dynamicColor = false) {
        HomeScreen(
            state = HomeUiState(
                results = results,
                consensus = ComputeConsensusUseCase()(results),
                lastUpdated = Instant.now(),
                favoriteLocationIds = setOf(DefaultLocations.SANTA_ROSA.id),
            ),
            onLocationSelected = {},
            onRefresh = {},
            onToggleSource = {},
            onToggleFavorite = {},
        )
    }
}

private fun previewSuccess(
    sourceId: String,
    displayName: String,
    temperature: Double,
    condition: WeatherCondition,
    rainProbability: Int? = 20,
): SourceForecastResult.Success {
    val now = Instant.now()
    return SourceForecastResult.Success(
        sourceId = sourceId,
        displayName = displayName,
        forecast = SourceForecast(
            sourceId = sourceId,
            locationId = "santa_rosa",
            currentTempC = temperature,
            feelsLikeC = temperature - 1,
            todayMaxC = temperature + 4,
            todayMinC = temperature - 6,
            rainProbabilityPct = rainProbability,
            precipitationMm = 0.0,
            windSpeedKmh = 14.0,
            condition = condition,
            hourly = (0 until 24).map { hour ->
                HourlyPoint(
                    time = now.plus(Duration.ofHours(hour.toLong())),
                    temperatureC = temperature + (hour % 6) - 3,
                    rainProbabilityPct = rainProbability,
                    condition = condition,
                )
            },
            daily = (0 until 5).map { day ->
                com.kevdev.klima.domain.model.DailyPoint(
                    date = LocalDate.now().plusDays(day.toLong()),
                    maxC = temperature + 4,
                    minC = temperature - 6,
                    rainProbabilityPct = rainProbability,
                    precipitationMm = 0.0,
                    condition = condition,
                )
            },
            fetchedAt = now,
        ),
        fromCache = false,
    )
}

private fun previewFailure(
    sourceId: String,
    displayName: String,
    error: SourceError,
): SourceForecastResult.Failure = SourceForecastResult.Failure(
    sourceId = sourceId,
    displayName = displayName,
    error = error,
)
