package com.xianyu.pokemonexplorer.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xianyu.pokemonexplorer.data.GraphQlPokeApi
import com.xianyu.pokemonexplorer.data.LaunchFlagStore
import com.xianyu.pokemonexplorer.data.Pokemon
import com.xianyu.pokemonexplorer.data.PokemonSearchRepository
import com.xianyu.pokemonexplorer.data.PokemonRepository
import com.xianyu.pokemonexplorer.data.PokemonSpecies
import com.xianyu.pokemonexplorer.data.SharedPrefsLaunchFlagStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PokemonSelection(
    val speciesName: String,
    val pokemon: Pokemon,
)

data class PokemonSearchUiState(
    val showWelcome: Boolean,
    val pageSize: Int,
    val query: String = "",
    val activeQuery: String = "",
    val species: List<PokemonSpecies> = emptyList(),
    val totalCount: Int = 0,
    val page: Int = 0,
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null,
    val selection: PokemonSelection? = null,
) {
    val canClear: Boolean get() = query.isNotEmpty()

    val totalPages: Int get() = if (totalCount == 0) 0 else (totalCount - 1) / pageSize + 1

    val canGoPrevious: Boolean get() = !isLoading && page > 0

    val canGoNext: Boolean get() = !isLoading && page + 1 < totalPages

    val pageLabel: String
        get() = if (totalCount == 0) "" else "第 ${page + 1} / $totalPages 页 · 共 $totalCount 条"
}

class PokemonSearchViewModel(
    private val repository: PokemonSearchRepository,
    private val launchFlagStore: LaunchFlagStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PokemonSearchUiState(
            showWelcome = !launchFlagStore.isWelcomeSeen(),
            pageSize = DEFAULT_PAGE_SIZE,
        ),
    )
    val uiState: StateFlow<PokemonSearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var lastRequestQuery: String? = null
    private var lastRequestPage: Int = 0

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        val query = newQuery.trim()
        if (query.isEmpty()) {
            resetSearch()
            return
        }
        startSearch(query = query, page = 0, reset = true, debounce = true)
    }

    fun clearQuery() {
        onQueryChange("")
    }

    fun dismissWelcome() {
        launchFlagStore.markWelcomeSeen()
        _uiState.update { it.copy(showWelcome = false) }
    }

    /** Immediate search, used by the keyboard IME "search" action. */
    fun submitSearch() {
        val query = _uiState.value.query.trim()
        if (query.isEmpty()) return
        startSearch(query = query, page = 0, reset = true, debounce = false)
    }

    fun retry() {
        val query = lastRequestQuery ?: return
        startSearch(query = query, page = lastRequestPage, reset = false, debounce = false)
    }

    fun nextPage() {
        val state = _uiState.value
        if (!state.canGoNext) return
        startSearch(query = state.activeQuery, page = state.page + 1, reset = false, debounce = false)
    }

    fun previousPage() {
        val state = _uiState.value
        if (!state.canGoPrevious) return
        startSearch(query = state.activeQuery, page = state.page - 1, reset = false, debounce = false)
    }

    fun openDetail(speciesName: String, pokemon: Pokemon) {
        _uiState.update { it.copy(selection = PokemonSelection(speciesName, pokemon)) }
    }

    fun closeDetail() {
        _uiState.update { it.copy(selection = null) }
    }

    private fun resetSearch() {
        searchJob?.cancel()
        searchJob = null
        lastRequestQuery = null
        lastRequestPage = 0
        _uiState.update {
            it.copy(
                activeQuery = "",
                species = emptyList(),
                totalCount = 0,
                page = 0,
                isLoading = false,
                hasSearched = false,
                errorMessage = null,
            )
        }
    }

    private fun startSearch(query: String, page: Int, reset: Boolean, debounce: Boolean) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(SEARCH_DEBOUNCE_MS)
            lastRequestQuery = query
            lastRequestPage = page
            _uiState.update {
                if (reset) {
                    it.copy(
                        activeQuery = query,
                        species = emptyList(),
                        totalCount = 0,
                        page = 0,
                        isLoading = true,
                        hasSearched = true,
                        errorMessage = null,
                        selection = null,
                    )
                } else {
                    it.copy(
                        isLoading = true,
                        errorMessage = null,
                    )
                }
            }
            val result = repository.searchSpecies(query, page, _uiState.value.pageSize)
            result.fold(
                onSuccess = { pageData ->
                    _uiState.update {
                        it.copy(
                            species = pageData.species,
                            totalCount = pageData.totalCount,
                            page = page,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: DEFAULT_ERROR_MESSAGE,
                        )
                    }
                },
            )
        }
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 5
        const val SEARCH_DEBOUNCE_MS = 300L
        const val DEFAULT_ERROR_MESSAGE = "搜索失败，请重试"

        fun factory(context: Context): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = PokemonRepository(GraphQlPokeApi())
                return PokemonSearchViewModel(repository, SharedPrefsLaunchFlagStore(context)) as T
            }
        }
    }
}
