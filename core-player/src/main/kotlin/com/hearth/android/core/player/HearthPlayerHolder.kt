package com.hearth.android.core.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.hearth.android.core.api.HearthServiceFactory
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.PlaybackState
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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Factory abstraction for creating Media3 [Player] instances.
 */
interface HearthPlayerFactory {
    fun create(): Player
}

@Singleton
class HearthExoPlayerFactory
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val serviceFactory: HearthServiceFactory,
    ) : HearthPlayerFactory {
        @OptIn(UnstableApi::class)
        override fun create(): Player {
            val okHttpClient = serviceFactory.createAuthenticatedOkHttpClient()
            val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            return ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .build()
        }
    }

/**
 * Single lifecycle-aware owner of the active Media3 [Player] instance.
 */
@Singleton
class HearthPlayerHolder(
    private val playerFactory: HearthPlayerFactory,
    mainDispatcher: CoroutineDispatcher,
    private val mediaItemFactory: (String) -> MediaItem,
) {
    @Inject
    constructor(
        playerFactory: HearthPlayerFactory,
    ) : this(
        playerFactory = playerFactory,
        mainDispatcher = Dispatchers.Main.immediate,
        mediaItemFactory = { MediaItem.fromUri(it) },
    )

    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var player: Player? = null
    private var positionJob: Job? = null
    private var activeSession: PlaybackSession? = null
    private var onHlsSeek: (suspend (sessionId: String, positionSeconds: Double) -> Unit)? = null
    private var onHlsStop: (suspend (sessionId: String) -> Unit)? = null

    private val listener =
        object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) startPositionTicker() else stopPositionTicker()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val active = player
                _state.update {
                    it.copy(
                        isBuffering = playbackState == Player.STATE_BUFFERING,
                        hasEnded = playbackState == Player.STATE_ENDED,
                        durationMs = active?.duration?.coerceAtLeast(0L) ?: it.durationMs,
                        positionMs = active?.currentPosition?.coerceAtLeast(0L) ?: it.positionMs,
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                stopPositionTicker()
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = error.localizedMessage ?: "Playback error",
                    )
                }
            }
        }

    fun acquirePlayer(): Player {
        val existing = player
        if (existing != null) return existing
        return playerFactory.create().also { created ->
            created.addListener(listener)
            player = created
        }
    }

    fun currentPlayerOrNull(): Player? = player

    fun playSession(
        session: PlaybackSession,
        title: String,
        startPositionMs: Long = session.startTimeOffsetMs,
        onHlsSeek: (suspend (sessionId: String, positionSeconds: Double) -> Unit)? = null,
        onHlsStop: (suspend (sessionId: String) -> Unit)? = null,
    ) {
        stopActiveHlsIfAny()
        this.activeSession = session
        this.onHlsSeek = onHlsSeek
        this.onHlsStop = onHlsStop

        val active = acquirePlayer()
        _state.value =
            PlaybackState(
                itemId = session.itemId,
                title = title,
                mode = session.mode,
                sessionId = session.sessionId,
                isBuffering = true,
                positionMs = startPositionMs,
                durationMs = session.durationMs,
            )
        val playerStartMs =
            if (session.mode == PlaybackMode.DIRECT_PLAY) startPositionMs else 0L
        active.setMediaItem(mediaItemFactory(session.streamUrl), playerStartMs)
        active.prepare()
        active.playWhenReady = true
    }

    fun playUrl(
        itemId: String,
        title: String,
        streamUrl: String,
        startPositionMs: Long = 0L,
    ) {
        playSession(
            session =
                PlaybackSession(
                    itemId = itemId,
                    fileId = itemId,
                    mode = PlaybackMode.DIRECT_PLAY,
                    streamUrl = streamUrl,
                ),
            title = title,
            startPositionMs = startPositionMs,
        )
    }

    fun play() {
        player?.play()
    }

    fun pause() {
        player?.pause()
    }

    fun togglePlayPause() {
        val active = player ?: return
        if (active.isPlaying) active.pause() else active.play()
    }

    fun seekTo(positionMs: Long) {
        val active = player ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        val session = activeSession
        val hlsId = session?.sessionId
        val seekCallback = onHlsSeek
        if (session != null && session.mode != PlaybackMode.DIRECT_PLAY && hlsId != null && seekCallback != null) {
            scope.launch {
                seekCallback(hlsId, clamped / 1000.0)
            }
        }
        active.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun release() {
        stopPositionTicker()
        stopActiveHlsIfAny()
        player?.let { active ->
            active.removeListener(listener)
            active.stop()
            active.clearMediaItems()
            active.release()
        }
        player = null
        activeSession = null
        onHlsSeek = null
        onHlsStop = null
        _state.value = PlaybackState()
    }

    private fun stopActiveHlsIfAny() {
        val session = activeSession ?: return
        val hlsId = session.sessionId ?: return
        val stopCallback = onHlsStop ?: return
        if (session.mode != PlaybackMode.DIRECT_PLAY) {
            scope.launch {
                stopCallback(hlsId)
            }
        }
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
                                durationMs = active.duration.coerceAtLeast(0L),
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

    private companion object {
        const val POSITION_POLL_MS = 500L
    }
}
