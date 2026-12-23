package com.hearth.android.core.api

import android.content.Context
import android.os.Build
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadScheduler
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import com.hearth.android.core.model.DownloadedSubtitle
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.PendingProgressSync
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackNegotiationResult
import com.hearth.android.core.model.PlaybackProgressState
import com.hearth.android.core.model.PlaybackQuality
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.isAssFormat
import com.hearth.android.core.model.resolveAssSubtitleUrl
import com.hearth.android.core.model.sanitizePathSegment
import com.hearth.android.core.model.toLrcText
import com.hearth.android.core.model.toOfflineMusicTrack
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.File
import java.io.IOException
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages app-private offline media downloads and offline progress synchronization.
 */
interface DownloadRepository {
    fun observeAllDownloads(): Flow<List<DownloadedItem>>

    fun observeDownload(itemId: String): Flow<DownloadedItem?>

    fun observeByParentId(parentId: String): Flow<List<DownloadedItem>>

    suspend fun getDownload(itemId: String): DownloadedItem?

    suspend fun getCompletedDownload(itemId: String): DownloadedItem?

    suspend fun enqueueVideoDownload(
        itemId: String,
        title: String,
        subtitle: String? = null,
        seriesTitle: String? = null,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        parentId: String? = null,
        artworkUrl: String? = null,
        libraryId: String? = null,
        libraryName: String? = null,
    ): Result<Unit>

    suspend fun enqueueMusicTrackDownload(
        track: MusicTrack,
        albumTitle: String? = null,
        artworkUrl: String? = null,
        libraryId: String? = null,
        libraryName: String? = null,
    ): Result<Unit>

    suspend fun enqueueAlbumDownload(album: MediaDetail.Album): Result<Unit>

    suspend fun enqueueBookDownload(
        book: MediaDetail.Book,
        format: String,
    ): Result<Unit>

    suspend fun retryDownload(itemId: String)

    suspend fun cancelOrDeleteDownload(itemId: String)

    suspend fun clearAllDownloads()

    suspend fun totalBytesUsed(): Long

    suspend fun markDownloading(
        itemId: String,
        bytesDownloaded: Long,
        totalBytes: Long,
    )

    suspend fun markCompleted(
        itemId: String,
        localArtworkPath: String?,
        subtitles: List<DownloadedSubtitle>,
        totalBytes: Long,
    )

    suspend fun markFailed(
        itemId: String,
        errorMessage: String,
        bytesDownloaded: Long,
        totalBytes: Long,
    )

    /**
     * Completed music downloads as playable tracks with local `file://`
     * stream (and artwork) URLs, in stored order. Used by playback
     * surfaces that must work offline (Android Auto Downloads node).
     */
    suspend fun getCompletedMusicTracks(): List<MusicTrack>

    suspend fun queueOfflineProgress(sync: PendingProgressSync)

    suspend fun flushPendingProgress(): Result<Int>

    fun authenticatedOkHttpClient(): OkHttpClient
}

/**
 * Subtitle files to fetch alongside a downloaded video: external sidecars and
 * embedded tracks the server extracted to a URL. Embedded tracks without an
 * extracted URL are skipped here; they remain in the downloaded container and
 * are offered from the player's discovered tracks during offline playback.
 */
internal fun downloadableSubtitles(
    session: PlaybackSession,
    videoDir: File,
): List<DownloadedSubtitle> =
    session.subtitleTracks.mapNotNull { sub ->
        val subUrl = sub.url ?: return@mapNotNull null
        val ext = sanitizePathSegment(sub.format.lowercase().ifBlank { "vtt" })
        val localSubPath = File(videoDir, "subtitles/${sanitizePathSegment(sub.id)}.$ext").absolutePath
        DownloadedSubtitle(
            id = sub.id,
            label = sub.label,
            language = sub.language,
            format = sub.format,
            // ASS tracks must download raw ASS bytes, not the WebVTT
            // conversion (older servers advertise them with a .vtt URL;
            // resolveAssSubtitleUrl adds raw=true).
            remoteUrl =
                if (sub.isAssFormat()) {
                    resolveAssSubtitleUrl(subUrl)
                } else {
                    subUrl
                },
            localPath = localSubPath,
        )
    }

@Singleton
class HearthDownloadRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val dao: DownloadDao,
        private val serviceFactory: HearthServiceFactory,
        private val playbackRepository: PlaybackRepository,
        private val musicRepository: MusicRepository,
        private val bookRepository: BookRepository,
        private val libraryRepository: LibraryRepository,
        private val preferencesStore: DownloadPreferencesStore,
        private val schedulerOptional: Optional<DownloadScheduler>,
        private val stateLock: DownloadStateLock,
    ) : DownloadRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
        private val json = Json { ignoreUnknownKeys = true }
        private val downloadsRoot: File
            get() = File(context.filesDir, "downloads")

        override fun observeAllDownloads(): Flow<List<DownloadedItem>> = dao.observeAll().map { entities -> entities.map { it.toDomain() } }

        override fun observeDownload(itemId: String): Flow<DownloadedItem?> = dao.observeById(itemId).map { it?.toDomain() }

        override fun observeByParentId(parentId: String): Flow<List<DownloadedItem>> =
            dao.observeByParentId(parentId).map { entities -> entities.map { it.toDomain() } }

        override suspend fun getDownload(itemId: String): DownloadedItem? =
            withContext(ioDispatcher) {
                dao.getById(itemId)?.toDomain()
            }

        override suspend fun getCompletedDownload(itemId: String): DownloadedItem? =
            withContext(ioDispatcher) {
                val item = dao.getById(itemId)?.toDomain() ?: return@withContext null
                if (!item.isCompleted) return@withContext null
                val file = File(item.localFilePath)
                if (file.exists() && file.length() > 0L) item else null
            }

        override suspend fun enqueueVideoDownload(
            itemId: String,
            title: String,
            subtitle: String?,
            seriesTitle: String?,
            seasonNumber: Int?,
            episodeNumber: Int?,
            parentId: String?,
            artworkUrl: String?,
            libraryId: String?,
            libraryName: String?,
        ): Result<Unit> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()?.trimEnd('/')
                            ?: return@withContext Result.failure(IllegalStateException("No server configured"))
                    val existing = getCompletedDownload(itemId)
                    if (existing != null) return@withContext Result.success(Unit)

                    val resolution =
                        playbackRepository.negotiatePlayback(
                            itemId = itemId,
                            quality = PlaybackQuality.AUTO,
                        )
                    val session =
                        when (resolution) {
                            is PlaybackNegotiationResult.Success -> resolution.session
                            is PlaybackNegotiationResult.CapacityExceeded ->
                                return@withContext Result.failure(IOException("Server is busy; try again shortly"))
                            is PlaybackNegotiationResult.Error ->
                                return@withContext Result.failure(IOException(resolution.message))
                        }

                    val remoteUrl =
                        if (session.mode == PlaybackMode.DIRECT_PLAY) {
                            session.streamUrl
                        } else {
                            "$baseUrl/api/v1/stream/${session.fileId}"
                        }
                    val videoDir = File(downloadsRoot, "videos/${sanitizePathSegment(itemId)}").apply { mkdirs() }
                    val localVideoFile = File(videoDir, "${sanitizePathSegment(session.fileId)}.bin")
                    val downloadedSubs = downloadableSubtitles(session, videoDir)
                    val resolvedLibraryName = resolveLibraryName(libraryId, libraryName)

                    val item =
                        DownloadedItem(
                            itemId = itemId,
                            mediaType = DownloadMediaType.VIDEO,
                            title = title,
                            subtitle = subtitle,
                            seriesTitle = seriesTitle,
                            seasonNumber = seasonNumber,
                            episodeNumber = episodeNumber,
                            parentId = parentId,
                            libraryId = libraryId,
                            libraryName = resolvedLibraryName,
                            fileId = session.fileId,
                            remoteUrl = remoteUrl,
                            remoteArtworkUrl = artworkUrl,
                            localFilePath = localVideoFile.absolutePath,
                            subtitles = downloadedSubs,
                            chapters = session.chapters,
                            durationMs = session.durationMs,
                            status = DownloadStatus.QUEUED,
                            createdAtMs = System.currentTimeMillis(),
                        )
                    dao.upsert(item.toEntity())
                    scheduleWorker(itemId)
                    Result.success(Unit)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        override suspend fun enqueueMusicTrackDownload(
            track: MusicTrack,
            albumTitle: String?,
            artworkUrl: String?,
            libraryId: String?,
            libraryName: String?,
        ): Result<Unit> =
            withContext(ioDispatcher) {
                try {
                    val existing = getCompletedDownload(track.id)
                    if (existing != null) return@withContext Result.success(Unit)

                    val lyricsText =
                        track.lyrics?.takeIf { it.isNotBlank() }
                            ?: musicRepository
                                .getLyrics(track.id)
                                .getOrNull()
                                ?.toLrcText()
                    val musicDir = File(downloadsRoot, "music").apply { mkdirs() }
                    val localFile = File(musicDir, "${sanitizePathSegment(track.id)}.audio")
                    val resolvedLibrary = resolveMusicLibrary(libraryId, libraryName)
                    val item =
                        DownloadedItem(
                            itemId = track.id,
                            mediaType = DownloadMediaType.MUSIC_TRACK,
                            title = track.title,
                            subtitle = albumTitle ?: track.artistName,
                            parentId = track.albumId,
                            libraryId = resolvedLibrary?.first,
                            libraryName = resolvedLibrary?.second,
                            remoteUrl = track.streamUrl,
                            remoteArtworkUrl = artworkUrl ?: track.artworkUrl,
                            localFilePath = localFile.absolutePath,
                            durationMs = track.durationMs,
                            status = DownloadStatus.QUEUED,
                            createdAtMs = System.currentTimeMillis(),
                            lyrics = lyricsText,
                        )
                    dao.upsert(item.toEntity())
                    scheduleWorker(track.id)
                    Result.success(Unit)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        override suspend fun enqueueAlbumDownload(album: MediaDetail.Album): Result<Unit> =
            withContext(ioDispatcher) {
                val baseUrl =
                    serviceFactory.activeBaseUrl()?.trimEnd('/')
                        ?: return@withContext Result.failure(IllegalStateException("No server configured"))
                if (album.tracks.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("Album has no tracks"))
                }
                for (track in album.tracks) {
                    val musicTrack =
                        MusicTrack(
                            id = track.id,
                            title = track.title,
                            artistName = album.artistName,
                            albumId = album.id,
                            albumTitle = album.title,
                            trackNumber = track.trackNumber,
                            durationMs = (track.durationSeconds ?: 0) * 1000L,
                            streamUrl = "$baseUrl/api/v1/stream/audio/${track.id}",
                            artworkUrl = album.posterUrl,
                        )
                    enqueueMusicTrackDownload(
                        track = musicTrack,
                        albumTitle = album.title,
                        artworkUrl = album.posterUrl,
                        libraryId = album.libraryId,
                    )
                }
                Result.success(Unit)
            }

        override suspend fun enqueueBookDownload(
            book: MediaDetail.Book,
            format: String,
        ): Result<Unit> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()?.trimEnd('/')
                            ?: return@withContext Result.failure(IllegalStateException("No server configured"))
                    val existing = getCompletedDownload(book.id)
                    if (existing != null) return@withContext Result.success(Unit)

                    val normalizedFormat = format.lowercase()
                    val booksDir = File(downloadsRoot, "books").apply { mkdirs() }
                    val localFile = File(booksDir, "${sanitizePathSegment(book.id)}.${sanitizePathSegment(normalizedFormat)}")
                    val remoteUrl = "$baseUrl/api/v1/books/${book.id}/file/$normalizedFormat"
                    val resolvedLibraryName = resolveLibraryName(book.libraryId, null)
                    val item =
                        DownloadedItem(
                            itemId = book.id,
                            mediaType = DownloadMediaType.BOOK,
                            title = book.title,
                            subtitle = book.authorName ?: normalizedFormat.uppercase(),
                            libraryId = book.libraryId,
                            libraryName = resolvedLibraryName,
                            remoteUrl = remoteUrl,
                            remoteArtworkUrl = book.coverUrl,
                            localFilePath = localFile.absolutePath,
                            format = normalizedFormat,
                            status = DownloadStatus.QUEUED,
                            createdAtMs = System.currentTimeMillis(),
                        )
                    dao.upsert(item.toEntity())
                    scheduleWorker(book.id)
                    Result.success(Unit)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        override suspend fun retryDownload(itemId: String) {
            withContext(ioDispatcher) {
                val existing = dao.getById(itemId) ?: return@withContext
                dao.updateProgress(
                    itemId = itemId,
                    status = DownloadStatus.QUEUED.name,
                    bytesDownloaded = existing.bytesDownloaded,
                    totalBytes = existing.totalBytes,
                    errorMessage = null,
                )
                scheduleWorker(itemId)
            }
        }

        override suspend fun cancelOrDeleteDownload(itemId: String) {
            withContext(ioDispatcher) {
                stateLock.mutex.withLock {
                    if (schedulerOptional.isPresent) {
                        schedulerOptional.get().cancelDownload(itemId)
                    }
                    val existing = dao.getById(itemId)?.toDomain()
                    if (existing != null) {
                        deleteLocalFilesFor(existing)
                    }
                    dao.deleteById(itemId)
                }
            }
        }

        override suspend fun clearAllDownloads() {
            withContext(ioDispatcher) {
                stateLock.mutex.withLock {
                    val all = dao.getAllOnce().map { it.toDomain() }
                    all.forEach { item ->
                        if (schedulerOptional.isPresent) {
                            schedulerOptional.get().cancelDownload(item.itemId)
                        }
                        deleteLocalFilesFor(item)
                    }
                    dao.deleteAll()
                    downloadsRoot.deleteRecursively()
                }
            }
        }

        override suspend fun totalBytesUsed(): Long =
            withContext(ioDispatcher) {
                if (!downloadsRoot.exists()) return@withContext 0L
                downloadsRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            }

        override suspend fun markDownloading(
            itemId: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) {
            withContext(ioDispatcher) {
                stateLock.mutex.withLock {
                    dao.updateProgress(
                        itemId = itemId,
                        status = DownloadStatus.DOWNLOADING.name,
                        bytesDownloaded = bytesDownloaded,
                        totalBytes = totalBytes,
                        errorMessage = null,
                    )
                }
            }
        }

        override suspend fun markCompleted(
            itemId: String,
            localArtworkPath: String?,
            subtitles: List<DownloadedSubtitle>,
            totalBytes: Long,
        ) {
            withContext(ioDispatcher) {
                stateLock.mutex.withLock {
                    dao.markCompleted(
                        itemId = itemId,
                        status = DownloadStatus.COMPLETED.name,
                        localArtworkPath = localArtworkPath,
                        subtitlesJson = json.encodeToString(subtitles),
                        bytesDownloaded = totalBytes,
                        totalBytes = totalBytes,
                    )
                }
            }
        }

        override suspend fun markFailed(
            itemId: String,
            errorMessage: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) {
            withContext(ioDispatcher) {
                stateLock.mutex.withLock {
                    dao.updateProgress(
                        itemId = itemId,
                        status = DownloadStatus.FAILED.name,
                        bytesDownloaded = bytesDownloaded,
                        totalBytes = totalBytes,
                        errorMessage = errorMessage,
                    )
                }
            }
        }

        override suspend fun getCompletedMusicTracks(): List<MusicTrack> =
            withContext(ioDispatcher) {
                dao
                    .getAllOnce()
                    .map { it.toDomain() }
                    .filter { it.mediaType == DownloadMediaType.MUSIC_TRACK && it.isCompleted }
                    .filter { item ->
                        val file = File(item.localFilePath)
                        file.exists() && file.length() > 0L
                    }.map { item -> item.toOfflineMusicTrack() }
            }

        override suspend fun queueOfflineProgress(sync: PendingProgressSync) {
            withContext(ioDispatcher) {
                dao.upsertPendingProgress(sync.toEntity())
                if (schedulerOptional.isPresent) {
                    schedulerOptional.get().schedulePendingProgressSync()
                }
            }
        }

        override suspend fun flushPendingProgress(): Result<Int> =
            withContext(ioDispatcher) {
                try {
                    val pending = dao.getAllPendingProgress().map { it.toDomain() }
                    var syncedCount = 0
                    for (entry in pending) {
                        val result =
                            when (entry.mediaType) {
                                DownloadMediaType.VIDEO ->
                                    playbackRepository
                                        .reportProgress(
                                            itemId = entry.itemId,
                                            positionMs = entry.positionMs,
                                            durationMs = null,
                                            state =
                                                if (entry.completed) {
                                                    PlaybackProgressState.STOPPED
                                                } else {
                                                    PlaybackProgressState.PAUSED
                                                },
                                        ).map { }

                                DownloadMediaType.BOOK ->
                                    bookRepository
                                        .updateReadingProgress(
                                            bookId = entry.itemId,
                                            locator = entry.locator ?: "",
                                            percentage = entry.percentage,
                                            completed = entry.completed,
                                            deviceName = Build.MODEL,
                                        ).map { }

                                DownloadMediaType.MUSIC_TRACK -> Result.success(Unit)
                            }
                        if (result.isSuccess) {
                            dao.deletePendingProgress(entry.itemId)
                            syncedCount++
                        }
                    }
                    Result.success(syncedCount)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        override fun authenticatedOkHttpClient(): OkHttpClient = serviceFactory.createAuthenticatedOkHttpClient()

        private suspend fun cachedOrRemoteLibraries(): List<Library> =
            libraryRepository.getCachedLibraries()
                ?: libraryRepository.getLibraries().getOrNull().orEmpty()

        private suspend fun resolveLibraryName(
            libraryId: String?,
            explicitName: String?,
        ): String? {
            if (!explicitName.isNullOrBlank()) return explicitName
            if (libraryId.isNullOrBlank()) return null
            return cachedOrRemoteLibraries().firstOrNull { it.id == libraryId }?.name
        }

        private suspend fun resolveMusicLibrary(
            libraryId: String?,
            explicitName: String?,
        ): Pair<String?, String?>? {
            if (!libraryId.isNullOrBlank()) {
                return libraryId to resolveLibraryName(libraryId, explicitName)
            }
            val musicLib = cachedOrRemoteLibraries().firstOrNull { it.type == LibraryType.MUSIC } ?: return null
            return musicLib.id to musicLib.name
        }

        private fun scheduleWorker(itemId: String) {
            if (schedulerOptional.isPresent) {
                schedulerOptional.get().scheduleDownload(
                    itemId = itemId,
                    wifiOnly = preferencesStore.get().wifiOnly,
                )
            }
        }

        private fun deleteLocalFilesFor(item: DownloadedItem) {
            val file = File(item.localFilePath)
            if (item.mediaType == DownloadMediaType.VIDEO) {
                val parent = file.parentFile?.canonicalFile
                val root = downloadsRoot.canonicalFile
                if (parent != null && parent.path.startsWith(root.path + File.separator)) {
                    parent.deleteRecursively()
                } else {
                    file.delete()
                }
            } else {
                file.delete()
                File("${item.localFilePath}.tmp").delete()
            }
            item.localArtworkPath?.let { File(it).delete() }
        }
    }
