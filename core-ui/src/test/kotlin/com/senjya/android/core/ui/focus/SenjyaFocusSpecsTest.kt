package com.senjya.android.core.ui.focus

import androidx.compose.foundation.ExperimentalFoundationApi
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalFoundationApi::class)
class SenjyaFocusSpecsTest {
    @Test
    fun `center row spec centers item in container`() {
        val distance =
            CenterRowBringIntoViewSpec.calculateScrollDistance(
                offset = 200f,
                size = 100f,
                containerSize = 1000f,
            )
        // Target leading edge = (1000 - 100) / 2 = 450; delta = 200 - 450 = -250
        assertEquals(-250f, distance, 0.01f)
    }

    @Test
    fun `center row spec returns zero when item already centered`() {
        val distance =
            CenterRowBringIntoViewSpec.calculateScrollDistance(
                offset = 450f,
                size = 100f,
                containerSize = 1000f,
            )
        assertEquals(0f, distance, 0.01f)
    }

    @Test
    fun `padded spec returns zero when item sits inside margins`() {
        val spec = paddedBringIntoViewSpec(marginPx = 20f)
        val distance =
            spec.calculateScrollDistance(
                offset = 100f,
                size = 200f,
                containerSize = 500f,
            )
        assertEquals(0f, distance, 0.01f)
    }

    @Test
    fun `padded spec scrolls leading edge into safe margin`() {
        val spec = paddedBringIntoViewSpec(marginPx = 20f)
        val distance =
            spec.calculateScrollDistance(
                offset = 5f,
                size = 200f,
                containerSize = 500f,
            )
        assertEquals(-15f, distance, 0.01f)
    }

    @Test
    fun `padded spec scrolls trailing edge into safe margin`() {
        val spec = paddedBringIntoViewSpec(marginPx = 20f)
        val distance =
            spec.calculateScrollDistance(
                offset = 320f,
                size = 200f,
                containerSize = 500f,
            )
        // trailing = 520, safeTrailing = 480 -> delta = 40
        assertEquals(40f, distance, 0.01f)
    }
}
