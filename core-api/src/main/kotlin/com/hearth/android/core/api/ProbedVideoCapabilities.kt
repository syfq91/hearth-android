package com.hearth.android.core.api

import android.media.MediaCodecInfo
import android.media.MediaCodecList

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

internal fun probeDeviceVideoCapabilities(): ProbedVideoCapabilities =
    try {
        probeAndroidVideoCapabilities()
    } catch (_: Exception) {
        // Host-side unit tests and restricted environments: claim only the
        // universally supported AVC baseline-to-high profiles.
        ProbedVideoCapabilities(
            videoCodecs = listOf("h264"),
            videoProfiles = listOf("baseline", "main", "high"),
            maxWidth = FALLBACK_MAX_WIDTH,
            maxHeight = FALLBACK_MAX_HEIGHT,
        )
    }

private fun probeAndroidVideoCapabilities(): ProbedVideoCapabilities {
    var hasAvc = false
    var hasHevc = false
    var hevcMain10 = false
    var hasVp9 = false
    var hasAv1 = false
    var maxWidth = 0
    var maxHeight = 0

    val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
    for (info in codecList.codecInfos) {
        if (info.isEncoder) continue
        for (type in info.supportedTypes) {
            val caps = info.getCapabilitiesForType(type) ?: continue
            when (type) {
                MIME_AVC -> hasAvc = true
                MIME_HEVC -> {
                    hasHevc = true
                    if (!hevcMain10 && caps.supportsHevcMain10()) hevcMain10 = true
                }
                MIME_VP9 -> hasVp9 = true
                MIME_AV1 -> hasAv1 = true
            }
            caps.videoCapabilities?.let { vc ->
                vc.supportedWidths?.upper?.let { maxWidth = maxOf(maxWidth, it) }
                vc.supportedHeights?.upper?.let { maxHeight = maxOf(maxHeight, it) }
            }
        }
    }

    return decideVideoCapabilities(
        hasAvc = hasAvc,
        hasHevc = hasHevc,
        hevcMain10 = hevcMain10,
        hasVp9 = hasVp9,
        hasAv1 = hasAv1,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
    )
}

private fun MediaCodecInfo.CodecCapabilities.supportsHevcMain10(): Boolean {
    val maxMain10Level =
        profileLevels
            .filter { it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 }
            .maxOfOrNull { it.level } ?: return false
    if (maxMain10Level < MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel5) return false

    val vc = videoCapabilities ?: return false
    if (!vc.isSizeSupported(MAIN10_MIN_WIDTH, MAIN10_MIN_HEIGHT)) return false

    return colorFormats.any {
        it == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUVP010 ||
            it == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
    }
}
