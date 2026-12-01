package com.hearth.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.feature.library.HomeScreen
import com.hearth.android.feature.library.HomeUiState
import com.hearth.android.feature.library.ItemDetailScreen
import com.hearth.android.feature.library.ItemDetailUiState
import com.hearth.android.feature.library.LibraryItemsScreen
import com.hearth.android.feature.library.LibraryItemsUiState
import com.hearth.android.feature.library.LibraryListScreen
import com.hearth.android.feature.library.LibraryListUiState
import com.hearth.android.feature.settings.SettingsScreen
import com.hearth.android.feature.settings.SettingsUiState

enum class MobileDestination(
    val labelRes: Int,
    val icon: ImageVector,
) {
    HOME(R.string.nav_home, Icons.Filled.Home),
    LIBRARIES(R.string.nav_libraries, Icons.Filled.VideoLibrary),
    SEARCH(R.string.nav_search, Icons.Filled.Search),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings),
}

@Composable
fun HearthMobileShell(
    widthSizeClass: WindowWidthSizeClass,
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
    initialDestination: MobileDestination = MobileDestination.HOME,
) {
    var currentDestination by rememberSaveable { mutableStateOf(initialDestination) }
    val useNavigationRail = widthSizeClass != WindowWidthSizeClass.Compact

    if (useNavigationRail) {
        Row(modifier = modifier.fillMaxSize()) {
            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                MobileDestination.entries.forEach { destination ->
                    val label = stringResource(destination.labelRes)
                    NavigationRailItem(
                        selected = currentDestination == destination,
                        onClick = { currentDestination = destination },
                        icon = { Icon(destination.icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
            MobileDestinationContent(
                destination = currentDestination,
                homeUiState = homeUiState,
                libraryListUiState = libraryListUiState,
                libraryItemsUiState = libraryItemsUiState,
                itemDetailUiState = itemDetailUiState,
                selectedLibraryId = selectedLibraryId,
                selectedItemId = selectedItemId,
                onLibraryClick = onLibraryClick,
                onBackFromLibraryItems = onBackFromLibraryItems,
                onLoadMoreLibraryItems = onLoadMoreLibraryItems,
                onRetryLibraryItemsClick = onRetryLibraryItemsClick,
                onItemClick = onItemClick,
                onBackFromDetail = onBackFromDetail,
                onSeasonSelected = onSeasonSelected,
                onRetryDetailClick = onRetryDetailClick,
                onRetryLibrariesClick = onRetryLibrariesClick,
                onRetryHomeClick = onRetryHomeClick,
                settingsUiState = settingsUiState,
                onSignOutClicked = onSignOutClicked,
                onChangeServerClicked = onChangeServerClicked,
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
        }
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            bottomBar = {
                NavigationBar {
                    MobileDestination.entries.forEach { destination ->
                        val label = stringResource(destination.labelRes)
                        NavigationBarItem(
                            selected = currentDestination == destination,
                            onClick = { currentDestination = destination },
                            icon = { Icon(destination.icon, contentDescription = label) },
                            label = { Text(label) },
                        )
                    }
                }
            },
        ) { innerPadding ->
            MobileDestinationContent(
                destination = currentDestination,
                homeUiState = homeUiState,
                libraryListUiState = libraryListUiState,
                libraryItemsUiState = libraryItemsUiState,
                itemDetailUiState = itemDetailUiState,
                selectedLibraryId = selectedLibraryId,
                selectedItemId = selectedItemId,
                onLibraryClick = onLibraryClick,
                onBackFromLibraryItems = onBackFromLibraryItems,
                onLoadMoreLibraryItems = onLoadMoreLibraryItems,
                onRetryLibraryItemsClick = onRetryLibraryItemsClick,
                onItemClick = onItemClick,
                onBackFromDetail = onBackFromDetail,
                onSeasonSelected = onSeasonSelected,
                onRetryDetailClick = onRetryDetailClick,
                onRetryLibrariesClick = onRetryLibrariesClick,
                onRetryHomeClick = onRetryHomeClick,
                settingsUiState = settingsUiState,
                onSignOutClicked = onSignOutClicked,
                onChangeServerClicked = onChangeServerClicked,
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
            )
        }
    }
}

@Composable
private fun MobileDestinationContent(
    destination: MobileDestination,
    homeUiState: HomeUiState,
    libraryListUiState: LibraryListUiState,
    libraryItemsUiState: LibraryItemsUiState,
    itemDetailUiState: ItemDetailUiState,
    selectedLibraryId: String?,
    selectedItemId: String?,
    onLibraryClick: (Library) -> Unit,
    onBackFromLibraryItems: () -> Unit,
    onLoadMoreLibraryItems: () -> Unit,
    onRetryLibraryItemsClick: () -> Unit,
    onItemClick: (MediaItemSummary) -> Unit,
    onBackFromDetail: () -> Unit,
    onSeasonSelected: (String) -> Unit,
    onRetryDetailClick: () -> Unit,
    onRetryLibrariesClick: () -> Unit,
    onRetryHomeClick: () -> Unit,
    settingsUiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selectedItemId != null) {
        BackHandler(onBack = onBackFromDetail)
        ItemDetailScreen(
            uiState = itemDetailUiState,
            onBackClick = onBackFromDetail,
            onSeasonSelected = onSeasonSelected,
            onRetryClick = onRetryDetailClick,
            modifier = modifier,
        )
        return
    }
    when (destination) {
        MobileDestination.HOME -> {
            HomeScreen(
                uiState = homeUiState,
                onItemClick = onItemClick,
                onRetryClick = onRetryHomeClick,
                modifier = modifier,
            )
        }
        MobileDestination.LIBRARIES -> {
            if (selectedLibraryId != null) {
                BackHandler(onBack = onBackFromLibraryItems)
                LibraryItemsScreen(
                    uiState = libraryItemsUiState,
                    onBackClick = onBackFromLibraryItems,
                    onItemClick = onItemClick,
                    onLoadMore = onLoadMoreLibraryItems,
                    onRetryClick = onRetryLibraryItemsClick,
                    modifier = modifier,
                )
            } else {
                LibraryListScreen(
                    uiState = libraryListUiState,
                    onLibraryClick = onLibraryClick,
                    onRetryClick = onRetryLibrariesClick,
                    modifier = modifier,
                )
            }
        }

        MobileDestination.SETTINGS -> {
            SettingsScreen(
                uiState = settingsUiState,
                onSignOutClicked = onSignOutClicked,
                onChangeServerClicked = onChangeServerClicked,
                modifier = modifier,
            )
        }

        MobileDestination.SEARCH -> {
            Box(
                modifier = modifier.padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(destination.labelRes),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(R.string.placeholder_section_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
