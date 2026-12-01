package com.hearth.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.feature.library.HomeUiState
import com.hearth.android.feature.library.ItemDetailUiState
import com.hearth.android.feature.library.LibraryItemsUiState
import com.hearth.android.feature.library.LibraryListUiState
import com.hearth.android.feature.settings.SettingsUiState

enum class TvDestination(val labelRes: Int) {
    HOME(R.string.nav_home),
    LIBRARIES(R.string.nav_libraries),
    SEARCH(R.string.nav_search),
    SETTINGS(R.string.nav_settings),
}

@Composable
fun TvAppShell(
    settingsUiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    modifier: Modifier = Modifier,
    homeUiState: HomeUiState = HomeUiState.Loading,
    libraryListUiState: LibraryListUiState = LibraryListUiState.Loading,
    libraryItemsUiState: LibraryItemsUiState = LibraryItemsUiState(),
    itemDetailUiState: ItemDetailUiState = ItemDetailUiState(),
    selectedLibraryId: String? = null,
    selectedItemId: String? = null,
    onLibraryClick: (Library) -> Unit = {},
    onBackFromLibraryItems: () -> Unit = {},
    onLoadMoreLibraryItems: () -> Unit = {},
    onRetryLibraryItemsClick: () -> Unit = {},
    onItemClick: (MediaItemSummary) -> Unit = {},
    onBackFromDetail: () -> Unit = {},
    onSeasonSelected: (String) -> Unit = {},
    onRetryDetailClick: () -> Unit = {},
    onRetryLibrariesClick: () -> Unit = {},
    onRetryHomeClick: () -> Unit = {},
    initialDestination: TvDestination = TvDestination.HOME,
) {
    var selectedDestination by rememberSaveable { mutableStateOf(initialDestination) }
    val selectedIndex = TvDestination.entries.indexOf(selectedDestination)

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 27.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        TabRow(selectedTabIndex = selectedIndex) {
            TvDestination.entries.forEachIndexed { index, destination ->
                Tab(
                    selected = index == selectedIndex,
                    onFocus = { selectedDestination = destination },
                    onClick = { selectedDestination = destination },
                ) {
                    Text(
                        text = stringResource(destination.labelRes),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }

        if (selectedItemId != null) {
            TvItemDetailScreen(
                uiState = itemDetailUiState,
                onBackClick = onBackFromDetail,
                onSeasonSelected = onSeasonSelected,
                onRetryClick = onRetryDetailClick,
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
            return
        }

        when (selectedDestination) {
            TvDestination.HOME -> {
                TvHomeScreen(
                    uiState = homeUiState,
                    onItemClick = onItemClick,
                    onRetryClick = onRetryHomeClick,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                )
            }

            TvDestination.LIBRARIES -> {
                if (selectedLibraryId != null) {
                    TvLibraryItemsScreen(
                        uiState = libraryItemsUiState,
                        onBackClick = onBackFromLibraryItems,
                        onItemClick = onItemClick,
                        onLoadMore = onLoadMoreLibraryItems,
                        onRetryClick = onRetryLibraryItemsClick,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                } else {
                    TvLibraryListScreen(
                        uiState = libraryListUiState,
                        onLibraryClick = onLibraryClick,
                        onRetryClick = onRetryLibrariesClick,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }
            }

            TvDestination.SETTINGS -> {
                TvSettingsScreen(
                    uiState = settingsUiState,
                    onSignOutClicked = onSignOutClicked,
                    onChangeServerClicked = onChangeServerClicked,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                )
            }

            TvDestination.SEARCH -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(selectedDestination.labelRes),
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Text(
                            text = stringResource(R.string.placeholder_section_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
    }
}
