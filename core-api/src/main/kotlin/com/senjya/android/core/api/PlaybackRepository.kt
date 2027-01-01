package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.HlsApi
import com.senjya.android.core.api.generated.apis.ItemsApi
import com.senjya.android.core.api.generated.apis.PlaybackApi
import com.senjya.android.core.api.generated.apis.ShowsApi
import com.senjya.android.core.api.generated.apis.UsersApi
import com.senjya.android.core.api.generated.models.ClientCapabilities
import com.senjya.android.core.api.generated.models.MediaSegmentResponse
import com.senjya.android.core.api.generated.models.PlaybackInfoRequest
import com.senjya.android.core.api.generated.models.PlaybackInfoResponse
import com.senjya.android.core.api.generated.models.ProgressRequest
import com.senjya.android.core.api.generated.models.SessionSeekRequest
import com.senjya.android.core.api.generated.models.SessionStopRequest
import com.senjya.android.core.api.generated.models.SubtitleProfile
import com.senjya.android.core.api.generated.models.WatchedRequest
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.AutoPlayNextMode
import com.senjya.android.core.model.ChapterInfo
import com.senjya.android.core.model.EpisodeQueue
import com.senjya.android.core.model.FontAttachment
import com.senjya.android.core.model.MediaSegmentInfo
import com.senjya.android.core.model.MediaSegmentType
import com.senjya.android.core.model.NextEpisodeInfo
import com.senjya.android.core.model.PlaybackMode
import com.senjya.android.core.model.PlaybackNegotiationResult
import com.senjya.android.core.model.PlaybackProgressState
import com.senjya.android.core.model.PlaybackQuality
import com.senjya.android.core.model.PlaybackSession
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.UiMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Negotiates playback sessions, manages HLS seek/stop lifecycle, and syncs progress.
 */
interface PlaybackRepository {
    suspend fun negotiatePlayback(
        itemId: String,
        quality: PlaybackQuality = PlaybackQuality.AUTO,
        audioTrackIndex: Int? = null,
        subtitleTrackIndex: Int? = null,
        subtitleId: String? = null,
        startPositionMs: Long = 0L,
        forceBurnInSubtitles: Boolean = false,
        maxBitrateOverride: Int? = null,
    ): PlaybackNegotiationResult

    suspend fun seekHlsSession(
        sessionId: String,
        positionSeconds: Double,
    )

    suspend fun stopHlsSession(sessionId: String)

    suspend fun getSavedPositionMs(itemId: String): Long = 0L

    suspend fun reportProgress(
        itemId: String,
        positionMs: Long,
        durationMs: Long?,
        state: PlaybackProgressState,
    ): Result<Boolean> = Result.success(false)

    suspend fun getNextEpisodeForItem(itemId: String): NextEpisodeInfo? = null

    suspend fun getEpisodeQueueForItem(itemId: String): EpisodeQueue = EpisodeQueue(next = getNextEpisodeForItem(itemId))

    suspend fun getAutoPlayNextMode(): AutoPlayNextMode = AutoPlayNextMode.PROMPT

    suspend fun markWatched(
        itemId: String,
        watched: Boolean = true,
    ): Result<Boolean> = Result.success(watched)
}

@Singleton
class SenjyaPlaybackRepository
    @Inject
    constructor(
        private val serviceFactory: SenjyaServiceFactory,
        private val deviceIdentityStore: DeviceIdentityStore,
        private val capabilitiesProvider: DevicePlaybackCapabilitiesProvider,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : PlaybackRepository {
        override suspend fun negotiatePlayback(
            itemId: String,
            quality: PlaybackQuality,
            audioTrackIndex: Int?,
            subtitleTrackIndex: Int?,
            subtitleId: String?,
            startPositionMs: Long,
            forceBurnInSubtitles: Boolean,
            maxBitrateOverride: Int?,
        ): PlaybackNegotiationResult =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext PlaybackNegotiationResult.Error(UiMessage.Resource(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(PlaybackApi::class.java)
                            ?: return@withContext PlaybackNegotiationResult.Error(UiMessage.Resource(R.string.error_no_server_configured))

                    val capabilities =
                        if (maxBitrateOverride != null) {
                            defaultAndroidCapabilities().copy(maxBitrate = maxBitrateOverride)
                        } else {
                            defaultAndroidCapabilities()
                        }

                    val request =
                        PlaybackInfoRequest(
                            capabilities = capabilities,
                            audioTrackIndex = audioTrackIndex,
                            subtitleTrackIndex = subtitleTrackIndex,
                            subtitleId = subtitleId,
                            startTimeOffsetSeconds = BigDecimal.valueOf(startPositionMs / 1000.0),
                            targetMaxBitrate = maxBitrateOverride,
                            forceBurnInSubtitles = forceBurnInSubtitles,
                            quality = quality.toApiQuality(),
                        )

                    val response =
                        api.playbackInfoApiV1ItemsItemIdPlaybackInfoPost(
                            itemId = itemId,
                            playbackInfoRequest = request,
                        )

                    if (response.code() == HTTP_SERVICE_UNAVAILABLE) {
                        val retryAfter = response.headers()["Retry-After"]?.toIntOrNull() ?: DEFAULT_RETRY_AFTER_SECONDS
                        return@withContext PlaybackNegotiationResult.CapacityExceeded(retryAfter)
                    }
                    if (!response.isSuccessful) {
                        return@withContext PlaybackNegotiationResult.Error(
                            UiMessage.Resource(
                                R.string.error_http_detail_format,
                                listOf(response.code(), response.message()),
                            ),
                        )
                    }

                    val body =
                        response.body()
                            ?: return@withContext PlaybackNegotiationResult.Error(UiMessage.Resource(R.string.error_empty_playback_info))

                    val mode =
                        when (body.mode) {
                            PlaybackInfoResponse.Mode.DIRECT_PLAY -> PlaybackMode.DIRECT_PLAY
                            PlaybackInfoResponse.Mode.REMUX_HLS -> PlaybackMode.REMUX_HLS
                            PlaybackInfoResponse.Mode.TRANSCODE_HLS -> PlaybackMode.TRANSCODE_HLS
                        }
                    val rawPath =
                        if (mode == PlaybackMode.DIRECT_PLAY) {
                            body.url ?: body.hlsUrl
                        } else {
                            body.hlsUrl ?: body.url
                        } ?: return@withContext PlaybackNegotiationResult.Error(UiMessage.Resource(R.string.error_no_stream_url))

                    val embeddedUrlsByIndex =
                        body.embeddedSubtitleUrls.orEmpty().associateBy { it.index }

                    val embeddedSubs =
                        body.embeddedSubtitles.orEmpty().map { sub ->
                            val extUrl = embeddedUrlsByIndex[sub.index]?.url
                            val format = embeddedUrlsByIndex[sub.index]?.format ?: sub.codecName ?: "vtt"
                            SubtitleTrackOption(
                                id = "emb:${sub.index}",
                                streamIndex = sub.index,
                                label = sub.title ?: sub.language ?: "Subtitle ${sub.index}",
                                language = sub.languageCode ?: sub.language,
                                format = format,
                                isExternal = false,
                                url = extUrl?.let { resolveStreamUrl(baseUrl, it) },
                            )
                        }

                    val sidecarSubs =
                        body.subtitles.orEmpty().map { sub ->
                            SubtitleTrackOption(
                                id = sub.id,
                                streamIndex = null,
                                label = sub.name.ifBlank { sub.language ?: sub.format.uppercase() },
                                language = sub.languageCode ?: sub.language,
                                format = sub.format,
                                isExternal = true,
                                url = resolveStreamUrl(baseUrl, sub.url),
                            )
                        }

                    val audioTracks =
                        body.audioStreams.orEmpty().map { audio ->
                            AudioTrackOption(
                                index = audio.index,
                                codec = audio.codecName ?: "unknown",
                                language = audio.languageCode ?: audio.language,
                                title = audio.title,
                                channels = audio.channels,
                            )
                        }

                    val attachments =
                        body.attachments.orEmpty().map { att ->
                            FontAttachment(
                                index = att.index,
                                filename = att.filename ?: "font_${att.index}",
                                url = resolveStreamUrl(baseUrl, att.url),
                            )
                        }

                    val durationMs =
                        body.file.durationSeconds
                            ?.toDouble()
                            ?.times(1000.0)
                            ?.toLong() ?: 0L
                    val startOffsetMs =
                        body.startTimeSeconds
                            ?.toDouble()
                            ?.times(1000.0)
                            ?.toLong() ?: 0L

                    PlaybackNegotiationResult.Success(
                        PlaybackSession(
                            itemId = itemId,
                            fileId = body.file.id,
                            mode = mode,
                            streamUrl = resolveStreamUrl(baseUrl, rawPath),
                            sessionId = body.sessionId,
                            durationMs = durationMs,
                            startTimeOffsetMs = startOffsetMs,
                            audioTracks = audioTracks,
                            subtitleTracks = embeddedSubs + sidecarSubs,
                            attachments = attachments,
                            chapters = mapChapters(body.chapters),
                            segments = mapMediaSegments(body.segments),
                            burnInSubtitles = body.burnInComplexSubtitles == true,
                            reasons = body.reasons.orEmpty(),
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    PlaybackNegotiationResult.Error(e.toUiMessage())
                }
            }

        override suspend fun seekHlsSession(
            sessionId: String,
            positionSeconds: Double,
        ) {
            withContext(ioDispatcher) {
                try {
                    val api = serviceFactory.createAuthenticatedService(HlsApi::class.java) ?: return@withContext
                    api.seekHlsSessionApiV1HlsSessionIdSeekPost(
                        sessionId = sessionId,
                        sessionSeekRequest = SessionSeekRequest(positionSeconds = BigDecimal.valueOf(positionSeconds)),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: IOException) {
                    // Best-effort seek notification
                }
            }
        }

        override suspend fun stopHlsSession(sessionId: String) {
            withContext(ioDispatcher) {
                try {
                    val api = serviceFactory.createAuthenticatedService(HlsApi::class.java) ?: return@withContext
                    api.stopHlsSessionApiV1HlsSessionIdStopPost(
                        sessionId = sessionId,
                        sessionStopRequest = SessionStopRequest(),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: IOException) {
                    // Best-effort stop notification
                }
            }
        }

        override suspend fun getSavedPositionMs(itemId: String): Long =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(ItemsApi::class.java)
                            ?: return@withContext 0L
                    val response = api.getItemApiV1ItemsItemIdGet(itemId = itemId)
                    if (!response.isSuccessful) return@withContext 0L
                    val watchState = response.body()?.watchState ?: return@withContext 0L
                    if (watchState.watched == true) {
                        0L
                    } else {
                        (watchState.positionMs ?: 0).toLong().coerceAtLeast(0L)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: IOException) {
                    0L
                }
            }

        override suspend fun reportProgress(
            itemId: String,
            positionMs: Long,
            durationMs: Long?,
            state: PlaybackProgressState,
        ): Result<Boolean> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(PlaybackApi::class.java)
                            ?: return@withContext Result.failure(IOException("No server configured."))
                    val apiState =
                        when (state) {
                            PlaybackProgressState.PLAYING -> ProgressRequest.State.PLAYING
                            PlaybackProgressState.PAUSED -> ProgressRequest.State.PAUSED
                            PlaybackProgressState.STOPPED -> ProgressRequest.State.STOPPED
                        }
                    val identity = deviceIdentityStore.get()
                    val response =
                        api.reportProgressApiV1ItemsItemIdProgressPost(
                            itemId = itemId,
                            progressRequest =
                                ProgressRequest(
                                    positionMs = positionMs.coerceAtLeast(0L).toInt(),
                                    durationMs = durationMs?.takeIf { it > 0L }?.toInt(),
                                    state = apiState,
                                    clientName = identity.clientName,
                                    deviceId = identity.deviceId,
                                    deviceName = identity.deviceName,
                                ),
                        )
                    if (response.isSuccessful) {
                        Result.success(response.body()?.watched == true)
                    } else {
                        Result.failure(IOException("Progress report failed (HTTP ${response.code()})."))
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (io: IOException) {
                    Result.failure(io)
                }
            }

        override suspend fun getNextEpisodeForItem(itemId: String): NextEpisodeInfo? =
            withContext(ioDispatcher) {
                try {
                    val itemsApi =
                        serviceFactory.createAuthenticatedService(ItemsApi::class.java)
                            ?: return@withContext null
                    val itemRes = itemsApi.getItemApiV1ItemsItemIdGet(itemId = itemId)
                    if (!itemRes.isSuccessful) return@withContext null
                    val seriesId = itemRes.body()?.seriesId ?: return@withContext null

                    val showsApi =
                        serviceFactory.createAuthenticatedService(ShowsApi::class.java)
                            ?: return@withContext null
                    val nextRes = showsApi.getSeriesNextUpApiV1SeriesSeriesIdNextUpGet(seriesId = seriesId)
                    if (!nextRes.isSuccessful) return@withContext null
                    val next = nextRes.body() ?: return@withContext null
                    if (next.id == itemId) return@withContext null
                    NextEpisodeInfo(
                        episodeId = next.id,
                        seriesId = next.seriesId,
                        title = next.title,
                        seriesTitle = next.seriesTitle,
                        seasonNumber = next.seasonNumber,
                        episodeNumber = next.episodeNumber,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: IOException) {
                    null
                }
            }

        override suspend fun getEpisodeQueueForItem(itemId: String): EpisodeQueue =
            withContext(ioDispatcher) {
                try {
                    val showsApi =
                        serviceFactory.createAuthenticatedService(ShowsApi::class.java)
                            ?: return@withContext EpisodeQueue()
                    val detailRes = showsApi.getEpisodeDetailApiV1EpisodesEpisodeIdGet(episodeId = itemId)
                    val detail = if (detailRes.isSuccessful) detailRes.body() else null
                    val seasonId = detail?.seasonId
                    if (detail == null || seasonId == null) {
                        return@withContext EpisodeQueue(next = getNextEpisodeForItem(itemId))
                    }
                    val episodesRes =
                        showsApi.listSeasonEpisodesApiV1SeasonsSeasonIdEpisodesGet(seasonId = seasonId)
                    val episodes =
                        if (episodesRes.isSuccessful) {
                            episodesRes
                                .body()
                                .orEmpty()
                                .sortedWith(compareBy({ it.seasonNumber ?: 0 }, { it.episodeNumber ?: 0 }))
                        } else {
                            emptyList()
                        }
                    val idx = episodes.indexOfFirst { it.id == itemId }
                    if (idx < 0) {
                        return@withContext EpisodeQueue(next = getNextEpisodeForItem(itemId))
                    }
                    val previous =
                        episodes.getOrNull(idx - 1)?.let { prev ->
                            NextEpisodeInfo(
                                episodeId = prev.id,
                                seriesId = prev.seriesId,
                                title = prev.title,
                                seriesTitle = detail.seriesTitle,
                                seasonNumber = prev.seasonNumber,
                                episodeNumber = prev.episodeNumber,
                            )
                        }
                    val next =
                        episodes.getOrNull(idx + 1)?.let { nxt ->
                            NextEpisodeInfo(
                                episodeId = nxt.id,
                                seriesId = nxt.seriesId,
                                title = nxt.title,
                                seriesTitle = detail.seriesTitle,
                                seasonNumber = nxt.seasonNumber,
                                episodeNumber = nxt.episodeNumber,
                            )
                        } ?: getNextEpisodeForItem(itemId)
                    EpisodeQueue(previous = previous, next = next)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: IOException) {
                    EpisodeQueue(next = getNextEpisodeForItem(itemId))
                }
            }

        override suspend fun getAutoPlayNextMode(): AutoPlayNextMode =
            withContext(ioDispatcher) {
                try {
                    val usersApi =
                        serviceFactory.createAuthenticatedService(UsersApi::class.java)
                            ?: return@withContext AutoPlayNextMode.PROMPT
                    val response = usersApi.getMyPreferencesApiV1UsersMePreferencesGet()
                    if (!response.isSuccessful) return@withContext AutoPlayNextMode.PROMPT
                    mapAutoPlayNextMode(response.body()?.autoPlayNext)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: IOException) {
                    AutoPlayNextMode.PROMPT
                }
            }

        override suspend fun markWatched(
            itemId: String,
            watched: Boolean,
        ): Result<Boolean> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(PlaybackApi::class.java)
                            ?: return@withContext Result.failure(IOException("No server configured."))
                    val response =
                        api.setWatchedApiV1ItemsItemIdWatchedPost(
                            itemId = itemId,
                            watchedRequest = WatchedRequest(watched = watched),
                        )
                    if (response.isSuccessful) {
                        Result.success(response.body()?.watched ?: watched)
                    } else {
                        Result.failure(IOException("Mark watched failed (HTTP ${response.code()})."))
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (io: IOException) {
                    Result.failure(io)
                }
            }

        private fun defaultAndroidCapabilities(): ClientCapabilities {
            val probed = capabilitiesProvider.capabilities
            val audio = probed.audio
            return ClientCapabilities(
                containers = listOf("mp4", "mkv", "matroska,webm", "webm"),
                videoCodecs = probed.video.videoCodecs,
                videoProfiles = probed.video.videoProfiles,
                audioCodecs = audio.audioCodecs,
                videoTranscodeCodecs =
                    probed.video.videoCodecs.filter { it == "h264" || it == "hevc" },
                audioTranscodeCodecs = listOf(preferredAudioTranscodeFormat(audio.audioCodecs)),
                maxWidth = probed.video.maxWidth,
                maxHeight = probed.video.maxHeight,
                maxAudioChannels = audio.maxChannels,
                maxAudioSampleRate = audio.maxSampleRate,
                hdr = probed.hdrClaim,
                subtitleFormats = listOf("vtt", "ass", "srt"),
                subtitleProfiles =
                    listOf(
                        SubtitleProfile(format = "ass", method = "external"),
                        SubtitleProfile(format = "vtt", method = "external"),
                        SubtitleProfile(format = "srt", method = "external"),
                    ),
            )
        }

        private fun PlaybackQuality.toApiQuality(): PlaybackInfoRequest.Quality =
            when (this) {
                PlaybackQuality.AUTO -> PlaybackInfoRequest.Quality.AUTO
                PlaybackQuality.SD -> PlaybackInfoRequest.Quality.SD
                PlaybackQuality.HD -> PlaybackInfoRequest.Quality.HD
                PlaybackQuality.FHD -> PlaybackInfoRequest.Quality.FHD
                PlaybackQuality.UHD_4K -> PlaybackInfoRequest.Quality._4K
            }

        private companion object {
            const val HTTP_SERVICE_UNAVAILABLE = 503
            const val DEFAULT_RETRY_AFTER_SECONDS = 5
        }
    }

internal fun mapAutoPlayNextMode(raw: String?): AutoPlayNextMode =
    when (raw?.trim()?.lowercase()) {
        "yes" -> AutoPlayNextMode.YES
        "no" -> AutoPlayNextMode.NO
        else -> AutoPlayNextMode.PROMPT
    }

internal fun resolveStreamUrl(
    baseUrl: String,
    urlOrPath: String,
): String {
    if (urlOrPath.startsWith("http://", ignoreCase = true) ||
        urlOrPath.startsWith("https://", ignoreCase = true)
    ) {
        return urlOrPath
    }
    val cleanBase = baseUrl.trimEnd('/')
    val cleanPath = if (urlOrPath.startsWith("/")) urlOrPath else "/$urlOrPath"
    return "$cleanBase$cleanPath"
}

private val CREDITS_TITLE_REGEX =
    Regex("""\b(end[\s_-]*credits?|credits?|outro)\b""", RegexOption.IGNORE_CASE)

internal fun mapChapters(rawChapters: List<Map<String, Any>?>?): List<ChapterInfo> {
    if (rawChapters.isNullOrEmpty()) return emptyList()
    return rawChapters
        .mapNotNull { raw ->
            val startSeconds = (raw?.get("start_seconds") as? Number)?.toDouble() ?: return@mapNotNull null
            if (!startSeconds.isFinite() || startSeconds < 0.0) return@mapNotNull null
            val startMs = (startSeconds * 1000.0).toLong()
            val endSeconds = (raw["end_seconds"] as? Number)?.toDouble()
            val endMs =
                if (endSeconds != null && endSeconds.isFinite() && endSeconds >= startSeconds) {
                    (endSeconds * 1000.0).toLong()
                } else {
                    null
                }
            val title = (raw["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            val type = (raw["type"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            val isCredits =
                type.equals("credits", ignoreCase = true) ||
                    (title != null && CREDITS_TITLE_REGEX.containsMatchIn(title))
            ChapterInfo(
                startMs = startMs,
                endMs = endMs,
                title = title,
                type = type,
                isCredits = isCredits,
            )
        }.sortedBy { it.startMs }
}

internal fun mapMediaSegments(rawSegments: List<MediaSegmentResponse>?): List<MediaSegmentInfo> {
    if (rawSegments.isNullOrEmpty()) return emptyList()
    return rawSegments
        .mapNotNull { raw ->
            val startMs =
                raw.startSeconds
                    .toDouble()
                    .times(1000.0)
                    .toLong()
            val endMs =
                raw.endSeconds
                    .toDouble()
                    .times(1000.0)
                    .toLong()
            if (startMs < 0 || endMs <= startMs) return@mapNotNull null
            val type =
                when (raw.type) {
                    MediaSegmentResponse.Type.INTRO -> MediaSegmentType.INTRO
                    MediaSegmentResponse.Type.OUTRO -> MediaSegmentType.OUTRO
                    MediaSegmentResponse.Type.RECAP -> MediaSegmentType.RECAP
                    MediaSegmentResponse.Type.PREVIEW -> MediaSegmentType.PREVIEW
                    MediaSegmentResponse.Type.COMMERCIAL -> MediaSegmentType.COMMERCIAL
                }
            MediaSegmentInfo(
                type = type,
                startMs = startMs,
                endMs = endMs,
                title = raw.title?.trim()?.takeIf { it.isNotEmpty() },
            )
        }.sortedBy { it.startMs }
}
