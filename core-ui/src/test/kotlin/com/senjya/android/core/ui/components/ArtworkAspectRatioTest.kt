package com.senjya.android.core.ui.components

import com.senjya.android.core.model.MediaItemType
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtworkAspectRatioTest {
    @Test
    fun `music artwork is square`() {
        assertEquals(1f, artworkAspectRatio(MediaItemType.ALBUM), 0f)
        assertEquals(1f, artworkAspectRatio(MediaItemType.TRACK), 0f)
    }

    @Test
    fun `episodes are 16 by 9`() {
        assertEquals(16f / 9f, artworkAspectRatio(MediaItemType.EPISODE), 0f)
    }

    @Test
    fun `non-music artwork is portrait`() {
        assertEquals(2f / 3f, artworkAspectRatio(MediaItemType.MOVIE), 0f)
        assertEquals(2f / 3f, artworkAspectRatio(MediaItemType.SERIES), 0f)
        assertEquals(2f / 3f, artworkAspectRatio(MediaItemType.BOOK), 0f)
        assertEquals(2f / 3f, artworkAspectRatio(MediaItemType.PERSON), 0f)
        assertEquals(2f / 3f, artworkAspectRatio(MediaItemType.UNKNOWN), 0f)
    }
}
