package com.hearth.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.feature.library.SearchResultState
import com.hearth.android.feature.library.SearchUiState
import com.hearth.android.feature.library.R as LibraryR

@Composable
fun TvSearchScreen(
    uiState: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onSearchSubmitted: () -> Unit,
    onItemClick: (MediaItemSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChanged,
                placeholder = { Text(stringResource(LibraryR.string.search_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmitted() }),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onSearchSubmitted) {
                Text(stringResource(LibraryR.string.search_button))
            }
        }

        when (val result = uiState.resultState) {
            SearchResultState.Idle -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = stringResource(LibraryR.string.search_idle), style = MaterialTheme.typography.bodyLarge)
                }
            }

            SearchResultState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = stringResource(LibraryR.string.search_title), style = MaterialTheme.typography.bodyLarge)
                }
            }

            is SearchResultState.Empty -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(LibraryR.string.search_empty_format, result.query),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            is SearchResultState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(LibraryR.string.search_error_format, result.message),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            is SearchResultState.Loaded -> {
                val results = result.results
                val sections =
                    listOf(
                        LibraryR.string.search_section_movies to results.movies,
                        LibraryR.string.search_section_series to results.series,
                        LibraryR.string.search_section_episodes to results.episodes,
                        LibraryR.string.search_section_albums to results.albums,
                        LibraryR.string.search_section_tracks to results.tracks,
                    ).filter { it.second.isNotEmpty() }

                LazyColumn(
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    sections.forEach { (titleRes, items) ->
                        item(key = titleRes) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(text = stringResource(titleRes), style = MaterialTheme.typography.titleLarge)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    items(items, key = { it.id }) { item ->
                                        Card(
                                            onClick = { onItemClick(item) },
                                            modifier = Modifier.width(150.dp),
                                        ) {
                                            Column {
                                                HearthArtworkImage(
                                                    imageUrl = item.imageUrl,
                                                    contentDescription = item.title,
                                                    itemType = item.type,
                                                    modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                                                )
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(10.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
