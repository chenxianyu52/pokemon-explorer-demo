package com.xianyu.pokemonexplorer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xianyu.pokemonexplorer.R
import com.xianyu.pokemonexplorer.data.Pokemon
import com.xianyu.pokemonexplorer.data.PokemonSpecies

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: PokemonSearchUiState,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onPokemonClick: (String, Pokemon) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(title = { Text("Pokémon 搜索") })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .testTag("search_input"),
                singleLine = true,
                label = { Text("输入宝可梦名称") },
                trailingIcon = {
                    IconButton(
                        onClick = onClear,
                        enabled = state.canClear,
                        modifier = Modifier.testTag("clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = "清空",
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            )

            if (state.isLoading) {
                LoadingView()
            }
            if (state.errorMessage != null) {
                ErrorView(message = state.errorMessage, onRetry = onRetry)
            }
            if (state.hasSearched && !state.isLoading && state.errorMessage == null && state.species.isEmpty()) {
                EmptyView()
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("results_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 10.dp),
            ) {
                items(state.species, key = { it.id }) { species ->
                    SpeciesCard(species = species, onPokemonClick = onPokemonClick)
                }
            }

            if (state.hasSearched && state.totalCount > 0) {
                PaginationBar(
                    state = state,
                    onPreviousPage = onPreviousPage,
                    onNextPage = onNextPage,
                )
            }
        }
    }
}

@Composable
private fun LoadingView() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("loading_view"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_loading),
            contentDescription = "加载中",
            modifier = Modifier.size(56.dp).testTag("loading_image"),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "正在搜索…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ErrorView(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "加载失败：$message",
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("error_message"),
        )
        TextButton(onClick = onRetry, modifier = Modifier.testTag("retry_button")) {
            Text("重试")
        }
    }
}

@Composable
private fun EmptyView() {
    Text(
        text = "没有找到匹配的宝可梦",
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp).testTag("empty_state"),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SpeciesCard(species: PokemonSpecies, onPokemonClick: (String, Pokemon) -> Unit) {
    val background = PokemonColors.backgroundFor(species.colorName)
    val contentColor = PokemonColors.contentFor(species.colorName)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("species_card_${species.id}")
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(14.dp),
    ) {
        Text(
            text = species.name,
            color = contentColor,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("species_name_${species.id}"),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "捕获率: ${species.captureRate} · 颜色: ${species.colorName}",
            color = contentColor,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("species_capture_${species.id}"),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "包含的宝可梦（点击查看详情）:",
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
        )
        species.pokemons.forEach { pokemon ->
            Text(
                text = "• ${pokemon.name}",
                color = contentColor,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pokemon_${species.id}_${pokemon.id}")
                    .clickable { onPokemonClick(species.name, pokemon) }
                    .padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PaginationBar(
    state: PokemonSearchUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onPreviousPage,
            enabled = state.canGoPrevious,
            modifier = Modifier.testTag("prev_button"),
        ) {
            Text("上一页")
        }
        Text(
            text = state.pageLabel,
            modifier = Modifier.weight(1f).testTag("page_label"),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(
            onClick = onNextPage,
            enabled = state.canGoNext,
            modifier = Modifier.testTag("next_button"),
        ) {
            Text("下一页")
        }
    }
}
