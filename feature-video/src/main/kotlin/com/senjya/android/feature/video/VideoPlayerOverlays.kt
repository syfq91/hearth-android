package com.senjya.android.feature.video

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.senjya.android.core.model.ChapterInfo
import com.senjya.android.core.model.MediaSegmentType
import com.senjya.android.core.model.PlaybackMode
import com.senjya.android.core.model.PlaybackQuality
import com.senjya.android.core.model.formatMediaDurationMs

@OptIn(UnstableApi::class)
@Composable
internal fun buildMobilePlaybackInfoRows(
    uiState: VideoPlayerUiState,
    player: Player?,
): List<Pair<String, String>> {
    val rows = mutableListOf<Pair<String, String>>()
    val session = uiState.session
    if (session != null) {
        val modeLabel =
            stringResource(
                when (session.mode) {
                    PlaybackMode.DIRECT_PLAY -> R.string.player_info_mode_direct
                    PlaybackMode.REMUX_HLS -> R.string.player_info_mode_remux
                    PlaybackMode.TRANSCODE_HLS -> R.string.player_info_mode_transcode
                },
            )
        rows += stringResource(R.string.player_info_mode) to modeLabel
    }
    rows += stringResource(R.string.player_quality) to qualityLabel(uiState.quality)
    if (session != null && session.reasons.isNotEmpty()) {
        rows += stringResource(R.string.player_info_reason) to session.reasons.joinToString(", ")
    }
    val videoSize = player?.videoSize
    if (videoSize != null && videoSize.width > 0 && videoSize.height > 0) {
        rows += stringResource(R.string.player_info_resolution) to "${videoSize.width}x${videoSize.height}"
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
            rows += stringResource(R.string.player_info_video) to details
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
        rows += stringResource(R.string.player_audio_tracks) to audioDetails
    }
    val subtitleTrack = session?.subtitleTracks?.firstOrNull { it.id == uiState.selectedSubtitleId }
    val subtitleValue =
        if (subtitleTrack != null) {
            "${subtitleTrack.label} (${subtitleTrack.format.uppercase()})"
        } else {
            stringResource(R.string.player_subtitles_off)
        }
    rows += stringResource(R.string.player_subtitles) to subtitleValue
    if (session?.burnInSubtitles == true) {
        rows += stringResource(R.string.player_info_burn_in) to stringResource(R.string.player_info_yes)
    }
    val durationMs = uiState.playback.durationMs.coerceAtLeast(0L)
    if (durationMs > 0L) {
        val positionMs = uiState.playback.positionMs.coerceIn(0L, durationMs)
        rows +=
            stringResource(R.string.player_info_position) to
            "${formatMediaDurationMs(positionMs)} / ${formatMediaDurationMs(durationMs)}"
    }
    return rows
}

@Composable
internal fun qualityLabel(quality: PlaybackQuality): String =
    when (quality) {
        PlaybackQuality.AUTO -> stringResource(R.string.player_quality_auto)
        PlaybackQuality.SD -> stringResource(R.string.player_quality_sd)
        PlaybackQuality.HD -> stringResource(R.string.player_quality_hd)
        PlaybackQuality.FHD -> stringResource(R.string.player_quality_fhd)
        PlaybackQuality.UHD_4K -> stringResource(R.string.player_quality_uhd)
    }

@Composable
internal fun TrackSelectionDialog(
    title: String,
    options: List<Pair<String, Boolean>>,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            LazyColumn {
                itemsIndexed(
                    items = options,
                    key = { index, (label, _) -> "${index}_$label" },
                ) { index, (label, selected) ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelectIndex(index) }
                                .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectIndex(index) },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.player_back))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
internal fun TrackSelectionDialogPreview() {
    MaterialTheme {
        TrackSelectionDialog(
            title = "Subtitles",
            options =
                listOf(
                    "Off" to false,
                    "English (ASS)" to true,
                    "Japanese (SRT)" to false,
                ),
            onSelectIndex = {},
            onDismiss = {},
        )
    }
}

@Composable
fun ChapterMarkersOverlay(
    chapters: List<ChapterInfo>,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    if (durationMs <= 0L || chapters.isEmpty()) return
    Canvas(modifier = modifier) {
        val centerY = size.height / 2f
        val halfTick = 6.dp.toPx()
        val strokeWidth = 2.dp.toPx()
        chapters.forEach { chapter ->
            if (chapter.startMs in 1L until durationMs) {
                val x = (chapter.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) * size.width
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(x, centerY - halfTick),
                    end = Offset(x, centerY + halfTick),
                    strokeWidth = strokeWidth,
                )
            }
        }
    }
}

@Composable
internal fun PlayerPillIconButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        content()
    }
}

@Composable
internal fun PlayerPill(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier.background(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(50),
            ),
    ) {
        content()
    }
}

@Composable
internal fun TransportControlsPill(
    isPlaying: Boolean,
    hasChapters: Boolean,
    onSkipPreviousChapter: () -> Unit,
    onRewind: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onForward: () -> Unit,
    onSkipNextChapter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlayerPill(modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (hasChapters) {
                PlayerPillIconButton(onClick = onSkipPreviousChapter) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.player_previous_chapter),
                        tint = Color.White,
                    )
                }
            }
            PlayerPillIconButton(onClick = onRewind) {
                Icon(
                    imageVector = Icons.Filled.Replay10,
                    contentDescription = stringResource(R.string.player_rewind),
                    tint = Color.White,
                )
            }
            PlayerPillIconButton(onClick = onTogglePlayPause) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription =
                        stringResource(
                            if (isPlaying) R.string.player_pause else R.string.player_play,
                        ),
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                )
            }
            PlayerPillIconButton(onClick = onForward) {
                Icon(
                    imageVector = Icons.Filled.Forward10,
                    contentDescription = stringResource(R.string.player_forward),
                    tint = Color.White,
                )
            }
            if (hasChapters) {
                PlayerPillIconButton(onClick = onSkipNextChapter) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.player_next_chapter),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
internal fun EndAtPill(
    endAtTime: String,
    modifier: Modifier = Modifier,
) {
    PlayerPill(modifier = modifier) {
        Text(
            text = stringResource(R.string.player_end_at, endAtTime),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
internal fun ActionsControlsPill(
    hasPreviousEpisode: Boolean,
    hasNextEpisode: Boolean,
    hasAudioTracks: Boolean,
    hasSubtitleTracks: Boolean,
    hasPip: Boolean,
    onPlayPreviousEpisode: () -> Unit,
    onPlayNextEpisode: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onOpenQuality: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenInfo: () -> Unit = {},
    onEnterPictureInPicture: () -> Unit,
) {
    PlayerPill(modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (hasPreviousEpisode) {
                PlayerPillIconButton(onClick = onPlayPreviousEpisode) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.NavigateBefore,
                        contentDescription = stringResource(R.string.player_previous_episode),
                        tint = Color.White,
                    )
                }
            }
            if (hasNextEpisode) {
                PlayerPillIconButton(onClick = onPlayNextEpisode) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                        contentDescription = stringResource(R.string.player_next_episode),
                        tint = Color.White,
                    )
                }
            }
            if (hasAudioTracks) {
                PlayerPillIconButton(onClick = onOpenAudio) {
                    Icon(
                        imageVector = Icons.Filled.Audiotrack,
                        contentDescription = stringResource(R.string.player_audio_tracks),
                        tint = Color.White,
                    )
                }
            }
            if (hasSubtitleTracks) {
                PlayerPillIconButton(onClick = onOpenSubtitles) {
                    Icon(
                        imageVector = Icons.Filled.Subtitles,
                        contentDescription = stringResource(R.string.player_subtitles),
                        tint = Color.White,
                    )
                }
            }
            PlayerPillIconButton(onClick = onOpenQuality) {
                Icon(
                    imageVector = Icons.Filled.HighQuality,
                    contentDescription = stringResource(R.string.player_quality),
                    tint = Color.White,
                )
            }
            PlayerPillIconButton(onClick = onOpenInfo) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = stringResource(R.string.player_info),
                    tint = Color.White,
                )
            }
            if (hasPip) {
                PlayerPillIconButton(onClick = onEnterPictureInPicture) {
                    Icon(
                        imageVector = Icons.Filled.PictureInPictureAlt,
                        contentDescription = stringResource(R.string.player_pip),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

internal tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@androidx.annotation.StringRes
internal fun segmentSkipLabelRes(type: MediaSegmentType): Int =
    when (type) {
        MediaSegmentType.INTRO -> R.string.player_skip_intro
        MediaSegmentType.OUTRO -> R.string.player_skip_outro
        MediaSegmentType.RECAP -> R.string.player_skip_recap
        MediaSegmentType.PREVIEW -> R.string.player_skip_preview
        MediaSegmentType.COMMERCIAL -> R.string.player_skip_ad
    }

internal const val CONTROLS_HIDE_DELAY_MS = 4_000L
