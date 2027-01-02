package com.senjya.android.tv

import android.widget.TextClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaDetail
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
import com.senjya.android.feature.settings.SettingsActions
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

data class TvShellState(
    val settingsUiState: SettingsUiState,
    val homeUiState: HomeUiState = HomeUiState.Loading,
    val libraryListUiState: LibraryListUiState = LibraryListUiState.Loading,
    val libraryItemsUiState: LibraryItemsUiState = LibraryItemsUiState(),
    val itemDetailUiState: ItemDetailUiState = ItemDetailUiState(),
    val searchUiState: SearchUiState = SearchUiState(),
    val selectedLibraryId: String? = null,
    val selectedItemId: String? = null,
    val nowPlaying: MusicPlaybackState? = null,
    val initialDestination: TvDestination = TvDestination.HOME,
    val appVersionName: String? = null,
    val clockText: String? = null,
)

data class TvShellActions(
    val settings: SettingsActions = SettingsActions(),
    val onLibraryClick: (Library) -> Unit = {},
    val onBackFromLibraryItems: () -> Unit = {},
    val onLoadMoreLibraryItems: () -> Unit = {},
    val onRetryLibraryItemsClick: () -> Unit = {},
    val onItemClick: (MediaItemSummary) -> Unit = {},
    val onBackFromDetail: () -> Unit = {},
    val onSeasonSelected: (String) -> Unit = {},
    val onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    val onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
    val onToggleFavorite: () -> Unit = {},
    val onToggleWatched: () -> Unit = {},
    val onPlayClick: (itemId: String, title: String) -> Unit = { _, _ -> },
    val onPlayFromStartClick: (itemId: String, title: String) -> Unit = { _, _ -> },
    val onPlayAlbum: (albumId: String, startTrackId: String?) -> Unit = { _, _ -> },
    val onRetryDetailClick: () -> Unit = {},
    val onRetryEpisodesClick: () -> Unit = {},
    val onRetryLibrariesClick: () -> Unit = {},
    val onRetryHomeClick: () -> Unit = {},
    val onSearchQueryChanged: (String) -> Unit = {},
    val onSearchSubmitted: () -> Unit = {},
    val onOpenNowPlaying: () -> Unit = {},
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvAppShell(
    state: TvShellState,
    actions: TvShellActions,
    modifier: Modifier = Modifier,
) {
    val settingsUiState = state.settingsUiState
    val homeUiState = state.homeUiState
    val libraryListUiState = state.libraryListUiState
    val libraryItemsUiState = state.libraryItemsUiState
    val itemDetailUiState = state.itemDetailUiState
    val searchUiState = state.searchUiState
    val selectedLibraryId = state.selectedLibraryId
    val selectedItemId = state.selectedItemId
    val nowPlaying = state.nowPlaying
    val initialDestination = state.initialDestination
    val appVersionName = state.appVersionName
    val onLibraryClick = actions.onLibraryClick
    val onBackFromLibraryItems = actions.onBackFromLibraryItems
    val onLoadMoreLibraryItems = actions.onLoadMoreLibraryItems
    val onRetryLibraryItemsClick = actions.onRetryLibraryItemsClick
    val onItemClick = actions.onItemClick
    val onBackFromDetail = actions.onBackFromDetail
    val onSeasonSelected = actions.onSeasonSelected
    val onSelectAudioTrack = actions.onSelectAudioTrack
    val onSelectSubtitleTrack = actions.onSelectSubtitleTrack
    val onToggleFavorite = actions.onToggleFavorite
    val onToggleWatched = actions.onToggleWatched
    val onPlayClick = actions.onPlayClick
    val onPlayFromStartClick = actions.onPlayFromStartClick
    val onPlayAlbum = actions.onPlayAlbum
    val onRetryDetailClick = actions.onRetryDetailClick
    val onRetryEpisodesClick = actions.onRetryEpisodesClick
    val onRetryLibrariesClick = actions.onRetryLibrariesClick
    val onRetryHomeClick = actions.onRetryHomeClick
    val onSearchQueryChanged = actions.onSearchQueryChanged
    val onSearchSubmitted = actions.onSearchSubmitted
    val onOpenNowPlaying = actions.onOpenNowPlaying
    val onSignOutClicked = actions.settings.onSignOutClicked
    val onChangeServerClicked = actions.settings.onChangeServerClicked
    val onEditServerClicked = actions.settings.onEditServerClicked
    val onEditServerUrlChanged = actions.settings.onEditServerUrlChanged
    val onEditLocalUrlChanged = actions.settings.onEditLocalUrlChanged
    val onEditAllowCleartextChanged = actions.settings.onEditAllowCleartextChanged
    val onSaveServerClicked = actions.settings.onSaveServerClicked
    val onCancelEditServerClicked = actions.settings.onCancelEditServerClicked
    val onPreferredAudioLanguageChanged = actions.settings.onPreferredAudioLanguageChanged
    val onPreferredSubtitleLanguageChanged = actions.settings.onPreferredSubtitleLanguageChanged
    val onSubtitleModeChanged = actions.settings.onSubtitleModeChanged
    val onResetPlaybackLanguageOverridesClicked = actions.settings.onResetPlaybackLanguageOverridesClicked
    val onAutoCheckUpdatesDailyChanged = actions.settings.onAutoCheckUpdatesDailyChanged
    val onCheckForUpdateClicked = actions.settings.onCheckForUpdateClicked
    val onDownloadUpdateClicked = actions.settings.onDownloadUpdateClicked
    val onInstallUpdateClicked = actions.settings.onInstallUpdateClicked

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

    LaunchedEffect(Unit) {
        if (selectedItemId == null && selectedLibraryId == null) {
            requestDestinationFocus(selectedDestination)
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SenjyaLogo(layout = SenjyaLogoLayout.HORIZONTAL, markSize = 28.dp)
                if (selectedItemId != null) {
                    val detail = itemDetailUiState.detail
                    val detailLibraryId =
                        when (detail) {
                            is MediaDetail.Movie -> detail.libraryId
                            is MediaDetail.Series -> detail.libraryId
                            is MediaDetail.Album -> detail.libraryId
                            is MediaDetail.Book -> detail.libraryId
                            null -> null
                        }
                    val loadedLibraries = (libraryListUiState as? LibraryListUiState.Loaded)?.libraries.orEmpty()
                    val libraryName =
                        libraryItemsUiState.library
                            ?.takeIf { selectedLibraryId != null && it.id == selectedLibraryId }
                            ?.name
                            ?: detailLibraryId?.let { id -> loadedLibraries.firstOrNull { it.id == id }?.name }
                    val detailFallbackLabel =
                        stringResource(
                            when (detail) {
                                is MediaDetail.Movie -> R.string.tv_detail_movie_title
                                is MediaDetail.Series -> R.string.tv_detail_series_title
                                is MediaDetail.Album -> R.string.tv_detail_album_title
                                is MediaDetail.Book -> R.string.tv_detail_book_title
                                null -> R.string.tv_detail_movie_title
                            },
                        )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(TvDestination.HOME.labelRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val middleLabelRes =
                        when {
                            libraryName != null -> TvDestination.LIBRARIES.labelRes
                            selectedDestination != TvDestination.HOME -> selectedDestination.labelRes
                            else -> null
                        }
                    if (middleLabelRes != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(middleLabelRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = libraryName ?: detailFallbackLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Spacer(modifier = Modifier.size(12.dp))
                    var focusedMainTabIndex by remember { mutableStateOf<Int?>(null) }
                    TabRow(
                        selectedTabIndex = mainTabIndex,
                        indicator = { tabPositions, doesTabRowHaveFocus ->
                            val indicatorIndex =
                                if (doesTabRowHaveFocus) {
                                    focusedMainTabIndex ?: if (isMainDestinationSelected) mainTabIndex else null
                                } else if (isMainDestinationSelected) {
                                    mainTabIndex
                                } else {
                                    null
                                }
                            indicatorIndex?.let { tabPositions.getOrNull(it) }?.let { position ->
                                TabRowDefaults.PillIndicator(
                                    currentTabPosition = position,
                                    doesTabRowHaveFocus = doesTabRowHaveFocus,
                                    activeColor = MaterialTheme.colorScheme.primary,
                                    inactiveColor = MaterialTheme.colorScheme.primaryContainer,
                                )
                            }
                        },
                        modifier =
                            Modifier
                                .onFocusChanged {
                                    if (!it.hasFocus) {
                                        focusedMainTabIndex = null
                                    }
                                }.focusRequester(tabRowFocusRequester)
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
                                    focusedMainTabIndex = index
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
                if (state.clockText != null) {
                    Text(
                        text = state.clockText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                } else {
                    val clockColor = MaterialTheme.colorScheme.onSurface.toArgb()
                    AndroidView(
                        factory = { context ->
                            TextClock(context).apply {
                                format12Hour = "h:mm a"
                                format24Hour = "h:mm a"
                                isAllCaps = true
                                textSize = 16f
                                setTextColor(clockColor)
                            }
                        },
                        modifier = Modifier.padding(start = 8.dp),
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
                onRetryEpisodesClick = onRetryEpisodesClick,
                onToggleFavorite = onToggleFavorite,
                onToggleWatched = onToggleWatched,
                onPlayClick = onPlayClick,
                onPlayFromStartClick = onPlayFromStartClick,
                onPlayAlbum = onPlayAlbum,
                onEpisodeClick = { episodeId ->
                    onItemClick(
                        MediaItemSummary(
                            id = episodeId,
                            title = "",
                            type = MediaItemType.EPISODE,
                        ),
                    )
                },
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
                    actions = actions.settings,
                    appVersionName = appVersionName,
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
