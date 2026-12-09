package com.hearth.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaSegmentTest {
    private val segments =
        listOf(
            MediaSegmentInfo(MediaSegmentType.INTRO, startMs = 0, endMs = 90_000),
            MediaSegmentInfo(MediaSegmentType.OUTRO, startMs = 3_400_000, endMs = 3_600_000),
        )

    @Test
    fun `activeAt returns the segment containing the position`() {
        assertEquals(MediaSegmentType.INTRO, segments.activeAt(45_000)?.type)
        assertEquals(MediaSegmentType.OUTRO, segments.activeAt(3_500_000)?.type)
    }

    @Test
    fun `activeAt is null outside segments and in the final half second`() {
        assertNull(segments.activeAt(600_000))
        assertNull(segments.activeAt(3_599_800))
        assertNull(emptyList<MediaSegmentInfo>().activeAt(0))
    }
}
