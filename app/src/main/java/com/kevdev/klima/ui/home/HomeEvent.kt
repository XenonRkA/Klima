package com.kevdev.klima.ui.home

/**
 * One-shot UI events that must not be stored in [HomeUiState].
 */
sealed interface HomeEvent {
    data object RefreshCoolingDown : HomeEvent
}
