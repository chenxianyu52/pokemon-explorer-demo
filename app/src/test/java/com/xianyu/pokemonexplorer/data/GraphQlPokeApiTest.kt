package com.xianyu.pokemonexplorer.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.exception.ApolloException
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphQlPokeApiTest {

    private val servers = mutableListOf<MockWebServer>()

    @After
    fun tearDown() {
        servers.forEach { runCatching { it.shutdown() } }
    }

    private fun startServer(): MockWebServer {
        val server = MockWebServer()
        server.start()
        servers += server
        return server
    }

    private fun apiFor(server: MockWebServer): GraphQlPokeApi =
        GraphQlPokeApi(
            ApolloClient.Builder()
                .serverUrl(server.url("/graphql/v1beta2").toString())
                .build(),
        )

    private fun speciesJson(id: Int, name: String): String = """
        {
          "id": $id,
          "name": "$name",
          "capture_rate": 190,
          "pokemoncolor": { "id": 10, "name": "yellow" },
          "pokemons": [
            {
              "id": $id,
              "name": "$name",
              "pokemonabilities": [
                { "id": 54, "ability": { "name": "static" } }
              ]
            }
          ]
        }
    """.trimIndent()

    private fun responseBody(count: Int = 1): String =
        """{"data":{"pokemonspecies":[${speciesJson(25, "pikachu")}],"pokemonspecies_aggregate":{"aggregate":{"count":$count}}}}"""

    @Test
    fun defaultUrl_pointsToV1beta2AndBuildsDefaultClient() {
        assertEquals("https://graphql.pokeapi.co/v1beta2", GraphQlPokeApi.DEFAULT_URL)
        assertEquals("%pikachu%", GraphQlPokeApi.buildLikePattern("  pikachu "))
        assertNotNull(GraphQlPokeApi())
    }

    @Test
    fun searchSpecies_postsApolloGraphQlRequestAndMapsResponse() = runBlocking {
        val server = startServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(responseBody(count = 3)))
        val api = apiFor(server)

        val page = api.searchSpecies("  pikachu ", 5, 10)

        assertEquals(3, page.totalCount)
        val species = page.species.single()
        assertEquals(25, species.id)
        assertEquals("pikachu", species.name)
        assertEquals(190, species.captureRate)
        assertEquals("yellow", species.colorName)
        val pokemon = species.pokemons.single()
        assertEquals(25, pokemon.id)
        assertEquals("pikachu", pokemon.name)
        assertEquals(listOf("static"), pokemon.abilities)

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/graphql/v1beta2", recorded.path)
        assertTrue(recorded.getHeader("Content-Type")!!.startsWith("application/json"))
        val payload = JsonParser.parseString(recorded.body.readUtf8()).asJsonObject
        assertEquals("SearchSpecies", payload.get("operationName").asString)
        val variables = payload.getAsJsonObject("variables")
        assertEquals("%pikachu%", variables.get("name").asString)
        assertEquals(5, variables.get("limit").asInt)
        assertEquals(10, variables.get("offset").asInt)
        val query = payload.get("query").asString
        assertTrue(query.contains("query SearchSpecies"))
        assertTrue(query.contains("pokemonspecies("))
        assertTrue(query.contains("_ilike"))
        assertTrue(query.contains("capture_rate"))
        assertTrue(query.contains("pokemoncolor"))
        assertTrue(query.contains("pokemons"))
        assertTrue(query.contains("pokemonabilities"))
        assertTrue(query.contains("ability"))
        assertTrue(query.contains("pokemonspecies_aggregate"))
    }

    @Test
    fun searchSpecies_mapsNullableFieldsToDefaults() = runBlocking {
        val server = startServer()
        val body = """
            {
              "data": {
                "pokemonspecies": [
                  {
                    "id": 1,
                    "name": "minimal",
                    "capture_rate": null,
                    "pokemoncolor": null,
                    "pokemons": [
                      {
                        "id": 10,
                        "name": "p-min",
                        "pokemonabilities": [
                          { "id": 100, "ability": null },
                          { "id": 101, "ability": { "name": null } },
                          { "id": 102, "ability": { "name": "static" } }
                        ]
                      },
                      { "id": 11, "name": "p-empty", "pokemonabilities": [] }
                    ]
                  },
                  {
                    "id": 2,
                    "name": "raichu",
                    "capture_rate": 75,
                    "pokemoncolor": { "id": 10, "name": "yellow" },
                    "pokemons": []
                  }
                ],
                "pokemonspecies_aggregate": { "aggregate": null }
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))
        val api = apiFor(server)

        val page = api.searchSpecies("a", 5, 0)

        assertEquals(2, page.totalCount)
        assertEquals(2, page.species.size)
        val minimal = page.species[0]
        assertEquals(1, minimal.id)
        assertEquals("minimal", minimal.name)
        assertEquals(0, minimal.captureRate)
        assertEquals("unknown", minimal.colorName)
        assertEquals(2, minimal.pokemons.size)
        assertEquals(listOf("static"), minimal.pokemons[0].abilities)
        assertTrue(minimal.pokemons[1].abilities.isEmpty())
        val raichu = page.species[1]
        assertEquals(75, raichu.captureRate)
        assertEquals("yellow", raichu.colorName)
        assertTrue(raichu.pokemons.isEmpty())
    }

    @Test
    fun searchSpecies_graphQlErrors_throwPokeApiException() {
        val server = startServer()
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"errors":[{"message":"validation failed"}]}"""),
        )
        val api = apiFor(server)

        val error = assertThrows(PokeApiException::class.java) {
            runBlocking { api.searchSpecies("pika", 5, 0) }
        }

        assertTrue(error.message!!.startsWith("GraphQL 返回错误"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun searchSpecies_httpError_throwsPokeApiException() {
        val server = startServer()
        server.enqueue(MockResponse().setResponseCode(521).setBody("error code: 521"))
        val api = apiFor(server)

        val error = assertThrows(PokeApiException::class.java) {
            runBlocking { api.searchSpecies("pika", 5, 0) }
        }

        assertEquals("HTTP 521", error.message)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun searchSpecies_nullData_throwsPokeApiException() {
        val server = startServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":null}"""))
        val api = apiFor(server)

        val error = assertThrows(PokeApiException::class.java) {
            runBlocking { api.searchSpecies("pika", 5, 0) }
        }

        assertEquals("响应缺少 data", error.message)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun searchSpecies_malformedJson_throwsPokeApiException() {
        val server = startServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("{"))
        val api = apiFor(server)

        val error = assertThrows(PokeApiException::class.java) {
            runBlocking { api.searchSpecies("pika", 5, 0) }
        }

        assertTrue(error.message!!.isNotBlank())
        assertTrue(error.cause is ApolloException)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun searchSpecies_wrapsNetworkFailure() {
        val deadServer = startServer()
        val url = deadServer.url("/graphql/v1beta2").toString()
        deadServer.shutdown()
        val api = GraphQlPokeApi(
            ApolloClient.Builder()
                .serverUrl(url)
                .build(),
        )

        val error = assertThrows(PokeApiException::class.java) {
            runBlocking { api.searchSpecies("pika", 1, 0) }
        }

        assertTrue(error.message!!.startsWith("网络请求失败"))
        assertTrue(error.cause is ApolloException)
    }
}
