package com.kevdev.klima.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kevdev.klima.data.local.SettingsStore
import com.kevdev.klima.data.repository.ForecastRepository
import com.kevdev.klima.di.AppContainer
import com.kevdev.klima.domain.model.DefaultLocations
import com.kevdev.klima.domain.model.Location
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.domain.usecase.ComputeConsensusUseCase
import com.kevdev.klima.domain.usecase.RefreshCooldown
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val repository: ForecastRepository,
    private val settings: SettingsStore,
    private val computeConsensus: ComputeConsensusUseCase,
    private val refreshCooldown: RefreshCooldown = RefreshCooldown(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(isLoading = true))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null

    init {
        observeFavorites()
        viewModelScope.launch {
            val savedId = try {
                settings.selectedLocationId.first()
            } catch (_: Exception) {
                null
            }
            val location = DefaultLocations.byId(savedId)
            _uiState.update { it.copy(selectedLocation = location) }
            load(location = location, forceRefresh = false, manualRefresh = false)
        }
    }

    fun onLocationSelected(location: Location) {
        val current = _uiState.value.selectedLocation
        if (current.id == location.id) return

        _uiState.update {
            it.copy(
                selectedLocation = location,
                results = emptyList(),
                consensus = null,
                lastUpdated = null,
                isLoading = true,
            )
        }
        viewModelScope.launch {
            try {
                settings.setSelectedLocationId(location.id)
            } catch (_: Exception) {
                // Selection still works for this session even if persistence fails.
            }
        }
        load(location = location, forceRefresh = false, manualRefresh = false)
    }

    fun refresh() {
        if (!refreshCooldown.tryAcquire()) {
            _events.tryEmit(HomeEvent.RefreshCoolingDown)
            return
        }
        load(
            location = _uiState.value.selectedLocation,
            forceRefresh = true,
            manualRefresh = true,
        )
    }

    /** Shows or hides a source series in the 24 h chart without refetching anything. */
    fun toggleSourceVisibility(sourceId: String) {
        _uiState.update { state ->
            val hidden = state.hiddenSourceIds
            state.copy(
                hiddenSourceIds = if (sourceId in hidden) hidden - sourceId else hidden + sourceId,
            )
        }
    }

    fun toggleFavorite(locationId: String) {
        viewModelScope.launch {
            try {
                settings.toggleFavorite(locationId)
            } catch (_: Exception) {
                // Favorites are a convenience; failing to persist must not break the session.
            }
        }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            try {
                settings.favoriteLocationIds.collect { ids ->
                    _uiState.update { it.copy(favoriteLocationIds = ids) }
                }
            } catch (_: Exception) {
                // Ignore storage failures and keep the in-memory state.
            }
        }
    }

    private fun load(location: Location, forceRefresh: Boolean, manualRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = !manualRefresh || state.results.isEmpty(),
                    isRefreshing = manualRefresh,
                )
            }

            val results = try {
                repository.getForecasts(location, forceRefresh)
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                return@launch
            }

            val lastUpdated = results
                .filterIsInstance<SourceForecastResult.Success>()
                .maxOfOrNull { result -> result.forecast.fetchedAt.toEpochMilli() }
                ?.let(Instant::ofEpochMilli)

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    isRefreshing = false,
                    results = results,
                    consensus = computeConsensus(results),
                    lastUpdated = lastUpdated,
                )
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    repository = container.forecastRepository,
                    settings = container.settingsStore,
                    computeConsensus = container.computeConsensus,
                )
            }
        }
    }
}
