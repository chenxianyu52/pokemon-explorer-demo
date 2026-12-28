package com.xianyu.pokemonexplorer

import android.app.Application
import android.content.Context
import com.xianyu.pokemonexplorer.data.SharedPrefsLaunchFlagStore
import com.xianyu.pokemonexplorer.ui.PokemonSearchViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidPlatformTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences(SharedPrefsLaunchFlagStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun sharedPrefsLaunchFlagStore_defaultsToFalse_andPersistsSeenFlag() {
        val store = SharedPrefsLaunchFlagStore(app)

        assertFalse(store.isWelcomeSeen())

        store.markWelcomeSeen()

        assertTrue(store.isWelcomeSeen())
        assertTrue(SharedPrefsLaunchFlagStore(app).isWelcomeSeen())
        assertTrue(
            app.getSharedPreferences(SharedPrefsLaunchFlagStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(SharedPrefsLaunchFlagStore.KEY_WELCOME_SEEN, false),
        )
    }

    @Test
    fun viewModelFactory_createsViewModel_andRespectsStoredFlag() {
        val first = PokemonSearchViewModel.factory(app).create(PokemonSearchViewModel::class.java)
        assertTrue(first.uiState.value.showWelcome)

        SharedPrefsLaunchFlagStore(app).markWelcomeSeen()
        val second = PokemonSearchViewModel.factory(app).create(PokemonSearchViewModel::class.java)

        assertFalse(second.uiState.value.showWelcome)
    }
}
