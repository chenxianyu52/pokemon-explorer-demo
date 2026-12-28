package com.xianyu.pokemonexplorer.ui

import com.xianyu.pokemonexplorer.FakeLaunchFlagStore
import com.xianyu.pokemonexplorer.FakePokeApi
import com.xianyu.pokemonexplorer.FakeSearchRepository
import com.xianyu.pokemonexplorer.MainDispatcherRule
import com.xianyu.pokemonexplorer.data.PokeApiException
import com.xianyu.pokemonexplorer.data.PokemonRepository
import com.xianyu.pokemonexplorer.data.PokemonSearchRepository
import com.xianyu.pokemonexplorer.data.SearchPage
import com.xianyu.pokemonexplorer.sampleSpecies
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PokemonSearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        api: FakePokeApi = FakePokeApi(),
        store: FakeLaunchFlagStore = FakeLaunchFlagStore(true),
    ): PokemonSearchViewModel = PokemonSearchViewModel(PokemonRepository(api, Dispatchers.Unconfined), store)

    @Test
    fun initialState_respectsWelcomeFlag_andComputesEmptyProperties() {
        val unseen = createViewModel(store = FakeLaunchFlagStore(false))
        val s1 = unseen.uiState.value
        assertTrue(s1.showWelcome)
        assertEquals(PokemonSearchViewModel.DEFAULT_PAGE_SIZE, s1.pageSize)
        assertFalse(s1.canClear)
        assertEquals(0, s1.totalPages)
        assertEquals("", s1.pageLabel)
        assertFalse(s1.canGoPrevious)
        assertFalse(s1.canGoNext)
        assertFalse(s1.isLoading)
        assertFalse(s1.hasSearched)
        assertNull(s1.errorMessage)
        assertNull(s1.selection)
        assertTrue(s1.species.isEmpty())

        val seen = createViewModel(store = FakeLaunchFlagStore(true))
        assertFalse(seen.uiState.value.showWelcome)
    }

    @Test
    fun dismissWelcome_marksStoreAndHidesSplash() {
        val store = FakeLaunchFlagStore(false)
        val viewModel = createViewModel(store = store)
        assertFalse(store.seen)

        viewModel.dismissWelcome()

        assertTrue(store.seen)
        assertEquals(1, store.markCalls)
        assertFalse(viewModel.uiState.value.showWelcome)
    }

    @Test
    fun blankQuery_clearsSearchState_andSubmitDoesNothing() {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> SearchPage(listOf(sampleSpecies()), 1) }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("pika")
        viewModel.submitSearch()
        assertTrue(viewModel.uiState.value.hasSearched)

        viewModel.onQueryChange("   ")

        val state = viewModel.uiState.value
        assertEquals("   ", state.query)
        assertTrue(state.canClear)
        assertEquals("", state.activeQuery)
        assertTrue(state.species.isEmpty())
        assertEquals(0, state.totalCount)
        assertEquals(0, state.page)
        assertFalse(state.isLoading)
        assertFalse(state.hasSearched)
        assertNull(state.errorMessage)

        viewModel.submitSearch()

        assertEquals(1, api.calls.size)
        assertFalse(viewModel.uiState.value.hasSearched)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun clearQuery_withoutPriorSearch_keepsInitialState() {
        val viewModel = createViewModel()

        viewModel.clearQuery()

        val state = viewModel.uiState.value
        assertEquals("", state.query)
        assertFalse(state.canClear)
        assertFalse(state.hasSearched)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertTrue(state.species.isEmpty())
    }

    @Test
    fun clearQuery_resetsInputAndResults_andClearsRetryTarget() {
        val api = FakePokeApi()
        var attempts = 0
        api.handler = { _, _, _ ->
            attempts++
            if (attempts == 1) throw PokeApiException("boom") else SearchPage(listOf(sampleSpecies()), 1)
        }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("pika")
        viewModel.submitSearch()
        assertTrue(viewModel.uiState.value.hasSearched)
        assertEquals("boom", viewModel.uiState.value.errorMessage)

        viewModel.clearQuery()

        val cleared = viewModel.uiState.value
        assertEquals("", cleared.query)
        assertFalse(cleared.canClear)
        assertFalse(cleared.hasSearched)
        assertFalse(cleared.isLoading)
        assertNull(cleared.errorMessage)
        assertTrue(cleared.species.isEmpty())
        assertEquals(0, cleared.totalCount)
        assertEquals(0, cleared.page)

        viewModel.retry()
        assertEquals(1, api.calls.size)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun submitSearch_success_trimsQueryAndShowsFirstPage() {
        val api = FakePokeApi()
        val expected = sampleSpecies()
        api.handler = { _, _, _ -> SearchPage(listOf(expected), totalCount = 12) }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("  pikachu ")

        assertTrue(viewModel.uiState.value.canClear)
        viewModel.submitSearch()

        val state = viewModel.uiState.value
        assertEquals("  pikachu ", state.query)
        assertEquals("pikachu", state.activeQuery)
        assertTrue(state.hasSearched)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertNull(state.selection)
        assertEquals(listOf(expected), state.species)
        assertEquals(12, state.totalCount)
        assertEquals(0, state.page)
        assertEquals(3, state.totalPages)
        assertFalse(state.canGoPrevious)
        assertTrue(state.canGoNext)
        assertEquals("第 1 / 3 页 · 共 12 条", state.pageLabel)
        assertEquals(Triple("pikachu", 5, 0), api.calls.single())
    }

    @Test
    fun submitSearch_showsLoading_thenFailureWithMessage() {
        val gate = CompletableDeferred<Unit>()
        val api = FakePokeApi()
        api.handler = { _, _, _ ->
            gate.await()
            throw PokeApiException("boom")
        }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("bad")

        viewModel.submitSearch()

        val loading = viewModel.uiState.value
        assertTrue(loading.isLoading)
        assertTrue(loading.hasSearched)
        assertEquals("bad", loading.activeQuery)
        assertTrue(loading.species.isEmpty())
        assertFalse(loading.canGoNext)

        gate.complete(Unit)

        val failed = viewModel.uiState.value
        assertFalse(failed.isLoading)
        assertEquals("boom", failed.errorMessage)
        assertEquals(0, failed.page)
        assertNull(failed.selection)
    }

    @Test
    fun failureWithoutMessage_usesDefaultErrorMessage() {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> throw IllegalStateException() }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("pika")

        viewModel.submitSearch()

        assertEquals(PokemonSearchViewModel.DEFAULT_ERROR_MESSAGE, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun retry_withoutPreviousRequest_doesNothing() {
        val api = FakePokeApi()
        val viewModel = createViewModel(api)

        viewModel.retry()

        assertTrue(api.calls.isEmpty())
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun retry_afterFailure_retriesSameRequest_andSuccessClearsError() {
        val api = FakePokeApi()
        var attempt = 0
        api.handler = { _, _, _ ->
            attempt++
            if (attempt == 1) throw PokeApiException("boom") else SearchPage(listOf(sampleSpecies()), 1)
        }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("pika")
        viewModel.submitSearch()
        assertEquals("boom", viewModel.uiState.value.errorMessage)

        viewModel.retry()

        val state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertFalse(state.isLoading)
        assertEquals(1, state.species.size)
        assertEquals(0, state.page)
        assertEquals(2, api.calls.size)
        assertEquals(Triple("pika", 5, 0), api.calls[1])
    }

    @Test
    fun nextAndPreviousPage_navigateWithinTotalPages_andIgnoreDisabledCalls() {
        val api = FakePokeApi()
        api.handler = { _, _, offset ->
            SearchPage(listOf(sampleSpecies(id = 100 + offset, name = "page-${offset / 5}")), totalCount = 12)
        }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("pika")
        viewModel.submitSearch()

        viewModel.previousPage()
        assertEquals(1, api.calls.size)

        viewModel.nextPage()
        var state = viewModel.uiState.value
        assertEquals(1, state.page)
        assertEquals(5, api.calls[1].third)
        assertTrue(state.canGoPrevious)
        assertTrue(state.canGoNext)
        assertEquals("第 2 / 3 页 · 共 12 条", state.pageLabel)

        viewModel.nextPage()
        state = viewModel.uiState.value
        assertEquals(2, state.page)
        assertEquals(10, api.calls[2].third)
        assertFalse(state.canGoNext)
        assertEquals("第 3 / 3 页 · 共 12 条", state.pageLabel)

        viewModel.nextPage()
        assertEquals(3, api.calls.size)

        viewModel.previousPage()
        state = viewModel.uiState.value
        assertEquals(1, state.page)
        assertEquals(5, api.calls[3].third)

        viewModel.previousPage()
        state = viewModel.uiState.value
        assertEquals(0, state.page)
        assertFalse(state.canGoPrevious)
        assertEquals(5, api.calls.size)

        viewModel.previousPage()
        assertEquals(5, api.calls.size)
    }

    @Test
    fun pagination_whileLoading_disablesNavigation_andCompletesToTargetPage() {
        val gate = CompletableDeferred<Unit>()
        val api = FakePokeApi()
        api.handler = { _, _, offset ->
            if (offset == 10) gate.await()
            SearchPage(listOf(sampleSpecies(id = 100 + offset, name = "page-${offset / 5}")), totalCount = 12)
        }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("pika")
        viewModel.submitSearch()
        viewModel.nextPage()
        assertEquals(1, viewModel.uiState.value.page)

        viewModel.nextPage()
        val loading = viewModel.uiState.value
        assertTrue(loading.isLoading)
        assertEquals(1, loading.page)
        assertFalse(loading.canGoPrevious)
        assertFalse(loading.canGoNext)

        viewModel.nextPage()
        viewModel.previousPage()
        assertEquals(3, api.calls.size)

        gate.complete(Unit)

        val done = viewModel.uiState.value
        assertFalse(done.isLoading)
        assertEquals(2, done.page)
        assertEquals("page-2", done.species.single().name)
        assertEquals(3, api.calls.size)
    }

    @Test
    fun nextPage_failure_keepsCurrentPage_andRetryRequestsTargetPage() {
        val api = FakePokeApi()
        var failNextPage = true
        api.handler = { _, _, offset ->
            if (offset == 5 && failNextPage) {
                failNextPage = false
                throw PokeApiException("page boom")
            }
            SearchPage(listOf(sampleSpecies(id = 100 + offset, name = "page-${offset / 5}")), totalCount = 12)
        }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("pika")
        viewModel.submitSearch()

        viewModel.nextPage()

        val failed = viewModel.uiState.value
        assertEquals(0, failed.page)
        assertEquals("page boom", failed.errorMessage)
        assertFalse(failed.isLoading)
        assertEquals("page-0", failed.species.single().name)

        viewModel.retry()

        val recovered = viewModel.uiState.value
        assertEquals(1, recovered.page)
        assertNull(recovered.errorMessage)
        assertEquals("page-1", recovered.species.single().name)
        assertEquals(listOf(0, 5, 5), api.calls.map { it.third })
    }

    @Test
    fun newSubmit_cancelsPreviousInFlightSearch() {
        val slowStarted = CompletableDeferred<Unit>()
        val slowGate = CompletableDeferred<Unit>()
        val api = FakePokeApi()
        api.handler = { query, _, _ ->
            if (query == "slow") {
                slowStarted.complete(Unit)
                slowGate.await()
                SearchPage(listOf(sampleSpecies(id = 1, name = "slow-result")), totalCount = 1)
            } else {
                SearchPage(listOf(sampleSpecies(id = 2, name = "fast-result")), totalCount = 1)
            }
        }
        val viewModel = createViewModel(api)
        viewModel.onQueryChange("slow")
        viewModel.submitSearch()
        assertTrue(slowStarted.isCompleted)
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.onQueryChange("fast")
        viewModel.submitSearch()

        var state = viewModel.uiState.value
        assertEquals("fast", state.activeQuery)
        assertEquals("fast-result", state.species.single().name)
        assertFalse(state.isLoading)
        assertEquals(2, api.calls.size)

        slowGate.complete(Unit)

        state = viewModel.uiState.value
        assertEquals("fast", state.activeQuery)
        assertEquals("fast-result", state.species.single().name)
        assertEquals(2, api.calls.size)
    }

    @Test
    fun openDetail_andCloseDetail_updateSelection() {
        val species = sampleSpecies()
        val pokemon = species.pokemons.single()
        val viewModel = createViewModel()

        viewModel.openDetail(species.name, pokemon)

        assertEquals(PokemonSelection("pikachu", pokemon), viewModel.uiState.value.selection)

        viewModel.closeDetail()
        assertNull(viewModel.uiState.value.selection)
    }

    @Test
    fun computedProperties_coverBoundaryCombinations() {
        val base = PokemonSearchUiState(
            showWelcome = false,
            pageSize = 5,
            totalCount = 12,
            page = 0,
            isLoading = false,
        )

        assertEquals(3, base.totalPages)
        assertTrue(base.canGoNext)
        assertEquals("第 1 / 3 页 · 共 12 条", base.pageLabel)
        assertFalse(base.canGoPrevious)

        val loading = base.copy(isLoading = true)
        assertFalse(loading.canGoPrevious)
        assertFalse(loading.canGoNext)

        val middle = base.copy(page = 1)
        assertTrue(middle.canGoPrevious)
        assertTrue(middle.canGoNext)
        assertEquals("第 2 / 3 页 · 共 12 条", middle.pageLabel)

        val last = base.copy(page = 2)
        assertTrue(last.canGoPrevious)
        assertFalse(last.canGoNext)
        assertEquals("第 3 / 3 页 · 共 12 条", last.pageLabel)

        assertFalse(base.canClear)
        val editable = base.copy(query = "x")
        assertTrue(editable.canClear)

        val empty = base.copy(totalCount = 0)
        assertEquals(0, empty.totalPages)
        assertEquals("", empty.pageLabel)

        val single = base.copy(totalCount = 1)
        assertEquals(1, single.totalPages)
        assertFalse(single.canGoNext)
    }

    @Test
    fun immediateRepository_completesSynchronously_andAppliesResult() {
        val repository = FakeSearchRepository()
        repository.handler = { _, page, pageSize ->
            Result.success(
                SearchPage(
                    species = listOf(sampleSpecies()),
                    totalCount = pageSize * (page + 1) + 3,
                ),
            )
        }
        val viewModel = PokemonSearchViewModel(repository, FakeLaunchFlagStore(true))

        viewModel.onQueryChange("pika")
        viewModel.submitSearch()

        assertEquals(1, repository.calls.size)
        assertEquals(Triple("pika", 0, PokemonSearchViewModel.DEFAULT_PAGE_SIZE), repository.calls.single())
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("pikachu", state.species.single().name)
        assertEquals(8, state.totalCount)
        assertEquals(2, state.totalPages)
        assertTrue(state.canGoNext)
        assertNull(state.errorMessage)
    }
}
