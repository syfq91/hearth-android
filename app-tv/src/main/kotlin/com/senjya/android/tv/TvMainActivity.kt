package com.senjya.android.tv

import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme
import com.senjya.android.core.api.AppUpdateVariant
import com.senjya.android.core.api.installUpdateApk
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.core.player.finishVideoPlayback
import com.senjya.android.core.ui.components.SenjyaLogo
import com.senjya.android.core.ui.components.SenjyaLogoLayout
import com.senjya.android.core.ui.input.TriggerKeySynthesizer
import com.senjya.android.core.ui.theme.SenjyaDarkColorScheme
import com.senjya.android.core.ui.theme.SenjyaTheme
import com.senjya.android.feature.library.HomeUiState
import com.senjya.android.feature.library.HomeViewModel
import com.senjya.android.feature.library.ItemDetailViewModel
import com.senjya.android.feature.library.LibraryItemsViewModel
import com.senjya.android.feature.library.LibraryListViewModel
import com.senjya.android.feature.library.SearchViewModel
import com.senjya.android.feature.music.NowPlayingViewModel
import com.senjya.android.feature.settings.AppEntryState
import com.senjya.android.feature.settings.AppSessionViewModel
import com.senjya.android.feature.settings.AppUpdateDialog
import com.senjya.android.feature.settings.LoginViewModel
import com.senjya.android.feature.settings.ServerConnectionViewModel
import com.senjya.android.feature.settings.SettingsActions
import com.senjya.android.feature.settings.SettingsViewModel
import com.senjya.android.feature.video.VideoPlayerViewModel
import com.senjya.android.tv.updates.AppUpdateCheckWorker
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

internal val SenjyaTvDarkColorScheme =
    darkColorScheme(
        primary = SenjyaDarkColorScheme.primary,
        onPrimary = SenjyaDarkColorScheme.onPrimary,
        primaryContainer = SenjyaDarkColorScheme.primaryContainer,
        onPrimaryContainer = SenjyaDarkColorScheme.onPrimaryContainer,
        secondary = SenjyaDarkColorScheme.secondary,
        onSecondary = SenjyaDarkColorScheme.onSecondary,
        secondaryContainer = SenjyaDarkColorScheme.secondaryContainer,
        onSecondaryContainer = SenjyaDarkColorScheme.onSecondaryContainer,
        tertiary = SenjyaDarkColorScheme.secondary,
        onTertiary = SenjyaDarkColorScheme.onSecondary,
        tertiaryContainer = SenjyaDarkColorScheme.secondaryContainer,
        onTertiaryContainer = SenjyaDarkColorScheme.onSecondaryContainer,
        background = SenjyaDarkColorScheme.background,
        onBackground = SenjyaDarkColorScheme.onBackground,
        surface = SenjyaDarkColorScheme.surface,
        onSurface = SenjyaDarkColorScheme.onSurface,
        surfaceVariant = SenjyaDarkColorScheme.surfaceVariant,
        onSurfaceVariant = SenjyaDarkColorScheme.onSurfaceVariant,
        inverseSurface = SenjyaDarkColorScheme.primary,
        inverseOnSurface = SenjyaDarkColorScheme.onPrimary,
        error = SenjyaDarkColorScheme.error,
        onError = SenjyaDarkColorScheme.onError,
        border = SenjyaDarkColorScheme.outline,
        borderVariant = SenjyaDarkColorScheme.outlineVariant,
    )

@Composable
internal fun SenjyaTvTheme(content: @Composable () -> Unit) {
    SenjyaTheme(darkTheme = true) {
        MaterialTheme(colorScheme = SenjyaTvDarkColorScheme, content = content)
    }
}

@AndroidEntryPoint
class TvMainActivity : ComponentActivity() {
    private val triggerSynthesizer = TriggerKeySynthesizer { window.decorView.dispatchKeyEvent(it) }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean =
        triggerSynthesizer.onGenericMotionEvent(ev) || super.dispatchGenericMotionEvent(ev)

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        requestNotificationPermissionIfNeeded()
        setContent {
            SenjyaTvTheme {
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
                                SenjyaLogo(layout = SenjyaLogoLayout.STACKED, markSize = 96.dp)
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
                            TvServerConnectionScreen(
                                uiState = uiState,
                                onUrlChanged = serverVm::onUrlChanged,
                                onLocalUrlChanged = serverVm::onLocalUrlChanged,
                                onAllowCleartextChanged = serverVm::onAllowCleartextChanged,
                                onConnectClicked = serverVm::onConnectClicked,
                            )
                        }

                        AppEntryState.NeedsAuth -> {
                            val loginVm: LoginViewModel = hiltViewModel()
                            val uiState by loginVm.uiState.collectAsStateWithLifecycle()
                            TvLoginScreen(
                                uiState = uiState,
                                onUsernameChanged = loginVm::onUsernameChanged,
                                onPasswordChanged = loginVm::onPasswordChanged,
                                onRememberMeChanged = loginVm::onRememberMeChanged,
                                onSignInClicked = loginVm::onSignInClicked,
                                onChangeServerClicked = sessionViewModel::onChangeServerRequested,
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
                                    variant = AppUpdateVariant.TV,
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
                            val playerState by playerVm.uiState.collectAsStateWithLifecycle()
                            val nowPlayingState by nowPlayingVm.uiState.collectAsStateWithLifecycle()
                            var selectedLibraryId by rememberSaveable { mutableStateOf<String?>(null) }
                            var selectedItemId by rememberSaveable { mutableStateOf<String?>(null) }
                            var selectedItemType by rememberSaveable { mutableStateOf<String?>(null) }
                            var playingItemId by rememberSaveable { mutableStateOf<String?>(null) }
                            var showNowPlaying by rememberSaveable { mutableStateOf(false) }
                            if (settingsState.showUpdateDialog && playingItemId == null) {
                                AppUpdateDialog(
                                    updateStatus = settingsState.updateStatus,
                                    onDownloadClicked = {
                                        settingsVm.onDownloadUpdateClicked(File(cacheDir, "updates"))
                                    },
                                    onInstallClicked = { apkPath ->
                                        installUpdateApk(this@TvMainActivity, apkPath)
                                    },
                                    onDismiss = settingsVm::onDismissUpdateDialog,
                                )
                            }

                            // Navigation ids survive process death, but the
                            // Activity-scoped ViewModels start empty. Reload the
                            // detail route and drop library/player/now-playing routes
                            // whose ViewModel has no matching state, so the TV app
                            // does not open on a blank screen with no focusable content.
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
                                if (showNowPlaying &&
                                    nowPlayingState.playback.currentTrack == null &&
                                    !nowPlayingState.isLoadingAlbum
                                ) {
                                    showNowPlaying = false
                                }
                            }

                            // Pause video when the TV app leaves the foreground;
                            // there is no picture-in-picture or media session for
                            // video, so background audio would be uncontrollable.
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
                                                    variant = AppUpdateVariant.TV,
                                                    supportedAbis = Build.SUPPORTED_ABIS.toList(),
                                                )
                                            }
                                            Lifecycle.Event.ON_STOP -> {
                                                sessionViewModel.onAppStopped()
                                                if (hasActiveVideo.value) {
                                                    playerVm.pause()
                                                }
                                            }
                                            else -> Unit
                                        }
                                    }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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

                            if (playingItemId != null) {
                                LaunchedEffect(playerState.playbackCompleted) {
                                    if (playerState.playbackCompleted) {
                                        finishVideo()
                                    }
                                }
                                TvVideoPlayerScreen(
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
                                )
                            } else if (showNowPlaying) {
                                TvNowPlayingScreen(
                                    uiState = nowPlayingState,
                                    onBackClick = { showNowPlaying = false },
                                    onTogglePlayPause = nowPlayingVm::togglePlayPause,
                                    onNext = nowPlayingVm::next,
                                    onPrevious = nowPlayingVm::previous,
                                    onToggleShuffle = nowPlayingVm::toggleShuffle,
                                    onCycleRepeat = nowPlayingVm::cycleRepeatMode,
                                    onRemoveFromQueue = nowPlayingVm::removeFromQueue,
                                    onMoveInQueue = nowPlayingVm::moveInQueue,
                                    onTrackClick = nowPlayingVm::playTrackAt,
                                    onToggleLyrics = nowPlayingVm::toggleLyrics,
                                    onToggleFavorite = nowPlayingVm::toggleFavorite,
                                    onSeekTo = nowPlayingVm::seekTo,
                                )
                            } else {
                                TvAppShell(
                                    state =
                                        TvShellState(
                                            settingsUiState = settingsState,
                                            homeUiState = homeState,
                                            libraryListUiState = libraryState,
                                            libraryItemsUiState = itemsState,
                                            itemDetailUiState = detailState,
                                            searchUiState = searchState,
                                            selectedLibraryId = selectedLibraryId,
                                            selectedItemId = selectedItemId,
                                            nowPlaying = nowPlayingState.playback,
                                            appVersionName =
                                                runCatching {
                                                    packageManager.getPackageInfo(packageName, 0).versionName
                                                }.getOrNull(),
                                        ),
                                    actions =
                                        TvShellActions(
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
                                                            variant = AppUpdateVariant.TV,
                                                            supportedAbis = Build.SUPPORTED_ABIS.toList(),
                                                        )
                                                    },
                                                    onDownloadUpdateClicked = {
                                                        settingsVm.onDownloadUpdateClicked(File(cacheDir, "updates"))
                                                    },
                                                    onInstallUpdateClicked = { apkPath ->
                                                        installUpdateApk(this@TvMainActivity, apkPath)
                                                    },
                                                ),
                                            onLibraryClick = { library ->
                                                selectedLibraryId = library.id
                                                itemsVm.openLibrary(library)
                                            },
                                            onBackFromLibraryItems = { selectedLibraryId = null },
                                            onLoadMoreLibraryItems = itemsVm::loadNextPage,
                                            onRetryLibraryItemsClick = itemsVm::refresh,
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
                                            onPlayClick = { itemId, title ->
                                                nowPlayingVm.releasePlayer()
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
                                                nowPlayingVm.releasePlayer()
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
                                            onPlayAlbum = { albumId, trackId ->
                                                nowPlayingVm.playAlbum(albumId, trackId)
                                                showNowPlaying = true
                                            },
                                            onRetryDetailClick = detailVm::retry,
                                            onRetryEpisodesClick = detailVm::retryEpisodes,
                                            onRetryLibrariesClick = libraryVm::refresh,
                                            onRetryHomeClick = homeVm::refresh,
                                            onSearchQueryChanged = searchVm::onQueryChanged,
                                            onSearchSubmitted = searchVm::onSearchSubmitted,
                                            onOpenNowPlaying = { showNowPlaying = true },
                                        ),
                                )
                            }
                            val isHomeRefreshing = (homeState as? HomeUiState.Loaded)?.isRefreshing == true
                            val showTopLoadingBar = (isHomeRefreshing || isReconnecting) && playingItemId == null
                            if (showTopLoadingBar) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    LinearProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .displayCutoutPadding()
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
