package com.hearth.android.core.model

import kotlinx.serialization.Serializable

enum class PlaybackMode {
    DIRECT_PLAY,
    REMUX_HLS,
    TRANSCODE_HLS,
}

enum class PlaybackProgressState {
    PLAYING,
    PAUSED,
    STOPPED,
}

enum class PlaybackQuality {
    AUTO,
    SD,
    HD,
    FHD,
    UHD_4K,
}

@Serializable
data class AudioTrackOption(
    val index: Int,
    val codec: String,
    val language: String? = null,
    val title: String? = null,
    val channels: Int? = null,
    val isDefault: Boolean = false,
)

@Serializable
data class SubtitleTrackOption(
    val id: String,
    val streamIndex: Int? = null,
    val label: String,
    val language: String? = null,
    val format: String,
    val isExternal: Boolean,
    val url: String? = null,
    val isDefault: Boolean = false,
)

/** Track preselection chosen on a detail page and handed to the player. */
data class PlaybackTrackSelection(
    val audioTrackIndex: Int? = null,
    val subtitleTrackId: String? = null,
    val subtitleStreamIndex: Int? = null,
    val subtitlesDisabled: Boolean = false,
)

fun AudioTrackOption.displayLabel(): String =
    listOfNotNull(
        title?.takeIf { it.isNotBlank() } ?: language?.takeIf { it.isNotBlank() }?.uppercase(),
        codec.takeIf { it.isNotBlank() }?.uppercase(),
        channels?.takeIf { it > 0 }?.let { "${it}ch" },
    ).joinToString(" • ").ifBlank { "Track ${index + 1}" }

fun SubtitleTrackOption.displayLabel(): String =
    listOfNotNull(
        label.takeIf { it.isNotBlank() },
        format.takeIf { it.isNotBlank() }?.uppercase(),
    ).joinToString(" • ").ifBlank { "Subtitle" }

/** True for ASS/SSA tracks, which need a styled (libass) renderer. */
fun SubtitleTrackOption.isAssFormat(): Boolean = format.equals("ass", ignoreCase = true) || format.equals("ssa", ignoreCase = true)

/**
 * Resolves the URL to fetch raw ASS bytes from for an external ASS/SSA track.
 *
 * Current servers advertise a dedicated `.ass` endpoint, which is returned
 * unchanged. Older servers advertise ASS sidecars with a `.vtt` URL; appending
 * `raw=true` makes that same endpoint return the real ASS document instead of
 * the WebVTT conversion. Local `file:` URLs (downloads) are unchanged.
 */
fun resolveAssSubtitleUrl(url: String): String {
    val queryStart = url.indexOf('?')
    val path = if (queryStart >= 0) url.substring(0, queryStart) else url
    if (!path.endsWith(".vtt", ignoreCase = true)) return url
    val query = if (queryStart >= 0) url.substring(queryStart + 1) else ""
    val params = query.split('&').filter { it.isNotEmpty() }
    if (params.any { it.startsWith("raw=") }) return url
    return if (queryStart >= 0) "$url&raw=true" else "$url?raw=true"
}

/** Classified time ranges (intro/outro/recap/preview/commercial) from chapter markers. */
enum class MediaSegmentType {
    INTRO,
    OUTRO,
    RECAP,
    PREVIEW,
    COMMERCIAL,
}

data class MediaSegmentInfo(
    val type: MediaSegmentType,
    val startMs: Long,
    val endMs: Long,
    val title: String? = null,
)

/** Hides within the final 0.5s so the skip affordance does not linger as the segment ends. */
private const val SEGMENT_END_MARGIN_MS = 500L

fun List<MediaSegmentInfo>.activeAt(positionMs: Long): MediaSegmentInfo? =
    firstOrNull { positionMs >= it.startMs && positionMs < it.endMs - SEGMENT_END_MARGIN_MS }

data class FontAttachment(
    val index: Int,
    val filename: String,
    val url: String,
)

@Serializable
data class ChapterInfo(
    val startMs: Long,
    val endMs: Long? = null,
    val title: String? = null,
    val type: String? = null,
    val isCredits: Boolean = false,
)

data class PlaybackSession(
    val itemId: String,
    val fileId: String,
    val mode: PlaybackMode,
    val streamUrl: String,
    val sessionId: String? = null,
    val durationMs: Long = 0L,
    val startTimeOffsetMs: Long = 0L,
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
    val attachments: List<FontAttachment> = emptyList(),
    val chapters: List<ChapterInfo> = emptyList(),
    val segments: List<MediaSegmentInfo> = emptyList(),
    val burnInSubtitles: Boolean = false,
    val reasons: List<String> = emptyList(),
)

sealed interface PlaybackNegotiationResult {
    data class Success(
        val session: PlaybackSession,
    ) : PlaybackNegotiationResult

    data class CapacityExceeded(
        val retryAfterSeconds: Int,
    ) : PlaybackNegotiationResult

    data class Error(
        val message: String,
    ) : PlaybackNegotiationResult
}

enum class AutoPlayNextMode {
    YES,
    NO,
    PROMPT,
}

data class EpisodeQueue(
    val previous: NextEpisodeInfo? = null,
    val next: NextEpisodeInfo? = null,
)

data class NextEpisodeInfo(
    val episodeId: String,
    val seriesId: String,
    val title: String,
    val seriesTitle: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
)
