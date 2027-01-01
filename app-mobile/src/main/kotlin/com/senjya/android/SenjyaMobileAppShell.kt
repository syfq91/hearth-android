package com.senjya.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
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
import com.senjya.android.core.api.AppThemeMode
import com.senjya.android.core.api.SubtitleMode
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryFolderItem
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicPlaybackState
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

@Composable
fun SenjyaMobileShell(
    widthSizeClass: WindowWidthSizeClass,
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
    onLibraryFolderClick: (LibraryFolderItem) -> Unit = {},
    onItemClick: (MediaItemSummary) -> Unit = {},
    onBackFromDetail: () -> Unit = {},
    onSeasonSelected: (String) -> Unit = {},
    onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
    onToggleFavorite: () -> Unit = {},
    onToggleWatched: (() -> Unit)? = null,
    onPlayClick: (itemId: String, title: String) -> Unit = { _, _ -> },
    onPlayFromStartClick: ((itemId: String, title: String) -> Unit)? = null,
    onPlayAlbum: (albumId: String, startTrackId: String?) -> Unit = { _, _ -> },
    onReadBook: (bookId: String, title: String, formats: List<String>) -> Unit = { _, _, _ -> },
    onRetryDetailClick: () -> Unit = {},
    onRetryEpisodesClick: () -> Unit = {},
    onRetryLibrariesClick: () -> Unit = {},
    onRetryHomeClick: () -> Unit = {},
    onSearchQueryChanged: (String) -> Unit = {},
    onSearchSubmitted: () -> Unit = {},
    nowPlaying: MusicPlaybackState? = null,
    onExpandNowPlaying: () -> Unit = {},
    onMusicPlaybackStarted: () -> Unit = {},
    onPlayNextTrack: ((com.senjya.android.core.model.MusicTrack) -> Unit)? = null,
    onAddTrackToQueue: ((com.senjya.android.core.model.MusicTrack) -> Unit)? = null,
    onMiniPlayerToggle: () -> Unit = {},
    onMiniPlayerNext: () -> Unit = {},
    hasLyrics: Boolean = false,
    onShowLyrics: () -> Unit = {},
    initialDestination: MobileDestination = MobileDestination.HOME,
    downloadsUiState: DownloadsUiState = DownloadsUiState(),
    showDownloads: Boolean = false,
    onOpenDownloads: (() -> Unit)? = null,
    onBackFromDownloads: () -> Unit = {},
    onDownloadItemClick: (DownloadedItem) -> Unit = {},
    onSelectDownloadLibrary: (String) -> Unit = {},
    onBackFromDownloadLibrary: () -> Unit = {},
    onRetryDownload: (String) -> Unit = {},
    onDeleteDownload: (String) -> Unit = {},
    onClearAllDownloads: () -> Unit = {},
    onDownloadDetail: (() -> Unit)? = null,
    onDownloadEpisode: ((EpisodeInfo) -> Unit)? = null,
    onWifiOnlyDownloadsChanged: ((Boolean) -> Unit)? = null,
    onSmartDownloadsEnabledChanged: ((Boolean) -> Unit)? = null,
    onSmartDownloadEpisodesPerShowChanged: ((Int) -> Unit)? = null,
    onSmartDownloadMaxShowsChanged: ((Int) -> Unit)? = null,
    onSmartDownloadMaxMoviesChanged: ((Int) -> Unit)? = null,
    onThemeModeChanged: ((AppThemeMode) -> Unit)? = null,
    onDynamicColorEnabledChanged: ((Boolean) -> Unit)? = null,
    onAutoLandscapeVideoChanged: ((Boolean) -> Unit)? = null,
    onPreferredAudioLanguageChanged: ((String?) -> Unit)? = null,
    onPreferredSubtitleLanguageChanged: ((String?) -> Unit)? = null,
    onSubtitleModeChanged: ((SubtitleMode) -> Unit)? = null,
    onResetPlaybackLanguageOverridesClicked: (() -> Unit)? = null,
    appVersionName: String? = null,
    onAutoCheckUpdatesDailyChanged: ((Boolean) -> Unit)? = null,
    onCheckForUpdateClicked: (() -> Unit)? = null,
    onDownloadUpdateClicked: (() -> Unit)? = null,
    onInstallUpdateClicked: ((String) -> Unit)? = null,
) {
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
        Scaffold(
            modifier = shellModifier,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                MiniPlayerFor(
                    nowPlaying,
                    onExpandNowPlaying,
                    onMiniPlayerToggle,
                    onMiniPlayerNext,
                    hasLyrics,
                    onShowLyrics,
                    // The scaffold insets only its content, so the player
                    // clears the navigation/gesture bar itself. MiniPlayer
                    // handles the horizontal insets.
                    modifier =
                        Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
                        ),
                )
            },
        ) { innerPadding ->
            Row(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                NavigationRail(
                    // The scaffold already pads its content for the system
                    // bars and a display cutout, so the rail adds nothing on
                    // top of that.
                    windowInsets = WindowInsets(0),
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
                MobileDestinationContent(
                    destination = currentDestination,
                    homeUiState = homeUiState,
                    libraryListUiState = libraryListUiState,
                    libraryItemsUiState = libraryItemsUiState,
                    itemDetailUiState = itemDetailUiState,
                    searchUiState = searchUiState,
                    selectedLibraryId = selectedLibraryId,
                    selectedItemId = selectedItemId,
                    onLibraryClick = onLibraryClick,
                    onOpenLibrary = onOpenLibrary,
                    onOpenMusicLibrary = onOpenMusicLibrary,
                    onMusicPlaybackStarted = onMusicPlaybackStarted,
                    onPlayNextTrack = onPlayNextTrack,
                    onAddTrackToQueue = onAddTrackToQueue,
                    onBackFromLibraryItems = onBackFromLibraryItems,
                    onLoadMoreLibraryItems = onLoadMoreLibraryItems,
                    onRetryLibraryItemsClick = onRetryLibraryItemsClick,
                    onLibraryFolderClick = onLibraryFolderClick,
                    onItemClick = onItemClick,
                    onBackFromDetail = onBackFromDetail,
                    onSeasonSelected = onSeasonSelected,
                    onSelectAudioTrack = onSelectAudioTrack,
                    onSelectSubtitleTrack = onSelectSubtitleTrack,
                    onToggleFavorite = onToggleFavorite,
                    onToggleWatched = onToggleWatched,
                    onPlayClick = onPlayClick,
                    onPlayFromStartClick = onPlayFromStartClick,
                    onPlayAlbum = onPlayAlbum,
                    onReadBook = onReadBook,
                    onRetryDetailClick = onRetryDetailClick,
                    onRetryEpisodesClick = onRetryEpisodesClick,
                    onRetryLibrariesClick = onRetryLibrariesClick,
                    onRetryHomeClick = onRetryHomeClick,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onSearchSubmitted = onSearchSubmitted,
                    settingsUiState = settingsUiState,
                    onSignOutClicked = onSignOutClicked,
                    onChangeServerClicked = onChangeServerClicked,
                    onEditServerClicked = onEditServerClicked,
                    onEditServerUrlChanged = onEditServerUrlChanged,
                    onEditLocalUrlChanged = onEditLocalUrlChanged,
                    onEditAllowCleartextChanged = onEditAllowCleartextChanged,
                    onSaveServerClicked = onSaveServerClicked,
                    onCancelEditServerClicked = onCancelEditServerClicked,
                    showProfile = showProfile,
                    onOpenProfile = { showProfile = true },
                    onBackFromProfile = { showProfile = false },
                    downloadsUiState = downloadsUiState,
                    showDownloads = showDownloads,
                    onOpenDownloads = onOpenDownloads,
                    onBackFromDownloads = onBackFromDownloads,
                    showFavorites = showFavorites,
                    onOpenFavorites = { showFavorites = true },
                    onBackFromFavorites = { showFavorites = false },
                    showSearch = showSearch,
                    onOpenSearch = { showSearch = true },
                    onBackFromSearch = { showSearch = false },
                    onDownloadItemClick = onDownloadItemClick,
                    onSelectDownloadLibrary = onSelectDownloadLibrary,
                    onBackFromDownloadLibrary = onBackFromDownloadLibrary,
                    onRetryDownload = onRetryDownload,
                    onDeleteDownload = onDeleteDownload,
                    onClearAllDownloads = onClearAllDownloads,
                    onDownloadDetail = onDownloadDetail,
                    onDownloadEpisode = onDownloadEpisode,
                    onWifiOnlyDownloadsChanged = onWifiOnlyDownloadsChanged,
                    onSmartDownloadsEnabledChanged = onSmartDownloadsEnabledChanged,
                    onSmartDownloadEpisodesPerShowChanged = onSmartDownloadEpisodesPerShowChanged,
                    onSmartDownloadMaxShowsChanged = onSmartDownloadMaxShowsChanged,
                    onSmartDownloadMaxMoviesChanged = onSmartDownloadMaxMoviesChanged,
                    onThemeModeChanged = onThemeModeChanged,
                    onDynamicColorEnabledChanged = onDynamicColorEnabledChanged,
                    onAutoLandscapeVideoChanged = onAutoLandscapeVideoChanged,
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
        }
    } else {
        Scaffold(
            modifier = shellModifier,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                Column {
                    MiniPlayerFor(nowPlaying, onExpandNowPlaying, onMiniPlayerToggle, onMiniPlayerNext, hasLyrics, onShowLyrics)
                    NavigationBar(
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
            MobileDestinationContent(
                destination = currentDestination,
                homeUiState = homeUiState,
                libraryListUiState = libraryListUiState,
                libraryItemsUiState = libraryItemsUiState,
                itemDetailUiState = itemDetailUiState,
                searchUiState = searchUiState,
                selectedLibraryId = selectedLibraryId,
                selectedItemId = selectedItemId,
                onLibraryClick = onLibraryClick,
                onOpenLibrary = onOpenLibrary,
                onOpenMusicLibrary = onOpenMusicLibrary,
                onMusicPlaybackStarted = onMusicPlaybackStarted,
                onPlayNextTrack = onPlayNextTrack,
                onAddTrackToQueue = onAddTrackToQueue,
                onBackFromLibraryItems = onBackFromLibraryItems,
                onLoadMoreLibraryItems = onLoadMoreLibraryItems,
                onRetryLibraryItemsClick = onRetryLibraryItemsClick,
                onLibraryFolderClick = onLibraryFolderClick,
                onItemClick = onItemClick,
                onBackFromDetail = onBackFromDetail,
                onSeasonSelected = onSeasonSelected,
                onSelectAudioTrack = onSelectAudioTrack,
                onSelectSubtitleTrack = onSelectSubtitleTrack,
                onToggleFavorite = onToggleFavorite,
                onToggleWatched = onToggleWatched,
                onPlayClick = onPlayClick,
                onPlayFromStartClick = onPlayFromStartClick,
                onPlayAlbum = onPlayAlbum,
                onReadBook = onReadBook,
                onRetryDetailClick = onRetryDetailClick,
                onRetryEpisodesClick = onRetryEpisodesClick,
                onRetryLibrariesClick = onRetryLibrariesClick,
                onRetryHomeClick = onRetryHomeClick,
                onSearchQueryChanged = onSearchQueryChanged,
                onSearchSubmitted = onSearchSubmitted,
                settingsUiState = settingsUiState,
                onSignOutClicked = onSignOutClicked,
                onChangeServerClicked = onChangeServerClicked,
                onEditServerClicked = onEditServerClicked,
                onEditServerUrlChanged = onEditServerUrlChanged,
                onEditLocalUrlChanged = onEditLocalUrlChanged,
                onEditAllowCleartextChanged = onEditAllowCleartextChanged,
                onSaveServerClicked = onSaveServerClicked,
                onCancelEditServerClicked = onCancelEditServerClicked,
                showProfile = showProfile,
                onOpenProfile = { showProfile = true },
                onBackFromProfile = { showProfile = false },
                downloadsUiState = downloadsUiState,
                showDownloads = showDownloads,
                onOpenDownloads = onOpenDownloads,
                onBackFromDownloads = onBackFromDownloads,
                showFavorites = showFavorites,
                onOpenFavorites = { showFavorites = true },
                onBackFromFavorites = { showFavorites = false },
                showSearch = showSearch,
                onOpenSearch = { showSearch = true },
                onBackFromSearch = { showSearch = false },
                onDownloadItemClick = onDownloadItemClick,
                onSelectDownloadLibrary = onSelectDownloadLibrary,
                onBackFromDownloadLibrary = onBackFromDownloadLibrary,
                onRetryDownload = onRetryDownload,
                onDeleteDownload = onDeleteDownload,
                onClearAllDownloads = onClearAllDownloads,
                onDownloadDetail = onDownloadDetail,
                onDownloadEpisode = onDownloadEpisode,
                onWifiOnlyDownloadsChanged = onWifiOnlyDownloadsChanged,
                onSmartDownloadsEnabledChanged = onSmartDownloadsEnabledChanged,
                onSmartDownloadEpisodesPerShowChanged = onSmartDownloadEpisodesPerShowChanged,
                onSmartDownloadMaxShowsChanged = onSmartDownloadMaxShowsChanged,
                onSmartDownloadMaxMoviesChanged = onSmartDownloadMaxMoviesChanged,
                onThemeModeChanged = onThemeModeChanged,
                onDynamicColorEnabledChanged = onDynamicColorEnabledChanged,
                onAutoLandscapeVideoChanged = onAutoLandscapeVideoChanged,
                onPreferredAudioLanguageChanged = onPreferredAudioLanguageChanged,
                onPreferredSubtitleLanguageChanged = onPreferredSubtitleLanguageChanged,
                onSubtitleModeChanged = onSubtitleModeChanged,
                onResetPlaybackLanguageOverridesClicked = onResetPlaybackLanguageOverridesClicked,
                appVersionName = appVersionName,
                onAutoCheckUpdatesDailyChanged = onAutoCheckUpdatesDailyChanged,
                onCheckForUpdateClicked = onCheckForUpdateClicked,
                onDownloadUpdateClicked = onDownloadUpdateClicked,
                onInstallUpdateClicked = onInstallUpdateClicked,
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
            )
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
) {
    if (nowPlaying == null || nowPlaying.currentTrack == null) return
    MiniPlayer(
        playback = nowPlaying,
        onExpand = onExpand,
        onTogglePlayPause = onToggle,
        onNext = onNext,
        hasLyrics = hasLyrics,
        onShowLyrics = onShowLyrics,
        modifier = modifier,
    )
}

@Composable
private fun MobileDestinationContent(
    destination: MobileDestination,
    homeUiState: HomeUiState,
    libraryListUiState: LibraryListUiState,
    libraryItemsUiState: LibraryItemsUiState,
    itemDetailUiState: ItemDetailUiState,
    searchUiState: SearchUiState,
    selectedLibraryId: String?,
    selectedItemId: String?,
    onLibraryClick: (Library) -> Unit,
    onOpenLibrary: (Library) -> Unit,
    onOpenMusicLibrary: (() -> Unit)?,
    onMusicPlaybackStarted: () -> Unit,
    onPlayNextTrack: ((com.senjya.android.core.model.MusicTrack) -> Unit)?,
    onAddTrackToQueue: ((com.senjya.android.core.model.MusicTrack) -> Unit)?,
    onBackFromLibraryItems: () -> Unit,
    onLoadMoreLibraryItems: () -> Unit,
    onRetryLibraryItemsClick: () -> Unit,
    onLibraryFolderClick: (LibraryFolderItem) -> Unit,
    onItemClick: (MediaItemSummary) -> Unit,
    onBackFromDetail: () -> Unit,
    onSeasonSelected: (String) -> Unit,
    onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onToggleWatched: (() -> Unit)?,
    onPlayClick: (itemId: String, title: String) -> Unit,
    onPlayFromStartClick: ((itemId: String, title: String) -> Unit)?,
    onPlayAlbum: (albumId: String, startTrackId: String?) -> Unit,
    onReadBook: (bookId: String, title: String, formats: List<String>) -> Unit,
    onRetryDetailClick: () -> Unit,
    onRetryEpisodesClick: () -> Unit,
    onRetryLibrariesClick: () -> Unit,
    onRetryHomeClick: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSearchSubmitted: () -> Unit,
    settingsUiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    onEditServerClicked: (() -> Unit)?,
    onEditServerUrlChanged: ((String) -> Unit)?,
    onEditLocalUrlChanged: ((String) -> Unit)?,
    onEditAllowCleartextChanged: ((Boolean) -> Unit)?,
    onSaveServerClicked: (() -> Unit)?,
    onCancelEditServerClicked: (() -> Unit)?,
    showProfile: Boolean,
    onOpenProfile: () -> Unit,
    onBackFromProfile: () -> Unit,
    downloadsUiState: DownloadsUiState,
    showDownloads: Boolean,
    onOpenDownloads: (() -> Unit)?,
    onBackFromDownloads: () -> Unit,
    showFavorites: Boolean,
    onOpenFavorites: () -> Unit,
    onBackFromFavorites: () -> Unit,
    showSearch: Boolean,
    onOpenSearch: () -> Unit,
    onBackFromSearch: () -> Unit,
    onDownloadItemClick: (DownloadedItem) -> Unit,
    onSelectDownloadLibrary: (String) -> Unit,
    onBackFromDownloadLibrary: () -> Unit,
    onRetryDownload: (String) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onClearAllDownloads: () -> Unit,
    onDownloadDetail: (() -> Unit)?,
    onDownloadEpisode: ((EpisodeInfo) -> Unit)?,
    onWifiOnlyDownloadsChanged: ((Boolean) -> Unit)?,
    onSmartDownloadsEnabledChanged: ((Boolean) -> Unit)?,
    onSmartDownloadEpisodesPerShowChanged: ((Int) -> Unit)?,
    onSmartDownloadMaxShowsChanged: ((Int) -> Unit)?,
    onSmartDownloadMaxMoviesChanged: ((Int) -> Unit)?,
    onThemeModeChanged: ((AppThemeMode) -> Unit)?,
    onDynamicColorEnabledChanged: ((Boolean) -> Unit)?,
    onAutoLandscapeVideoChanged: ((Boolean) -> Unit)?,
    onPreferredAudioLanguageChanged: ((String?) -> Unit)?,
    onPreferredSubtitleLanguageChanged: ((String?) -> Unit)?,
    onSubtitleModeChanged: ((SubtitleMode) -> Unit)?,
    onResetPlaybackLanguageOverridesClicked: (() -> Unit)?,
    appVersionName: String?,
    onAutoCheckUpdatesDailyChanged: ((Boolean) -> Unit)?,
    onCheckForUpdateClicked: (() -> Unit)?,
    onDownloadUpdateClicked: (() -> Unit)?,
    onInstallUpdateClicked: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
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
            actions =
                SettingsActions(
                    onSignOutClicked = onSignOutClicked,
                    onChangeServerClicked = onChangeServerClicked,
                    onBackClick = onBackFromProfile,
                    onEditServerClicked = onEditServerClicked ?: {},
                    onEditServerUrlChanged = onEditServerUrlChanged ?: {},
                    onEditLocalUrlChanged = onEditLocalUrlChanged ?: {},
                    onEditAllowCleartextChanged = onEditAllowCleartextChanged ?: {},
                    onSaveServerClicked = onSaveServerClicked ?: {},
                    onCancelEditServerClicked = onCancelEditServerClicked ?: {},
                    onWifiOnlyDownloadsChanged = onWifiOnlyDownloadsChanged ?: {},
                    onSmartDownloadsEnabledChanged = onSmartDownloadsEnabledChanged ?: {},
                    onSmartDownloadEpisodesPerShowChanged = onSmartDownloadEpisodesPerShowChanged ?: {},
                    onSmartDownloadMaxShowsChanged = onSmartDownloadMaxShowsChanged ?: {},
                    onSmartDownloadMaxMoviesChanged = onSmartDownloadMaxMoviesChanged ?: {},
                    onThemeModeChanged = onThemeModeChanged ?: {},
                    onDynamicColorEnabledChanged = onDynamicColorEnabledChanged ?: {},
                    onOpenDownloadsClicked = onOpenDownloads ?: {},
                    onAutoLandscapeVideoChanged = onAutoLandscapeVideoChanged ?: {},
                    onPreferredAudioLanguageChanged = onPreferredAudioLanguageChanged ?: {},
                    onPreferredSubtitleLanguageChanged = onPreferredSubtitleLanguageChanged ?: {},
                    onSubtitleModeChanged = onSubtitleModeChanged ?: {},
                    onResetPlaybackLanguageOverridesClicked = onResetPlaybackLanguageOverridesClicked ?: {},
                    onAutoCheckUpdatesDailyChanged = onAutoCheckUpdatesDailyChanged ?: {},
                    onCheckForUpdateClicked = onCheckForUpdateClicked ?: {},
                    onDownloadUpdateClicked = onDownloadUpdateClicked ?: {},
                    onInstallUpdateClicked = onInstallUpdateClicked ?: {},
                ),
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
