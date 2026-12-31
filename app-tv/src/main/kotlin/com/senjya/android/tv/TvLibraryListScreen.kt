package com.senjya.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryType
import com.senjya.android.feature.library.LibraryListUiState
import com.senjya.android.feature.library.icon
import com.senjya.android.feature.library.labelRes
import com.senjya.android.feature.library.R as LibraryR

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvLibraryListScreen(
    uiState: LibraryListUiState,
    onLibraryClick: (Library) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    lastFocusedLibraryId: String? = null,
    restoreFocus: Boolean = true,
    onLibraryFocused: (String) -> Unit = {},
) {
    val shouldRestoreFocus = remember { restoreFocus }
    when (uiState) {
        LibraryListUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }

        LibraryListUiState.Empty -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(LibraryR.string.libraries_empty),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }

        is LibraryListUiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(LibraryR.string.libraries_error_format, uiState.message),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onRetryClick) {
                        Text(stringResource(LibraryR.string.libraries_retry))
                    }
                }
            }
        }

        is LibraryListUiState.Loaded -> {
            val tvLibraries = uiState.libraries.filter { it.type != LibraryType.BOOK }
            if (tvLibraries.isEmpty()) {
                Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(LibraryR.string.libraries_empty),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                return
            }
            val gridState = rememberLazyGridState()
            val restoreRequester = remember { FocusRequester() }
            var restored by remember(lastFocusedLibraryId) { mutableStateOf(false) }
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 220.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = modifier.fillMaxSize().focusRestorer(),
            ) {
                items(tvLibraries, key = { it.id }) { library ->
                    val cardModifier =
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (shouldRestoreFocus && library.id == lastFocusedLibraryId) {
                                    Modifier
                                        .focusRequester(restoreRequester)
                                        .onGloballyPositioned {
                                            if (!restored) {
                                                restored = true
                                                runCatching { restoreRequester.requestFocus() }
                                            }
                                        }
                                } else {
                                    Modifier
                                },
                            ).onFocusChanged { state ->
                                if (state.isFocused) onLibraryFocused(library.id)
                            }
                    Card(
                        onClick = { onLibraryClick(library) },
                        border = senjyaCardBorder(),
                        modifier = cardModifier,
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = library.type.icon(),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = library.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(library.type.labelRes()),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
