package com.xianyu.pokemonexplorer

import com.xianyu.pokemonexplorer.data.LaunchFlagStore
import com.xianyu.pokemonexplorer.data.PokeApi
import com.xianyu.pokemonexplorer.data.Pokemon
import com.xianyu.pokemonexplorer.data.PokemonSpecies
import com.xianyu.pokemonexplorer.data.PokemonSearchRepository
import com.xianyu.pokemonexplorer.data.SearchPage

class FakeLaunchFlagStore(initialSeen: Boolean = false) : LaunchFlagStore {
    var seen: Boolean = initialSeen
    var markCalls: Int = 0

    override fun isWelcomeSeen(): Boolean = seen

    override fun markWelcomeSeen() {
        seen = true
        markCalls++
    }
}

class FakeSearchRepository : PokemonSearchRepository {
    val calls = mutableListOf<Triple<String, Int, Int>>()
    var handler: (String, Int, Int) -> Result<SearchPage> = { _, _, _ ->
        Result.success(SearchPage(emptyList(), 0))
    }

    override suspend fun searchSpecies(query: String, page: Int, pageSize: Int): Result<SearchPage> {
        calls += Triple(query, page, pageSize)
        return handler(query, page, pageSize)
    }
}

class FakePokeApi : PokeApi {
    val calls = mutableListOf<Triple<String, Int, Int>>()
    var handler: suspend (String, Int, Int) -> SearchPage = { _, _, _ -> SearchPage(emptyList(), 0) }

    override suspend fun searchSpecies(query: String, limit: Int, offset: Int): SearchPage {
        calls += Triple(query, limit, offset)
        return handler(query, limit, offset)
    }
}

fun sampleSpecies(
    id: Int = 25,
    name: String = "pikachu",
    captureRate: Int = 190,
    colorName: String = "yellow",
    pokemons: List<Pokemon> = listOf(
        Pokemon(id = 25, name = "pikachu", abilities = listOf("static", "lightning-rod")),
    ),
): PokemonSpecies = PokemonSpecies(
    id = id,
    name = name,
    captureRate = captureRate,
    colorName = colorName,
    pokemons = pokemons,
)
