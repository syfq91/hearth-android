package com.hearth.android

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.android.core.api.AppUpdateVariant
import com.hearth.android.core.api.BookRepository
import com.hearth.android.core.api.PlaybackPreferences
import com.hearth.android.core.api.PlaybackPreferencesStore
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.ServerConnectionResult
import com.hearth.android.core.model.formatMediaDisplayTitle
import com.hearth.android.core.ui.input.TriggerKeySynthesizer
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.library.DownloadsViewModel
import com.hearth.android.feature.library.HomeViewModel
import com.hearth.android.feature.library.ItemDetailViewModel
import com.hearth.android.feature.library.LibraryItemsViewModel
import com.hearth.android.feature.library.LibraryListViewModel
import com.hearth.android.feature.library.SearchViewModel
import com.hearth.android.feature.music.LyricsScreen
import com.hearth.android.feature.music.NowPlayingScreen
import com.hearth.android.feature.music.NowPlayingViewModel
import com.hearth.android.feature.reader.BookReaderScreen
import com.hearth.android.feature.reader.ReaderViewModel
import com.hearth.android.feature.settings.AppEntryState
import com.hearth.android.feature.settings.AppSessionViewModel
import com.hearth.android.feature.settings.LoginScreen
import com.hearth.android.feature.settings.LoginViewModel
import com.hearth.android.feature.settings.ServerConnectionScreen
import com.hearth.android.feature.settings.ServerConnectionViewModel
import com.hearth.android.feature.settings.SettingsViewModel
import com.hearth.android.feature.video.VideoPlayerScreen
import com.hearth.android.feature.video.VideoPlayerViewModel
import com.hearth.android.updates.AppUpdateCheckWorker
import com.hearth.android.updates.installUpdateApk
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val triggerSynthesizer = TriggerKeySynthesizer { window.decorView.dispatchKeyEvent(it) }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean =
        triggerSynthesizer.onGenericMotionEvent(ev) || super.dispatchGenericMotionEvent(ev)

    @Inject
    lateinit var playbackPreferencesStore: PlaybackPreferencesStore

    private var isPlayerActive by mutableStateOf(false)
    private var isReaderActive by mutableStateOf(false)
    private var inPipMode by mutableStateOf(false)

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params =
                PictureInPictureParams
                    .Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isPlayerActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
    }

    private fun enterFullscreen(autoLandscape: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val targetOrientation =
            if (autoLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        if (requestedOrientation != targetOrientation) {
            requestedOrientation = targetOrientation
        }
    }

    private fun exitFullscreen() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val playbackPrefs by playbackPreferencesStore.preferences.collectAsStateWithLifecycle(
                initialValue = PlaybackPreferences(),
            )
            val autoLandscapeVideo = playbackPrefs.autoLandscapeVideo
            HearthTheme {
                DisposableEffect(isPlayerActive, isReaderActive, inPipMode, autoLandscapeVideo) {
                    when {
                        isPlayerActive && !inPipMode -> enterFullscreen(autoLandscapeVideo)
                        isReaderActive -> enterFullscreen(autoLandscape = false)
                        else -> exitFullscreen()
                    }
                    onDispose {
                        exitFullscreen()
                    }
                }
                Surface(modifier = Modifier.fillMaxSize()) {
                    val sessionViewModel: AppSessionViewModel = hiltViewModel()
                    val entryState by sessionViewModel.entryState.collectAsStateWithLifecycle()
                    val playerVm: VideoPlayerViewModel = hiltViewModel()
                    val nowPlayingVm: NowPlayingViewModel = hiltViewModel()

                    // Leaving Ready (session expiry or sign-out) must stop
                    // playback so buffered media does not continue over login.
                    LaunchedEffect(entryState) {
                        if (entryState !is AppEntryState.Ready) {
                            playerVm.releasePlayer()
                            nowPlayingVm.releasePlayer()
                        }
                    }

                    when (entryState) {
                        AppEntryState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        AppEntryState.NeedsServer -> {
                            val serverVm: ServerConnectionViewModel = hiltViewModel()
                            val uiState by serverVm.uiState.collectAsStateWithLifecycle()
                            LaunchedEffect(uiState.result) {
                                if (uiState.result is ServerConnectionResult.Success) {
                                    sessionViewModel.onServerConnected()
                                }
                            }
                            ServerConnectionScreen(
                                uiState = uiState,
                                onUrlChanged = serverVm::onUrlChanged,
                                onLocalUrlChanged = serverVm::onLocalUrlChanged,
                                onAllowCleartextChanged = serverVm::onAllowCleartextChanged,
                                onConnectClicked = serverVm::onConnectClicked,
                                modifier = Modifier.safeDrawingPadding(),
                            )
                        }

                        AppEntryState.NeedsAuth -> {
                            val loginVm: LoginViewModel = hiltViewModel()
                            val uiState by loginVm.uiState.collectAsStateWithLifecycle()
                            LoginScreen(
                                uiState = uiState,
                                onUsernameChanged = loginVm::onUsernameChanged,
                                onPasswordChanged = loginVm::onPasswordChanged,
                                onRememberMeChanged = loginVm::onRememberMeChanged,
                                onSignInClicked = loginVm::onSignInClicked,
                                onChangeServerClicked = sessionViewModel::onChangeServerRequested,
                                modifier = Modifier.safeDrawingPadding(),
                            )
                        }

                        is AppEntryState.Ready -> {
                            val settingsVm: SettingsViewModel = hiltViewModel()
                            val settingsState by settingsVm.uiState.collectAsStateWithLifecycle()
                            val libraryVm: LibraryListViewModel = hiltViewModel()
                            val libraryState by libraryVm.uiState.collectAsStateWithLifecycle()
                            val homeVm: HomeViewModel = hiltViewModel()
                            val homeState by homeVm.uiState.collectAsStateWithLifecycle()
                            val itemsVm: LibraryItemsViewModel = hiltViewModel()
                            val itemsState by itemsVm.uiState.collectAsStateWithLifecycle()
                            val detailVm: ItemDetailViewModel = hiltViewModel()
                            val detailState by detailVm.uiState.collectAsStateWithLifecycle()
                            val searchVm: SearchViewModel = hiltViewModel()
                            val searchState by searchVm.uiState.collectAsStateWithLifecycle()
                            val playerState by playerVm.uiState.collectAsStateWithLifecycle()
                            val nowPlayingState by nowPlayingVm.uiState.collectAsStateWithLifecycle()
                            val lyrics = nowPlayingState.lyrics

                            // A track without lyrics must not leave the lyrics
                            // screen (or its "shown" state) lingering.
                            LaunchedEffect(lyrics, nowPlayingState.showLyrics) {
                                if (lyrics == null && nowPlayingState.showLyrics) {
                                    nowPlayingVm.setLyricsVisible(false)
                                }
                            }
                            val readerVm: ReaderViewModel = hiltViewModel()
                            val readerState by readerVm.uiState.collectAsStateWithLifecycle()
                            val downloadsVm: DownloadsViewModel = hiltViewModel()
                            val downloadsState by downloadsVm.uiState.collectAsStateWithLifecycle()
                            var selectedLibraryId by rememberSaveable { mutableStateOf<String?>(null) }
                            var selectedItemId by rememberSaveable { mutableStateOf<String?>(null) }
                            var selectedItemType by rememberSaveable { mutableStateOf<String?>(null) }
                            var showDownloads by rememberSaveable { mutableStateOf(false) }
                            var playingItemId by rememberSaveable { mutableStateOf<String?>(null) }
                            var showNowPlaying by rememberSaveable { mutableStateOf(false) }
                            var readingBookId by rememberSaveable { mutableStateOf<String?>(null) }

                            // Navigation ids are saved across process death, but the
                            // Activity-scoped ViewModels start empty. Restore the detail
                            // route by reloading it, and drop player/reader/now-playing
                            // routes whose ViewModel has no matching state so the app
                            // does not open a blank screen or an empty player.
                            LaunchedEffect(Unit) {
                                val detailId = selectedItemId
                                if (detailId != null) {
                                    val type = selectedItemType?.let { runCatching { MediaItemType.valueOf(it) }.getOrNull() }
                                    if (type != null && detailState.detail?.id != detailId && !detailState.isLoading) {
                                        detailVm.load(detailId, type)
                                    } else if (type == null && detailState.detail?.id != detailId) {
                                        selectedItemId = null
                                    }
                                }
                                val libraryId = selectedLibraryId
                                if (libraryId != null &&
                                    itemsState.library?.id != libraryId &&
                                    !itemsState.isLoading
                                ) {
                                    selectedLibraryId = null
                                }
                                val playingId = playingItemId
                                if (playingId != null &&
                                    playerState.playback.itemId != playingId &&
                                    !playerState.isResolvingStream &&
                                    playerState.resolveError == null
                                ) {
                                    playerVm.releasePlayer()
                                    playingItemId = null
                                }
                                val readingId = readingBookId
                                if (readingId != null &&
                                    readerState.bookId != readingId &&
                                    !readerState.isLoading
                                ) {
                                    readingBookId = null
                                }
                                if (showNowPlaying &&
                                    nowPlayingState.playback.currentTrack == null &&
                                    !nowPlayingState.isLoadingAlbum
                                ) {
                                    showNowPlaying = false
                                }
                            }

                            DisposableEffect(playingItemId) {
                                isPlayerActive = playingItemId != null
                                onDispose {
                                    isPlayerActive = false
                                }
                            }

                            // Pause video when the app is backgrounded without PiP;
                            // otherwise audio would keep playing with no controls.
                            val lifecycleOwner = LocalLifecycleOwner.current
                            val hasActiveVideo = rememberUpdatedState(playingItemId != null)
                            DisposableEffect(lifecycleOwner) {
                                val observer =
                                    LifecycleEventObserver { _, event ->
                                        if (event == Lifecycle.Event.ON_STOP &&
                                            hasActiveVideo.value &&
                                            !inPipMode
                                        ) {
                                            playerVm.pause()
                                        }
                                    }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            DisposableEffect(readingBookId) {
                                isReaderActive = readingBookId != null
                                onDispose {
                                    isReaderActive = false
                                }
                            }

                            if (playingItemId != null) {
                                LaunchedEffect(playerState.playbackCompleted) {
                                    if (playerState.playbackCompleted) {
                                        val finishedId =
                                            playerState.playback.itemId?.takeIf { it.isNotBlank() } ?: playingItemId
                                        if (finishedId != null) {
                                            homeVm.removeFromContinueWatching(finishedId)
                                        }
                                        playerVm.releasePlayer()
                                        playingItemId = null
                                        homeVm.refresh()
                                    }
                                }
                                BackHandler {
                                    if (playerState.playback.hasEnded || playerState.playbackCompleted) {
                                        val finishedId =
                                            playerState.playback.itemId?.takeIf { it.isNotBlank() } ?: playingItemId
                                        if (finishedId != null) {
                                            homeVm.removeFromContinueWatching(finishedId)
                                        }
                                    }
                                    playerVm.releasePlayer()
                                    playingItemId = null
                                    homeVm.refresh()
                                }
                                VideoPlayerScreen(
                                    uiState = playerState,
                                    playerProvider = playerVm::acquirePlayer,
                                    onBackClick = {
                                        if (playerState.playback.hasEnded || playerState.playbackCompleted) {
                                            val finishedId =
                                                playerState.playback.itemId?.takeIf { it.isNotBlank() } ?: playingItemId
                                            if (finishedId != null) {
                                                homeVm.removeFromContinueWatching(finishedId)
                                            }
                                        }
                                        playerVm.releasePlayer()
                                        playingItemId = null
                                        homeVm.refresh()
                                    },
                                    onTogglePlayPause = playerVm::togglePlayPause,
                                    onSeekTo = playerVm::seekTo,
                                    onRetryClick = playerVm::retry,
                                    onSelectAudioTrack = playerVm::selectAudioTrack,
                                    onSelectSubtitleTrack = playerVm::selectSubtitleTrack,
                                    onSelectQuality = playerVm::changeQuality,
                                    onAttachSubtitleView = playerVm::attachSubtitleView,
                                    onPlayNextEpisode = playerVm::playNextEpisode,
                                    onPlayPreviousEpisode = playerVm::playPreviousEpisode,
                                    onDismissNextEpisode = playerVm::dismissNextEpisode,
                                    onSkipPreviousChapter = playerVm::skipToPreviousChapter,
                                    onSkipNextChapter = playerVm::skipToNextChapter,
                                    onSkipCredits = playerVm::skipCredits,
                                    onDismissCredits = playerVm::dismissCreditsSkip,
                                    onSkipSegment = playerVm::skipActiveSegment,
                                    isInPictureInPicture = inPipMode,
                                    onEnterPictureInPicture =
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            ::enterPip
                                        } else {
                                            null
                                        },
                                )
                            } else if (readingBookId != null) {
                                BackHandler {
                                    val closedBookId = readingBookId
                                    if (closedBookId != null &&
                                        readerState.currentPercentage >= BookRepository.COMPLETED_PERCENTAGE_THRESHOLD
                                    ) {
                                        homeVm.removeFromContinueReading(closedBookId)
                                    }
                                    readerVm.closeBook { homeVm.refresh() }
                                    readingBookId = null
                                }
                                BookReaderScreen(
                                    uiState = readerState,
                                    onBackClick = {
                                        val closedBookId = readingBookId
                                        if (closedBookId != null &&
                                            readerState.currentPercentage >= BookRepository.COMPLETED_PERCENTAGE_THRESHOLD
                                        ) {
                                            homeVm.removeFromContinueReading(closedBookId)
                                        }
                                        readerVm.closeBook { homeVm.refresh() }
                                        readingBookId = null
                                    },
                                    onRetryClick = readerVm::retry,
                                    onToggleControls = readerVm::toggleControls,
                                    onShowTocChange = readerVm::setShowToc,
                                    onShowSettingsChange = readerVm::setShowSettings,
                                    onThemeSelected = readerVm::setTheme,
                                    onAdjustFontSize = readerVm::adjustFontSize,
                                    onPageTurnModeSelected = readerVm::setPageTurnMode,
                                    onLocationChanged = readerVm::onLocationChanged,
                                    onComicReadingDirectionSelected = readerVm::setComicReadingDirection,
                                    onFontFamilySelected = readerVm::setFontFamily,
                                    onComicPageChanged = readerVm::onComicPageChanged,
                                    onComicJumpToPage = readerVm::jumpToComicPage,
                                    onFontSizePercentSelected = readerVm::setFontSizePercent,
                                    onReaderOrientationSelected = readerVm::setReaderOrientation,
                                    comicPageUrlProvider = { id, page -> readerVm.comicPageUrl(id, page) },
                                    okHttpClientProvider = readerVm::authenticatedOkHttpClient,
                                )
                            } else if (showNowPlaying) {
                                BackHandler { showNowPlaying = false }
                                NowPlayingScreen(
                                    uiState = nowPlayingState,
                                    onCollapseClick = { showNowPlaying = false },
                                    onCloseClick = {
                                        nowPlayingVm.releasePlayer()
                                        showNowPlaying = false
                                    },
                                    onTogglePlayPause = nowPlayingVm::togglePlayPause,
                                    onNext = nowPlayingVm::next,
                                    onPrevious = nowPlayingVm::previous,
                                    onSeekTo = nowPlayingVm::seekTo,
                                    onToggleShuffle = nowPlayingVm::toggleShuffle,
                                    onCycleRepeat = nowPlayingVm::cycleRepeatMode,
                                    onMoveInQueue = { from, to -> nowPlayingVm.moveInQueue(from, to) },
                                    onRemoveFromQueue = nowPlayingVm::removeFromQueue,
                                    onTrackClick = nowPlayingVm::playTrackAt,
                                    onRetryClick = nowPlayingVm::retryLastAlbum,
                                    onToggleLyrics = {
                                        nowPlayingVm.setLyricsVisible(true)
                                        showNowPlaying = false
                                    },
                                    onToggleFavorite = nowPlayingVm::toggleFavorite,
                                    modifier = Modifier.safeDrawingPadding(),
                                )
                            } else if (nowPlayingState.showLyrics && lyrics != null) {
                                BackHandler { nowPlayingVm.setLyricsVisible(false) }
                                LyricsScreen(
                                    lyrics = lyrics,
                                    playback = nowPlayingState.playback,
                                    onClose = { nowPlayingVm.setLyricsVisible(false) },
                                    onClosePlayerClick = {
                                        nowPlayingVm.releasePlayer()
                                        showNowPlaying = false
                                    },
                                    onSeekToLine = nowPlayingVm::seekTo,
                                    onTogglePlayPause = nowPlayingVm::togglePlayPause,
                                    onNext = nowPlayingVm::next,
                                    onExpandPlayer = {
                                        nowPlayingVm.setLyricsVisible(false)
                                        showNowPlaying = true
                                    },
                                    modifier = Modifier.safeDrawingPadding(),
                                )
                            } else {
                                HearthMobileShell(
                                    widthSizeClass = windowSizeClass.widthSizeClass,
                                    settingsUiState = settingsState,
                                    onSignOutClicked = settingsVm::onSignOutClicked,
                                    onChangeServerClicked = settingsVm::onChangeServerClicked,
                                    onEditServerClicked = settingsVm::onEditServerClicked,
                                    onEditServerUrlChanged = settingsVm::onEditServerUrlChanged,
                                    onEditLocalUrlChanged = settingsVm::onEditLocalUrlChanged,
                                    onEditAllowCleartextChanged = settingsVm::onEditAllowCleartextChanged,
                                    onSaveServerClicked = settingsVm::onSaveServerClicked,
                                    onCancelEditServerClicked = settingsVm::onCancelEditServerClicked,
                                    homeUiState = homeState,
                                    libraryListUiState = libraryState,
                                    libraryItemsUiState = itemsState,
                                    itemDetailUiState = detailState,
                                    searchUiState = searchState,
                                    selectedLibraryId = selectedLibraryId,
                                    selectedItemId = selectedItemId,
                                    onLibraryClick = { library ->
                                        selectedLibraryId = library.id
                                        itemsVm.openLibrary(
                                            library = library,
                                            browseByFolder = library.type == LibraryType.BOOK,
                                        )
                                    },
                                    onBackFromLibraryItems = {
                                        if (!itemsVm.navigateUp()) {
                                            selectedLibraryId = null
                                        }
                                    },
                                    onLoadMoreLibraryItems = itemsVm::loadNextPage,
                                    onRetryLibraryItemsClick = itemsVm::refresh,
                                    onLibraryFolderClick = itemsVm::openFolder,
                                    onItemClick = { item ->
                                        val trackAlbumId = item.albumId
                                        if (item.type == MediaItemType.TRACK && trackAlbumId != null) {
                                            nowPlayingVm.playAlbum(trackAlbumId, item.id)
                                            showNowPlaying = true
                                        } else {
                                            selectedItemId = item.id
                                            selectedItemType = item.type.name
                                            detailVm.load(item.id, item.type)
                                        }
                                    },
                                    onBackFromDetail = { selectedItemId = null },
                                    onSeasonSelected = detailVm::selectSeason,
                                    onSelectAudioTrack = detailVm::selectAudioTrack,
                                    onSelectSubtitleTrack = detailVm::selectSubtitleTrack,
                                    onToggleFavorite = { detailVm.toggleFavorite { homeVm.refresh() } },
                                    onToggleWatched = {
                                        val detail = detailState.detail
                                        if (detail != null) {
                                            val markingWatched =
                                                when (detail) {
                                                    is MediaDetail.Movie -> !detail.watched
                                                    is MediaDetail.Series -> !detail.watched
                                                    is MediaDetail.Book -> !detail.watched
                                                    is MediaDetail.Album -> false
                                                }
                                            if (markingWatched) {
                                                if (detail is MediaDetail.Book) {
                                                    homeVm.removeFromContinueReading(detail.id)
                                                } else {
                                                    homeVm.removeFromContinueWatching(detail.id)
                                                }
                                            }
                                        }
                                        detailVm.toggleWatched { homeVm.refresh() }
                                    },
                                    onPlayAlbum = { albumId, trackId ->
                                        nowPlayingVm.playAlbum(albumId, trackId)
                                        showNowPlaying = true
                                    },
                                    onPlayClick = { itemId, title ->
                                        playingItemId = itemId
                                        val selection =
                                            detailState.activeTrackSelection?.takeIf { detailState.detail?.id == itemId }
                                        playerVm.openItem(
                                            itemId = itemId,
                                            title = title,
                                            initialTrackSelection = selection,
                                        )
                                    },
                                    onPlayFromStartClick = { itemId, title ->
                                        playingItemId = itemId
                                        val selection =
                                            detailState.activeTrackSelection?.takeIf { detailState.detail?.id == itemId }
                                        playerVm.openItem(
                                            itemId = itemId,
                                            title = title,
                                            startFromBeginning = true,
                                            initialTrackSelection = selection,
                                        )
                                    },
                                    onReadBook = { bookId, title, formats ->
                                        readingBookId = bookId
                                        readerVm.openBook(bookId, title, formats)
                                    },
                                    onRetryDetailClick = detailVm::retry,
                                    onRetryEpisodesClick = detailVm::retryEpisodes,
                                    onRetryLibrariesClick = libraryVm::refresh,
                                    onRetryHomeClick = homeVm::refresh,
                                    onSearchQueryChanged = searchVm::onQueryChanged,
                                    onSearchSubmitted = searchVm::onSearchSubmitted,
                                    nowPlaying = nowPlayingState.playback,
                                    onExpandNowPlaying = { showNowPlaying = true },
                                    onMusicPlaybackStarted = { showNowPlaying = true },
                                    onMiniPlayerToggle = nowPlayingVm::togglePlayPause,
                                    onMiniPlayerNext = nowPlayingVm::next,
                                    hasLyrics = lyrics != null,
                                    onShowLyrics = { nowPlayingVm.setLyricsVisible(true) },
                                    downloadsUiState = downloadsState,
                                    showDownloads = showDownloads,
                                    onOpenDownloads = { showDownloads = true },
                                    onBackFromDownloads = { showDownloads = false },
                                    onDownloadItemClick = { downloaded ->
                                        when (downloaded.mediaType) {
                                            DownloadMediaType.VIDEO -> {
                                                playingItemId = downloaded.itemId
                                                playerVm.openItem(
                                                    downloaded.itemId,
                                                    formatMediaDisplayTitle(
                                                        downloaded.title,
                                                        downloaded.seriesTitle,
                                                        downloaded.seasonNumber,
                                                        downloaded.episodeNumber,
                                                    ),
                                                )
                                            }
                                            DownloadMediaType.MUSIC_TRACK -> {
                                                val tracks =
                                                    downloadsState.musicTracks
                                                        .filter { it.isCompleted }
                                                        .map { item ->
                                                            MusicTrack(
                                                                id = item.itemId,
                                                                title = item.title,
                                                                artistName = item.subtitle,
                                                                albumId = item.parentId.orEmpty(),
                                                                albumTitle = item.subtitle,
                                                                trackNumber = 1,
                                                                durationMs = item.durationMs,
                                                                lyrics = item.lyrics,
                                                                streamUrl =
                                                                    java.io
                                                                        .File(item.localFilePath)
                                                                        .toURI()
                                                                        .toString(),
                                                                artworkUrl =
                                                                    item.localArtworkPath
                                                                        ?.takeIf {
                                                                            java.io
                                                                                .File(it)
                                                                                .exists()
                                                                        }?.let { path ->
                                                                            val raw =
                                                                                java.io
                                                                                    .File(path)
                                                                                    .toURI()
                                                                                    .toString()
                                                                            if (raw.startsWith("file:///")) {
                                                                                raw
                                                                            } else {
                                                                                raw.replaceFirst("file:/", "file:///")
                                                                            }
                                                                        }
                                                                        ?: item.remoteArtworkUrl,
                                                            )
                                                        }
                                                nowPlayingVm.playOfflineTracks(tracks, downloaded.itemId)
                                                showNowPlaying = true
                                            }
                                            DownloadMediaType.BOOK -> {
                                                readingBookId = downloaded.itemId
                                                readerVm.openBook(
                                                    downloaded.itemId,
                                                    downloaded.title,
                                                    listOfNotNull(downloaded.format),
                                                )
                                            }
                                        }
                                    },
                                    onRetryDownload = downloadsVm::retry,
                                    onDeleteDownload = downloadsVm::delete,
                                    onClearAllDownloads = downloadsVm::clearAll,
                                    onDownloadDetail = {
                                        requestNotificationPermissionIfNeeded()
                                        detailVm.downloadDetail()
                                    },
                                    onDownloadEpisode = { episode ->
                                        requestNotificationPermissionIfNeeded()
                                        detailVm.downloadEpisode(episode)
                                    },
                                    onWifiOnlyDownloadsChanged = settingsVm::onWifiOnlyDownloadsChanged,
                                    onAutoLandscapeVideoChanged = settingsVm::onAutoLandscapeVideoChanged,
                                    onPreferredAudioLanguageChanged = settingsVm::onPreferredAudioLanguageChanged,
                                    onPreferredSubtitleLanguageChanged = settingsVm::onPreferredSubtitleLanguageChanged,
                                    onSubtitleModeChanged = settingsVm::onSubtitleModeChanged,
                                    onResetPlaybackLanguageOverridesClicked = settingsVm::onResetPlaybackLanguageOverridesClicked,
                                    appVersionName =
                                        runCatching {
                                            packageManager.getPackageInfo(packageName, 0).versionName
                                        }.getOrNull(),
                                    onAutoCheckUpdatesDailyChanged = { enabled ->
                                        settingsVm.onAutoCheckUpdatesDailyChanged(enabled)
                                        AppUpdateCheckWorker.setEnabled(applicationContext, enabled)
                                    },
                                    onCheckForUpdateClicked = {
                                        val currentVersion =
                                            runCatching {
                                                packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
                                            }.getOrDefault("")
                                        settingsVm.onCheckForUpdateClicked(
                                            currentVersion = currentVersion,
                                            variant = AppUpdateVariant.MOBILE,
                                            supportedAbis = Build.SUPPORTED_ABIS.toList(),
                                        )
                                    },
                                    onDownloadUpdateClicked = {
                                        settingsVm.onDownloadUpdateClicked(File(cacheDir, "updates"))
                                    },
                                    onInstallUpdateClicked = { apkPath ->
                                        installUpdateApk(this@MainActivity, apkPath)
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
