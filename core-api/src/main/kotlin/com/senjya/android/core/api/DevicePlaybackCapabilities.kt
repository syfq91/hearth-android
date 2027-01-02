package com.senjya.android.core.api

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.view.Display

/**
 * Video claims sent to the server during playback negotiation. Only codecs
 * and profiles backed by a real device decoder may be advertised; claiming
 * HEVC unconditionally makes the server direct-play 10-bit files that some
 * hardware decoders cannot handle.
 */
internal data class ProbedVideoCapabilities(
    val videoCodecs: List<String>,
    val videoProfiles: List<String>,
    val maxWidth: Int,
    val maxHeight: Int,
)

/**
 * Audio claims sent to the server during playback negotiation, likewise
 * derived from the decoders actually present on the device. The players use
 * a plain `DefaultRenderersFactory` (no FFmpeg extension), so the
 * `MediaCodecList` inventory matches what ExoPlayer can decode; if a
 * software-decoder extension is ever bundled, its codecs must be added here.
 */
internal data class ProbedAudioCapabilities(
    val audioCodecs: List<String>,
    val maxChannels: Int,
    val maxSampleRate: Int,
)

/**
 * Everything this device claims to the server at playback-negotiation time:
 * decodable video/audio codecs and ceilings, plus whether the attached
 * display can show HDR. [hdrClaim] additionally requires a decoder that can
 * handle 10-bit (HEVC Main10) video, since HDR10 content arrives as Main10.
 */
internal data class DevicePlaybackCapabilities(
    val video: ProbedVideoCapabilities,
    val audio: ProbedAudioCapabilities,
    val hdrDisplaySupported: Boolean,
) {
    val hdrClaim: Boolean
        get() = hdrDisplaySupported && video.videoProfiles.contains("main 10")
}

/**
 * Probes the device once and shares the result with every repository that
 * negotiates playback or builds stream URLs, so the claims stay consistent.
 * [withoutContext] is for host-side tests where no Android context exists.
 */
class DevicePlaybackCapabilitiesProvider(
    private val context: Context?,
) {
    private val staticCapabilities: DevicePlaybackCapabilities by lazy {
        probeDevicePlaybackCapabilities(context)
    }

    internal val capabilities: DevicePlaybackCapabilities
        get() =
            staticCapabilities.copy(
                hdrDisplaySupported = probeHdrDisplaySupported(context),
            )

    companion object {
        fun withoutContext(): DevicePlaybackCapabilitiesProvider = DevicePlaybackCapabilitiesProvider(null)
    }
}

private const val MIME_AVC = "video/avc"
private const val MIME_HEVC = "video/hevc"
private const val MIME_VP9 = "video/x-vnd.on2.vp9"
private const val MIME_AV1 = "video/av01"
private const val FALLBACK_MAX_WIDTH = 1920
private const val FALLBACK_MAX_HEIGHT = 1080
private const val CLAIM_MAX_WIDTH = 3840
private const val CLAIM_MAX_HEIGHT = 2160
private const val MAIN10_MIN_WIDTH = 1920
private const val MAIN10_MIN_HEIGHT = 1080

private const val FALLBACK_MAX_CHANNELS = 2
private const val FALLBACK_MAX_SAMPLE_RATE = 48_000
private const val CLAIM_MAX_CHANNELS = 8
private const val CLAIM_MAX_SAMPLE_RATE = 192_000

/** Server codec names in claim order, keyed by Android decoder MIME type. */
private val AUDIO_CODEC_BY_MIME =
    mapOf(
        "audio/mp4a-latm" to "aac",
        "audio/opus" to "opus",
        "audio/flac" to "flac",
        "audio/mpeg" to "mp3",
        "audio/vorbis" to "vorbis",
        "audio/ac3" to "ac3",
        "audio/eac3" to "eac3",
    )

private val AUDIO_CODEC_PREFERENCE = listOf("aac", "opus", "flac", "mp3", "vorbis", "ac3", "eac3")

/**
 * Codec to request when the server must transcode audio for this device:
 * the most widely decodable formats first, falling back to whatever the
 * device claims (ultimately AAC, which every Android audio stack decodes).
 */
internal fun preferredAudioTranscodeFormat(audioCodecs: List<String>): String =
    listOf("aac", "opus", "mp3").firstOrNull { it in audioCodecs }
        ?: audioCodecs.firstOrNull()
        ?: "aac"

internal fun decideVideoCapabilities(
    hasAvc: Boolean,
    hasHevc: Boolean,
    hevcMain10: Boolean,
    hasVp9: Boolean,
    hasAv1: Boolean,
    maxWidth: Int,
    maxHeight: Int,
): ProbedVideoCapabilities {
    val codecs =
        buildList {
            if (hasAvc) add("h264")
            if (hasHevc) add("hevc")
            if (hasVp9) add("vp9")
            if (hasAv1) add("av1")
        }
    val profiles =
        buildList {
            if (hasAvc) {
                add("baseline")
                add("main")
                add("high")
            }
            // Server only direct-plays HEVC Main10 when clients claim it.
            if (hasHevc && hevcMain10) add("main 10")
        }
    return ProbedVideoCapabilities(
        videoCodecs = codecs.ifEmpty { listOf("h264") },
        videoProfiles = profiles,
        maxWidth = maxWidth.takeIf { it > 0 }?.coerceAtMost(CLAIM_MAX_WIDTH) ?: FALLBACK_MAX_WIDTH,
        maxHeight = maxHeight.takeIf { it > 0 }?.coerceAtMost(CLAIM_MAX_HEIGHT) ?: FALLBACK_MAX_HEIGHT,
    )
}

internal fun decideAudioCapabilities(
    presentCodecs: Set<String>,
    maxChannels: Int,
    maxSampleRate: Int,
): ProbedAudioCapabilities {
    val codecs = AUDIO_CODEC_PREFERENCE.filter { it in presentCodecs }
    return ProbedAudioCapabilities(
        audioCodecs = codecs.ifEmpty { listOf("aac") },
        maxChannels =
            maxChannels.takeIf { it > 0 }?.coerceAtMost(CLAIM_MAX_CHANNELS) ?: FALLBACK_MAX_CHANNELS,
        maxSampleRate =
            maxSampleRate.takeIf { it > 0 }?.coerceAtMost(CLAIM_MAX_SAMPLE_RATE)
                ?: FALLBACK_MAX_SAMPLE_RATE,
    )
}

internal fun probeDevicePlaybackCapabilities(context: Context?): DevicePlaybackCapabilities =
    try {
        probeAndroidDeviceCapabilities(context)
    } catch (_: Exception) {
        // Host-side unit tests and restricted environments: claim only the
        // universally supported baseline — H264 video, AAC audio, 1080p/48kHz.
        DevicePlaybackCapabilities(
            video =
                ProbedVideoCapabilities(
                    videoCodecs = listOf("h264"),
                    videoProfiles = listOf("baseline", "main", "high"),
                    maxWidth = FALLBACK_MAX_WIDTH,
                    maxHeight = FALLBACK_MAX_HEIGHT,
                ),
            audio =
                ProbedAudioCapabilities(
                    audioCodecs = listOf("aac"),
                    maxChannels = FALLBACK_MAX_CHANNELS,
                    maxSampleRate = FALLBACK_MAX_SAMPLE_RATE,
                ),
            hdrDisplaySupported = false,
        )
    }

private fun probeAndroidDeviceCapabilities(context: Context?): DevicePlaybackCapabilities {
    var hasAvc = false
    var hasHevc = false
    var hevcMain10 = false
    var hasVp9 = false
    var hasAv1 = false
    var maxWidth = 0
    var maxHeight = 0

    val presentAudioCodecs = mutableSetOf<String>()
    var maxAudioChannels = 0
    var maxAudioSampleRate = 0

    val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
    for (info in codecList.codecInfos) {
        if (info.isEncoder) continue
        for (type in info.supportedTypes) {
            val caps = info.getCapabilitiesForType(type) ?: continue
            val isClaimedVideo =
                when (type) {
                    MIME_AVC -> {
                        hasAvc = true
                        true
                    }
                    MIME_HEVC -> {
                        hasHevc = true
                        if (!hevcMain10 && caps.supportsHevcMain10()) hevcMain10 = true
                        true
                    }
                    MIME_VP9 -> {
                        hasVp9 = true
                        true
                    }
                    MIME_AV1 -> {
                        hasAv1 = true
                        true
                    }
                    else -> false
                }
            val claimedAudioCodec = AUDIO_CODEC_BY_MIME[type]
            if (claimedAudioCodec != null) {
                presentAudioCodecs += claimedAudioCodec
                caps.audioCapabilities?.let { ac ->
                    val channels: Int = ac.maxInputChannelCount
                    maxAudioChannels = maxOf(maxAudioChannels, channels)
                    val sampleRate: Int? = ac.supportedSampleRates?.maxOrNull()
                    if (sampleRate != null) maxAudioSampleRate = maxOf(maxAudioSampleRate, sampleRate)
                }
            }
            if (isClaimedVideo) {
                caps.videoCapabilities?.let { vc ->
                    vc.supportedWidths?.upper?.let { maxWidth = maxOf(maxWidth, it) }
                    vc.supportedHeights?.upper?.let { maxHeight = maxOf(maxHeight, it) }
                }
            }
        }
    }

    return DevicePlaybackCapabilities(
        video =
            decideVideoCapabilities(
                hasAvc = hasAvc,
                hasHevc = hasHevc,
                hevcMain10 = hevcMain10,
                hasVp9 = hasVp9,
                hasAv1 = hasAv1,
                maxWidth = maxWidth,
                maxHeight = maxHeight,
            ),
        audio = decideAudioCapabilities(presentAudioCodecs, maxAudioChannels, maxAudioSampleRate),
        hdrDisplaySupported = probeHdrDisplaySupported(context),
    )
}

@Suppress("DEPRECATION")
private fun probeHdrDisplaySupported(context: Context?): Boolean {
    if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    return try {
        val displayManager =
            context.getSystemService(DisplayManager::class.java) ?: return false
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return false
        val types =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                display.mode.supportedHdrTypes
            } else {
                display.hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
            }
        supportsHdr10OrHlg(types)
    } catch (_: Exception) {
        false
    }
}

internal fun supportsHdr10OrHlg(supportedHdrTypes: IntArray): Boolean =
    Display.HdrCapabilities.HDR_TYPE_HDR10 in supportedHdrTypes ||
        Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS in supportedHdrTypes ||
        Display.HdrCapabilities.HDR_TYPE_HLG in supportedHdrTypes

private fun MediaCodecInfo.CodecCapabilities.supportsHevcMain10(): Boolean {
    val maxMain10Level =
        profileLevels
            .filter { it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 }
            .maxOfOrNull { it.level } ?: return false
    if (maxMain10Level < MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel5) return false

    val vc = videoCapabilities ?: return false
    if (!vc.isSizeSupported(MAIN10_MIN_WIDTH, MAIN10_MIN_HEIGHT)) return false

    val supportsP010 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    return colorFormats.any {
        (supportsP010 && it == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUVP010) ||
            it == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
    }
}
