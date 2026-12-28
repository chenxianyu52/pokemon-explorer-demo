package com.xianyu.pokemonexplorer.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PokemonSearchRepository {
    suspend fun searchSpecies(query: String, page: Int, pageSize: Int): Result<SearchPage>
}

class PokemonRepository(
    private val api: PokeApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PokemonSearchRepository {
    override suspend fun searchSpecies(query: String, page: Int, pageSize: Int): Result<SearchPage> =
        withContext(ioDispatcher) {
            try {
                Result.success(api.searchSpecies(query, limit = pageSize, offset = page * pageSize))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
