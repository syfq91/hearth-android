package com.senjya.android.core.api

import android.view.Display
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCapabilitiesTest {
    @Test
    fun `hevc without Main10 support is not claimed as main 10`() {
        val caps =
            decideVideoCapabilities(
                hasAvc = true,
                hasHevc = true,
                hevcMain10 = false,
                hasVp9 = false,
                hasAv1 = false,
                maxWidth = 1920,
                maxHeight = 1080,
            )

        assertEquals(listOf("h264", "hevc"), caps.videoCodecs)
        assertEquals(listOf("baseline", "main", "high"), caps.videoProfiles)
        assertFalse(caps.videoProfiles.contains("main 10"))
    }

    @Test
    fun `hevc Main10 support adds main 10 profile`() {
        val caps =
            decideVideoCapabilities(
                hasAvc = true,
                hasHevc = true,
                hevcMain10 = true,
                hasVp9 = true,
                hasAv1 = true,
                maxWidth = 3840,
                maxHeight = 2160,
            )

        assertEquals(listOf("h264", "hevc", "vp9", "av1"), caps.videoCodecs)
        assertTrue(caps.videoProfiles.contains("main 10"))
        assertEquals(3840, caps.maxWidth)
        assertEquals(2160, caps.maxHeight)
    }

    @Test
    fun `missing decoders fall back to h264 and capped sizes`() {
        val caps =
            decideVideoCapabilities(
                hasAvc = false,
                hasHevc = false,
                hevcMain10 = false,
                hasVp9 = false,
                hasAv1 = false,
                maxWidth = 7680,
                maxHeight = 4320,
            )

        assertEquals(listOf("h264"), caps.videoCodecs)
        assertEquals(3840, caps.maxWidth)
        assertEquals(2160, caps.maxHeight)
    }

    @Test
    fun `unknown sizes fall back to 1080p`() {
        val caps =
            decideVideoCapabilities(
                hasAvc = true,
                hasHevc = false,
                hevcMain10 = false,
                hasVp9 = false,
                hasAv1 = false,
                maxWidth = 0,
                maxHeight = 0,
            )

        assertEquals(1920, caps.maxWidth)
        assertEquals(1080, caps.maxHeight)
    }

    @Test
    fun `probe on host environment stays conservative`() {
        val caps = probeDevicePlaybackCapabilities(null)

        assertEquals(listOf("h264"), caps.video.videoCodecs)
        assertFalse(caps.video.videoProfiles.contains("main 10"))
        assertEquals(listOf("aac"), caps.audio.audioCodecs)
        assertEquals(2, caps.audio.maxChannels)
        assertEquals(48_000, caps.audio.maxSampleRate)
        assertFalse(caps.hdrClaim)
    }

    @Test
    fun `audio codecs are claimed in preference order from probed decoders`() {
        val caps =
            decideAudioCapabilities(
                presentCodecs = setOf("eac3", "flac", "aac", "opus"),
                maxChannels = 6,
                maxSampleRate = 96_000,
            )

        assertEquals(listOf("aac", "opus", "flac", "eac3"), caps.audioCodecs)
        assertEquals(6, caps.maxChannels)
        assertEquals(96_000, caps.maxSampleRate)
    }

    @Test
    fun `missing audio decoders fall back to aac stereo 48k`() {
        val caps =
            decideAudioCapabilities(
                presentCodecs = emptySet(),
                maxChannels = 0,
                maxSampleRate = 0,
            )

        assertEquals(listOf("aac"), caps.audioCodecs)
        assertEquals(2, caps.maxChannels)
        assertEquals(48_000, caps.maxSampleRate)
    }

    @Test
    fun `audio channels and sample rate claims are capped`() {
        val caps =
            decideAudioCapabilities(
                presentCodecs = setOf("aac"),
                maxChannels = 32,
                maxSampleRate = 768_000,
            )

        assertEquals(8, caps.maxChannels)
        assertEquals(192_000, caps.maxSampleRate)
    }

    @Test
    fun `hdr claim requires both hdr display and main10 decoder`() {
        val main10Video =
            decideVideoCapabilities(
                hasAvc = true,
                hasHevc = true,
                hevcMain10 = true,
                hasVp9 = false,
                hasAv1 = false,
                maxWidth = 3840,
                maxHeight = 2160,
            )
        val sdrVideo =
            decideVideoCapabilities(
                hasAvc = true,
                hasHevc = true,
                hevcMain10 = false,
                hasVp9 = false,
                hasAv1 = false,
                maxWidth = 1920,
                maxHeight = 1080,
            )
        val audio = decideAudioCapabilities(setOf("aac"), 2, 48_000)

        assertTrue(
            DevicePlaybackCapabilities(main10Video, audio, hdrDisplaySupported = true).hdrClaim,
        )
        assertFalse(
            DevicePlaybackCapabilities(main10Video, audio, hdrDisplaySupported = false).hdrClaim,
        )
        assertFalse(
            DevicePlaybackCapabilities(sdrVideo, audio, hdrDisplaySupported = true).hdrClaim,
        )
    }

    @Test
    fun `preferred audio transcode format follows decodable preference`() {
        assertEquals("aac", preferredAudioTranscodeFormat(listOf("opus", "aac")))
        assertEquals("opus", preferredAudioTranscodeFormat(listOf("flac", "opus")))
        assertEquals("flac", preferredAudioTranscodeFormat(listOf("flac")))
        assertEquals("aac", preferredAudioTranscodeFormat(emptyList()))
    }

    @Test
    fun `hdr display support requires HDR10, HDR10+, or HLG`() {
        assertTrue(supportsHdr10OrHlg(intArrayOf(Display.HdrCapabilities.HDR_TYPE_HDR10)))
        assertTrue(supportsHdr10OrHlg(intArrayOf(Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS)))
        assertTrue(supportsHdr10OrHlg(intArrayOf(Display.HdrCapabilities.HDR_TYPE_HLG)))
        assertFalse(supportsHdr10OrHlg(intArrayOf(Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION)))
        assertFalse(supportsHdr10OrHlg(intArrayOf()))
    }
}
