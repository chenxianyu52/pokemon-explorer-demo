package com.xianyu.pokemonexplorer.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.exception.ApolloException
import com.apollographql.apollo.exception.ApolloHttpException
import com.xianyu.pokemonexplorer.graphql.SearchSpeciesQuery

/**
 * GraphQL client for PokéAPI (v1beta2) backed by Apollo Kotlin.
 * The query, variables and response mapping are generated from
 * `app/src/main/graphql/SearchSpecies.graphql` and `schema.graphqls`.
 */
class GraphQlPokeApi(
    private val client: ApolloClient = defaultClient(),
) : PokeApi {

    override suspend fun searchSpecies(query: String, limit: Int, offset: Int): SearchPage {
        val response = client.query(
            SearchSpeciesQuery(
                name = buildLikePattern(query),
                limit = limit,
                offset = offset,
            ),
        ).execute()
        response.exception?.let { throw it.toPokeApiException() }
        if (response.hasErrors()) {
            throw PokeApiException("GraphQL 返回错误: ${response.errors}")
        }
        val data = response.data ?: throw PokeApiException("响应缺少 data")
        return data.toSearchPage()
    }

    private fun SearchSpeciesQuery.Data.toSearchPage(): SearchPage {
        val species = pokemonspecies.map { item ->
            val color = item.pokemoncolor
            PokemonSpecies(
                id = item.id,
                name = item.name,
                captureRate = item.capture_rate ?: 0,
                colorName = if (color != null) color.name else "unknown",
                pokemons = item.pokemons.map { pokemon ->
                    Pokemon(
                        id = pokemon.id,
                        name = pokemon.name,
                        abilities = pokemon.pokemonabilities.mapNotNull { it.ability?.name },
                    )
                },
            )
        }
        val totalCount = pokemonspecies_aggregate.aggregate?.count ?: species.size
        return SearchPage(species = species, totalCount = totalCount)
    }

    private fun ApolloException.toPokeApiException(): PokeApiException =
        if (this is ApolloHttpException) {
            PokeApiException("HTTP $statusCode", this)
        } else {
            PokeApiException("网络请求失败: $message", this)
        }

    companion object {
        const val DEFAULT_URL = "https://graphql.pokeapi.co/v1beta2"

        fun defaultClient(): ApolloClient = ApolloClient.Builder()
            .serverUrl(DEFAULT_URL)
            .build()

        fun buildLikePattern(query: String): String = "%${query.trim()}%"
    }
}
