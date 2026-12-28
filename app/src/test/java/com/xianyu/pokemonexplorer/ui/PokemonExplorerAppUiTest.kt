package com.xianyu.pokemonexplorer.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.xianyu.pokemonexplorer.FakeLaunchFlagStore
import com.xianyu.pokemonexplorer.FakePokeApi
import com.xianyu.pokemonexplorer.MainDispatcherRule
import com.xianyu.pokemonexplorer.data.PokeApiException
import com.xianyu.pokemonexplorer.data.Pokemon
import com.xianyu.pokemonexplorer.data.PokemonRepository
import com.xianyu.pokemonexplorer.data.PokemonSpecies
import com.xianyu.pokemonexplorer.data.SearchPage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PokemonExplorerAppUiTest {

    private val mainDispatcherRule = MainDispatcherRule()
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(mainDispatcherRule).around(composeRule)

    private fun pikaSpecies(): PokemonSpecies = PokemonSpecies(
        id = 25,
        name = "pikachu",
        captureRate = 190,
        colorName = "yellow",
        pokemons = listOf(
            Pokemon(id = 25, name = "pikachu", abilities = listOf("static", "lightning-rod")),
        ),
    )

    private fun startApp(
        api: FakePokeApi,
        store: FakeLaunchFlagStore = FakeLaunchFlagStore(true),
    ): PokemonSearchViewModel {
        val viewModel = PokemonSearchViewModel(PokemonRepository(api, Dispatchers.Unconfined), store)
        composeRule.setContent { PokemonExplorerApp(viewModel) }
        composeRule.mainClock.advanceTimeBy(SPLASH_DURATION_MS + 100)
        composeRule.waitForIdle()
        return viewModel
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun advanceDebounce() {
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(PokemonSearchViewModel.SEARCH_DEBOUNCE_MS + 1)
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
        composeRule.waitForIdle()
    }

    @Test
    fun splash_showsCenteredPokeball_thenOpensSearch_whenWelcomeAlreadySeen() {
        val viewModel = PokemonSearchViewModel(
            PokemonRepository(FakePokeApi(), Dispatchers.Unconfined),
            FakeLaunchFlagStore(true),
        )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { PokemonExplorerApp(viewModel) }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("splash_screen").assertExists()
        composeRule.onNodeWithTag("splash_pokeball").assertExists()
        composeRule.onNodeWithTag("search_input").assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(SPLASH_DURATION_MS + 100)
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("splash_screen").assertDoesNotExist()
        composeRule.onNodeWithTag("search_input").assertExists()
    }

    @Test
    fun firstLaunch_welcomeFlow_marksSeenAndShowsSearch() {
        val api = FakePokeApi()
        val store = FakeLaunchFlagStore(false)

        val viewModel = startApp(api, store)

        composeRule.onNodeWithTag("welcome_screen").assertExists()
        composeRule.onNodeWithTag("search_input").assertDoesNotExist()

        composeRule.onNodeWithTag("welcome_continue").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_input").assertExists()
        composeRule.onNodeWithTag("clear_button").assertIsNotEnabled()
        assertTrue(store.seen)
        assertEquals(1, store.markCalls)
        assertFalse(viewModel.uiState.value.showWelcome)
    }

    @Test
    fun search_thenOpenDetail_thenBack_retainsSearchResult() {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> SearchPage(listOf(pikaSpecies()), 1) }
        startApp(api)

        composeRule.onNodeWithTag("clear_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("search_input").performTextInput("pika")
        composeRule.onNodeWithTag("clear_button").assertIsEnabled()
        advanceDebounce()

        composeRule.onNodeWithTag("species_name_25").assertTextEquals("pikachu")
        composeRule.onNodeWithTag("species_capture_25").assertTextContains("190", substring = true)
        composeRule.onNodeWithTag("page_label").assertTextEquals("第 1 / 1 页 · 共 1 条")

        composeRule.onNodeWithTag("pokemon_25_25").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_screen").assertExists()
        composeRule.onNodeWithTag("detail_pokemon_name").assertTextEquals("pikachu")
        composeRule.onNodeWithTag("detail_ability_0").assertTextContains("static", substring = true)
        composeRule.onNodeWithTag("detail_ability_1").assertTextContains("lightning-rod", substring = true)
        composeRule.onNodeWithContentDescription("返回").assertExists()

        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_input").assertExists()
        composeRule.onNodeWithTag("species_name_25").assertTextEquals("pikachu")
        composeRule.onNodeWithTag("page_label").assertTextEquals("第 1 / 1 页 · 共 1 条")
        assertEquals(1, api.calls.size)
    }

    @Test
    fun detail_withoutAbilities_showsEmptyHint_andSystemBackReturnsToSearch() {
        val api = FakePokeApi()
        val ditto = PokemonSpecies(
            id = 1,
            name = "ditto",
            captureRate = 35,
            colorName = "purple",
            pokemons = listOf(Pokemon(id = 132, name = "ditto", abilities = emptyList())),
        )
        api.handler = { _, _, _ -> SearchPage(listOf(ditto), 1) }
        startApp(api)

        composeRule.onNodeWithTag("search_input").performTextInput("ditto")
        advanceDebounce()
        composeRule.onNodeWithTag("pokemon_1_132").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_pokemon_name").assertTextEquals("ditto")
        composeRule.onNodeWithTag("detail_no_abilities").assertExists()
        composeRule.onNodeWithTag("detail_ability_0").assertDoesNotExist()

        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_input").assertExists()
        composeRule.onNodeWithTag("detail_screen").assertDoesNotExist()
    }

    @Test
    fun loadingImage_isShownWhileWaiting_thenResultsRender() {
        val gate = CompletableDeferred<Unit>()
        val api = FakePokeApi()
        api.handler = { _, _, _ ->
            gate.await()
            SearchPage(listOf(pikaSpecies()), 1)
        }
        startApp(api)

        composeRule.onNodeWithTag("search_input").performTextInput("pika")
        advanceDebounce()

        composeRule.onNodeWithTag("loading_view").assertExists()
        composeRule.onNodeWithTag("loading_image").assertExists()
        composeRule.onNodeWithTag("species_name_25").assertDoesNotExist()

        gate.complete(Unit)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("loading_image").assertDoesNotExist()
        composeRule.onNodeWithTag("species_name_25").assertTextEquals("pikachu")
    }

    @Test
    fun failureShowsError_andRetryLoadsResults() {
        val api = FakePokeApi()
        var attempts = 0
        api.handler = { _, _, _ ->
            attempts++
            if (attempts == 1) throw PokeApiException("boom") else SearchPage(listOf(pikaSpecies()), 1)
        }
        startApp(api)

        composeRule.onNodeWithTag("search_input").performTextInput("pika")
        advanceDebounce()

        composeRule.onNodeWithTag("error_message").assertTextContains("boom", substring = true)
        composeRule.onNodeWithTag("retry_button").assertExists()

        composeRule.onNodeWithTag("retry_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("error_message").assertDoesNotExist()
        composeRule.onNodeWithTag("species_name_25").assertTextEquals("pikachu")
        assertEquals(2, api.calls.size)
    }

    @Test
    fun emptyResult_showsEmptyState_andHidesPagination() {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> SearchPage(emptyList(), 0) }
        startApp(api)

        composeRule.onNodeWithTag("search_input").performTextInput("zzzz")
        advanceDebounce()

        composeRule.onNodeWithTag("empty_state").assertExists()
        composeRule.onNodeWithTag("page_label").assertDoesNotExist()
        composeRule.onNodeWithTag("prev_button").assertDoesNotExist()
        composeRule.onNodeWithTag("next_button").assertDoesNotExist()
        composeRule.onNodeWithTag("species_name_25").assertDoesNotExist()
    }

    @Test
    fun paginationBar_navigatesPages_andUpdatesEnabledStates() {
        val api = FakePokeApi()
        api.handler = { _, _, offset ->
            val pika = PokemonSpecies(
                id = 100 + offset,
                name = "species-${offset / 5}",
                captureRate = 190,
                colorName = "yellow",
                pokemons = listOf(Pokemon(id = 200 + offset, name = "pokemon-${offset / 5}", abilities = listOf("static"))),
            )
            SearchPage(listOf(pika), 12)
        }
        startApp(api)

        composeRule.onNodeWithTag("search_input").performTextInput("pika")
        advanceDebounce()

        composeRule.onNodeWithTag("page_label").assertTextEquals("第 1 / 3 页 · 共 12 条")
        composeRule.onNodeWithTag("prev_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("next_button").assertIsEnabled()

        composeRule.onNodeWithTag("next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page_label").assertTextEquals("第 2 / 3 页 · 共 12 条")
        composeRule.onNodeWithTag("prev_button").assertIsEnabled()
        composeRule.onNodeWithTag("next_button").assertIsEnabled()

        composeRule.onNodeWithTag("next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page_label").assertTextEquals("第 3 / 3 页 · 共 12 条")
        composeRule.onNodeWithTag("next_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("prev_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page_label").assertTextEquals("第 2 / 3 页 · 共 12 条")

        assertEquals(listOf(0, 5, 10, 5), api.calls.map { it.third })
    }

    @Test
    fun keyboardSearchAction_triggersSearch() {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> SearchPage(listOf(pikaSpecies()), 1) }
        startApp(api)

        composeRule.onNodeWithTag("search_input").performTextInput("pika")
        composeRule.onNodeWithTag("search_input").performImeAction()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("species_name_25").assertTextEquals("pikachu")
        assertEquals(1, api.calls.size)
    }

    @Test
    fun typing_searchesAutomatically_andClearButtonResetsResults() {
        val api = FakePokeApi()
        api.handler = { query, _, _ ->
            SearchPage(listOf(pikaSpecies().copy(name = if (query == "pika") "pikachu" else query)), 1)
        }
        val viewModel = startApp(api)

        composeRule.onNodeWithTag("clear_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("search_input").performTextInput("pika")

        assertTrue(viewModel.uiState.value.canClear)
        composeRule.onNodeWithTag("clear_button").assertIsEnabled()
        assertTrue(api.calls.isEmpty())
        composeRule.onNodeWithTag("species_name_25").assertDoesNotExist()

        advanceDebounce()

        assertEquals(listOf(Triple("pika", 5, 0)), api.calls)
        composeRule.onNodeWithTag("species_name_25").assertTextEquals("pikachu")
        composeRule.onNodeWithTag("page_label").assertTextEquals("第 1 / 1 页 · 共 1 条")

        composeRule.onNodeWithTag("clear_button").performClick()
        composeRule.waitForIdle()

        assertEquals("", viewModel.uiState.value.query)
        assertFalse(viewModel.uiState.value.hasSearched)
        composeRule.onNodeWithTag("clear_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("species_name_25").assertDoesNotExist()
        composeRule.onNodeWithTag("page_label").assertDoesNotExist()
        composeRule.onNodeWithTag("empty_state").assertDoesNotExist()

        advanceDebounce()
        assertEquals(1, api.calls.size)

        composeRule.onNodeWithTag("search_input").performTextInput("ditto")
        composeRule.onNodeWithTag("clear_button").assertIsEnabled()
        advanceDebounce()

        assertEquals(listOf(Triple("pika", 5, 0), Triple("ditto", 5, 0)), api.calls)
        composeRule.onNodeWithTag("species_name_25").assertTextEquals("ditto")
    }

    @Test
    fun clearButton_duringPendingDebounce_preventsRequest() {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> SearchPage(listOf(pikaSpecies()), 1) }
        val viewModel = startApp(api)

        composeRule.onNodeWithTag("search_input").performTextInput("pika")
        composeRule.onNodeWithTag("clear_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        advanceDebounce()

        assertTrue(api.calls.isEmpty())
        assertEquals("", viewModel.uiState.value.query)
        composeRule.onNodeWithTag("clear_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("loading_view").assertDoesNotExist()
        composeRule.onNodeWithTag("species_name_25").assertDoesNotExist()
    }
}
