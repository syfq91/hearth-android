package com.hearth.android.feature.video

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerGesturesTest {
    @Test
    fun `classifySwipeZone divides width into left, center, and right thirds`() {
        assertEquals(VerticalSwipeZone.LEFT, classifySwipeZone(x = 100f, width = 900f))
        assertEquals(VerticalSwipeZone.CENTER, classifySwipeZone(x = 450f, width = 900f))
        assertEquals(VerticalSwipeZone.RIGHT, classifySwipeZone(x = 750f, width = 900f))
        assertEquals(VerticalSwipeZone.CENTER, classifySwipeZone(x = 100f, width = 0f))
    }

    @Test
    fun `applyVerticalSwipeDelta increases on upward drag and clamps to 0 to 1`() {
        assertEquals(0.75f, applyVerticalSwipeDelta(current = 0.5f, deltaY = -250f, containerHeight = 1000f), 0.001f)
        assertEquals(0.25f, applyVerticalSwipeDelta(current = 0.5f, deltaY = 250f, containerHeight = 1000f), 0.001f)
        assertEquals(1f, applyVerticalSwipeDelta(current = 0.9f, deltaY = -500f, containerHeight = 1000f), 0.001f)
        assertEquals(0f, applyVerticalSwipeDelta(current = 0.1f, deltaY = 500f, containerHeight = 1000f), 0.001f)
    }

    @Test
    fun `applyPinchZoom scales and clamps between min and max`() {
        assertEquals(1.5f, applyPinchZoom(currentScale = 1.0f, zoomChange = 1.5f), 0.001f)
        assertEquals(3.0f, applyPinchZoom(currentScale = 2.5f, zoomChange = 2.0f), 0.001f)
        assertEquals(1.0f, applyPinchZoom(currentScale = 1.2f, zoomChange = 0.5f), 0.001f)
    }
}
