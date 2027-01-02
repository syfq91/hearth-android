package com.senjya.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryFolderItem
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.feature.library.DownloadsScreen
import com.senjya.android.feature.library.DownloadsUiState
import com.senjya.android.feature.library.FavoritesScreen
import com.senjya.android.feature.library.HomeScreen
import com.senjya.android.feature.library.HomeUiState
import com.senjya.android.feature.library.ItemDetailScreen
import com.senjya.android.feature.library.ItemDetailUiState
import com.senjya.android.feature.library.LibraryItemsScreen
import com.senjya.android.feature.library.LibraryItemsUiState
import com.senjya.android.feature.library.LibraryListScreen
import com.senjya.android.feature.library.LibraryListUiState
import com.senjya.android.feature.library.SearchScreen
import com.senjya.android.feature.library.SearchUiState
import com.senjya.android.feature.music.MiniPlayer
import com.senjya.android.feature.music.MusicBrowseViewModel
import com.senjya.android.feature.music.MusicLibraryScreen
import com.senjya.android.feature.settings.SettingsActions
import com.senjya.android.feature.settings.SettingsScreen
import com.senjya.android.feature.settings.SettingsUiState

enum class MobileDestination(
    val labelRes: Int,
    val icon: ImageVector,
) {
    HOME(R.string.nav_home, Icons.Filled.Home),
    DOWNLOADS(R.string.nav_downloads, Icons.Filled.Download),
    LIBRARIES(R.string.nav_libraries, Icons.Filled.VideoLibrary),
}

data class MobileShellState(
    val settingsUiState: SettingsUiState,
    val homeUiState: HomeUiState = HomeUiState.Loading,
    val libraryListUiState: LibraryListUiState = LibraryListUiState.Loading,
    val libraryItemsUiState: LibraryItemsUiState = LibraryItemsUiState(),
    val itemDetailUiState: ItemDetailUiState = ItemDetailUiState(),
    val searchUiState: SearchUiState = SearchUiState(),
    val selectedLibraryId: String? = null,
    val selectedItemId: String? = null,
    val nowPlaying: MusicPlaybackState? = null,
    val hasLyrics: Boolean = false,
    val downloadsUiState: DownloadsUiState = DownloadsUiState(),
    val showDownloads: Boolean = false,
    val initialDestination: MobileDestination = MobileDestination.HOME,
    val appVersionName: String? = null,
    val showTopLoadingBar: Boolean = false,
)

data class MobileShellActions(
    val settings: SettingsActions = SettingsActions(),
    val onLibraryClick: (Library) -> Unit = {},
    val onBackFromLibraryItems: () -> Unit = {},
    val onLoadMoreLibraryItems: () -> Unit = {},
    val onRetryLibraryItemsClick: () -> Unit = {},
    val onLibraryFolderClick: (LibraryFolderItem) -> Unit = {},
    val onItemClick: (MediaItemSummary) -> Unit = {},
    val onBackFromDetail: () -> Unit = {},
    val onSeasonSelected: (String) -> Unit = {},
    val onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    val onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
    val onToggleFavorite: () -> Unit = {},
    val onToggleWatched: (() -> Unit)? = null,
    val onToggleEpisodeFavorite: ((EpisodeInfo) -> Unit)? = null,
    val onToggleEpisodeWatched: ((EpisodeInfo) -> Unit)? = null,
    val onPlayClick: (itemId: String, title: String) -> Unit = { _, _ -> },
    val onPlayFromStartClick: ((itemId: String, title: String) -> Unit)? = null,
    val onPlayAlbum: (albumId: String, startTrackId: String?) -> Unit = { _, _ -> },
    val onReadBook: (bookId: String, title: String, formats: List<String>) -> Unit = { _, _, _ -> },
    val onRetryDetailClick: () -> Unit = {},
    val onRetryEpisodesClick: () -> Unit = {},
    val onRetryLibrariesClick: () -> Unit = {},
    val onRetryHomeClick: () -> Unit = {},
    val onSearchQueryChanged: (String) -> Unit = {},
    val onSearchSubmitted: () -> Unit = {},
    val onExpandNowPlaying: () -> Unit = {},
    val onMusicPlaybackStarted: () -> Unit = {},
    val onPlayNextTrack: ((MusicTrack) -> Unit)? = null,
    val onAddTrackToQueue: ((MusicTrack) -> Unit)? = null,
    val onMiniPlayerToggle: () -> Unit = {},
    val onMiniPlayerNext: () -> Unit = {},
    val onShowLyrics: () -> Unit = {},
    val onBackFromDownloads: () -> Unit = {},
    val onDownloadItemClick: (DownloadedItem) -> Unit = {},
    val onSelectDownloadLibrary: (String) -> Unit = {},
    val onBackFromDownloadLibrary: () -> Unit = {},
    val onRetryDownload: (String) -> Unit = {},
    val onDeleteDownload: (String) -> Unit = {},
    val onClearAllDownloads: () -> Unit = {},
    val onDownloadDetail: (() -> Unit)? = null,
    val onDownloadEpisode: ((EpisodeInfo) -> Unit)? = null,
)

@Composable
fun SenjyaMobileShell(
    widthSizeClass: WindowWidthSizeClass,
    state: MobileShellState,
    actions: MobileShellActions,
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
    val hasLyrics = state.hasLyrics
    val downloadsUiState = state.downloadsUiState
    val showDownloads = state.showDownloads
    val initialDestination = state.initialDestination
    val appVersionName = state.appVersionName
    val onOpenDownloads: (() -> Unit)? = actions.settings.onOpenDownloadsClicked
    val onLibraryClick = actions.onLibraryClick
    val onBackFromLibraryItems = actions.onBackFromLibraryItems
    val onLoadMoreLibraryItems = actions.onLoadMoreLibraryItems
    val onRetryLibraryItemsClick = actions.onRetryLibraryItemsClick
    val onLibraryFolderClick = actions.onLibraryFolderClick
    val onItemClick = actions.onItemClick
    val onBackFromDetail = actions.onBackFromDetail
    val onSeasonSelected = actions.onSeasonSelected
    val onSelectAudioTrack = actions.onSelectAudioTrack
    val onSelectSubtitleTrack = actions.onSelectSubtitleTrack
    val onToggleFavorite = actions.onToggleFavorite
    val onToggleWatched = actions.onToggleWatched
    val onToggleEpisodeFavorite = actions.onToggleEpisodeFavorite
    val onToggleEpisodeWatched = actions.onToggleEpisodeWatched
    val onPlayClick = actions.onPlayClick
    val onPlayFromStartClick = actions.onPlayFromStartClick
    val onPlayAlbum = actions.onPlayAlbum
    val onReadBook = actions.onReadBook
    val onRetryDetailClick = actions.onRetryDetailClick
    val onRetryEpisodesClick = actions.onRetryEpisodesClick
    val onRetryLibrariesClick = actions.onRetryLibrariesClick
    val onRetryHomeClick = actions.onRetryHomeClick
    val onSearchQueryChanged = actions.onSearchQueryChanged
    val onSearchSubmitted = actions.onSearchSubmitted
    val onExpandNowPlaying = actions.onExpandNowPlaying
    val onMusicPlaybackStarted = actions.onMusicPlaybackStarted
    val onPlayNextTrack = actions.onPlayNextTrack
    val onAddTrackToQueue = actions.onAddTrackToQueue
    val onMiniPlayerToggle = actions.onMiniPlayerToggle
    val onMiniPlayerNext = actions.onMiniPlayerNext
    val onShowLyrics = actions.onShowLyrics
    val onBackFromDownloads = actions.onBackFromDownloads
    val onDownloadItemClick = actions.onDownloadItemClick
    val onSelectDownloadLibrary = actions.onSelectDownloadLibrary
    val onBackFromDownloadLibrary = actions.onBackFromDownloadLibrary
    val onRetryDownload = actions.onRetryDownload
    val onDeleteDownload = actions.onDeleteDownload
    val onClearAllDownloads = actions.onClearAllDownloads
    val onDownloadDetail = actions.onDownloadDetail
    val onDownloadEpisode = actions.onDownloadEpisode
    val onSignOutClicked = actions.settings.onSignOutClicked
    val onChangeServerClicked = actions.settings.onChangeServerClicked
    val onEditServerClicked = actions.settings.onEditServerClicked
    val onEditServerUrlChanged = actions.settings.onEditServerUrlChanged
    val onEditLocalUrlChanged = actions.settings.onEditLocalUrlChanged
    val onEditAllowCleartextChanged = actions.settings.onEditAllowCleartextChanged
    val onSaveServerClicked = actions.settings.onSaveServerClicked
    val onCancelEditServerClicked = actions.settings.onCancelEditServerClicked
    val onWifiOnlyDownloadsChanged = actions.settings.onWifiOnlyDownloadsChanged
    val onSmartDownloadsEnabledChanged = actions.settings.onSmartDownloadsEnabledChanged
    val onSmartDownloadEpisodesPerShowChanged = actions.settings.onSmartDownloadEpisodesPerShowChanged
    val onSmartDownloadMaxShowsChanged = actions.settings.onSmartDownloadMaxShowsChanged
    val onSmartDownloadMaxMoviesChanged = actions.settings.onSmartDownloadMaxMoviesChanged
    val onThemeModeChanged = actions.settings.onThemeModeChanged
    val onDynamicColorEnabledChanged = actions.settings.onDynamicColorEnabledChanged
    val onAutoLandscapeVideoChanged = actions.settings.onAutoLandscapeVideoChanged
    val onPreferredAudioLanguageChanged = actions.settings.onPreferredAudioLanguageChanged
    val onPreferredSubtitleLanguageChanged = actions.settings.onPreferredSubtitleLanguageChanged
    val onSubtitleModeChanged = actions.settings.onSubtitleModeChanged
    val onResetPlaybackLanguageOverridesClicked = actions.settings.onResetPlaybackLanguageOverridesClicked
    val onAutoCheckUpdatesDailyChanged = actions.settings.onAutoCheckUpdatesDailyChanged
    val onCheckForUpdateClicked = actions.settings.onCheckForUpdateClicked
    val onDownloadUpdateClicked = actions.settings.onDownloadUpdateClicked
    val onInstallUpdateClicked = actions.settings.onInstallUpdateClicked

    var currentDestination by rememberSaveable { mutableStateOf(initialDestination) }
    var showFavorites by rememberSaveable { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    val useNavigationRail = widthSizeClass != WindowWidthSizeClass.Compact
    val focusManager = LocalFocusManager.current
    val onOpenLibrary: (Library) -> Unit = { library ->
        currentDestination = MobileDestination.LIBRARIES
        onLibraryClick(library)
    }
    val musicLibrary =
        (libraryListUiState as? LibraryListUiState.Loaded)
            ?.libraries
            ?.firstOrNull { it.type == LibraryType.MUSIC }
    val onOpenMusicLibrary: (() -> Unit)? = musicLibrary?.let { lib -> { onOpenLibrary(lib) } }
    val onDestinationSelected: (MobileDestination) -> Unit = { destination ->
        if (showDownloads) onBackFromDownloads()
        if (showFavorites) showFavorites = false
        if (showSearch) showSearch = false
        if (showProfile) showProfile = false
        if (selectedItemId != null) onBackFromDetail()
        if (destination == MobileDestination.LIBRARIES &&
            currentDestination == MobileDestination.LIBRARIES &&
            selectedLibraryId != null
        ) {
            onBackFromLibraryItems()
        }
        if (destination == MobileDestination.DOWNLOADS &&
            currentDestination == MobileDestination.DOWNLOADS &&
            downloadsUiState.selectedLibraryKey != null
        ) {
            onBackFromDownloadLibrary()
        }
        currentDestination = destination
    }
    val handleGamepadBack: () -> Boolean = {
        when {
            selectedItemId != null -> false
            showProfile -> {
                showProfile = false
                true
            }
            showSearch -> {
                showSearch = false
                true
            }
            showFavorites -> {
                showFavorites = false
                true
            }
            showDownloads -> {
                if (downloadsUiState.selectedLibraryKey != null) {
                    onBackFromDownloadLibrary()
                } else {
                    onBackFromDownloads()
                }
                true
            }
            selectedLibraryId != null -> {
                onBackFromLibraryItems()
                true
            }
            currentDestination != MobileDestination.HOME -> {
                onDestinationSelected(MobileDestination.HOME)
                true
            }
            else -> false
        }
    }
    val shellModifier =
        modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.ButtonL1 -> {
                        if (selectedItemId == null) {
                            val entries = MobileDestination.entries
                            val index = entries.indexOf(currentDestination)
                            onDestinationSelected(entries[(index - 1 + entries.size) % entries.size])
                            true
                        } else {
                            false
                        }
                    }
                    Key.ButtonR1 -> {
                        if (selectedItemId == null) {
                            val entries = MobileDestination.entries
                            val index = entries.indexOf(currentDestination)
                            onDestinationSelected(entries[(index + 1) % entries.size])
                            true
                        } else {
                            false
                        }
                    }
                    Key.ButtonX -> {
                        if (selectedItemId == null) {
                            if (showProfile) showProfile = false
                            if (showFavorites) showFavorites = false
                            if (showDownloads) onBackFromDownloads()
                            showSearch = true
                            true
                        } else {
                            false
                        }
                    }
                    Key.ButtonY -> {
                        if (nowPlaying?.currentTrack != null) {
                            onExpandNowPlaying()
                            true
                        } else {
                            false
                        }
                    }
                    Key.ButtonSelect -> {
                        if (selectedItemId == null) {
                            onDestinationSelected(MobileDestination.HOME)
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
                    Key.ButtonB -> handleGamepadBack()
                    else -> false
                }
            }

    if (useNavigationRail) {
        val railInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
        Row(modifier = shellModifier.fillMaxSize()) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                windowInsets = railInsets,
                modifier = Modifier.fillMaxHeight(),
            ) {
                MobileDestination.entries.forEach { destination ->
                    val label = stringResource(destination.labelRes)
                    NavigationRailItem(
                        selected = currentDestination == destination,
                        onClick = { onDestinationSelected(destination) },
                        icon = { Icon(destination.icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
            Scaffold(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)),
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End),
                bottomBar = {
                    MiniPlayerFor(
                        nowPlaying,
                        onExpandNowPlaying,
                        onMiniPlayerToggle,
                        onMiniPlayerNext,
                        hasLyrics,
                        onShowLyrics,
                        contentWindowInsets =
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                            ),
                    )
                },
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                    MobileDestinationContent(
                        destination = currentDestination,
                        state = state,
                        actions = actions,
                        showProfile = showProfile,
                        onOpenProfile = { showProfile = true },
                        onBackFromProfile = { showProfile = false },
                        showFavorites = showFavorites,
                        onOpenFavorites = { showFavorites = true },
                        onBackFromFavorites = { showFavorites = false },
                        showSearch = showSearch,
                        onOpenSearch = { showSearch = true },
                        onBackFromSearch = { showSearch = false },
                        onOpenLibrary = onOpenLibrary,
                        onOpenMusicLibrary = onOpenMusicLibrary,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (state.showTopLoadingBar) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                        )
                    }
                }
            }
        }
    } else {
        Scaffold(
            modifier = shellModifier,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                Column {
                    MiniPlayerFor(nowPlaying, onExpandNowPlaying, onMiniPlayerToggle, onMiniPlayerNext, hasLyrics, onShowLyrics)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        // safeDrawing, unlike the system-bars default, also
                        // clears any display cutout at the bottom/side edges.
                        windowInsets =
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                            ),
                    ) {
                        MobileDestination.entries.forEach { destination ->
                            val label = stringResource(destination.labelRes)
                            NavigationBarItem(
                                selected = currentDestination == destination,
                                onClick = { onDestinationSelected(destination) },
                                icon = { Icon(destination.icon, contentDescription = label) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                MobileDestinationContent(
                    destination = currentDestination,
                    state = state,
                    actions = actions,
                    showProfile = showProfile,
                    onOpenProfile = { showProfile = true },
                    onBackFromProfile = { showProfile = false },
                    showFavorites = showFavorites,
                    onOpenFavorites = { showFavorites = true },
                    onBackFromFavorites = { showFavorites = false },
                    showSearch = showSearch,
                    onOpenSearch = { showSearch = true },
                    onBackFromSearch = { showSearch = false },
                    onOpenLibrary = onOpenLibrary,
                    onOpenMusicLibrary = onOpenMusicLibrary,
                    modifier = Modifier.fillMaxSize(),
                )
                if (state.showTopLoadingBar) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerFor(
    nowPlaying: MusicPlaybackState?,
    onExpand: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    hasLyrics: Boolean,
    onShowLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    contentWindowInsets: WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
) {
    if (nowPlaying == null || nowPlaying.currentTrack == null) return
    MiniPlayer(
        playback = nowPlaying,
        onExpand = onExpand,
        onTogglePlayPause = onToggle,
        onNext = onNext,
        hasLyrics = hasLyrics,
        onShowLyrics = onShowLyrics,
        contentWindowInsets = contentWindowInsets,
        modifier = modifier,
    )
}

@Composable
private fun MobileDestinationContent(
    destination: MobileDestination,
    state: MobileShellState,
    actions: MobileShellActions,
    showProfile: Boolean,
    onOpenProfile: () -> Unit,
    onBackFromProfile: () -> Unit,
    showFavorites: Boolean,
    onOpenFavorites: () -> Unit,
    onBackFromFavorites: () -> Unit,
    showSearch: Boolean,
    onOpenSearch: () -> Unit,
    onBackFromSearch: () -> Unit,
    onOpenLibrary: (Library) -> Unit,
    onOpenMusicLibrary: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val homeUiState = state.homeUiState
    val libraryListUiState = state.libraryListUiState
    val libraryItemsUiState = state.libraryItemsUiState
    val itemDetailUiState = state.itemDetailUiState
    val searchUiState = state.searchUiState
    val selectedLibraryId = state.selectedLibraryId
    val selectedItemId = state.selectedItemId
    val settingsUiState = state.settingsUiState
    val downloadsUiState = state.downloadsUiState
    val showDownloads = state.showDownloads
    val appVersionName = state.appVersionName
    val onLibraryClick = actions.onLibraryClick
    val onMusicPlaybackStarted = actions.onMusicPlaybackStarted
    val onPlayNextTrack = actions.onPlayNextTrack
    val onAddTrackToQueue = actions.onAddTrackToQueue
    val onBackFromLibraryItems = actions.onBackFromLibraryItems
    val onLoadMoreLibraryItems = actions.onLoadMoreLibraryItems
    val onRetryLibraryItemsClick = actions.onRetryLibraryItemsClick
    val onLibraryFolderClick = actions.onLibraryFolderClick
    val onItemClick = actions.onItemClick
    val onBackFromDetail = actions.onBackFromDetail
    val onSeasonSelected = actions.onSeasonSelected
    val onSelectAudioTrack = actions.onSelectAudioTrack
    val onSelectSubtitleTrack = actions.onSelectSubtitleTrack
    val onToggleFavorite = actions.onToggleFavorite
    val onToggleWatched = actions.onToggleWatched
    val onToggleEpisodeFavorite = actions.onToggleEpisodeFavorite
    val onToggleEpisodeWatched = actions.onToggleEpisodeWatched
    val onPlayClick = actions.onPlayClick
    val onPlayFromStartClick = actions.onPlayFromStartClick
    val onPlayAlbum = actions.onPlayAlbum
    val onReadBook = actions.onReadBook
    val onRetryDetailClick = actions.onRetryDetailClick
    val onRetryEpisodesClick = actions.onRetryEpisodesClick
    val onRetryLibrariesClick = actions.onRetryLibrariesClick
    val onRetryHomeClick = actions.onRetryHomeClick
    val onSearchQueryChanged = actions.onSearchQueryChanged
    val onSearchSubmitted = actions.onSearchSubmitted
    val onDownloadItemClick = actions.onDownloadItemClick
    val onSelectDownloadLibrary = actions.onSelectDownloadLibrary
    val onBackFromDownloadLibrary = actions.onBackFromDownloadLibrary
    val onRetryDownload = actions.onRetryDownload
    val onDeleteDownload = actions.onDeleteDownload
    val onClearAllDownloads = actions.onClearAllDownloads
    val onDownloadDetail = actions.onDownloadDetail
    val onDownloadEpisode = actions.onDownloadEpisode
    val onBackFromDownloads = actions.onBackFromDownloads
    val onOpenDownloads: (() -> Unit)? = actions.settings.onOpenDownloadsClicked

    if (showDownloads) {
        BackHandler(onBack = onBackFromDownloads)
        DownloadsScreen(
            uiState = downloadsUiState,
            onBackClick = onBackFromDownloads,
            onItemClick = onDownloadItemClick,
            onLibraryClick = onSelectDownloadLibrary,
            onBackFromLibrary = onBackFromDownloadLibrary,
            onRetryClick = onRetryDownload,
            onDeleteClick = onDeleteDownload,
            onClearAllClick = onClearAllDownloads,
            onProfileClick = onOpenProfile,
            modifier = modifier,
        )
        return
    }
    if (selectedItemId != null) {
        BackHandler(onBack = onBackFromDetail)
        ItemDetailScreen(
            uiState = itemDetailUiState,
            onBackClick = onBackFromDetail,
            onSeasonSelected = onSeasonSelected,
            onRetryClick = onRetryDetailClick,
            onRetryEpisodesClick = onRetryEpisodesClick,
            onToggleFavorite = onToggleFavorite,
            onToggleWatched = onToggleWatched,
            onToggleEpisodeFavorite = onToggleEpisodeFavorite,
            onToggleEpisodeWatched = onToggleEpisodeWatched,
            onPlayClick = onPlayClick,
            onPlayFromStartClick = onPlayFromStartClick,
            onPlayAlbum = onPlayAlbum,
            onReadBook = onReadBook,
            onDownloadClick = onDownloadDetail,
            onDownloadEpisodeClick = onDownloadEpisode,
            onDeleteDownloadClick = onDeleteDownload,
            onRetryDownloadClick = onRetryDownload,
            onSelectAudioTrack = onSelectAudioTrack,
            onSelectSubtitleTrack = onSelectSubtitleTrack,
            modifier = modifier,
        )
        return
    }
    if (showSearch) {
        BackHandler(onBack = onBackFromSearch)
        SearchScreen(
            uiState = searchUiState,
            onQueryChanged = onSearchQueryChanged,
            onSearchSubmitted = onSearchSubmitted,
            onItemClick = onItemClick,
            onBackClick = onBackFromSearch,
            modifier = modifier,
        )
        return
    }
    if (showProfile) {
        BackHandler(onBack = onBackFromProfile)
        SettingsScreen(
            uiState = settingsUiState,
            actions = actions.settings.copy(onBackClick = onBackFromProfile),
            appVersionName = appVersionName,
            modifier = modifier,
        )
        return
    }
    if (showFavorites) {
        BackHandler(onBack = onBackFromFavorites)
        FavoritesScreen(
            uiState = homeUiState,
            onItemClick = onItemClick,
            onRetryClick = onRetryHomeClick,
            onBackClick = onBackFromFavorites,
            onProfileClick = onOpenProfile,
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
                onDownloadsClick = onOpenDownloads,
                onFavoritesClick = onOpenFavorites,
                onSearchClick = onOpenSearch,
                onProfileClick = onOpenProfile,
                onOpenLibraryClick = onOpenLibrary,
                onOpenMusicLibraryClick = onOpenMusicLibrary,
                modifier = modifier,
            )
        }
        MobileDestination.DOWNLOADS -> {
            DownloadsScreen(
                uiState = downloadsUiState,
                onBackClick = null,
                onItemClick = onDownloadItemClick,
                onLibraryClick = onSelectDownloadLibrary,
                onBackFromLibrary = onBackFromDownloadLibrary,
                onRetryClick = onRetryDownload,
                onDeleteClick = onDeleteDownload,
                onClearAllClick = onClearAllDownloads,
                onFavoritesClick = onOpenFavorites,
                onSearchClick = onOpenSearch,
                onProfileClick = onOpenProfile,
                modifier = modifier,
            )
        }
        MobileDestination.LIBRARIES -> {
            if (selectedLibraryId != null) {
                BackHandler(onBack = onBackFromLibraryItems)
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
                    BackHandler(onBack = handleMusicBack)
                    LaunchedEffect(library.id) { musicVm.openLibrary(library) }
                    MusicLibraryScreen(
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
                        onPlayAllClick = { musicVm.playAll(shuffle = false, onPlaybackStarted = onMusicPlaybackStarted) },
                        onShuffleAllClick = { musicVm.playAll(shuffle = true, onPlaybackStarted = onMusicPlaybackStarted) },
                        onPlayNextClick = onPlayNextTrack,
                        onAddToQueueClick = onAddTrackToQueue,
                        onDownloadAllClick = musicVm::downloadAll,
                        modifier = modifier,
                    )
                } else {
                    LibraryItemsScreen(
                        uiState = libraryItemsUiState,
                        onBackClick = onBackFromLibraryItems,
                        onItemClick = onItemClick,
                        onLoadMore = onLoadMoreLibraryItems,
                        onRetryClick = onRetryLibraryItemsClick,
                        onFolderClick = onLibraryFolderClick,
                        modifier = modifier,
                    )
                }
            } else {
                LibraryListScreen(
                    uiState = libraryListUiState,
                    onLibraryClick = onLibraryClick,
                    onRetryClick = onRetryLibrariesClick,
                    onFavoritesClick = onOpenFavorites,
                    onSearchClick = onOpenSearch,
                    onProfileClick = onOpenProfile,
                    modifier = modifier,
                )
            }
        }
    }
}
