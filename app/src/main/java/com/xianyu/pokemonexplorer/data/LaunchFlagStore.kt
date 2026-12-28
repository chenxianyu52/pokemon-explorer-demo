package com.xianyu.pokemonexplorer.data

import android.content.Context
import android.content.SharedPreferences

interface LaunchFlagStore {
    fun isWelcomeSeen(): Boolean
    fun markWelcomeSeen()
}

class SharedPrefsLaunchFlagStore(context: Context) : LaunchFlagStore {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun isWelcomeSeen(): Boolean = prefs.getBoolean(KEY_WELCOME_SEEN, false)

    override fun markWelcomeSeen() {
        prefs.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()
    }

    companion object {
        const val PREFS_NAME = "pokemon_explorer_prefs"
        const val KEY_WELCOME_SEEN = "welcome_seen"
    }
}
