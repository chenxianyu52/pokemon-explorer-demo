package com.xianyu.pokemonexplorer.data

interface PokeApi {
    suspend fun searchSpecies(query: String, limit: Int, offset: Int): SearchPage
}

class PokeApiException(message: String, cause: Throwable? = null) : Exception(message, cause)
