package com.hearth.android.core.api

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
        val caps = probeDeviceVideoCapabilities()

        assertEquals(listOf("h264"), caps.videoCodecs)
        assertFalse(caps.videoProfiles.contains("main 10"))
    }
}
