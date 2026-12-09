package com.hearth.android.core.api

import com.hearth.android.core.api.generated.models.MediaSegmentResponse
import com.hearth.android.core.model.MediaSegmentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class MediaSegmentMappingTest {
    @Test
    fun `valid segments map and sort, invalid ranges are dropped`() {
        val mapped =
            mapMediaSegments(
                listOf(
                    MediaSegmentResponse(
                        type = MediaSegmentResponse.Type.OUTRO,
                        startSeconds = BigDecimal("3400"),
                        endSeconds = BigDecimal("3600"),
                        title = "End Credits",
                    ),
                    MediaSegmentResponse(
                        type = MediaSegmentResponse.Type.INTRO,
                        startSeconds = BigDecimal("0"),
                        endSeconds = BigDecimal("90"),
                    ),
                    MediaSegmentResponse(
                        type = MediaSegmentResponse.Type.RECAP,
                        startSeconds = BigDecimal("100"),
                        endSeconds = BigDecimal("100"),
                    ),
                ),
            )

        assertEquals(2, mapped.size)
        assertEquals(MediaSegmentType.INTRO, mapped[0].type)
        assertEquals(0L, mapped[0].startMs)
        assertEquals(90_000L, mapped[0].endMs)
        assertEquals(MediaSegmentType.OUTRO, mapped[1].type)
        assertEquals("End Credits", mapped[1].title)
    }

    @Test
    fun `null and empty segments map to empty`() {
        assertTrue(mapMediaSegments(null).isEmpty())
        assertTrue(mapMediaSegments(emptyList()).isEmpty())
    }
}
