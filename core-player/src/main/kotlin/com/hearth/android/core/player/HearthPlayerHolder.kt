package com.hearth.android.core.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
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
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    // handleAudioFocus: take focus from music playback and
                    // pause on calls, other media apps and headphone unplug.
                    true,
                ).setHandleAudioBecomingNoisy(true)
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

    private val _playerSubtitleTracks = MutableStateFlow<List<SubtitleTrackOption>>(emptyList())

    /**
     * Text tracks actually present in the loaded media container, mapped to
     * [SubtitleTrackOption]s. Lets offline playback of downloaded files offer
     * embedded tracks (e.g. ASS in an MKV) that were never downloaded as
     * separate subtitle files.
     */
    val playerSubtitleTracks: StateFlow<List<SubtitleTrackOption>> = _playerSubtitleTracks.asStateFlow()

    private var player: Player? = null
    private var positionJob: Job? = null
    private var fontLoadJob: Job? = null
    private var seekJob: Job? = null
    private var activeSession: PlaybackSession? = null
    private var desiredSubtitleTrack: SubtitleTrackOption? = null
    private var desiredSubtitleOrdinal: Int? = null
    private var attachedSubtitleId: String? = null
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

            override fun onTracksChanged(tracks: Tracks) {
                val discovered = tracks.toSubtitleTrackOptions()
                if (discovered != _playerSubtitleTracks.value) {
                    _playerSubtitleTracks.value = discovered
                }
                val active = player ?: return
                applyDesiredSubtitleSelection(active, tracks)
                if (desiredSubtitleTrack != null) {
                    assSubtitleController.requestRedraw()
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
        initialSubtitleTrack: SubtitleTrackOption? = null,
        onHlsSeek: (suspend (sessionId: String, positionSeconds: Double) -> Unit)? = null,
        onHlsStop: (suspend (sessionId: String) -> Unit)? = null,
    ) {
        fontLoadJob?.cancel()
        seekJob?.cancel()
        stopActiveHlsIfAny()
        this.activeSession = session
        this.onHlsSeek = onHlsSeek
        this.onHlsStop = onHlsStop
        desiredSubtitleTrack = null
        desiredSubtitleOrdinal = null
        attachedSubtitleId = null
        _playerSubtitleTracks.value = emptyList()

        assSubtitleController.setBypassed(session.burnInSubtitles)
        if (!session.burnInSubtitles && session.attachments.isNotEmpty()) {
            fontLoadJob =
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
        val baseItem = mediaItemFactory(session.streamUrl)
        val mediaItem =
            if (initialSubtitleTrack != null && shouldAttachExternal(initialSubtitleTrack, session)) {
                attachedSubtitleId = initialSubtitleTrack.id
                baseItem
                    .buildUpon()
                    .setSubtitleConfigurations(listOf(buildSubtitleConfiguration(initialSubtitleTrack)))
                    .build()
            } else {
                baseItem
            }
        active.setMediaItem(mediaItem, playerStartMs)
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
            // Cancel a previous in-flight seek so a slow response cannot
            // overwrite a newer seek target.
            seekJob?.cancel()
            seekJob =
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
        desiredSubtitleTrack = track
        desiredSubtitleOrdinal =
            track?.let { desired ->
                if (desired.isExternal) {
                    null
                } else {
                    activeSession
                        ?.subtitleTracks
                        ?.filter { !it.isExternal }
                        ?.indexOfFirst { it.id == desired.id }
                        ?.takeIf { it >= 0 }
                        ?: _playerSubtitleTracks.value
                            .indexOfFirst { it.id == desired.id }
                            .takeIf { it >= 0 }
                }
            }
        val active = player ?: return
        if (track == null) {
            applySubtitleTrackSelection(active, null, true)
            assSubtitleController.setSubtitlesEnabled(false)
            return
        }
        assSubtitleController.setSubtitlesEnabled(true)
        applySubtitleTrackSelection(active, track.language, false)
        // Preferred-language selection alone does not select container tracks
        // whose format language is missing or mismatched (common for embedded
        // ASS). Pin the exact track when it is already known; onTracksChanged
        // applies the same override once tracks arrive.
        applyDesiredSubtitleSelection(active, active.currentTracks)
        assSubtitleController.requestRedraw()

        // External tracks (sidecar files, extracted VTT, downloaded subs) are
        // attached as subtitle configurations. Embedded ASS tracks render
        // from the container on direct play, so they are not attached again;
        // in HLS modes there is no container track, so attach the extracted
        // .ass URL instead. Skip reloading the MediaItem if this exact track
        // is already attached so toggling off/on is instant.
        val session = activeSession ?: return
        if (shouldAttachExternal(track, session) && attachedSubtitleId != track.id) {
            val currentPos = active.currentPosition.coerceAtLeast(0L)
            val wasPlayWhenReady = active.playWhenReady
            val updatedItem =
                mediaItemFactory(session.streamUrl)
                    .buildUpon()
                    .setSubtitleConfigurations(listOf(buildSubtitleConfiguration(track)))
                    .build()
            attachedSubtitleId = track.id
            active.setMediaItem(updatedItem, currentPos)
            active.prepare()
            active.playWhenReady = wasPlayWhenReady
        }
    }

    private fun shouldAttachExternal(
        track: SubtitleTrackOption,
        session: PlaybackSession,
    ): Boolean {
        val subUrl = track.url ?: return false
        if (subUrl.isBlank()) return false
        return !track.isAssFormat() || track.isExternal || session.mode != PlaybackMode.DIRECT_PLAY
    }

    private fun buildSubtitleConfiguration(track: SubtitleTrackOption): MediaItem.SubtitleConfiguration {
        val subUrl = requireNotNull(track.url)
        val isAss = track.isAssFormat()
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
        return MediaItem.SubtitleConfiguration
            .Builder(Uri.parse(resolvedUrl))
            // ass-media's AssHandler dereferences format.id and keys
            // tracks by substringAfter(":"), so the id must be
            // non-null and colon-free.
            .setId(track.streamIndex?.toString() ?: track.id.replace(':', '_'))
            .setMimeType(mime)
            .setLanguage(track.language)
            .setLabel(track.label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
    }

    private fun applyDesiredSubtitleSelection(
        player: Player,
        tracks: Tracks?,
    ) {
        val desired = desiredSubtitleTrack ?: return
        val safeTracks = tracks ?: return
        val candidate =
            findSubtitleTrackCandidate(
                candidates = safeTracks.toSubtitleCandidates(),
                desired = desired,
                desiredOrdinal = desiredSubtitleOrdinal,
            ) ?: return
        val group = safeTracks.groups.getOrNull(candidate.groupIndex) ?: return
        if (group.isSelected && group.isTrackSelected(candidate.trackIndex)) return
        val params = player.trackSelectionParameters ?: return
        player.trackSelectionParameters =
            params
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(
                    TrackSelectionOverride(group.mediaTrackGroup, listOf(candidate.trackIndex)),
                ).build()
    }

    fun release() {
        stopPositionTicker()
        fontLoadJob?.cancel()
        fontLoadJob = null
        seekJob?.cancel()
        seekJob = null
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
        desiredSubtitleTrack = null
        desiredSubtitleOrdinal = null
        attachedSubtitleId = null
        _playerSubtitleTracks.value = emptyList()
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

/**
 * Maps the text tracks present in a loaded container to [SubtitleTrackOption]s
 * in track order. Used for downloaded files, whose embedded tracks are not
 * part of any server session and were not downloaded as separate files.
 */
internal fun Tracks.toSubtitleTrackOptions(): List<SubtitleTrackOption> {
    val options = mutableListOf<SubtitleTrackOption>()
    groups.forEach { group ->
        if (group.type != C.TRACK_TYPE_TEXT) return@forEach
        for (trackIndex in 0 until group.length) {
            val format = group.getTrackFormat(trackIndex)
            val ordinal = options.size
            options +=
                SubtitleTrackOption(
                    id = "container:${format.id ?: ordinal}",
                    streamIndex = null,
                    label =
                        format.label
                            ?: format.language?.uppercase()
                            ?: "Subtitle ${ordinal + 1}",
                    language = format.language,
                    format = subtitleFormatFromMime(format.sampleMimeType ?: format.codecs),
                    isExternal = false,
                )
        }
    }
    return options
}

internal data class SubtitleTrackCandidate(
    val groupIndex: Int,
    val trackIndex: Int,
    val language: String?,
    val label: String?,
    val mimeType: String?,
    val codecs: String?,
    val textOrdinal: Int,
)

internal fun Tracks.toSubtitleCandidates(): List<SubtitleTrackCandidate> {
    val candidates = mutableListOf<SubtitleTrackCandidate>()
    groups.forEachIndexed { groupIndex, group ->
        if (group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
        for (trackIndex in 0 until group.length) {
            val format = group.getTrackFormat(trackIndex)
            candidates +=
                SubtitleTrackCandidate(
                    groupIndex = groupIndex,
                    trackIndex = trackIndex,
                    language = format.language,
                    label = format.label,
                    mimeType = format.sampleMimeType,
                    codecs = format.codecs,
                    textOrdinal = candidates.size,
                )
        }
    }
    return candidates
}

/**
 * Picks the container text track that best matches [desired]. Scoring keeps
 * selection working when the format language is missing ("und") or uses a
 * different code form than the session metadata (server "eng" vs container
 * "en"): format kind, label, language (normalized) and the track's ordinal
 * among embedded tracks all contribute.
 */
internal fun findSubtitleTrackCandidate(
    candidates: List<SubtitleTrackCandidate>,
    desired: SubtitleTrackOption,
    desiredOrdinal: Int?,
): SubtitleTrackCandidate? {
    if (candidates.isEmpty()) return null
    val desiredCategory = subtitleFormatFromMime(desired.format)
    val desiredLanguage = normalizeSubtitleLanguage(desired.language)
    var best: SubtitleTrackCandidate? = null
    var bestScore = MIN_SUBTITLE_MATCH_SCORE - 1
    candidates.forEach { candidate ->
        var score = 0
        val candidateCategory = subtitleFormatFromMime(candidate.mimeType ?: candidate.codecs)
        if (candidateCategory == desiredCategory) score += 3
        val candidateLanguage = normalizeSubtitleLanguage(candidate.language)
        if (desiredLanguage != null && candidateLanguage != null) {
            score += if (candidateLanguage == desiredLanguage) 2 else -2
        }
        if (
            desired.label.isNotBlank() &&
            candidate.label?.equals(desired.label, ignoreCase = true) == true
        ) {
            score += 2
        }
        if (desiredOrdinal != null && candidate.textOrdinal == desiredOrdinal) score += 2
        if (score > bestScore) {
            bestScore = score
            best = candidate
        }
    }
    return best?.takeIf { bestScore >= MIN_SUBTITLE_MATCH_SCORE }
}

internal const val MIN_SUBTITLE_MATCH_SCORE = 3

internal fun normalizeSubtitleLanguage(language: String?): String? {
    val primary =
        language
            ?.trim()
            ?.lowercase()
            ?.substringBefore('-')
            ?.substringBefore('_')
            ?.takeIf { it.isNotEmpty() }
            ?: return null
    if (primary == "und") return null
    return ISO3_TO_ISO1_LANGUAGES[primary] ?: primary
}

private val ISO3_TO_ISO1_LANGUAGES =
    mapOf(
        "ara" to "ar",
        "ben" to "bn",
        "bul" to "bg",
        "cat" to "ca",
        "ces" to "cs",
        "chi" to "zh",
        "dan" to "da",
        "deu" to "de",
        "ell" to "el",
        "eng" to "en",
        "fas" to "fa",
        "fin" to "fi",
        "fra" to "fr",
        "hin" to "hi",
        "hun" to "hu",
        "ind" to "id",
        "ita" to "it",
        "jpn" to "ja",
        "kor" to "ko",
        "msa" to "ms",
        "nld" to "nl",
        "nor" to "no",
        "pol" to "pl",
        "por" to "pt",
        "ron" to "ro",
        "rus" to "ru",
        "spa" to "es",
        "swe" to "sv",
        "tha" to "th",
        "tur" to "tr",
        "ukr" to "uk",
        "vie" to "vi",
        "zho" to "zh",
    )

internal fun subtitleFormatFromMime(mimeType: String?): String {
    val value = mimeType?.trim()?.lowercase().orEmpty()
    return when {
        value.contains("ssa") -> "ass"
        value.contains("subrip") || value == "srt" -> "srt"
        value.contains("vtt") -> "vtt"
        value.isBlank() -> "vtt"
        else -> value
    }
}

internal fun defaultApplySubtitleTrackSelection(
    player: Player,
    language: String?,
    disabled: Boolean,
) {
    val builder = player.trackSelectionParameters.buildUpon()
    if (disabled) {
        builder
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
    } else {
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        language?.takeIf { it.isNotBlank() }?.let { lang ->
            builder.setPreferredTextLanguage(lang)
        }
    }
    player.trackSelectionParameters = builder.build()
}
