package com.xianyu.pokemonexplorer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay

const val SPLASH_DURATION_MS = 1500L

private val ExplorerLightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    background = Color(0xFFF8FAFC),
    surface = Color.White,
)

@Composable
fun PokemonExplorerApp(viewModel: PokemonSearchViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    var showSplash by rememberSaveable { mutableStateOf(true) }
    BackHandler(enabled = state.selection != null) { viewModel.closeDetail() }
    LaunchedEffect(Unit) {
        delay(SPLASH_DURATION_MS)
        showSplash = false
    }

    MaterialTheme(colorScheme = ExplorerLightColorScheme) {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (showSplash) {
                SplashScreen()
            } else {
                val selection = state.selection
                when {
                    state.showWelcome -> WelcomeScreen(onContinue = viewModel::dismissWelcome)
                    selection != null -> DetailScreen(selection = selection, onBack = viewModel::closeDetail)
                    else -> SearchScreen(
                        state = state,
                        listState = listState,
                        onQueryChange = viewModel::onQueryChange,
                        onClear = viewModel::clearQuery,
                        onSearch = viewModel::submitSearch,
                        onRetry = viewModel::retry,
                        onPreviousPage = viewModel::previousPage,
                        onNextPage = viewModel::nextPage,
                        onPokemonClick = viewModel::openDetail,
                    )
                }
            }
        }
    }
}
