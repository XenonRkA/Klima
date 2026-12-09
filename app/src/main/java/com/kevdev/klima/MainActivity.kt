package com.kevdev.klima

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kevdev.klima.ui.home.HomeScreen
import com.kevdev.klima.ui.home.HomeViewModel
import com.kevdev.klima.ui.theme.KlimaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as KlimaApplication).container

        setContent {
            KlimaTheme {
                val viewModel: HomeViewModel = viewModel(
                    factory = HomeViewModel.factory(container),
                )
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                HomeScreen(
                    state = state,
                    onLocationSelected = viewModel::onLocationSelected,
                    onRefresh = viewModel::refresh,
                    onToggleSource = viewModel::toggleSourceVisibility,
                    onToggleFavorite = viewModel::toggleFavorite,
                    events = viewModel.events,
                )
            }
        }
    }
}
