package com.senjya.android.feature.video

import android.content.Context
import android.media.AudioManager
import android.text.format.DateFormat
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.AutoPlayNextMode
import com.senjya.android.core.model.PlaybackQuality
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.formatMediaDurationMs
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.roundToInt

private enum class PlayerPickerSheet {
    AUDIO,
    SUBTITLE,
    QUALITY,
    INFO,
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    uiState: VideoPlayerUiState,
    playerProvider: () -> Player?,
    onBackClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectAudioTrack: (AudioTrackOption) -> Unit = {},
    onSelectSubtitleTrack: (SubtitleTrackOption?) -> Unit = {},
    onSelectQuality: (PlaybackQuality) -> Unit = {},
    onAttachSubtitleView: (SubtitleView) -> Unit = {},
    onPlayNextEpisode: () -> Unit = {},
    onPlayPreviousEpisode: () -> Unit = {},
    onDismissNextEpisode: () -> Unit = {},
    onSkipPreviousChapter: () -> Unit = {},
    onSkipNextChapter: () -> Unit = {},
    onSkipCredits: () -> Unit = {},
    onDismissCredits: () -> Unit = {},
    onSkipSegment: () -> Unit = {},
    isInPictureInPicture: Boolean = false,
    onEnterPictureInPicture: (() -> Unit)? = null,
    // Injectable for deterministic screenshot tests; production uses wall clock.
    nowMs: Long = System.currentTimeMillis(),
) {
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    var activePicker by remember { mutableStateOf<PlayerPickerSheet?>(null) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var videoScale by remember(uiState.playback.itemId) { mutableFloatStateOf(1f) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var brightnessFraction by remember {
        val initial = activity?.window?.attributes?.screenBrightness
        mutableFloatStateOf(if (initial != null && initial >= 0f) initial.coerceIn(0f, 1f) else 0.5f)
    }
    var swipeZone by remember { mutableStateOf(VerticalSwipeZone.CENTER) }
    var volumeFraction by remember { mutableFloatStateOf(0.5f) }
    val errorText = uiState.resolveError ?: uiState.playback.errorMessage
    val shouldKeepScreenOn =
        uiState.isResolvingStream || uiState.playback.isPlaying || uiState.playback.isBuffering

    DisposableEffect(activity) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness
        onDispose {
            if (window != null && originalBrightness != null) {
                val attrs = window.attributes
                attrs.screenBrightness = originalBrightness
                window.attributes = attrs
            }
        }
    }

    LaunchedEffect(controlsVisible, uiState.playback.isPlaying, activePicker, isInPictureInPicture) {
        if (isInPictureInPicture) {
            controlsVisible = false
            activePicker = null
        } else if (controlsVisible && uiState.playback.isPlaying && activePicker == null) {
            delay(CONTROLS_HIDE_DELAY_MS)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(800L)
            seekFeedbackText = null
        }
    }

    val activeCredits = uiState.activeCreditsChapter()
    val activeSegment = uiState.activeSegment()
    val activeSkipKey = activeCredits?.let { "credits:${it.startMs}" } ?: activeSegment?.let { "${it.type}:${it.startMs}" }
    var skipAutoHidden by remember(activeSkipKey) { mutableStateOf(false) }

    LaunchedEffect(activeSkipKey, controlsVisible, skipAutoHidden) {
        if (activeSkipKey == null) return@LaunchedEffect
        if (controlsVisible) {
            skipAutoHidden = false
        } else if (!skipAutoHidden) {
            delay(CONTROLS_HIDE_DELAY_MS)
            skipAutoHidden = true
        }
    }

    val latestPositionMs by rememberUpdatedState(uiState.playback.positionMs)
    val latestDurationMs by rememberUpdatedState(uiState.playback.durationMs)
    val rootFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isInPictureInPicture) {
        if (!isInPictureInPicture) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds()
                .background(Color.Black)
                .focusRequester(rootFocusRequester)
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (isInPictureInPicture || keyEvent.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    when (keyEvent.key) {
                        Key.MediaPlayPause, Key.Spacebar, Key.ButtonX, Key.ButtonStart -> {
                            onTogglePlayPause()
                            controlsVisible = true
                            true
                        }
                        Key.MediaPlay -> {
                            if (!uiState.playback.isPlaying) onTogglePlayPause()
                            controlsVisible = true
                            true
                        }
                        Key.MediaPause -> {
                            if (uiState.playback.isPlaying) onTogglePlayPause()
                            controlsVisible = true
                            true
                        }
                        Key.MediaFastForward, Key.MediaSkipForward, Key.ButtonR1 -> {
                            val maxPos = latestDurationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                            onSeekTo((latestPositionMs + 10_000L).coerceAtMost(maxPos))
                            controlsVisible = true
                            true
                        }
                        Key.MediaRewind, Key.MediaSkipBackward, Key.ButtonL1 -> {
                            onSeekTo((latestPositionMs - 10_000L).coerceAtLeast(0L))
                            controlsVisible = true
                            true
                        }
                        Key.MediaNext -> {
                            onSkipNextChapter()
                            controlsVisible = true
                            true
                        }
                        Key.MediaPrevious -> {
                            onSkipPreviousChapter()
                            controlsVisible = true
                            true
                        }
                        Key.ButtonR2 -> {
                            if (uiState.chapters.isNotEmpty()) onSkipNextChapter() else onPlayNextEpisode()
                            controlsVisible = true
                            true
                        }
                        Key.ButtonL2 -> {
                            if (uiState.chapters.isNotEmpty()) onSkipPreviousChapter() else onPlayPreviousEpisode()
                            controlsVisible = true
                            true
                        }
                        Key.ButtonY -> {
                            if (uiState.activeSegment() != null) {
                                onSkipSegment()
                            } else if (uiState.activeCreditsChapter() != null) {
                                onSkipCredits()
                            } else {
                                controlsVisible = true
                                activePicker =
                                    when (activePicker) {
                                        null -> PlayerPickerSheet.SUBTITLE
                                        PlayerPickerSheet.SUBTITLE -> PlayerPickerSheet.AUDIO
                                        PlayerPickerSheet.AUDIO -> PlayerPickerSheet.QUALITY
                                        PlayerPickerSheet.QUALITY, PlayerPickerSheet.INFO -> null
                                    }
                            }
                            true
                        }
                        Key.ButtonSelect -> {
                            controlsVisible = !controlsVisible
                            true
                        }
                        Key.ButtonB -> {
                            when {
                                activePicker != null -> activePicker = null
                                controlsVisible -> controlsVisible = false
                                else -> onBackClick()
                            }
                            true
                        }
                        Key.ButtonA -> {
                            if (!controlsVisible) {
                                controlsVisible = true
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                }.pointerInput(isInPictureInPicture) {
                    detectPinchZoom { zoomFactor ->
                        if (isInPictureInPicture) return@detectPinchZoom
                        videoScale = applyPinchZoom(videoScale, zoomFactor)
                        seekFeedbackText = resources.getString(R.string.player_zoom_format, videoScale)
                    }
                }.pointerInput(isInPictureInPicture) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            if (isInPictureInPicture) {
                                swipeZone = VerticalSwipeZone.CENTER
                                return@detectVerticalDragGestures
                            }
                            swipeZone = classifySwipeZone(offset.x, size.width.toFloat())
                            if (swipeZone == VerticalSwipeZone.RIGHT && audioManager != null) {
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                volumeFraction = curVol.toFloat() / maxVol.toFloat()
                            }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            if (isInPictureInPicture) return@detectVerticalDragGestures
                            when (swipeZone) {
                                VerticalSwipeZone.LEFT -> {
                                    brightnessFraction =
                                        applyVerticalSwipeDelta(
                                            current = brightnessFraction,
                                            deltaY = dragAmount,
                                            containerHeight = size.height.toFloat(),
                                        )
                                    activity?.window?.let { window ->
                                        val attrs = window.attributes
                                        attrs.screenBrightness = brightnessFraction.coerceAtLeast(0.01f)
                                        window.attributes = attrs
                                    }
                                    seekFeedbackText =
                                        resources.getString(
                                            R.string.player_brightness_format,
                                            (brightnessFraction * 100f).roundToInt(),
                                        )
                                }
                                VerticalSwipeZone.RIGHT -> {
                                    if (audioManager != null) {
                                        volumeFraction =
                                            applyVerticalSwipeDelta(
                                                current = volumeFraction,
                                                deltaY = dragAmount,
                                                containerHeight = size.height.toFloat(),
                                            )
                                        val maxVol =
                                            audioManager
                                                .getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                                .coerceAtLeast(1)
                                        val targetVol = (volumeFraction * maxVol).roundToInt().coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                        val pct = (targetVol.toFloat() / maxVol.toFloat() * 100f).roundToInt()
                                        seekFeedbackText = resources.getString(R.string.player_volume_format, pct)
                                    }
                                }
                                VerticalSwipeZone.CENTER -> Unit
                            }
                        },
                    )
                }.pointerInput(isInPictureInPicture) {
                    detectTapGestures(
                        onTap = {
                            if (!isInPictureInPicture) {
                                controlsVisible = !controlsVisible
                            }
                        },
                        onDoubleTap = { offset ->
                            if (isInPictureInPicture) return@detectTapGestures
                            val seekStepMs = 10_000L
                            val duration = latestDurationMs
                            val current = latestPositionMs
                            if (offset.x < size.width / 2f) {
                                onSeekTo((current - seekStepMs).coerceAtLeast(0L))
                                seekFeedbackText = "-10s"
                            } else {
                                val maxPos = if (duration > 0L) duration else Long.MAX_VALUE
                                onSeekTo((current + seekStepMs).coerceAtMost(maxPos))
                                seekFeedbackText = "+10s"
                            }
                        },
                    )
                },
    ) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    useController = false
                    player = playerProvider()
                    subtitleView?.let(onAttachSubtitleView)
                }
            },
            update = { view ->
                val expected = playerProvider()
                if (view.player !== expected) {
                    view.player = expected
                }
                view.keepScreenOn = shouldKeepScreenOn
            },
            onRelease = { view ->
                view.keepScreenOn = false
                view.player = null
            },
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = videoScale
                        scaleY = videoScale
                    },
        )

        if (uiState.isResolvingStream || uiState.playback.isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
            )
        }

        if (errorText != null) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.75f), MaterialTheme.shapes.medium)
                        .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_error_format, errorText),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Button(onClick = onRetryClick) {
                    Text(stringResource(R.string.player_retry))
                }
            }
        }

        val seekLabel = seekFeedbackText
        if (seekLabel != null && !isInPictureInPicture) {
            Text(
                text = seekLabel,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.7f), MaterialTheme.shapes.medium)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }

        val showSkip = controlsVisible || !skipAutoHidden
        val controlsBottomOffset = if (controlsVisible) 176.dp else 24.dp
        if (activeSegment != null &&
            activeCredits == null &&
            !uiState.playback.hasEnded &&
            errorText == null &&
            !isInPictureInPicture &&
            showSkip
        ) {
            Button(
                onClick = onSkipSegment,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .safeDrawingPadding()
                        .padding(start = 24.dp, end = 24.dp, bottom = controlsBottomOffset),
            ) {
                Text(text = stringResource(segmentSkipLabelRes(activeSegment.type)))
            }
        }

        val nextEpisode = uiState.nextEpisode
        val showNextEpisode =
            nextEpisode != null &&
                !uiState.nextEpisodeDismissed &&
                (uiState.playback.hasEnded || activeCredits != null) &&
                uiState.autoPlayNextMode != AutoPlayNextMode.NO &&
                errorText == null &&
                !isInPictureInPicture

        if (activeCredits != null &&
            !uiState.playback.hasEnded &&
            errorText == null &&
            !isInPictureInPicture &&
            showSkip
        ) {
            val skipCreditsBottom =
                if (showNextEpisode) {
                    controlsBottomOffset + 156.dp
                } else {
                    controlsBottomOffset
                }
            Row(
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .safeDrawingPadding()
                        .padding(start = 24.dp, end = 24.dp, bottom = skipCreditsBottom)
                        .background(Color.Black.copy(alpha = 0.8f), MaterialTheme.shapes.medium)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Button(onClick = onSkipCredits) {
                    Text(text = stringResource(R.string.player_skip_credits))
                }
                IconButton(onClick = onDismissCredits) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.player_dismiss),
                        tint = Color.White,
                    )
                }
            }
        }

        val nextEpisodeItem = nextEpisode?.takeIf { showNextEpisode }
        if (nextEpisodeItem != null) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .safeDrawingPadding()
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = 24.dp,
                            bottom = controlsBottomOffset,
                        ).background(Color.Black.copy(alpha = 0.85f), MaterialTheme.shapes.medium)
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_next_episode),
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelMedium,
                )
                val episodePrefix =
                    if (nextEpisodeItem.seasonNumber != null && nextEpisodeItem.episodeNumber != null) {
                        "S${nextEpisodeItem.seasonNumber}E${nextEpisodeItem.episodeNumber} • "
                    } else {
                        ""
                    }
                Text(
                    text = "$episodePrefix${nextEpisodeItem.title}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPlayNextEpisode) {
                        Text(text = stringResource(R.string.player_play_next))
                    }
                    TextButton(onClick = onDismissNextEpisode) {
                        Text(
                            text = stringResource(R.string.player_dismiss),
                            color = Color.White,
                        )
                    }
                }
            }
        }

        if (controlsVisible && !isInPictureInPicture) {
            val duration = uiState.playback.durationMs.coerceAtLeast(0L)
            val position = uiState.playback.positionMs.coerceIn(0L, duration.coerceAtLeast(1L))
            val remainingMs = (duration - position).coerceAtLeast(0L)
            val chapters = uiState.chapters
            val currentChapterTitle = uiState.currentChapter(position)?.title
            val endAtTime =
                if (duration > 0L) {
                    remember(remainingMs / 60_000L, context) {
                        DateFormat.getTimeFormat(context).format(Date(nowMs + remainingMs))
                    }
                } else {
                    null
                }

            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(16.dp),
            ) {
                PlayerPill(
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        PlayerPillIconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.player_back),
                                tint = Color.White,
                            )
                        }
                        Text(
                            text = uiState.playback.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    }
                }

                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (currentChapterTitle != null) {
                        PlayerPill {
                            Text(
                                text = currentChapterTitle,
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PlayerPill {
                            Text(
                                text = formatMediaDurationMs(position),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            val sliderFraction = if (duration > 0L) position.toFloat() / duration.toFloat() else 0f
                            var pendingSeekFraction by remember { mutableStateOf<Float?>(null) }
                            val sliderState = remember { SliderState(value = sliderFraction) }
                            LaunchedEffect(sliderFraction, pendingSeekFraction) {
                                val target = pendingSeekFraction ?: sliderFraction
                                if (sliderState.value != target) {
                                    sliderState.value = target
                                }
                            }
                            Slider(
                                state = sliderState,
                                onValueChange = { fraction -> pendingSeekFraction = fraction },
                                onValueChangeFinished = {
                                    val fraction = pendingSeekFraction
                                    pendingSeekFraction = null
                                    if (fraction != null && duration > 0L) {
                                        onSeekTo((fraction * duration).toLong())
                                    }
                                },
                                enabled = duration > 0L,
                                thumb = {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(14.dp)
                                                .background(color = MaterialTheme.colorScheme.primary, shape = CircleShape),
                                    )
                                },
                                track = { sliderState ->
                                    val activeFraction = sliderState.coercedValueAsFraction.coerceIn(0f, 1f)
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .background(
                                                    color = Color.White.copy(alpha = 0.35f),
                                                    shape = RoundedCornerShape(50),
                                                ),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth(activeFraction)
                                                    .height(4.dp)
                                                    .background(
                                                        color = MaterialTheme.colorScheme.primary,
                                                        shape = RoundedCornerShape(50),
                                                    ),
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (duration > 0L && chapters.isNotEmpty()) {
                                ChapterMarkersOverlay(
                                    chapters = chapters,
                                    durationMs = duration,
                                    modifier =
                                        Modifier
                                            .matchParentSize()
                                            .padding(horizontal = 7.dp),
                                )
                            }
                        }
                        PlayerPill {
                            Text(
                                text = if (duration > 0L) "-${formatMediaDurationMs(remainingMs)}" else formatMediaDurationMs(0L),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    val seekStepMs = 10_000L
                    val maxSeekPos = if (duration > 0L) duration else Long.MAX_VALUE
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth >= 600.dp) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                TransportControlsPill(
                                    isPlaying = uiState.playback.isPlaying,
                                    hasChapters = chapters.isNotEmpty(),
                                    onSkipPreviousChapter = onSkipPreviousChapter,
                                    onRewind = { onSeekTo((position - seekStepMs).coerceAtLeast(0L)) },
                                    onTogglePlayPause = onTogglePlayPause,
                                    onForward = { onSeekTo((position + seekStepMs).coerceAtMost(maxSeekPos)) },
                                    onSkipNextChapter = onSkipNextChapter,
                                    modifier = Modifier.align(Alignment.CenterStart),
                                )
                                if (endAtTime != null) {
                                    EndAtPill(
                                        endAtTime = endAtTime,
                                        modifier = Modifier.align(Alignment.Center),
                                    )
                                }
                                ActionsControlsPill(
                                    hasPreviousEpisode = uiState.previousEpisode != null,
                                    hasNextEpisode = uiState.nextEpisode != null,
                                    hasAudioTracks = !uiState.session?.audioTracks.isNullOrEmpty(),
                                    hasSubtitleTracks = !uiState.session?.subtitleTracks.isNullOrEmpty(),
                                    hasPip = onEnterPictureInPicture != null,
                                    onPlayPreviousEpisode = onPlayPreviousEpisode,
                                    onPlayNextEpisode = onPlayNextEpisode,
                                    onOpenAudio = { activePicker = PlayerPickerSheet.AUDIO },
                                    onOpenSubtitles = { activePicker = PlayerPickerSheet.SUBTITLE },
                                    onOpenQuality = { activePicker = PlayerPickerSheet.QUALITY },
                                    onOpenInfo = { activePicker = PlayerPickerSheet.INFO },
                                    onEnterPictureInPicture = onEnterPictureInPicture ?: {},
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                )
                            }
                        } else {
                            val containerWidth = maxWidth
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (endAtTime != null) {
                                    EndAtPill(endAtTime = endAtTime)
                                }
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                ) {
                                    Row(
                                        modifier = Modifier.widthIn(min = containerWidth),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TransportControlsPill(
                                            isPlaying = uiState.playback.isPlaying,
                                            hasChapters = chapters.isNotEmpty(),
                                            onSkipPreviousChapter = onSkipPreviousChapter,
                                            onRewind = { onSeekTo((position - seekStepMs).coerceAtLeast(0L)) },
                                            onTogglePlayPause = onTogglePlayPause,
                                            onForward = { onSeekTo((position + seekStepMs).coerceAtMost(maxSeekPos)) },
                                            onSkipNextChapter = onSkipNextChapter,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        ActionsControlsPill(
                                            hasPreviousEpisode = uiState.previousEpisode != null,
                                            hasNextEpisode = uiState.nextEpisode != null,
                                            hasAudioTracks = !uiState.session?.audioTracks.isNullOrEmpty(),
                                            hasSubtitleTracks = !uiState.session?.subtitleTracks.isNullOrEmpty(),
                                            hasPip = onEnterPictureInPicture != null,
                                            onPlayPreviousEpisode = onPlayPreviousEpisode,
                                            onPlayNextEpisode = onPlayNextEpisode,
                                            onOpenAudio = { activePicker = PlayerPickerSheet.AUDIO },
                                            onOpenSubtitles = { activePicker = PlayerPickerSheet.SUBTITLE },
                                            onOpenQuality = { activePicker = PlayerPickerSheet.QUALITY },
                                            onOpenInfo = { activePicker = PlayerPickerSheet.INFO },
                                            onEnterPictureInPicture = onEnterPictureInPicture ?: {},
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        when (activePicker) {
            PlayerPickerSheet.AUDIO -> {
                val tracks = uiState.session?.audioTracks.orEmpty()
                TrackSelectionDialog(
                    title = stringResource(R.string.player_audio_tracks),
                    options =
                        tracks.map { track ->
                            val label =
                                track.title
                                    ?: track.language?.uppercase()
                                    ?: stringResource(R.string.player_track_unknown, track.index + 1)
                            val detail =
                                listOfNotNull(
                                    track.codec.uppercase(),
                                    track.channels?.let { "${it}ch" },
                                ).joinToString(" • ")
                            "$label ($detail)" to (track.index == uiState.selectedAudioIndex)
                        },
                    onSelectIndex = { idx ->
                        tracks.getOrNull(idx)?.let(onSelectAudioTrack)
                        activePicker = null
                    },
                    onDismiss = { activePicker = null },
                )
            }

            PlayerPickerSheet.SUBTITLE -> {
                val tracks = uiState.session?.subtitleTracks.orEmpty()
                val options =
                    buildList {
                        add(
                            stringResource(R.string.player_subtitles_off) to
                                (uiState.selectedSubtitleId == null),
                        )
                        tracks.forEach { track ->
                            add(track.label to (track.id == uiState.selectedSubtitleId))
                        }
                    }
                TrackSelectionDialog(
                    title = stringResource(R.string.player_subtitles),
                    options = options,
                    onSelectIndex = { idx ->
                        if (idx == 0) {
                            onSelectSubtitleTrack(null)
                        } else {
                            onSelectSubtitleTrack(tracks.getOrNull(idx - 1))
                        }
                        activePicker = null
                    },
                    onDismiss = { activePicker = null },
                )
            }

            PlayerPickerSheet.QUALITY -> {
                val qualities = PlaybackQuality.entries
                TrackSelectionDialog(
                    title = stringResource(R.string.player_quality),
                    options =
                        qualities.map { quality ->
                            qualityLabel(quality) to (quality == uiState.quality)
                        },
                    onSelectIndex = { idx ->
                        qualities.getOrNull(idx)?.let(onSelectQuality)
                        activePicker = null
                    },
                    onDismiss = { activePicker = null },
                )
            }

            PlayerPickerSheet.INFO -> {
                val infoRows = buildMobilePlaybackInfoRows(uiState, playerProvider())
                AlertDialog(
                    onDismissRequest = { activePicker = null },
                    title = { Text(text = stringResource(R.string.player_info)) },
                    text = {
                        // unslop-anything-ignore unvirtualized-list
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            infoRows.forEach { (label, value) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(start = 16.dp),
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { activePicker = null }) {
                            Text(text = stringResource(R.string.player_dismiss))
                        }
                    },
                )
            }

            null -> Unit
        }
    }
}
