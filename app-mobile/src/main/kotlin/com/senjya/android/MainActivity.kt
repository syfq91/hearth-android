package com.senjya.android

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.senjya.android.core.api.AppThemeMode
import com.senjya.android.core.api.AppUpdateVariant
import com.senjya.android.core.api.BookRepository
import com.senjya.android.core.api.PlaybackPreferences
import com.senjya.android.core.api.PlaybackPreferencesStore
import com.senjya.android.core.api.ThemePreferencesStore
import com.senjya.android.core.api.installUpdateApk
import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicArtist
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.ParsedLyrics
import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.core.model.formatMediaDisplayTitle
import com.senjya.android.core.model.toOfflineMusicTrack
import com.senjya.android.core.player.finishVideoPlayback
import com.senjya.android.core.ui.components.SenjyaLogo
import com.senjya.android.core.ui.components.SenjyaLogoLayout
import com.senjya.android.core.ui.input.TriggerKeySynthesizer
import com.senjya.android.core.ui.theme.SenjyaTheme
import com.senjya.android.feature.library.DownloadsViewModel
import com.senjya.android.feature.library.HomeUiState
import com.senjya.android.feature.library.HomeViewModel
import com.senjya.android.feature.library.ItemDetailViewModel
import com.senjya.android.feature.library.LibraryItemsViewModel
import com.senjya.android.feature.library.LibraryListUiState
import com.senjya.android.feature.library.LibraryListViewModel
import com.senjya.android.feature.library.SearchViewModel
import com.senjya.android.feature.music.LyricsScreen
import com.senjya.android.feature.music.MiniPlayer
import com.senjya.android.feature.music.MusicBrowseViewModel
import com.senjya.android.feature.music.NowPlayingScreen
import com.senjya.android.feature.music.NowPlayingUiState
import com.senjya.android.feature.music.NowPlayingViewModel
import com.senjya.android.feature.reader.BookReaderScreen
import com.senjya.android.feature.reader.ReaderViewModel
import com.senjya.android.feature.settings.AppEntryState
import com.senjya.android.feature.settings.AppSessionViewModel
import com.senjya.android.feature.settings.AppUpdateDialog
import com.senjya.android.feature.settings.LoginScreen
import com.senjya.android.feature.settings.LoginViewModel
import com.senjya.android.feature.settings.ServerConnectionScreen
import com.senjya.android.feature.settings.ServerConnectionViewModel
import com.senjya.android.feature.settings.SettingsActions
import com.senjya.android.feature.settings.SettingsViewModel
import com.senjya.android.feature.video.VideoPlayerScreen
import com.senjya.android.feature.video.VideoPlayerViewModel
import com.senjya.android.updates.AppUpdateCheckWorker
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

    @Inject
    lateinit var themePreferencesStore: ThemePreferencesStore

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
                    .apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            setAutoEnterEnabled(true)
                        }
                        val view = window.decorView
                        if (view.width > 0 && view.height > 0) {
                            setSourceRectHint(Rect(0, 0, view.width, view.height))
                        }
                    }.build()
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
            val themeMode by themePreferencesStore.themeMode.collectAsStateWithLifecycle(
                initialValue = AppThemeMode.SYSTEM,
            )
            val dynamicColorEnabled by themePreferencesStore.dynamicColor.collectAsStateWithLifecycle(
                initialValue = false,
            )
            val systemDark = isSystemInDarkTheme()
            val darkTheme =
                when (themeMode) {
                    AppThemeMode.SYSTEM -> systemDark
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.DARK -> true
                }
            val autoLandscapeVideo = playbackPrefs.autoLandscapeVideo
            SenjyaTheme(darkTheme = darkTheme, dynamicColor = dynamicColorEnabled) {
                DisposableEffect(darkTheme) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                    onDispose {}
                }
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
                                SenjyaLogo(layout = SenjyaLogoLayout.STACKED, markSize = 80.dp)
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
                            val appVersionName =
                                remember {
                                    runCatching {
                                        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
                                    }.getOrDefault("")
                                }
                            LaunchedEffect(Unit) {
                                settingsVm.onAppStartedCheckForUpdate(
                                    currentVersion = appVersionName,
                                    variant = AppUpdateVariant.MOBILE,
                                    supportedAbis = Build.SUPPORTED_ABIS.toList(),
                                )
                            }
                            val libraryVm: LibraryListViewModel = hiltViewModel()
                            val libraryState by libraryVm.uiState.collectAsStateWithLifecycle()
                            val homeVm: HomeViewModel = hiltViewModel()
                            val homeState by homeVm.uiState.collectAsStateWithLifecycle()
                            val isReconnecting by sessionViewModel.isReconnecting.collectAsStateWithLifecycle()
                            val itemsVm: LibraryItemsViewModel = hiltViewModel()
                            val itemsState by itemsVm.uiState.collectAsStateWithLifecycle()
                            val detailVm: ItemDetailViewModel = hiltViewModel()
                            val detailState by detailVm.uiState.collectAsStateWithLifecycle()
                            val searchVm: SearchViewModel = hiltViewModel()
                            val searchState by searchVm.uiState.collectAsStateWithLifecycle()
                            val musicVm: MusicBrowseViewModel = hiltViewModel()
                            val playerState by playerVm.uiState.collectAsStateWithLifecycle()
                            val nowPlayingState by nowPlayingVm.uiState.collectAsStateWithLifecycle()
                            val lyrics = nowPlayingState.lyrics
                            val readerVm: ReaderViewModel = hiltViewModel()
                            val readerState by readerVm.uiState.collectAsStateWithLifecycle()
                            val downloadsVm: DownloadsViewModel = hiltViewModel()
                            val downloadsState by downloadsVm.uiState.collectAsStateWithLifecycle()
                            val navigation =
                                rememberSaveable(saver = MobileNavigationState.Saver) { MobileNavigationState() }
                            var selectedLibraryId by navigation.selectedLibraryIdState
                            var selectedItemId by navigation.selectedItemIdState
                            var selectedItemType by navigation.selectedItemTypeState
                            var showDownloads by navigation.showDownloadsState
                            var playingItemId by navigation.playingItemIdState
                            var showNowPlaying by navigation.showNowPlayingState
                            var readingBookId by navigation.readingBookIdState
                            val isMediaActive = playingItemId != null || readingBookId != null
                            if (settingsState.showUpdateDialog && !isMediaActive) {
                                AppUpdateDialog(
                                    updateStatus = settingsState.updateStatus,
                                    onDownloadClicked = {
                                        settingsVm.onDownloadUpdateClicked(File(cacheDir, "updates"))
                                    },
                                    onInstallClicked = { apkPath ->
                                        installUpdateApk(this@MainActivity, apkPath)
                                    },
                                    onDismiss = settingsVm::onDismissUpdateDialog,
                                )
                            }

                            // Keep lyrics open while the next track's lyrics load;
                            // if the track has no lyrics, return to the full player
                            // instead of minimizing.
                            LaunchedEffect(
                                lyrics,
                                nowPlayingState.showLyrics,
                                nowPlayingState.isLoadingLyrics,
                                nowPlayingState.playback.currentTrack,
                            ) {
                                if (nowPlayingState.showLyrics && lyrics == null && !nowPlayingState.isLoadingLyrics) {
                                    nowPlayingVm.setLyricsVisible(false)
                                    if (nowPlayingState.playback.currentTrack != null) {
                                        showNowPlaying = true
                                    }
                                }
                            }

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

                            val openMusicArtist: (String, String?) -> Unit = { artistId, artistName ->
                                val musicLibrary =
                                    (libraryState as? LibraryListUiState.Loaded)
                                        ?.libraries
                                        ?.firstOrNull { it.type == LibraryType.MUSIC }
                                if (musicLibrary != null) {
                                    showNowPlaying = false
                                    selectedItemId = null
                                    selectedLibraryId = musicLibrary.id
                                    musicVm.openArtist(
                                        library = musicLibrary,
                                        artist =
                                            MusicArtist(
                                                id = artistId,
                                                name = artistName.orEmpty(),
                                                albumCount = 0,
                                                trackCount = 0,
                                            ),
                                    )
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
                            // On resume after an idle gap, evict stale sockets,
                            // warm the endpoint, and refresh Home shelves.
                            val lifecycleOwner = LocalLifecycleOwner.current
                            val hasActiveVideo = rememberUpdatedState(playingItemId != null)
                            DisposableEffect(lifecycleOwner) {
                                val observer =
                                    LifecycleEventObserver { _, event ->
                                        when (event) {
                                            Lifecycle.Event.ON_START -> {
                                                if (sessionViewModel.onAppStarted()) {
                                                    homeVm.refresh()
                                                }
                                                settingsVm.onAppStartedCheckForUpdate(
                                                    currentVersion = appVersionName,
                                                    variant = AppUpdateVariant.MOBILE,
                                                    supportedAbis = Build.SUPPORTED_ABIS.toList(),
                                                )
                                            }
                                            Lifecycle.Event.ON_STOP -> {
                                                sessionViewModel.onAppStopped()
                                                if (hasActiveVideo.value && !inPipMode) {
                                                    playerVm.pause()
                                                }
                                            }
                                            else -> Unit
                                        }
                                    }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            val showingLyricsOverlay =
                                nowPlayingState.showLyrics && (lyrics != null || nowPlayingState.isLoadingLyrics)
                            val showingNowPlayingOverlay =
                                showNowPlaying || showingLyricsOverlay
                            DisposableEffect(readingBookId, showingNowPlayingOverlay) {
                                isReaderActive = readingBookId != null && !showingNowPlayingOverlay
                                onDispose {
                                    isReaderActive = false
                                }
                            }

                            fun finishVideo() {
                                finishVideoPlayback(
                                    hasEnded = playerState.playback.hasEnded,
                                    playbackCompleted = playerState.playbackCompleted,
                                    playbackItemId = playerState.playback.itemId,
                                    fallbackItemId = playingItemId,
                                    onFinished = homeVm::removeFromContinueWatching,
                                    releasePlayer = playerVm::releasePlayer,
                                    onRefreshHome = homeVm::refresh,
                                )
                                playingItemId = null
                            }

                            fun closeReader() {
                                val closedBookId = readingBookId
                                if (closedBookId != null &&
                                    readerState.currentPercentage >= BookRepository.COMPLETED_PERCENTAGE_THRESHOLD
                                ) {
                                    homeVm.removeFromContinueReading(closedBookId)
                                }
                                readerVm.closeBook { homeVm.refresh() }
                                readingBookId = null
                            }

                            if (playingItemId != null) {
                                LaunchedEffect(playerState.playbackCompleted) {
                                    if (playerState.playbackCompleted) {
                                        finishVideo()
                                    }
                                }
                                BackHandler { finishVideo() }
                                SenjyaTheme(darkTheme = true) {
                                    VideoPlayerScreen(
                                        uiState = playerState,
                                        playerProvider = playerVm::acquirePlayer,
                                        onBackClick = { finishVideo() },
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
                                }
                            } else if (readingBookId != null) {
                                BackHandler { closeReader() }
                                Box(modifier = Modifier.fillMaxSize()) {
                                    BookReaderScreen(
                                        uiState = readerState,
                                        onBackClick = { closeReader() },
                                        onRetryClick = readerVm::retry,
                                        onToggleControls = readerVm::toggleControls,
                                        onShowTocChange = readerVm::setShowToc,
                                        onShowSettingsChange = readerVm::setShowSettings,
                                        onThemeSelected = readerVm::setTheme,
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
                                        bottomControls =
                                            nowPlayingState.playback.currentTrack?.let {
                                                {
                                                    MiniPlayer(
                                                        playback = nowPlayingState.playback,
                                                        onExpand = { showNowPlaying = true },
                                                        onTogglePlayPause = nowPlayingVm::togglePlayPause,
                                                        onNext = nowPlayingVm::next,
                                                        hasLyrics = lyrics != null,
                                                        onShowLyrics = { nowPlayingVm.setLyricsVisible(true) },
                                                        modifier =
                                                            Modifier.windowInsetsPadding(
                                                                WindowInsets.safeDrawing.only(
                                                                    WindowInsetsSides.Bottom,
                                                                ),
                                                            ),
                                                    )
                                                }
                                            },
                                    )
                                    if (showNowPlaying) {
                                        BackHandler { showNowPlaying = false }
                                        Surface(modifier = Modifier.fillMaxSize()) {
                                            MobileNowPlayingOverlay(
                                                uiState = nowPlayingState,
                                                nowPlayingVm = nowPlayingVm,
                                                onCollapseClick = { showNowPlaying = false },
                                                onCloseClick = {
                                                    nowPlayingVm.releasePlayer()
                                                    showNowPlaying = false
                                                },
                                                onToggleLyrics = {
                                                    nowPlayingVm.setLyricsVisible(true)
                                                    showNowPlaying = false
                                                },
                                                onArtistClick = { artistId, artistName ->
                                                    closeReader()
                                                    openMusicArtist(artistId, artistName)
                                                },
                                                modifier = Modifier.safeDrawingPadding(),
                                            )
                                        }
                                    } else if (showingLyricsOverlay) {
                                        BackHandler { nowPlayingVm.setLyricsVisible(false) }
                                        Surface(modifier = Modifier.fillMaxSize()) {
                                            MobileLyricsOverlay(
                                                lyrics = lyrics,
                                                playback = nowPlayingState.playback,
                                                nowPlayingVm = nowPlayingVm,
                                                onClose = { nowPlayingVm.setLyricsVisible(false) },
                                                onClosePlayerClick = {
                                                    nowPlayingVm.releasePlayer()
                                                    showNowPlaying = false
                                                },
                                                onExpandPlayer = {
                                                    nowPlayingVm.setLyricsVisible(false)
                                                    showNowPlaying = true
                                                },
                                                modifier = Modifier.safeDrawingPadding(),
                                            )
                                        }
                                    }
                                }
                            } else if (showNowPlaying) {
                                BackHandler { showNowPlaying = false }
                                MobileNowPlayingOverlay(
                                    uiState = nowPlayingState,
                                    nowPlayingVm = nowPlayingVm,
                                    onCollapseClick = { showNowPlaying = false },
                                    onCloseClick = {
                                        nowPlayingVm.releasePlayer()
                                        showNowPlaying = false
                                    },
                                    onToggleLyrics = {
                                        nowPlayingVm.setLyricsVisible(true)
                                        showNowPlaying = false
                                    },
                                    onArtistClick = openMusicArtist,
                                    modifier = Modifier.safeDrawingPadding(),
                                )
                            } else if (showingLyricsOverlay) {
                                BackHandler { nowPlayingVm.setLyricsVisible(false) }
                                MobileLyricsOverlay(
                                    lyrics = lyrics,
                                    playback = nowPlayingState.playback,
                                    nowPlayingVm = nowPlayingVm,
                                    onClose = { nowPlayingVm.setLyricsVisible(false) },
                                    onClosePlayerClick = {
                                        nowPlayingVm.releasePlayer()
                                        showNowPlaying = false
                                    },
                                    onExpandPlayer = {
                                        nowPlayingVm.setLyricsVisible(false)
                                        showNowPlaying = true
                                    },
                                    modifier = Modifier.safeDrawingPadding(),
                                )
                            } else {
                                SenjyaMobileShell(
                                    widthSizeClass = windowSizeClass.widthSizeClass,
                                    state =
                                        MobileShellState(
                                            settingsUiState = settingsState,
                                            homeUiState = homeState,
                                            libraryListUiState = libraryState,
                                            libraryItemsUiState = itemsState,
                                            itemDetailUiState = detailState,
                                            searchUiState = searchState,
                                            selectedLibraryId = selectedLibraryId,
                                            selectedItemId = selectedItemId,
                                            nowPlaying = nowPlayingState.playback,
                                            hasLyrics = lyrics != null,
                                            downloadsUiState = downloadsState,
                                            showDownloads = showDownloads,
                                            appVersionName =
                                                runCatching {
                                                    packageManager.getPackageInfo(packageName, 0).versionName
                                                }.getOrNull(),
                                        ),
                                    actions =
                                        MobileShellActions(
                                            settings =
                                                SettingsActions(
                                                    onSignOutClicked = settingsVm::onSignOutClicked,
                                                    onChangeServerClicked = settingsVm::onChangeServerClicked,
                                                    onEditServerClicked = settingsVm::onEditServerClicked,
                                                    onEditServerUrlChanged = settingsVm::onEditServerUrlChanged,
                                                    onEditLocalUrlChanged = settingsVm::onEditLocalUrlChanged,
                                                    onEditAllowCleartextChanged = settingsVm::onEditAllowCleartextChanged,
                                                    onSaveServerClicked = settingsVm::onSaveServerClicked,
                                                    onCancelEditServerClicked = settingsVm::onCancelEditServerClicked,
                                                    onOpenDownloadsClicked = { showDownloads = true },
                                                    onWifiOnlyDownloadsChanged = settingsVm::onWifiOnlyDownloadsChanged,
                                                    onSmartDownloadsEnabledChanged = settingsVm::onSmartDownloadsEnabledChanged,
                                                    onSmartDownloadEpisodesPerShowChanged =
                                                        settingsVm::onSmartDownloadEpisodesPerShowChanged,
                                                    onSmartDownloadMaxShowsChanged = settingsVm::onSmartDownloadMaxShowsChanged,
                                                    onSmartDownloadMaxMoviesChanged = settingsVm::onSmartDownloadMaxMoviesChanged,
                                                    onThemeModeChanged = settingsVm::onThemeModeChanged,
                                                    onDynamicColorEnabledChanged = settingsVm::onDynamicColorEnabledChanged,
                                                    onAutoLandscapeVideoChanged = settingsVm::onAutoLandscapeVideoChanged,
                                                    onPreferredAudioLanguageChanged = settingsVm::onPreferredAudioLanguageChanged,
                                                    onPreferredSubtitleLanguageChanged = settingsVm::onPreferredSubtitleLanguageChanged,
                                                    onSubtitleModeChanged = settingsVm::onSubtitleModeChanged,
                                                    onResetPlaybackLanguageOverridesClicked =
                                                        settingsVm::onResetPlaybackLanguageOverridesClicked,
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
                                                ),
                                            onLibraryClick = { library ->
                                                selectedLibraryId = library.id
                                                itemsVm.openLibrary(library = library)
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
                                                detailVm.toggleWatchedFromDetail(
                                                    onMarkedWatched = { detail ->
                                                        if (detail is MediaDetail.Book) {
                                                            homeVm.removeFromContinueReading(detail.id)
                                                        } else {
                                                            homeVm.removeFromContinueWatching(detail.id)
                                                        }
                                                    },
                                                    onUpdated = { homeVm.refresh() },
                                                )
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
                                            onExpandNowPlaying = { showNowPlaying = true },
                                            onMusicPlaybackStarted = { showNowPlaying = true },
                                            onPlayNextTrack = nowPlayingVm::addNext,
                                            onAddTrackToQueue = { track -> nowPlayingVm.addToEnd(listOf(track)) },
                                            onMiniPlayerToggle = nowPlayingVm::togglePlayPause,
                                            onMiniPlayerNext = nowPlayingVm::next,
                                            onShowLyrics = { nowPlayingVm.setLyricsVisible(true) },
                                            onBackFromDownloads = {
                                                downloadsVm.clearSelectedLibrary()
                                                showDownloads = false
                                            },
                                            onSelectDownloadLibrary = downloadsVm::selectLibrary,
                                            onBackFromDownloadLibrary = downloadsVm::clearSelectedLibrary,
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
                                                                .map { it.toOfflineMusicTrack() }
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
                                        ),
                                )
                            }
                            val isHomeRefreshing = (homeState as? HomeUiState.Loaded)?.isRefreshing == true
                            val showTopLoadingBar =
                                (isHomeRefreshing || isReconnecting) &&
                                    playingItemId == null &&
                                    readingBookId == null
                            if (showTopLoadingBar) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    LinearProgressIndicator(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .statusBarsPadding()
                                                .align(Alignment.TopCenter),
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
private fun MobileNowPlayingOverlay(
    uiState: NowPlayingUiState,
    nowPlayingVm: NowPlayingViewModel,
    onCollapseClick: () -> Unit,
    onCloseClick: () -> Unit,
    onToggleLyrics: () -> Unit,
    onArtistClick: (String, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    NowPlayingScreen(
        uiState = uiState,
        onCollapseClick = onCollapseClick,
        onCloseClick = onCloseClick,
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
        onToggleLyrics = onToggleLyrics,
        onToggleFavorite = nowPlayingVm::toggleFavorite,
        onArtistClick = onArtistClick,
        modifier = modifier,
    )
}

@Composable
private fun MobileLyricsOverlay(
    lyrics: ParsedLyrics?,
    playback: MusicPlaybackState,
    nowPlayingVm: NowPlayingViewModel,
    onClose: () -> Unit,
    onClosePlayerClick: () -> Unit,
    onExpandPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LyricsScreen(
        lyrics = lyrics,
        playback = playback,
        onClose = onClose,
        onClosePlayerClick = onClosePlayerClick,
        onSeekToLine = nowPlayingVm::seekTo,
        onTogglePlayPause = nowPlayingVm::togglePlayPause,
        onNext = nowPlayingVm::next,
        onExpandPlayer = onExpandPlayer,
        modifier = modifier,
    )
}
