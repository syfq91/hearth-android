package com.senjya.android.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.PersonResult
import com.senjya.android.core.model.SearchResults
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.components.SenjyaEmptyState
import com.senjya.android.core.ui.components.SenjyaErrorState
import com.senjya.android.core.ui.components.SenjyaLoadingState
import com.senjya.android.core.ui.components.SenjyaPageHeader
import com.senjya.android.core.ui.components.artworkAspectRatio
import com.senjya.android.core.ui.focus.ProvideCenterRowBringIntoView
import com.senjya.android.core.ui.focus.ProvidePaddedHorizontalBringIntoView
import com.senjya.android.core.ui.theme.SenjyaSpacing
import com.senjya.android.core.ui.theme.SenjyaTheme
import com.senjya.android.core.ui.R as CoreUiR

@Composable
fun SearchScreen(
    uiState: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onSearchSubmitted: () -> Unit,
    onItemClick: (MediaItemSummary) -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        SenjyaPageHeader(
            title = stringResource(R.string.search_title),
            onBackClick = onBackClick,
        )

        OutlinedTextField(
            value = uiState.query,
            onValueChange = onQueryChanged,
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (uiState.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChanged("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.search_clear))
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmitted() }),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 4.dp),
        )

        when (val result = uiState.resultState) {
            SearchResultState.Idle -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.search_idle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SearchResultState.Loading -> SenjyaLoadingState()

            is SearchResultState.Empty -> {
                SenjyaEmptyState(
                    message = stringResource(R.string.search_empty_format, result.query),
                    illustrationRes = CoreUiR.drawable.state_no_results,
                )
            }

            is SearchResultState.Error -> {
                SenjyaErrorState(
                    message = stringResource(R.string.search_error_format, result.message),
                    onRetryClick = onSearchSubmitted,
                )
            }

            is SearchResultState.Loaded -> {
                val results = result.results
                ProvideCenterRowBringIntoView {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val sections =
                            listOf(
                                R.string.search_section_movies to results.movies,
                                R.string.search_section_series to results.series,
                                R.string.search_section_episodes to results.episodes,
                                R.string.search_section_albums to results.albums,
                                R.string.search_section_tracks to results.tracks,
                                R.string.search_section_books to results.books,
                            ).filter { it.second.isNotEmpty() }

                        sections.forEach { (titleRes, items) ->
                            item(key = titleRes) {
                                SearchMediaSection(
                                    title = stringResource(titleRes),
                                    items = items,
                                    onItemClick = onItemClick,
                                )
                            }
                        }

                        if (results.people.isNotEmpty()) {
                            item(key = R.string.search_section_people) {
                                SearchPeopleSection(
                                    title = stringResource(R.string.search_section_people),
                                    people = results.people,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchMediaSection(
    title: String,
    items: List<MediaItemSummary>,
    onItemClick: (MediaItemSummary) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = SenjyaSpacing.ScreenHorizontal),
        )
        ProvidePaddedHorizontalBringIntoView {
            LazyRow(
                contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    ElevatedCard(
                        onClick = { onItemClick(item) },
                        modifier = Modifier.width(130.dp),
                    ) {
                        Column {
                            SenjyaArtworkImage(
                                imageUrl = item.imageUrl,
                                contentDescription = item.title,
                                itemType = item.type,
                                modifier = Modifier.fillMaxWidth().aspectRatio(artworkAspectRatio(item.type)),
                            )
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                item.subtitle?.let { sub ->
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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

@Composable
private fun SearchPeopleSection(
    title: String,
    people: List<PersonResult>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = SenjyaSpacing.ScreenHorizontal),
        )
        ProvidePaddedHorizontalBringIntoView {
            LazyRow(
                contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(people, key = { it.id }) { person ->
                    ElevatedCard(modifier = Modifier.width(120.dp)) {
                        Column {
                            SenjyaArtworkImage(
                                imageUrl = person.imageUrl,
                                contentDescription = person.name,
                                itemType = MediaItemType.PERSON,
                                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                            )
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = person.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                person.role?.let { role ->
                                    Text(
                                        text = role,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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

@Preview(showBackground = true)
@Composable
private fun SearchScreenPreview() {
    SenjyaTheme {
        Surface {
            SearchScreen(
                uiState =
                    SearchUiState(
                        query = "Frieren",
                        resultState =
                            SearchResultState.Loaded(
                                SearchResults(
                                    series = listOf(MediaItemSummary("1", "Frieren", "28 episodes", MediaItemType.SERIES)),
                                    people = listOf(PersonResult("p1", "Atsumi Tanezaki", "Actor")),
                                ),
                            ),
                    ),
                onQueryChanged = {},
                onSearchSubmitted = {},
                onItemClick = {},
            )
        }
    }
}
