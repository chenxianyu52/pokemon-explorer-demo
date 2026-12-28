package com.xianyu.pokemonexplorer.ui

import com.xianyu.pokemonexplorer.FakeLaunchFlagStore
import com.xianyu.pokemonexplorer.FakePokeApi
import com.xianyu.pokemonexplorer.MainDispatcherRule
import com.xianyu.pokemonexplorer.data.PokemonRepository
import com.xianyu.pokemonexplorer.data.SearchPage
import com.xianyu.pokemonexplorer.sampleSpecies
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PokemonSearchViewModelSuspendedTest {

    @get:Rule
    val mainRule = MainDispatcherRule(StandardTestDispatcher())

    @Test
    fun submitSearch_suspendsOnDispatcher_thenResumesAndUpdatesState() = runTest(mainRule.dispatcher.scheduler) {
        val gate = CompletableDeferred<Unit>()
        val api = FakePokeApi()
        api.handler = { _, _, _ ->
            gate.await()
            SearchPage(listOf(sampleSpecies()), totalCount = 1)
        }
        val viewModel = PokemonSearchViewModel(
            PokemonRepository(api, mainRule.dispatcher),
            FakeLaunchFlagStore(true),
        )

        viewModel.onQueryChange("pika")
        viewModel.submitSearch()

        assertTrue(api.calls.isEmpty())
        runCurrent()
        assertTrue(viewModel.uiState.value.isLoading)
        assertEquals(1, api.calls.size)

        gate.complete(Unit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("pikachu", state.species.single().name)
        assertEquals(1, state.totalCount)
    }

    @Test
    fun typing_debounces_rapidInput_andSearchesLatestQuery() = runTest(mainRule.dispatcher.scheduler) {
        val api = FakePokeApi()
        api.handler = { query, _, _ -> SearchPage(listOf(sampleSpecies(name = query)), 1) }
        val viewModel = PokemonSearchViewModel(
            PokemonRepository(api, Dispatchers.Unconfined),
            FakeLaunchFlagStore(true),
        )

        viewModel.onQueryChange("p")
        runCurrent()
        viewModel.onQueryChange("pi")
        runCurrent()
        viewModel.onQueryChange("pika")
        runCurrent()

        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.hasSearched)
        advanceTimeBy(PokemonSearchViewModel.SEARCH_DEBOUNCE_MS - 1)
        runCurrent()
        assertTrue(api.calls.isEmpty())

        advanceTimeBy(2)
        runCurrent()

        assertEquals(1, api.calls.size)
        assertEquals(Triple("pika", 5, 0), api.calls.single())
        val state = viewModel.uiState.value
        assertTrue(state.hasSearched)
        assertFalse(state.isLoading)
        assertEquals("pika", state.activeQuery)
        assertEquals("pika", state.query)
        assertEquals("pika", state.species.single().name)
    }

    @Test
    fun clearQuery_beforeDebounceFires_cancelsPendingSearch() = runTest(mainRule.dispatcher.scheduler) {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> SearchPage(listOf(sampleSpecies()), 1) }
        val viewModel = PokemonSearchViewModel(
            PokemonRepository(api, Dispatchers.Unconfined),
            FakeLaunchFlagStore(true),
        )

        viewModel.onQueryChange("pika")
        runCurrent()
        viewModel.clearQuery()
        advanceUntilIdle()

        assertTrue(api.calls.isEmpty())
        val state = viewModel.uiState.value
        assertEquals("", state.query)
        assertFalse(state.hasSearched)
        assertFalse(state.isLoading)
        assertTrue(state.species.isEmpty())
    }

    @Test
    fun clearingWhileSearchInFlight_cancelsRequest_andResetsState() = runTest(mainRule.dispatcher.scheduler) {
        val gate = CompletableDeferred<Unit>()
        val api = FakePokeApi()
        api.handler = { _, _, _ ->
            gate.await()
            SearchPage(listOf(sampleSpecies()), 1)
        }
        val viewModel = PokemonSearchViewModel(
            PokemonRepository(api, Dispatchers.Unconfined),
            FakeLaunchFlagStore(true),
        )

        viewModel.onQueryChange("pika")
        runCurrent()
        advanceTimeBy(PokemonSearchViewModel.SEARCH_DEBOUNCE_MS + 1)
        runCurrent()

        assertEquals(1, api.calls.size)
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.onQueryChange("")
        runCurrent()

        var state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.hasSearched)
        assertEquals("", state.activeQuery)

        gate.complete(Unit)
        advanceUntilIdle()

        state = viewModel.uiState.value
        assertTrue(state.species.isEmpty())
        assertFalse(state.isLoading)
        assertFalse(state.hasSearched)
    }
}
