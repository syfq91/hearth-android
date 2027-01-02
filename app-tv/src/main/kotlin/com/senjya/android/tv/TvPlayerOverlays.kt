package com.senjya.android.tv

import android.text.format.DateFormat
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.tv.material3.Button
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedButtonDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.MediaSegmentType
import com.senjya.android.core.model.PlaybackMode
import com.senjya.android.core.model.PlaybackQuality
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.formatMediaDurationMs
import com.senjya.android.feature.video.ChapterMarkersOverlay
import com.senjya.android.feature.video.VideoPlayerUiState
import java.util.Date
import com.senjya.android.feature.library.R as LibraryR

@Composable
fun TvPlayerControlsOverlay(
    visible: Boolean,
    uiState: VideoPlayerUiState,
    onBackClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onOpenAudioMenu: () -> Unit,
    onOpenSubtitleMenu: () -> Unit,
    onOpenQualityMenu: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenInfoMenu: () -> Unit = {},
    onSkipPreviousChapter: () -> Unit = {},
    onSkipNextChapter: () -> Unit = {},
    onPlayPreviousEpisode: () -> Unit = {},
    onPlayNextEpisode: () -> Unit = {},
    playPauseFocusRequester: FocusRequester = remember { FocusRequester() },
    // Injectable for deterministic screenshot tests; production uses wall clock.
    nowMs: Long = System.currentTimeMillis(),
) {
    val playback = uiState.playback
    val durationMs = playback.durationMs.coerceAtLeast(0L)
    val positionMs = playback.positionMs.coerceIn(0L, durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
    val context = LocalContext.current
    val endAtTime =
        if (durationMs > 0L) {
            val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
            remember(remainingMs / 60_000L, context) {
                DateFormat.getTimeFormat(context).format(Date(nowMs + remainingMs))
            }
        } else {
            null
        }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp, vertical = 32.dp),
        ) {
            TvPlayerPill(
                modifier = Modifier.align(Alignment.TopStart),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(LibraryR.string.library_items_back),
                        )
                    }
                    Text(
                        text = playback.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PlayerOnOverlayColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val currentChapterTitle = uiState.currentChapter(positionMs)?.title
                if (currentChapterTitle != null) {
                    TvPlayerPill {
                        Text(
                            text = currentChapterTitle,
                            color = PlayerOnOverlaySecondaryColor,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
                val progress =
                    if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TvPlayerPill {
                        Text(
                            text = formatMediaDurationMs(positionMs),
                            style = MaterialTheme.typography.titleSmall,
                            color = PlayerOnOverlayColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                        )
                        if (durationMs > 0L && uiState.chapters.isNotEmpty()) {
                            ChapterMarkersOverlay(
                                chapters = uiState.chapters,
                                durationMs = durationMs,
                                modifier = Modifier.matchParentSize(),
                            )
                        }
                    }
                    val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
                    TvPlayerPill {
                        Text(
                            text = if (durationMs > 0L) "-${formatMediaDurationMs(remainingMs)}" else formatMediaDurationMs(0L),
                            style = MaterialTheme.typography.titleSmall,
                            color = PlayerOnOverlayColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiState.chapters.isNotEmpty()) {
                            IconButton(onClick = onSkipPreviousChapter) {
                                Icon(
                                    imageVector = Icons.Filled.SkipPrevious,
                                    contentDescription = stringResource(R.string.tv_player_previous_chapter),
                                )
                            }
                        }
                        IconButton(onClick = onRewind) {
                            Icon(
                                imageVector = Icons.Filled.Replay10,
                                contentDescription = stringResource(R.string.tv_player_rewind),
                            )
                        }
                        Button(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.focusRequester(playPauseFocusRequester),
                        ) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription =
                                    stringResource(
                                        if (playback.isPlaying) R.string.tv_player_pause else R.string.tv_player_play,
                                    ),
                            )
                        }
                        IconButton(onClick = onForward) {
                            Icon(
                                imageVector = Icons.Filled.Forward10,
                                contentDescription = stringResource(R.string.tv_player_forward),
                            )
                        }
                        if (uiState.chapters.isNotEmpty()) {
                            IconButton(onClick = onSkipNextChapter) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = stringResource(R.string.tv_player_next_chapter),
                                )
                            }
                        }
                    }

                    if (endAtTime != null) {
                        TvPlayerPill(modifier = Modifier.align(Alignment.Center)) {
                            Text(
                                text = stringResource(R.string.tv_player_end_at, endAtTime),
                                color = PlayerOnOverlaySecondaryColor,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiState.previousEpisode != null) {
                            IconButton(onClick = onPlayPreviousEpisode) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateBefore,
                                    contentDescription = stringResource(R.string.tv_player_previous_episode),
                                )
                            }
                        }
                        if (uiState.nextEpisode != null) {
                            IconButton(onClick = onPlayNextEpisode) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = stringResource(R.string.tv_player_play_next),
                                )
                            }
                        }
                        if (uiState.session?.audioTracks?.isNotEmpty() == true) {
                            IconButton(onClick = onOpenAudioMenu) {
                                Icon(
                                    imageVector = Icons.Filled.Audiotrack,
                                    contentDescription = stringResource(R.string.tv_player_audio),
                                )
                            }
                        }
                        if (uiState.session?.subtitleTracks?.isNotEmpty() == true) {
                            IconButton(onClick = onOpenSubtitleMenu) {
                                Icon(
                                    imageVector = Icons.Filled.Subtitles,
                                    contentDescription = stringResource(R.string.tv_player_subtitles),
                                )
                            }
                        }
                        IconButton(onClick = onOpenQualityMenu) {
                            Icon(
                                imageVector = Icons.Filled.HighQuality,
                                contentDescription =
                                    "${stringResource(R.string.tv_player_quality)}: ${uiState.quality.displayLabel()}",
                            )
                        }
                        IconButton(onClick = onOpenInfoMenu) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = stringResource(R.string.tv_player_info),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvPlayerPill(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier.background(
                color = PlayerOverlayScrimColor,
                shape = RoundedCornerShape(50),
            ),
    ) {
        content()
    }
}

@Composable
internal fun TvPlayerMenuOverlay(
    menu: TvPlayerMenu,
    uiState: VideoPlayerUiState,
    playerProvider: () -> Player? = { null },
    onDismiss: () -> Unit,
    onSelectAudioTrack: (AudioTrackOption) -> Unit,
    onSelectSubtitleTrack: (SubtitleTrackOption?) -> Unit,
    onSelectQuality: (PlaybackQuality) -> Unit,
) {
    val firstOptionRequester = remember { FocusRequester() }
    LaunchedEffect(menu) {
        runCatching { firstOptionRequester.requestFocus() }
    }

    val infoRows =
        if (menu == TvPlayerMenu.INFO) {
            buildPlaybackInfoRows(uiState, playerProvider())
        } else {
            emptyList()
        }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(PlayerOverlayScrimColor)
                .padding(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth(0.75f)
                    .widthIn(max = if (menu == TvPlayerMenu.INFO) 520.dp else 420.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text =
                        stringResource(
                            when (menu) {
                                TvPlayerMenu.AUDIO -> R.string.tv_player_audio
                                TvPlayerMenu.SUBTITLES -> R.string.tv_player_subtitles
                                TvPlayerMenu.QUALITY -> R.string.tv_player_quality
                                TvPlayerMenu.INFO -> R.string.tv_player_info
                            },
                        ),
                    style = MaterialTheme.typography.headlineSmall,
                )

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (menu) {
                        TvPlayerMenu.AUDIO -> {
                            val tracks = uiState.session?.audioTracks.orEmpty()
                            items(tracks, key = { it.index }) { track ->
                                val selected = track.index == uiState.selectedAudioIndex
                                val label = track.title ?: track.language ?: "Track ${track.index} (${track.codec})"
                                val mod =
                                    Modifier.fillMaxWidth().then(
                                        if (track == tracks.firstOrNull()) {
                                            Modifier.focusRequester(firstOptionRequester)
                                        } else {
                                            Modifier
                                        },
                                    )
                                if (selected) {
                                    Button(onClick = { onSelectAudioTrack(track) }, modifier = mod) {
                                        Text(label)
                                    }
                                } else {
                                    OutlinedButton(onClick = { onSelectAudioTrack(track) }, modifier = mod) {
                                        Text(label)
                                    }
                                }
                            }
                        }

                        TvPlayerMenu.SUBTITLES -> {
                            item {
                                val offSelected = uiState.selectedSubtitleId == null
                                val mod = Modifier.fillMaxWidth().focusRequester(firstOptionRequester)
                                if (offSelected) {
                                    Button(onClick = { onSelectSubtitleTrack(null) }, modifier = mod) {
                                        Text(stringResource(R.string.tv_player_subtitles_off))
                                    }
                                } else {
                                    OutlinedButton(onClick = { onSelectSubtitleTrack(null) }, modifier = mod) {
                                        Text(stringResource(R.string.tv_player_subtitles_off))
                                    }
                                }
                            }
                            items(uiState.session?.subtitleTracks.orEmpty(), key = { it.id }) { track ->
                                val selected = track.id == uiState.selectedSubtitleId
                                val mod = Modifier.fillMaxWidth()
                                if (selected) {
                                    Button(onClick = { onSelectSubtitleTrack(track) }, modifier = mod) {
                                        Text(track.label)
                                    }
                                } else {
                                    OutlinedButton(onClick = { onSelectSubtitleTrack(track) }, modifier = mod) {
                                        Text(track.label)
                                    }
                                }
                            }
                        }

                        TvPlayerMenu.QUALITY -> {
                            items(PlaybackQuality.entries, key = { it.name }) { quality ->
                                val selected = quality == uiState.quality
                                val mod =
                                    Modifier.fillMaxWidth().then(
                                        if (quality == PlaybackQuality.entries.first()) {
                                            Modifier.focusRequester(firstOptionRequester)
                                        } else {
                                            Modifier
                                        },
                                    )
                                if (selected) {
                                    Button(onClick = { onSelectQuality(quality) }, modifier = mod) {
                                        Text(quality.displayLabel())
                                    }
                                } else {
                                    OutlinedButton(onClick = { onSelectQuality(quality) }, modifier = mod) {
                                        Text(quality.displayLabel())
                                    }
                                }
                            }
                        }
                        TvPlayerMenu.INFO -> {
                            items(infoRows, key = { it.first }) { (label, value) ->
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
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    scale = OutlinedButtonDefaults.scale(focusedScale = 1f),
                    modifier =
                        Modifier.fillMaxWidth().then(
                            if (menu == TvPlayerMenu.INFO) {
                                Modifier.focusRequester(firstOptionRequester)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Text(stringResource(R.string.tv_player_dismiss))
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun buildPlaybackInfoRows(
    uiState: VideoPlayerUiState,
    player: Player?,
): List<Pair<String, String>> {
    val rows = mutableListOf<Pair<String, String>>()
    val session = uiState.session
    if (session != null) {
        val modeLabel =
            stringResource(
                when (session.mode) {
                    PlaybackMode.DIRECT_PLAY -> R.string.tv_player_info_mode_direct
                    PlaybackMode.REMUX_HLS -> R.string.tv_player_info_mode_remux
                    PlaybackMode.TRANSCODE_HLS -> R.string.tv_player_info_mode_transcode
                },
            )
        rows += stringResource(R.string.tv_player_info_mode) to modeLabel
    }
    rows += stringResource(R.string.tv_player_quality) to uiState.quality.displayLabel()
    if (session != null && session.reasons.isNotEmpty()) {
        rows += stringResource(R.string.tv_player_info_reason) to session.reasons.joinToString(", ")
    }
    val videoSize = player?.videoSize
    if (videoSize != null && videoSize.width > 0 && videoSize.height > 0) {
        rows += stringResource(R.string.tv_player_info_resolution) to "${videoSize.width}x${videoSize.height}"
    }
    val videoFormat =
        player
            ?.currentTracks
            ?.groups
            ?.firstOrNull { it.isSelected && it.type == C.TRACK_TYPE_VIDEO }
            ?.let { group ->
                (0 until group.length)
                    .firstOrNull { group.isTrackSelected(it) }
                    ?.let { group.getTrackFormat(it) }
            }
    if (videoFormat != null) {
        val details =
            listOfNotNull(
                videoFormat.codecs ?: videoFormat.sampleMimeType,
                videoFormat.frameRate.takeIf { it > 0f }?.let { "${it.toInt()} fps" },
                videoFormat.bitrate.takeIf { it > 0 }?.let { "${it / 1_000} kbps" },
            ).joinToString(" • ")
        if (details.isNotEmpty()) {
            rows += stringResource(R.string.tv_player_info_video) to details
        }
    }
    val audioTrack = session?.audioTracks?.firstOrNull { it.index == uiState.selectedAudioIndex }
    if (audioTrack != null) {
        val audioDetails =
            listOfNotNull(
                audioTrack.title ?: audioTrack.language,
                audioTrack.codec.uppercase(),
                audioTrack.channels?.let { "${it}ch" },
            ).joinToString(" • ")
        rows += stringResource(R.string.tv_player_audio) to audioDetails
    }
    val subtitleTrack = session?.subtitleTracks?.firstOrNull { it.id == uiState.selectedSubtitleId }
    val subtitleValue =
        if (subtitleTrack != null) {
            "${subtitleTrack.label} (${subtitleTrack.format.uppercase()})"
        } else {
            stringResource(R.string.tv_player_subtitles_off)
        }
    rows += stringResource(R.string.tv_player_subtitles) to subtitleValue
    if (session?.burnInSubtitles == true) {
        rows += stringResource(R.string.tv_player_info_burn_in) to stringResource(R.string.tv_player_info_yes)
    }
    val durationMs = uiState.playback.durationMs.coerceAtLeast(0L)
    if (durationMs > 0L) {
        val positionMs = uiState.playback.positionMs.coerceIn(0L, durationMs)
        rows +=
            stringResource(R.string.tv_player_info_position) to
            "${formatMediaDurationMs(positionMs)} / ${formatMediaDurationMs(durationMs)}"
    }
    return rows
}

internal fun PlaybackQuality.displayLabel(): String =
    when (this) {
        PlaybackQuality.UHD_4K -> "4K"
        else -> name
    }

@androidx.annotation.StringRes
internal fun tvSegmentSkipLabelRes(type: MediaSegmentType): Int =
    when (type) {
        MediaSegmentType.INTRO -> R.string.tv_player_skip_intro
        MediaSegmentType.OUTRO -> R.string.tv_player_skip_outro
        MediaSegmentType.RECAP -> R.string.tv_player_skip_recap
        MediaSegmentType.PREVIEW -> R.string.tv_player_skip_preview
        MediaSegmentType.COMMERCIAL -> R.string.tv_player_skip_ad
    }

internal const val SEEK_STEP_MS = 10_000L
internal const val CONTROLS_HIDE_DELAY_MS = 4_000L
