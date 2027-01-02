package com.senjya.android.core.player

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.senjya.android.core.api.IoDispatcher
import com.senjya.android.core.api.SenjyaServiceFactory
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicRepeatMode
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.sanitizePathSegment
import com.senjya.android.core.model.toFileUriString
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the single Media3 [Player] used for music playback.
 *
 * This is deliberately a plain player owner: [SenjyaPlaybackService] hosts it in a
 * foreground MediaLibrarySession so the same player drives notification, lock screen,
 * Bluetooth and Android Auto controls.
 */
interface MusicPlayerController {
    val state: StateFlow<MusicPlaybackState>

    fun playQueue(
        queue: MusicQueue,
        startIndex: Int,
        autoplay: Boolean = true,
    )

    fun togglePlayPause()

    fun next()

    fun previous()

    fun seekTo(positionMs: Long)

    fun addNext(track: MusicTrack)

    fun addToEnd(tracks: List<MusicTrack>)

    fun removeAt(index: Int)

    fun move(
        from: Int,
        to: Int,
    )

    fun toggleShuffle()

    fun cycleRepeatMode()

    /**
     * Returns the Media3 player backing this controller so a MediaSession can wrap it.
     */
    fun sessionPlayer(): Player

    fun release()
}

@Singleton
class SenjyaMusicPlayer
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val serviceFactory: SenjyaServiceFactory,
        private val artworkCache: AutoArtworkCache,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : MusicPlayerController {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        private val _state = MutableStateFlow(MusicPlaybackState())
        override val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

        private var player: Player? = null
        private var positionJob: Job? = null

        private val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.update { it.copy(isPlaying = isPlaying) }
                    if (isPlaying) {
                        startPositionTicker()
                        startPlaybackService()
                    } else {
                        stopPositionTicker()
                    }
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    val index = player?.currentMediaItemIndex ?: 0
                    val isSameItemUpdate =
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                            mediaItem?.mediaId == _state.value.currentTrack?.id
                    if (isSameItemUpdate) {
                        _state.update { it.copy(currentIndex = index) }
                        return
                    }
                    _state.update {
                        it.copy(
                            currentIndex = index,
                            positionMs = 0L,
                            durationMs = mediaItemDuration(mediaItem),
                            isDecoderError = false,
                        )
                    }
                    maybePopulateCurrentArtwork(index)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val active = player
                    _state.update {
                        it.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            positionMs = active?.currentPosition?.coerceAtLeast(0L) ?: it.positionMs,
                            durationMs = active?.duration?.takeIf { d -> d > 0L } ?: it.durationMs,
                        )
                    }
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    _state.update { it.copy(repeatMode = repeatMode.toModel()) }
                }

                override fun onPlayerError(error: PlaybackException) {
                    stopPositionTicker()
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = error.localizedMessage ?: "Playback error",
                            isDecoderError = isAudioDecoderError(error),
                        )
                    }
                }

                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                    val bytes = mediaMetadata.artworkData ?: return
                    val current = _state.value
                    val track = current.currentTrack ?: return
                    if (!track.artworkUrl.isNullOrBlank()) return
                    scope.launch {
                        val fileUri = saveEmbeddedArtwork(track.id, bytes) ?: return@launch
                        _state.update { state ->
                            val idx = state.queue.items.indexOfFirst { it.id == track.id }
                            val existing = state.queue.items.getOrNull(idx)
                            if (existing == null || !existing.artworkUrl.isNullOrBlank()) {
                                state
                            } else {
                                val updated = state.queue.items.toMutableList()
                                updated[idx] = updated[idx].copy(artworkUrl = fileUri)
                                state.copy(queue = MusicQueue(items = updated))
                            }
                        }
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    // A track group whose format no renderer supports is
                    // silently skipped: playback advances on the standalone
                    // clock with no AudioTrack and no onPlayerError, so the
                    // transcode fallback would never run. Treat it like a
                    // decoder failure to let the caller retry the stream in a
                    // format this device can decode.
                    if (tracks.hasUnsupportedAudioTrack()) {
                        Log.w(
                            TAG,
                            "No decoder supports the audio format; retrying with the transcoded stream",
                        )
                        _state.update { it.copy(isDecoderError = true) }
                    }
                }
            }

        private fun acquirePlayer(): Player {
            val existing = player
            if (existing != null) return existing
            return createPlayer().also {
                it.addListener(listener)
                player = it
            }
        }

        @OptIn(UnstableApi::class)
        private fun createPlayer(): Player {
            val okHttpClient = serviceFactory.createAuthenticatedOkHttpClient()
            val dataSourceFactory =
                DefaultDataSource.Factory(
                    context,
                    OkHttpDataSource.Factory(okHttpClient),
                )
            return ExoPlayer
                .Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    // handleAudioFocus =
                    true,
                ).setHandleAudioBecomingNoisy(true)
                .build()
        }

        override fun sessionPlayer(): Player = acquirePlayer()

        override fun playQueue(
            queue: MusicQueue,
            startIndex: Int,
            autoplay: Boolean,
        ) {
            val active = acquirePlayer()
            active.setMediaItems(
                queue.items.map { it.toPlayerMediaItem(artworkCache.getCached(it.artworkUrl)) },
            )
            val index = startIndex.coerceIn(0, (queue.items.size - 1).coerceAtLeast(0))
            active.seekToDefaultPosition(index)
            active.prepare()
            active.playWhenReady = autoplay
            if (autoplay) startPlaybackService()
            _state.update {
                it.copy(
                    queue = queue,
                    currentIndex = index,
                    positionMs = 0L,
                    durationMs = queue.items.getOrNull(index)?.durationMs ?: 0L,
                    errorMessage = null,
                    isDecoderError = false,
                )
            }
            maybePopulateCurrentArtwork(index)
        }

        override fun togglePlayPause() {
            val active = player ?: return
            if (active.isPlaying) active.pause() else active.play()
            if (active.playWhenReady) startPlaybackService()
        }

        override fun next() {
            player?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
        }

        override fun previous() {
            val active = player ?: return
            if (active.currentPosition > PREVIOUS_RESTART_THRESHOLD_MS) {
                active.seekTo(0L)
            } else if (active.hasPreviousMediaItem()) {
                active.seekToPreviousMediaItem()
            } else {
                active.seekTo(0L)
            }
        }

        override fun seekTo(positionMs: Long) {
            val active = player ?: return
            val clamped = positionMs.coerceAtLeast(0L)
            active.seekTo(clamped)
            _state.update { it.copy(positionMs = clamped) }
        }

        override fun addNext(track: MusicTrack) {
            val current = _state.value
            val newQueue = current.queue.addNext(current.currentIndex, track)
            _state.update { it.copy(queue = newQueue) }
            val active = player
            if (active != null) {
                active.addMediaItem(
                    current.currentIndex + 1,
                    track.toPlayerMediaItem(artworkCache.getCached(track.artworkUrl)),
                )
            }
        }

        override fun addToEnd(tracks: List<MusicTrack>) {
            if (tracks.isEmpty()) return
            val current = _state.value
            _state.update { it.copy(queue = current.queue.addToEnd(tracks)) }
            player?.addMediaItems(
                tracks.map { it.toPlayerMediaItem(artworkCache.getCached(it.artworkUrl)) },
            )
        }

        override fun removeAt(index: Int) {
            val current = _state.value
            if (index !in current.queue.items.indices) return
            _state.update { it.copy(queue = current.queue.removeAt(index)) }
            player?.removeMediaItem(index)
        }

        override fun move(
            from: Int,
            to: Int,
        ) {
            val current = _state.value
            if (from !in current.queue.items.indices || to !in current.queue.items.indices || from == to) return
            _state.update { it.copy(queue = current.queue.move(from, to)) }
            player?.moveMediaItem(from, to)
        }

        override fun toggleShuffle() {
            val active = player ?: return
            active.shuffleModeEnabled = !active.shuffleModeEnabled
        }

        override fun cycleRepeatMode() {
            val active = player ?: return
            active.repeatMode =
                when (active.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
        }

        override fun release() {
            stopPositionTicker()
            serviceController?.release()
            serviceController = null
            // Keep the ExoPlayer instance: SenjyaPlaybackService's MediaSession wraps it for the
            // service's lifetime, so releasing it here would leave the session pointing at a dead
            // player and later playback would have no notification or lock-screen controls.
            player?.let { active ->
                active.stop()
                active.clearMediaItems()
            }
            _state.value = MusicPlaybackState()
        }

        private fun startPositionTicker() {
            if (positionJob?.isActive == true) return
            positionJob =
                scope.launch {
                    while (isActive) {
                        player?.let { active ->
                            _state.update {
                                it.copy(
                                    positionMs = active.currentPosition.coerceAtLeast(0L),
                                    durationMs = active.duration.takeIf { d -> d > 0L } ?: it.durationMs,
                                )
                            }
                        }
                        delay(POSITION_POLL_MS)
                    }
                }
        }

        private fun stopPositionTicker() {
            positionJob?.cancel()
            positionJob = null
        }

        private var serviceController: MediaController? = null
        private var serviceBinding = false

        private val serviceListener =
            object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    if (serviceController === controller) serviceController = null
                }
            }

        private fun startPlaybackService() {
            if (serviceController != null || serviceBinding) return
            serviceBinding = true
            val sessionToken = SessionToken(context, ComponentName(context, SenjyaPlaybackService::class.java))
            val future =
                MediaController
                    .Builder(context, sessionToken)
                    .setListener(serviceListener)
                    .buildAsync()
            future.addListener(
                {
                    serviceBinding = false
                    try {
                        serviceController = future.get()
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not bind the playback service; media session unavailable", e)
                    }
                },
                MoreExecutors.directExecutor(),
            )
        }

        private fun maybePopulateCurrentArtwork(index: Int) {
            populateTrackArtwork(index)
            populateTrackArtwork(index + 1)
        }

        private fun populateTrackArtwork(index: Int) {
            val track =
                _state.value.queue.items
                    .getOrNull(index) ?: return
            val url = track.artworkUrl ?: return
            val cached = artworkCache.getCached(url)
            if (cached != null) {
                replaceMediaItemArtworkIfMissing(index, track, cached)
                return
            }
            scope.launch {
                val bytes = artworkCache.getOrFetch(url) ?: return@launch
                replaceMediaItemArtworkIfMissing(index, track, bytes)
            }
        }

        private fun replaceMediaItemArtworkIfMissing(
            index: Int,
            track: MusicTrack,
            bytes: ByteArray,
        ) {
            val active = player ?: return
            if (index !in 0 until active.mediaItemCount) return
            val item = active.getMediaItemAt(index)
            if (item.mediaId != track.id) return
            if (item.mediaMetadata.artworkData != null) return
            active.replaceMediaItem(index, track.toPlayerMediaItem(bytes))
        }

        private suspend fun saveEmbeddedArtwork(
            trackId: String,
            bytes: ByteArray,
        ): String? =
            withContext(ioDispatcher) {
                runCatching {
                    val dir = File(context.cacheDir, "embedded_artwork").apply { mkdirs() }
                    if (artworkPruneDone.compareAndSet(false, true)) {
                        pruneEmbeddedArtwork(dir)
                    }
                    val file = File(dir, "${sanitizePathSegment(trackId)}.jpg")
                    if (!file.exists() || file.length() == 0L) {
                        file.writeBytes(bytes)
                    }
                    file.toFileUriString()
                }.getOrNull()
            }

        /** Deletes expired artwork and oldest files above the cache size cap. */
        private fun pruneEmbeddedArtwork(dir: File) {
            val now = System.currentTimeMillis()
            val files =
                dir
                    .listFiles()
                    ?.filter { it.isFile }
                    ?.sortedBy { it.lastModified() }
                    .orEmpty()
            var total = files.sumOf { it.length() }
            for (file in files) {
                val expired = now - file.lastModified() > MAX_EMBEDDED_ARTWORK_AGE_MS
                if (!expired && total <= MAX_EMBEDDED_ARTWORK_BYTES) break
                total -= file.length()
                file.delete()
            }
        }

        private fun mediaItemDuration(mediaItem: MediaItem?): Long {
            val id = mediaItem?.mediaId ?: return 0L
            return _state.value.queue.items
                .firstOrNull { it.id == id }
                ?.durationMs ?: 0L
        }

        private fun Int.toModel(): MusicRepeatMode =
            when (this) {
                Player.REPEAT_MODE_ALL -> MusicRepeatMode.ALL
                Player.REPEAT_MODE_ONE -> MusicRepeatMode.ONE
                else -> MusicRepeatMode.OFF
            }

        private companion object {
            const val TAG = "SenjyaMusicPlayer"
            const val POSITION_POLL_MS = 500L
            const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L
            const val MAX_EMBEDDED_ARTWORK_AGE_MS = 7L * 24L * 60L * 60L * 1000L
            const val MAX_EMBEDDED_ARTWORK_BYTES = 50L * 1024L * 1024L
            val artworkPruneDone = AtomicBoolean(false)
        }
    }

/**
 * True when the media contains an audio track but no renderer supports its
 * format. Media3 then skips the track silently instead of raising a
 * [PlaybackException], so the caller must treat this as a decoder failure to
 * fall back to a server-transcoded stream.
 */
internal fun Tracks.hasUnsupportedAudioTrack(): Boolean = containsType(C.TRACK_TYPE_AUDIO) && !isTypeSupported(C.TRACK_TYPE_AUDIO)

/**
 * The playback [MediaItem] for a track (media id = track id, stream URI,
 * title/artist/album/artwork metadata). Shared by the player queue and
 * the Android Auto library session (playback resumption and resolved
 * playback items), so both surfaces produce identical items.
 */
internal fun MusicTrack.toPlayerMediaItem(artworkData: ByteArray? = null): MediaItem =
    MediaItem
        .Builder()
        .setMediaId(id)
        .setUri(streamUrl)
        .setMediaMetadata(
            MediaMetadata
                .Builder()
                .setTitle(title)
                .setArtist(artistName)
                .setAlbumTitle(albumTitle)
                .apply {
                    if (artworkData != null) {
                        setArtworkData(artworkData, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    } else {
                        val localArtworkUrl = artworkUrl
                        if (localArtworkUrl?.startsWith("file:") == true) {
                            // Local file artwork can be decoded directly without auth.
                            // Never expose an authenticated http(s):// artwork URI
                            // without embedded bytes: Android Auto's dashboard may
                            // cache or attempt to fetch it directly without our
                            // Bearer token.
                            setArtworkUri(localArtworkUrl.toUri())
                        }
                    }
                }.build(),
        ).build()

/**
 * Mirrors [isVideoDecoderError]: true when the failure is a decoder that
 * cannot handle the stream (unsupported codec/profile), as opposed to a
 * network or server error — the case where retrying with a server-transcoded
 * stream can actually help.
 */
internal fun isAudioDecoderError(error: Throwable?): Boolean {
    var current = error
    while (current != null) {
        if (current.javaClass.name.contains("MediaCodecAudioDecoderException")) return true
        val message = current.message.orEmpty()
        if (message.contains("NO_EXCEEDS_CAPABILITIES") || message.contains("Decoder failed")) return true
        current = current.cause
    }
    return false
}
