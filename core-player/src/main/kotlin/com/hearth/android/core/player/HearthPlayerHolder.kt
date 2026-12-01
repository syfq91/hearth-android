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

    fun playUrl(
        itemId: String,
        title: String,
        streamUrl: String,
        startPositionMs: Long = 0L,
    ) {
        val active = acquirePlayer()
        _state.value =
            PlaybackState(
                itemId = itemId,
                title = title,
                isBuffering = true,
                positionMs = startPositionMs,
            )
        active.setMediaItem(mediaItemFactory(streamUrl), startPositionMs)
        active.prepare()
        active.playWhenReady = true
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
        active.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun release() {
        stopPositionTicker()
        player?.let { active ->
            active.removeListener(listener)
            active.stop()
            active.clearMediaItems()
            active.release()
        }
        player = null
        _state.value = PlaybackState()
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
