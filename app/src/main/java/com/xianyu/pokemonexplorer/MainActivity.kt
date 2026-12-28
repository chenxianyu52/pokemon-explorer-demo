package com.xianyu.pokemonexplorer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.xianyu.pokemonexplorer.ui.PokemonExplorerApp
import com.xianyu.pokemonexplorer.ui.PokemonSearchViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: PokemonSearchViewModel by viewModels { PokemonSearchViewModel.factory(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PokemonExplorerApp(viewModel)
        }
    }
}
