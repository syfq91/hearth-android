package com.senjya.android.core.ui.focus

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.senjya.android.core.ui.theme.SenjyaSpacing

@OptIn(ExperimentalFoundationApi::class)
val CenterRowBringIntoViewSpec: BringIntoViewSpec =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(
            offset: Float,
            size: Float,
            containerSize: Float,
        ): Float {
            val targetLeadingEdge = (containerSize - size) / 2f
            return offset - targetLeadingEdge
        }
    }

@OptIn(ExperimentalFoundationApi::class)
fun paddedBringIntoViewSpec(marginPx: Float): BringIntoViewSpec =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(
            offset: Float,
            size: Float,
            containerSize: Float,
        ): Float {
            val trailingEdge = offset + size
            val safeTrailing = containerSize - marginPx
            return when {
                size >= containerSize - 2f * marginPx -> offset
                offset < marginPx -> offset - marginPx
                trailingEdge > safeTrailing -> trailingEdge - safeTrailing
                else -> 0f
            }
        }
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideCenterRowBringIntoView(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBringIntoViewSpec provides CenterRowBringIntoViewSpec, content = content)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvidePaddedHorizontalBringIntoView(
    margin: Dp = SenjyaSpacing.ScreenHorizontal,
    content: @Composable () -> Unit,
) {
    val marginPx = with(LocalDensity.current) { margin.toPx() }
    val spec = remember(marginPx) { paddedBringIntoViewSpec(marginPx) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}
