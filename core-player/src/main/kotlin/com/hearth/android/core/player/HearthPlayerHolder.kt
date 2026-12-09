package com.hearth.android.core.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.SubtitleView
import com.hearth.android.core.api.HearthServiceFactory
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.PlaybackState
import com.hearth.android.core.model.SubtitleTrackOption
import com.hearth.android.core.model.isAssFormat
import com.hearth.android.core.model.resolveAssSubtitleUrl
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
        private val assSubtitleController: AssSubtitleController,
    ) : HearthPlayerFactory {
        @OptIn(UnstableApi::class)
        override fun create(): Player {
            val okHttpClient = serviceFactory.createAuthenticatedOkHttpClient()
            val dataSourceFactory =
                DefaultDataSource.Factory(
                    context,
                    OkHttpDataSource.Factory(okHttpClient),
                )
            val renderersFactory = assSubtitleController.wrapRenderersFactory(DefaultRenderersFactory(context))
            val mediaSourceFactory =
                buildMediaSourceFactoryWithAss(
                    dataSourceFactory = dataSourceFactory,
                    extractorsFactory = DefaultExtractorsFactory(),
                    assSubtitleController = assSubtitleController,
                )
            return ExoPlayer
                .Builder(context, renderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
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
    private val applyAudioTrackSelection: (Player, String?) -> Unit = ::defaultApplyAudioTrackSelection,
    private val applySubtitleTrackSelection: (Player, String?, Boolean) -> Unit = ::defaultApplySubtitleTrackSelection,
    private val assSubtitleController: AssSubtitleController = NoOpAssSubtitleController(),
) {
    @Inject
    constructor(
        playerFactory: HearthPlayerFactory,
        assSubtitleController: AssSubtitleController,
    ) : this(
        playerFactory = playerFactory,
        mainDispatcher = Dispatchers.Main.immediate,
        mediaItemFactory = { MediaItem.fromUri(it) },
        assSubtitleController = assSubtitleController,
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
                        isDecoderError = isVideoDecoderError(error),
                    )
                }
            }
        }

    fun acquirePlayer(): Player {
        val existing = player
        if (existing != null) return existing
        return playerFactory.create().also { created ->
            created.addListener(listener)
            assSubtitleController.attachToPlayer(created)
            player = created
        }
    }

    @OptIn(UnstableApi::class)
    fun attachSubtitleView(subtitleView: SubtitleView) {
        assSubtitleController.attachToSubtitleView(subtitleView)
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

        assSubtitleController.setBypassed(session.burnInSubtitles)
        if (!session.burnInSubtitles && session.attachments.isNotEmpty()) {
            scope.launch {
                assSubtitleController.loadFonts(session.attachments)
            }
        }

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
            // The server must restart ffmpeg at the seek target before the
            // player requests segments there; seeking the player first can
            // hit a not-yet-produced segment and surface a demux error.
            scope.launch {
                seekCallback(hlsId, clamped / 1000.0)
                active.seekTo(clamped)
                _state.update { it.copy(positionMs = clamped) }
            }
            return
        }
        active.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun selectAudioLanguage(language: String?) {
        val active = player ?: return
        applyAudioTrackSelection(active, language)
    }

    fun selectSubtitleTrack(track: SubtitleTrackOption?) {
        val active = player ?: return
        if (track == null) {
            applySubtitleTrackSelection(active, null, true)
            return
        }
        applySubtitleTrackSelection(active, track.language, false)

        // External tracks (sidecar files, extracted VTT, downloaded subs) are
        // attached as subtitle configurations. Embedded ASS tracks are already
        // in the container and render through ass-media via language selection,
        // so they must not be attached again as external configurations.
        val subUrl = track.url
        val isAss = track.isAssFormat()
        if (subUrl != null && (!isAss || track.isExternal)) {
            val session = activeSession ?: return
            val currentPos = active.currentPosition.coerceAtLeast(0L)
            val (resolvedUrl, mime) =
                if (isAss) {
                    // Raw ASS bytes (dedicated .ass endpoint, or ?raw=true on
                    // older servers) parsed by the ASS parser factory.
                    resolveAssSubtitleUrl(subUrl) to MimeTypes.TEXT_SSA
                } else {
                    val mimeType =
                        when (track.format.lowercase()) {
                            "srt" -> MimeTypes.APPLICATION_SUBRIP
                            else -> MimeTypes.TEXT_VTT
                        }
                    subUrl to mimeType
                }
            val subConfig =
                MediaItem.SubtitleConfiguration
                    .Builder(Uri.parse(resolvedUrl))
                    .setMimeType(mime)
                    .setLanguage(track.language)
                    .setLabel(track.label)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            val updatedItem =
                mediaItemFactory(session.streamUrl)
                    .buildUpon()
                    .setSubtitleConfigurations(listOf(subConfig))
                    .build()
            active.setMediaItem(updatedItem, currentPos)
            active.prepare()
            active.playWhenReady = true
        }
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
        assSubtitleController.release()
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

internal fun isVideoDecoderError(error: Throwable?): Boolean {
    var current = error
    while (current != null) {
        if (current.javaClass.name.contains("MediaCodecVideoDecoderException")) return true
        val message = current.message.orEmpty()
        if (message.contains("NO_EXCEEDS_CAPABILITIES") || message.contains("Decoder failed")) return true
        current = current.cause
    }
    return false
}

private fun defaultApplyAudioTrackSelection(
    player: Player,
    language: String?,
) {
    val builder = player.trackSelectionParameters.buildUpon()
    if (language.isNullOrBlank()) {
        builder.setPreferredAudioLanguages()
    } else {
        builder.setPreferredAudioLanguage(language)
    }
    player.trackSelectionParameters = builder.build()
}

private fun defaultApplySubtitleTrackSelection(
    player: Player,
    language: String?,
    disabled: Boolean,
) {
    val builder = player.trackSelectionParameters.buildUpon()
    if (disabled) {
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
    } else {
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        language?.takeIf { it.isNotBlank() }?.let { lang ->
            builder.setPreferredTextLanguage(lang)
        }
    }
    player.trackSelectionParameters = builder.build()
}
