package com.xianyu.pokemonexplorer

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun firstLaunch_showsSplash_thenWelcome_thenEntersSearchScreen() {
        composeRule.onNodeWithTag("splash_screen").assertExists()
        composeRule.mainClock.advanceTimeBy(com.xianyu.pokemonexplorer.ui.SPLASH_DURATION_MS + 100)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("welcome_screen").assertExists()
        composeRule.onNodeWithTag("search_input").assertDoesNotExist()

        composeRule.onNodeWithTag("welcome_continue").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("welcome_screen").assertDoesNotExist()
        composeRule.onNodeWithTag("search_input").assertExists()
        composeRule.onNodeWithTag("clear_button").assertIsNotEnabled()
    }
}
