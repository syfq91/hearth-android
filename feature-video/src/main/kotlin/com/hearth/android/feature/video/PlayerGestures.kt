package com.hearth.android.feature.video

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerInputScope
import kotlin.math.abs

enum class VerticalSwipeZone {
    LEFT,
    CENTER,
    RIGHT,
}

internal fun classifySwipeZone(
    x: Float,
    width: Float,
): VerticalSwipeZone {
    if (width <= 0f) return VerticalSwipeZone.CENTER
    return when {
        x < width / 3f -> VerticalSwipeZone.LEFT
        x > width * 2f / 3f -> VerticalSwipeZone.RIGHT
        else -> VerticalSwipeZone.CENTER
    }
}

internal fun applyVerticalSwipeDelta(
    current: Float,
    deltaY: Float,
    containerHeight: Float,
): Float {
    val height = containerHeight.coerceAtLeast(1f)
    return (current - deltaY / height).coerceIn(0f, 1f)
}

internal fun applyPinchZoom(
    currentScale: Float,
    zoomChange: Float,
    minScale: Float = 1f,
    maxScale: Float = 3f,
): Float = (currentScale * zoomChange).coerceIn(minScale, maxScale)

/**
 * Detects two-finger pinch gestures without consuming single-finger taps or drags.
 */
internal suspend fun PointerInputScope.detectPinchZoom(onZoom: (zoomFactor: Float) -> Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var zoomed = false
        do {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            if (pressedCount >= 2) {
                val zoomChange = event.calculateZoom()
                if (zoomed || abs(1f - zoomChange) > 0.01f) {
                    zoomed = true
                    if (zoomChange != 1f) {
                        onZoom(zoomChange)
                    }
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}
