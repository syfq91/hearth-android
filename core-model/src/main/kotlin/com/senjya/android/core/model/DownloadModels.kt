package com.senjya.android.core.model

import kotlinx.serialization.Serializable
import java.io.File

enum class DownloadMediaType {
    VIDEO,
    MUSIC_TRACK,
    BOOK,
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
}

@Serializable
data class DownloadedSubtitle(
    val id: String,
    val label: String,
    val language: String? = null,
    val format: String? = null,
    val remoteUrl: String,
    val localPath: String? = null,
)

/**
 * Represents a media item (video, music track, or book) managed by the offline downloader.
 */
data class DownloadedItem(
    val itemId: String,
    val mediaType: DownloadMediaType,
    val title: String,
    val subtitle: String? = null,
    val seriesTitle: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val parentId: String? = null,
    val libraryId: String? = null,
    val libraryName: String? = null,
    val fileId: String? = null,
    val remoteUrl: String,
    val remoteArtworkUrl: String? = null,
    val localFilePath: String,
    val localArtworkPath: String? = null,
    val subtitles: List<DownloadedSubtitle> = emptyList(),
    val chapters: List<ChapterInfo> = emptyList(),
    val format: String? = null,
    val durationMs: Long = 0L,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorMessage: String? = null,
    val createdAtMs: Long = 0L,
    /** Lyrics snapshot (LRC or plain text) captured at enqueue time; null when untagged. */
    val lyrics: String? = null,
    /** True when managed automatically by Smart Downloads (auto-deleted after watched). */
    val isSmartDownload: Boolean = false,
) {
    val isCompleted: Boolean
        get() = status == DownloadStatus.COMPLETED

    val progressFraction: Float?
        get() =
            when {
                status == DownloadStatus.COMPLETED -> 1f
                totalBytes > 0L -> (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                else -> null
            }
}

/**
 * Maps a downloaded music item to a playable offline track with local
 * `file://` stream and artwork URLs.
 */
fun DownloadedItem.toOfflineMusicTrack(): MusicTrack =
    MusicTrack(
        id = itemId,
        title = title,
        artistName = subtitle,
        albumId = parentId.orEmpty(),
        albumTitle = subtitle,
        trackNumber = 1,
        durationMs = durationMs,
        lyrics = lyrics,
        streamUrl = File(localFilePath).toFileUriString(),
        artworkUrl =
            localArtworkPath
                ?.takeIf { File(it).exists() }
                ?.let { File(it).toFileUriString() }
                ?: remoteArtworkUrl,
    )

/**
 * Queued watch or reading progress recorded offline to be synced once online.
 */
data class PendingProgressSync(
    val itemId: String,
    val mediaType: DownloadMediaType,
    val positionMs: Long = 0L,
    val locator: String? = null,
    val percentage: Double = 0.0,
    val completed: Boolean = false,
    val updatedAtMs: Long = 0L,
)

/**
 * Abstracts background download and offline sync scheduling so `core-api` stays decoupled from `WorkManager`.
 */
interface DownloadScheduler {
    fun scheduleDownload(
        itemId: String,
        wifiOnly: Boolean,
    )

    fun rescheduleDownload(
        itemId: String,
        wifiOnly: Boolean,
    )

    fun cancelDownload(itemId: String)

    fun schedulePendingProgressSync()

    fun scheduleSmartDownloads() = Unit

    fun ensureSmartDownloadsScheduled() = scheduleSmartDownloads()

    fun cancelSmartDownloads() = Unit
}
