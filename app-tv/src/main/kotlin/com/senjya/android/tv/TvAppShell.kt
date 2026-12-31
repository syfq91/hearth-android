package com.senjya.android.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.TabRowDefaults
import androidx.tv.material3.Text
import com.senjya.android.core.api.SubtitleMode
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.components.SenjyaLogo
import com.senjya.android.core.ui.components.SenjyaLogoLayout
import com.senjya.android.feature.library.HomeUiState
import com.senjya.android.feature.library.ItemDetailUiState
import com.senjya.android.feature.library.LibraryItemsUiState
import com.senjya.android.feature.library.LibraryListUiState
import com.senjya.android.feature.library.SearchUiState
import com.senjya.android.feature.music.MusicBrowseViewModel
import com.senjya.android.feature.settings.SettingsUiState

enum class TvDestination(
    val labelRes: Int,
) {
    HOME(R.string.nav_home),
    LIBRARIES(R.string.nav_libraries),
    FAVORITES(R.string.nav_favorites),
    SEARCH(R.string.nav_search),
    SETTINGS(R.string.nav_settings),
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvAppShell(
    settingsUiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onEditServerClicked: (() -> Unit)? = null,
    onEditServerUrlChanged: ((String) -> Unit)? = null,
    onEditLocalUrlChanged: ((String) -> Unit)? = null,
    onEditAllowCleartextChanged: ((Boolean) -> Unit)? = null,
    onSaveServerClicked: (() -> Unit)? = null,
    onCancelEditServerClicked: (() -> Unit)? = null,
    onPreferredAudioLanguageChanged: ((String?) -> Unit)? = null,
    onPreferredSubtitleLanguageChanged: ((String?) -> Unit)? = null,
    onSubtitleModeChanged: ((SubtitleMode) -> Unit)? = null,
    onResetPlaybackLanguageOverridesClicked: (() -> Unit)? = null,
    homeUiState: HomeUiState = HomeUiState.Loading,
    libraryListUiState: LibraryListUiState = LibraryListUiState.Loading,
    libraryItemsUiState: LibraryItemsUiState = LibraryItemsUiState(),
    itemDetailUiState: ItemDetailUiState = ItemDetailUiState(),
    searchUiState: SearchUiState = SearchUiState(),
    selectedLibraryId: String? = null,
    selectedItemId: String? = null,
    onLibraryClick: (Library) -> Unit = {},
    onBackFromLibraryItems: () -> Unit = {},
    onLoadMoreLibraryItems: () -> Unit = {},
    onRetryLibraryItemsClick: () -> Unit = {},
    onItemClick: (MediaItemSummary) -> Unit = {},
    onBackFromDetail: () -> Unit = {},
    onSeasonSelected: (String) -> Unit = {},
    onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
    onToggleFavorite: () -> Unit = {},
    onToggleWatched: () -> Unit = {},
    onPlayClick: (itemId: String, title: String) -> Unit = { _, _ -> },
    onPlayFromStartClick: (itemId: String, title: String) -> Unit = { _, _ -> },
    onPlayAlbum: (albumId: String, startTrackId: String?) -> Unit = { _, _ -> },
    onRetryDetailClick: () -> Unit = {},
    onRetryEpisodesClick: () -> Unit = {},
    onRetryLibrariesClick: () -> Unit = {},
    onRetryHomeClick: () -> Unit = {},
    onSearchQueryChanged: (String) -> Unit = {},
    onSearchSubmitted: () -> Unit = {},
    nowPlaying: MusicPlaybackState? = null,
    onOpenNowPlaying: () -> Unit = {},
    initialDestination: TvDestination = TvDestination.HOME,
    appVersionName: String? = null,
    onAutoCheckUpdatesDailyChanged: ((Boolean) -> Unit)? = null,
    onCheckForUpdateClicked: (() -> Unit)? = null,
    onDownloadUpdateClicked: (() -> Unit)? = null,
    onInstallUpdateClicked: ((String) -> Unit)? = null,
) {
    var selectedDestination by rememberSaveable { mutableStateOf(initialDestination) }
    var lastFocusedHomeItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastFocusedFavoriteItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastFocusedLibraryId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastFocusedLibraryItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var isHeaderFocused by remember { mutableStateOf(false) }
    val selectedIndex = TvDestination.entries.indexOf(selectedDestination)
    val mainDestinations =
        remember {
            listOf(TvDestination.HOME, TvDestination.LIBRARIES, TvDestination.FAVORITES)
        }
    val actionDestinations =
        remember {
            listOf(
                TvDestination.SEARCH to Icons.Filled.Search,
                TvDestination.SETTINGS to Icons.Filled.Settings,
            )
        }
    val homeIndex = TvDestination.entries.indexOf(TvDestination.HOME)
    val tabRowFocusRequester = remember { FocusRequester() }
    val tabFocusRequesters = remember { List(TvDestination.entries.size) { FocusRequester() } }
    val focusManager = LocalFocusManager.current
    val requestDestinationFocus: (TvDestination) -> Unit = { destination ->
        val idx = TvDestination.entries.indexOf(destination)
        if (idx in tabFocusRequesters.indices) {
            runCatching { tabFocusRequesters[idx].requestFocus() }
        }
    }

    val handleTopLevelBack: () -> Boolean = {
        when {
            selectedItemId != null -> false
            selectedLibraryId != null -> {
                onBackFromLibraryItems()
                true
            }
            !isHeaderFocused -> {
                runCatching { tabFocusRequesters[selectedIndex].requestFocus() }
                true
            }
            selectedDestination != TvDestination.HOME -> {
                selectedDestination = TvDestination.HOME
                runCatching { tabFocusRequesters[homeIndex].requestFocus() }
                true
            }
            else -> false
        }
    }

    BackHandler(
        enabled =
            selectedItemId == null &&
                selectedLibraryId == null &&
                (!isHeaderFocused || selectedDestination != TvDestination.HOME),
    ) {
        handleTopLevelBack()
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(start = 48.dp, top = 16.dp, end = 48.dp, bottom = 27.dp)
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.ButtonL1 -> {
                            if (selectedItemId == null && selectedLibraryId == null) {
                                val entries = TvDestination.entries
                                val next = entries[(selectedIndex - 1 + entries.size) % entries.size]
                                selectedDestination = next
                                requestDestinationFocus(next)
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonR1 -> {
                            if (selectedItemId == null && selectedLibraryId == null) {
                                val entries = TvDestination.entries
                                val next = entries[(selectedIndex + 1) % entries.size]
                                selectedDestination = next
                                requestDestinationFocus(next)
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonX -> {
                            if (selectedItemId == null) {
                                if (selectedLibraryId != null) onBackFromLibraryItems()
                                selectedDestination = TvDestination.SEARCH
                                requestDestinationFocus(TvDestination.SEARCH)
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonY -> {
                            if (nowPlaying?.currentTrack != null) {
                                onOpenNowPlaying()
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonSelect -> {
                            if (selectedItemId == null) {
                                if (selectedLibraryId != null) onBackFromLibraryItems()
                                selectedDestination = TvDestination.HOME
                                runCatching { tabRowFocusRequester.requestFocus() }
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonL2 -> {
                            if (selectedItemId == null) {
                                repeat(2) { focusManager.moveFocus(FocusDirection.Up) }
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonR2 -> {
                            if (selectedItemId == null) {
                                repeat(2) { focusManager.moveFocus(FocusDirection.Down) }
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonB -> handleTopLevelBack()
                        else -> false
                    }
                },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isHeaderFocused = it.hasFocus },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isMainDestinationSelected = selectedDestination in mainDestinations
            val mainTabIndex =
                if (isMainDestinationSelected) mainDestinations.indexOf(selectedDestination) else 0
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                SenjyaLogo(layout = SenjyaLogoLayout.HORIZONTAL, markSize = 28.dp)
                TabRow(
                    selectedTabIndex = mainTabIndex,
                    indicator = { tabPositions, doesTabRowHaveFocus ->
                        if (isMainDestinationSelected) {
                            tabPositions.getOrNull(mainTabIndex)?.let { position ->
                                TabRowDefaults.PillIndicator(
                                    currentTabPosition = position,
                                    doesTabRowHaveFocus = doesTabRowHaveFocus,
                                    activeColor = MaterialTheme.colorScheme.primary,
                                    inactiveColor = MaterialTheme.colorScheme.primaryContainer,
                                )
                            }
                        }
                    },
                    modifier =
                        Modifier
                            .focusRequester(tabRowFocusRequester)
                            .focusProperties {
                                onEnter = {
                                    tabFocusRequesters[mainTabIndex].requestFocus()
                                }
                            },
                ) {
                    mainDestinations.forEachIndexed { index, destination ->
                        Tab(
                            selected = destination == selectedDestination,
                            // Only switch on tab focus when already browsing a main tab; on Settings/Search,
                            // focus fallback (e.g. swapping Edit addresses for text fields) must not kick the
                            // user back to Home.
                            onFocus = {
                                if (isMainDestinationSelected) {
                                    selectedDestination = destination
                                }
                            },
                            onClick = { selectedDestination = destination },
                            colors = senjyaTabColors(),
                            modifier = Modifier.focusRequester(tabFocusRequesters[index]),
                        ) {
                            Text(
                                text = stringResource(destination.labelRes),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val activeTrack = nowPlaying?.currentTrack
                if (activeTrack != null) {
                    OutlinedButton(
                        onClick = onOpenNowPlaying,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SenjyaArtworkImage(
                                imageUrl = activeTrack.artworkUrl,
                                contentDescription = stringResource(R.string.tv_music_now_playing),
                                itemType = MediaItemType.ALBUM,
                                modifier =
                                    Modifier
                                        .size(28.dp)
                                        .clip(MaterialTheme.shapes.small),
                            )
                            Text(
                                text = activeTrack.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                actionDestinations.forEach { (destination, icon) ->
                    val destIndex = TvDestination.entries.indexOf(destination)
                    val isSelected = selectedDestination == destination
                    IconButton(
                        onClick = { selectedDestination = destination },
                        colors =
                            IconButtonDefaults.colors(
                                containerColor =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                    },
                                contentColor =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                focusedContainerColor = MaterialTheme.colorScheme.primary,
                                focusedContentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        modifier =
                            Modifier
                                .focusRequester(tabFocusRequesters[destIndex])
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        selectedDestination = destination
                                    }
                                },
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = stringResource(destination.labelRes),
                        )
                    }
                }
            }
        }

        if (selectedItemId != null) {
            TvItemDetailScreen(
                uiState = itemDetailUiState,
                onBackClick = onBackFromDetail,
                onSeasonSelected = onSeasonSelected,
                onRetryClick = onRetryDetailClick,
                onRetryEpisodesClick = onRetryEpisodesClick,
                onToggleFavorite = onToggleFavorite,
                onToggleWatched = onToggleWatched,
                onPlayClick = onPlayClick,
                onPlayFromStartClick = onPlayFromStartClick,
                onPlayAlbum = onPlayAlbum,
                onSelectAudioTrack = onSelectAudioTrack,
                onSelectSubtitleTrack = onSelectSubtitleTrack,
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
            return
        }

        when (selectedDestination) {
            TvDestination.HOME -> {
                TvHomeScreen(
                    uiState = homeUiState,
                    onItemClick = { item ->
                        lastFocusedHomeItemId = item.id
                        onItemClick(item)
                    },
                    onRetryClick = onRetryHomeClick,
                    lastFocusedItemId = lastFocusedHomeItemId,
                    restoreFocus = !isHeaderFocused,
                    onItemFocused = { lastFocusedHomeItemId = it },
                    modifier = Modifier.weight(1f).fillMaxSize(),
                )
            }

            TvDestination.FAVORITES -> {
                TvFavoritesScreen(
                    uiState = homeUiState,
                    onItemClick = { item ->
                        lastFocusedFavoriteItemId = item.id
                        onItemClick(item)
                    },
                    onRetryClick = onRetryHomeClick,
                    lastFocusedItemId = lastFocusedFavoriteItemId,
                    restoreFocus = !isHeaderFocused,
                    onItemFocused = { lastFocusedFavoriteItemId = it },
                    modifier = Modifier.weight(1f).fillMaxSize(),
                )
            }

            TvDestination.LIBRARIES -> {
                if (selectedLibraryId != null) {
                    val library = libraryItemsUiState.library
                    if (library?.type == LibraryType.MUSIC) {
                        val musicVm: MusicBrowseViewModel = hiltViewModel()
                        val musicState by musicVm.uiState.collectAsStateWithLifecycle()
                        val handleMusicBack = {
                            if (musicState.isShowingArtistDetail || musicState.isShowingGenreDetail) {
                                musicVm.clearAlbumFilter()
                            } else {
                                onBackFromLibraryItems()
                            }
                        }
                        LaunchedEffect(library.id) { musicVm.openLibrary(library) }
                        TvMusicLibraryScreen(
                            uiState = musicState,
                            title = library.name,
                            onBackClick = handleMusicBack,
                            onTabSelected = musicVm::selectTab,
                            onAlbumClick = { album ->
                                onItemClick(
                                    MediaItemSummary(
                                        id = album.id,
                                        title = album.title,
                                        subtitle = album.artistName,
                                        type = MediaItemType.ALBUM,
                                        imageUrl = album.artworkUrl,
                                    ),
                                )
                            },
                            onArtistClick = musicVm::selectArtist,
                            onTrackClick = { track ->
                                onItemClick(
                                    MediaItemSummary(
                                        id = track.id,
                                        title = track.title,
                                        subtitle = track.artistName,
                                        type = MediaItemType.TRACK,
                                        imageUrl = track.artworkUrl,
                                        albumId = track.albumId,
                                    ),
                                )
                            },
                            onGenreClick = musicVm::selectGenre,
                            onClearFilterClick = musicVm::clearAlbumFilter,
                            onLoadMore = musicVm::loadNextPage,
                            onRetryClick = musicVm::retry,
                            onPlayAllClick = { musicVm.playAll(shuffle = false, onPlaybackStarted = onOpenNowPlaying) },
                            onShuffleAllClick = { musicVm.playAll(shuffle = true, onPlaybackStarted = onOpenNowPlaying) },
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    } else {
                        TvLibraryItemsScreen(
                            uiState = libraryItemsUiState,
                            onBackClick = onBackFromLibraryItems,
                            onItemClick = { item ->
                                lastFocusedLibraryItemId = item.id
                                onItemClick(item)
                            },
                            onLoadMore = onLoadMoreLibraryItems,
                            onRetryClick = onRetryLibraryItemsClick,
                            lastFocusedItemId = lastFocusedLibraryItemId,
                            restoreFocus = !isHeaderFocused,
                            onItemFocused = { lastFocusedLibraryItemId = it },
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                } else {
                    TvLibraryListScreen(
                        uiState = libraryListUiState,
                        onLibraryClick = { library ->
                            lastFocusedLibraryId = library.id
                            lastFocusedLibraryItemId = null
                            onLibraryClick(library)
                        },
                        onRetryClick = onRetryLibrariesClick,
                        lastFocusedLibraryId = lastFocusedLibraryId,
                        restoreFocus = !isHeaderFocused,
                        onLibraryFocused = { lastFocusedLibraryId = it },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }
            }

            TvDestination.SETTINGS -> {
                TvSettingsScreen(
                    uiState = settingsUiState,
                    onSignOutClicked = onSignOutClicked,
                    onChangeServerClicked = onChangeServerClicked,
                    onEditServerClicked = onEditServerClicked,
                    onEditServerUrlChanged = onEditServerUrlChanged,
                    onEditLocalUrlChanged = onEditLocalUrlChanged,
                    onEditAllowCleartextChanged = onEditAllowCleartextChanged,
                    onSaveServerClicked = onSaveServerClicked,
                    onCancelEditServerClicked = onCancelEditServerClicked,
                    onPreferredAudioLanguageChanged = onPreferredAudioLanguageChanged,
                    onPreferredSubtitleLanguageChanged = onPreferredSubtitleLanguageChanged,
                    onSubtitleModeChanged = onSubtitleModeChanged,
                    onResetPlaybackLanguageOverridesClicked = onResetPlaybackLanguageOverridesClicked,
                    appVersionName = appVersionName,
                    onAutoCheckUpdatesDailyChanged = onAutoCheckUpdatesDailyChanged,
                    onCheckForUpdateClicked = onCheckForUpdateClicked,
                    onDownloadUpdateClicked = onDownloadUpdateClicked,
                    onInstallUpdateClicked = onInstallUpdateClicked,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                )
            }

            TvDestination.SEARCH -> {
                TvSearchScreen(
                    uiState = searchUiState,
                    onQueryChanged = onSearchQueryChanged,
                    onSearchSubmitted = onSearchSubmitted,
                    onItemClick = onItemClick,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                )
            }
        }
    }
}
