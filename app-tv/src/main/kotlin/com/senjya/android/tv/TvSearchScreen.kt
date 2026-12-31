package com.senjya.android.tv

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.Text
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.components.artworkAspectRatio
import com.senjya.android.core.ui.focus.CenterRowBringIntoViewSpec
import com.senjya.android.core.ui.focus.paddedBringIntoViewSpec
import com.senjya.android.feature.library.SearchResultState
import com.senjya.android.feature.library.SearchUiState
import com.senjya.android.core.ui.R as CoreUiR
import com.senjya.android.feature.library.R as LibraryR

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun TvSearchScreen(
    uiState: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onSearchSubmitted: () -> Unit,
    onItemClick: (MediaItemSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val voiceIntent =
        remember {
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            }
        }
    val hasVoiceSearch =
        remember(context) {
            context.packageManager.queryIntentActivities(voiceIntent, 0).isNotEmpty()
        }
    val voiceLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val spoken =
                    result.data
                        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        ?.firstOrNull()
                        ?.trim()
                if (!spoken.isNullOrEmpty()) {
                    onQueryChanged(spoken)
                    onSearchSubmitted()
                }
            }
        }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasVoiceSearch) {
                IconButton(onClick = { voiceLauncher.launch(voiceIntent) }) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = stringResource(R.string.tv_search_voice),
                    )
                }
            }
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
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Image(
                            painter = painterResource(CoreUiR.drawable.state_no_results),
                            contentDescription = null,
                            modifier = Modifier.size(96.dp),
                        )
                        Text(
                            text = stringResource(LibraryR.string.search_empty_format, result.query),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }

            is SearchResultState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(LibraryR.string.search_error_format, result.message),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onSearchSubmitted) {
                            Text(stringResource(LibraryR.string.libraries_retry))
                        }
                    }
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

                val horizontalMarginPx = with(LocalDensity.current) { 16.dp.toPx() }
                val horizontalBringIntoViewSpec =
                    remember(horizontalMarginPx) { paddedBringIntoViewSpec(horizontalMarginPx) }
                CompositionLocalProvider(LocalBringIntoViewSpec provides CenterRowBringIntoViewSpec) {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        sections.forEach { (titleRes, items) ->
                            item(key = titleRes) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(text = stringResource(titleRes), style = MaterialTheme.typography.titleLarge)
                                    CompositionLocalProvider(LocalBringIntoViewSpec provides horizontalBringIntoViewSpec) {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            modifier = Modifier.focusRestorer(),
                                        ) {
                                            items(items, key = { it.id }) { item ->
                                                val cardDescription = tvCardContentDescription(item)
                                                StandardCardContainer(
                                                    modifier = Modifier.width(128.dp),
                                                    imageCard = { interactionSource ->
                                                        Card(
                                                            onClick = { onItemClick(item) },
                                                            interactionSource = interactionSource,
                                                            border = senjyaCardBorder(),
                                                            modifier = Modifier.semantics { contentDescription = cardDescription },
                                                        ) {
                                                            Box(
                                                                modifier =
                                                                    Modifier
                                                                        .fillMaxWidth()
                                                                        .aspectRatio(artworkAspectRatio(item.type)),
                                                            ) {
                                                                SenjyaArtworkImage(
                                                                    imageUrl = item.imageUrl,
                                                                    contentDescription = null,
                                                                    itemType = item.type,
                                                                    modifier = Modifier.fillMaxSize(),
                                                                )
                                                                if (item.watched &&
                                                                    item.type != MediaItemType.ALBUM &&
                                                                    item.type != MediaItemType.TRACK
                                                                ) {
                                                                    Box(
                                                                        modifier =
                                                                            Modifier
                                                                                .align(Alignment.TopEnd)
                                                                                .padding(6.dp)
                                                                                .size(18.dp),
                                                                        contentAlignment = Alignment.Center,
                                                                    ) {
                                                                        Box(
                                                                            modifier =
                                                                                Modifier
                                                                                    .size(13.dp)
                                                                                    .background(
                                                                                        MaterialTheme.colorScheme.onPrimary,
                                                                                        CircleShape,
                                                                                    ),
                                                                        )
                                                                        Icon(
                                                                            imageVector = Icons.Filled.CheckCircle,
                                                                            contentDescription =
                                                                                stringResource(
                                                                                    LibraryR.string.detail_mark_unplayed,
                                                                                ),
                                                                            tint = MaterialTheme.colorScheme.primary,
                                                                            modifier = Modifier.fillMaxSize(),
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                    title = {
                                                        Text(
                                                            text = item.title,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(top = 14.dp),
                                                        )
                                                    },
                                                    subtitle = {
                                                        TvCardSubtitle(item)
                                                    },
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
