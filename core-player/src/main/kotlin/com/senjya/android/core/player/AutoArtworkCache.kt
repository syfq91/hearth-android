package com.senjya.android.core.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.senjya.android.core.api.IoDispatcher
import com.senjya.android.core.api.SenjyaServiceFactory
import com.senjya.android.core.model.readBytesBounded
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared in-memory cache and fetcher for downscaled cover-art JPEG bytes
 * embedded into [androidx.media3.common.MediaMetadata.artworkData].
 *
 * Android Auto cannot present the app's Bearer token (and its dashboard card
 * does not reliably wait for or accept authenticated `http://` artwork URIs),
 * so embedding downscaled JPEG bytes keeps cover art visible across both the
 * browse tree and the active playback session (dashboard + full-screen player).
 */
@Singleton
class AutoArtworkCache
    @Inject
    constructor(
        private val serviceFactory: SenjyaServiceFactory,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) {
        private val cache =
            object : LruCache<String, ByteArray>(ARTWORK_CACHE_KB) {
                override fun sizeOf(
                    key: String,
                    value: ByteArray,
                ): Int = (value.size / 1024).coerceAtLeast(1)
            }
        private val client by lazy { serviceFactory.createAuthenticatedOkHttpClient() }

        /** Non-blocking cache lookup for [url]. */
        fun getCached(url: String?): ByteArray? {
            if (url.isNullOrBlank()) return null
            return cache.get(url)
        }

        /**
         * Returns cached JPEG bytes for [url], or fetches them via the
         * authenticated OkHttp client (or local `file:` path), downscales to
         * at most [ARTWORK_MAX_DIMENSION_PX], and caches the result. Returns
         * null on any failure — artwork is decorative and must never fail
         * browsing or playback.
         */
        suspend fun getOrFetch(url: String?): ByteArray? {
            if (url.isNullOrBlank()) return null
            cache.get(url)?.let { return it }
            val bytes =
                withContext(ioDispatcher) {
                    try {
                        val raw =
                            if (url.startsWith("file:")) {
                                File(url.removePrefix("file://").removePrefix("file:")).readBytes()
                            } else {
                                val request = Request.Builder().url(url).build()
                                client.newCall(request).execute().use { response ->
                                    if (!response.isSuccessful) {
                                        null
                                    } else {
                                        response.body?.byteStream()?.use { it.readBytesBounded(MAX_ARTWORK_BYTES) }
                                    }
                                }
                            }
                        raw?.let { downscaleJpeg(it) }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        null
                    }
                }
            if (bytes != null) cache.put(url, bytes)
            return bytes
        }

        private fun downscaleJpeg(raw: ByteArray): ByteArray? {
            val bounds =
                BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            var w = bounds.outWidth
            var h = bounds.outHeight
            while (w / 2 >= ARTWORK_MAX_DIMENSION_PX && h / 2 >= ARTWORK_MAX_DIMENSION_PX) {
                w /= 2
                h /= 2
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap: Bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size, options) ?: return null
            return try {
                ByteArrayOutputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, ARTWORK_JPEG_QUALITY, out)
                    out.toByteArray()
                }
            } finally {
                bitmap.recycle()
            }
        }

        private companion object {
            const val ARTWORK_MAX_DIMENSION_PX = 512
            const val ARTWORK_JPEG_QUALITY = 80
            const val ARTWORK_CACHE_KB = 4 * 1024
            const val MAX_ARTWORK_BYTES = 8L * 1024L * 1024L
        }
    }
