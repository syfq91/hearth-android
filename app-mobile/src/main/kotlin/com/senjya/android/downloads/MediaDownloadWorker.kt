package com.senjya.android.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.senjya.android.R
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.DownloadedSubtitle
import com.senjya.android.core.model.readBytesBounded
import com.senjya.android.core.model.sanitizePathSegment
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MediaDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun downloadRepository(): DownloadRepository
    }

    private val downloadRepository: DownloadRepository by lazy {
        EntryPointAccessors
            .fromApplication(
                applicationContext,
                WorkerEntryPoint::class.java,
            ).downloadRepository()
    }

    override suspend fun doWork(): Result {
        val itemId = inputData.getString(KEY_ITEM_ID) ?: return Result.failure()
        val item = downloadRepository.getDownload(itemId) ?: return Result.success()
        val okHttp = downloadRepository.authenticatedOkHttpClient()
        val notificationId = itemId.hashCode() and 0x7fffffff
        ensureNotificationChannel()
        setForeground(createForegroundInfo(notificationId, item.title, 0))

        return try {
            val destFile = File(item.localFilePath)
            destFile.parentFile?.mkdirs()
            val totalBytes =
                downloadFileWithResume(
                    okHttp = okHttp,
                    url = item.remoteUrl,
                    destFile = destFile,
                    onProgress = { downloaded, total ->
                        downloadRepository.markDownloading(itemId, downloaded, total)
                        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else -1
                        setForeground(createForegroundInfo(notificationId, item.title, pct))
                    },
                )

            val savedSubs = downloadSubtitles(okHttp, item.subtitles)
            val savedArtwork =
                downloadArtwork(okHttp, itemId, item.remoteArtworkUrl)
                    ?: if (item.mediaType == DownloadMediaType.MUSIC_TRACK) {
                        extractEmbeddedArtwork(itemId, destFile)
                    } else {
                        null
                    }

            downloadRepository.markCompleted(
                itemId = itemId,
                localArtworkPath = savedArtwork,
                subtitles = savedSubs,
                totalBytes = totalBytes,
            )
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            val existingTmp = File("${item.localFilePath}.tmp")
            val downloaded = if (existingTmp.exists()) existingTmp.length() else 0L
            downloadRepository.markFailed(
                itemId = itemId,
                errorMessage = e.message ?: applicationContext.getString(R.string.download_failed),
                bytesDownloaded = downloaded,
                totalBytes = item.totalBytes,
            )
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            downloadRepository.markFailed(
                itemId = itemId,
                errorMessage = e.message ?: applicationContext.getString(R.string.download_failed),
                bytesDownloaded = item.bytesDownloaded,
                totalBytes = item.totalBytes,
            )
            Result.failure()
        }
    }

    private suspend fun downloadFileWithResume(
        okHttp: OkHttpClient,
        url: String,
        destFile: File,
        onProgress: suspend (downloaded: Long, total: Long) -> Unit,
    ): Long =
        coroutineScope {
            val tempFile = File("${destFile.absolutePath}.tmp")
            val existingBytes = if (tempFile.exists()) tempFile.length() else 0L

            val requestBuilder = Request.Builder().url(url)
            if (existingBytes > 0L) {
                requestBuilder.header("Range", "bytes=$existingBytes-")
            }

            val call = okHttp.newCall(requestBuilder.build())
            val canceller =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        awaitCancellation()
                    } finally {
                        call.cancel()
                    }
                }
            try {
                call.awaitResponse().use { response ->
                    if (!response.isSuccessful && response.code != 416) {
                        throw IOException("HTTP ${response.code}")
                    }
                    if (response.code == 416 && tempFile.exists() && tempFile.length() > 0L) {
                        moveTempToDest(tempFile, destFile)
                        return@coroutineScope destFile.length()
                    }

                    val body = response.body ?: throw IOException("Empty response body")
                    val isAppend = response.code == 206 && existingBytes > 0L
                    val contentLength = body.contentLength()
                    val totalBytes =
                        when {
                            isAppend && contentLength > 0L -> existingBytes + contentLength
                            contentLength > 0L -> contentLength
                            else -> -1L
                        }
                    var downloaded = if (isAppend) existingBytes else 0L
                    var lastReportMs = 0L

                    onProgress(downloaded, totalBytes.coerceAtLeast(0L))

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile, isAppend).use { output ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs >= PROGRESS_THROTTLE_MS) {
                                    lastReportMs = now
                                    onProgress(downloaded, totalBytes.coerceAtLeast(0L))
                                }
                            }
                        }
                    }
                    moveTempToDest(tempFile, destFile)
                    return@coroutineScope destFile.length()
                }
            } finally {
                canceller.cancel()
            }
        }

    private suspend fun Call.awaitResponse(): Response =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { cancel() }
            enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(e)
                        }
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        if (continuation.isActive) {
                            continuation.resume(response)
                        } else {
                            response.close()
                        }
                    }
                },
            )
        }

    private fun moveTempToDest(
        tempFile: File,
        destFile: File,
    ) {
        if (!tempFile.renameTo(destFile)) {
            tempFile.copyTo(destFile, overwrite = true)
            tempFile.delete()
        }
    }

    private fun downloadSubtitles(
        okHttp: OkHttpClient,
        subtitles: List<DownloadedSubtitle>,
    ): List<DownloadedSubtitle> =
        subtitles.map { sub ->
            val targetPath = sub.localPath ?: return@map sub
            val targetFile = File(targetPath)
            targetFile.parentFile?.mkdirs()
            val downloaded =
                runCatching {
                    val req = Request.Builder().url(sub.remoteUrl).build()
                    okHttp.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use false
                        val bytes =
                            resp.body?.byteStream()?.use { it.readBytesBounded(MAX_SUBTITLE_BYTES) }
                                ?: return@use false
                        targetFile.writeBytes(bytes)
                        true
                    }
                }.getOrDefault(false)
            if (downloaded) sub else sub.copy(localPath = null)
        }

    private fun downloadArtwork(
        okHttp: OkHttpClient,
        itemId: String,
        artworkUrl: String?,
    ): String? {
        if (artworkUrl.isNullOrBlank()) return null
        val artworkDir = File(applicationContext.filesDir, "downloads/artwork").apply { mkdirs() }
        val targetFile = File(artworkDir, "${sanitizePathSegment(itemId)}.jpg")
        return runCatching {
            val req = Request.Builder().url(artworkUrl).build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val bytes =
                    resp.body?.byteStream()?.use { it.readBytesBounded(MAX_ARTWORK_BYTES) }
                        ?: return@use null
                targetFile.writeBytes(bytes)
                targetFile.absolutePath
            }
        }.getOrNull()
    }

    private fun extractEmbeddedArtwork(
        itemId: String,
        audioFile: File,
    ): String? {
        if (!audioFile.exists() || audioFile.length() == 0L) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(audioFile.absolutePath)
            val bytes = retriever.embeddedPicture ?: return null
            if (bytes.isEmpty()) return null
            val artworkDir = File(applicationContext.filesDir, "downloads/artwork").apply { mkdirs() }
            val targetFile = File(artworkDir, "${sanitizePathSegment(itemId)}.jpg")
            targetFile.writeBytes(bytes)
            targetFile.absolutePath
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel =
                    NotificationChannel(
                        CHANNEL_ID,
                        applicationContext.getString(R.string.downloads_notification_channel),
                        NotificationManager.IMPORTANCE_LOW,
                    )
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun createForegroundInfo(
        notificationId: Int,
        title: String,
        progressPercent: Int,
    ): ForegroundInfo {
        val builder =
            NotificationCompat
                .Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
        if (progressPercent in 0..100) {
            builder.setProgress(100, progressPercent, false)
            builder.setContentText("$progressPercent%")
        } else {
            builder.setProgress(0, 0, true)
        }
        val notification = builder.build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    companion object {
        const val KEY_ITEM_ID = "item_id"
        private const val CHANNEL_ID = "senjya_downloads"
        private const val BUFFER_SIZE = 32 * 1024
        private const val PROGRESS_THROTTLE_MS = 500L
        private const val MAX_RETRIES = 3
        private const val MAX_SUBTITLE_BYTES = 10L * 1024L * 1024L
        private const val MAX_ARTWORK_BYTES = 10L * 1024L * 1024L
    }
}
