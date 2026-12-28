package com.xianyu.pokemonexplorer.data

import com.xianyu.pokemonexplorer.FakePokeApi
import com.xianyu.pokemonexplorer.sampleSpecies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PokemonRepositoryTest {

    @Test
    fun searchSpecies_success_forwardsQueryAndPagingToApi() = runTest {
        val api = FakePokeApi()
        val expected = SearchPage(listOf(sampleSpecies()), 1)
        api.handler = { _, _, _ -> expected }
        val repository = PokemonRepository(api, UnconfinedTestDispatcher(testScheduler))

        val result = repository.searchSpecies("pika", 2, 5)

        assertTrue(result.isSuccess)
        assertEquals(expected, result.getOrThrow())
        assertEquals(Triple("pika", 5, 10), api.calls.single())
    }

    @Test
    fun searchSpecies_failure_isWrappedInResultFailure() = runTest {
        val api = FakePokeApi()
        val failure = IllegalStateException("boom")
        api.handler = { _, _, _ -> throw failure }
        val repository = PokemonRepository(api, UnconfinedTestDispatcher(testScheduler))

        val result = repository.searchSpecies("pika", 0, 5)

        assertTrue(result.isFailure)
        assertSame(failure, result.exceptionOrNull())
    }

    @Test
    fun searchSpecies_cancellation_isRethrown() = runTest {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> throw CancellationException("cancelled") }
        val repository = PokemonRepository(api, UnconfinedTestDispatcher(testScheduler))

        val thrown = runCatching { repository.searchSpecies("pika", 0, 5) }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
    }

    @Test
    fun searchSpecies_usesDefaultIoDispatcher() = runTest {
        val api = FakePokeApi()
        api.handler = { _, _, _ -> SearchPage(emptyList(), 0) }
        val repository = PokemonRepository(api)

        val result = repository.searchSpecies("pika", 0, 5)

        assertTrue(result.isSuccess)
    }
}
