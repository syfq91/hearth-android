package com.senjya.android.core.ui.focus

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.senjya.android.core.ui.theme.SenjyaSpacing
import com.senjya.android.core.ui.theme.SenjyaThemeTokens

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

fun Modifier.senjyaFocusRing(
    cornerRadius: Dp = 12.dp,
    strokeWidth: Dp = 2.dp,
    offset: Dp = 2.dp,
): Modifier =
    composed {
        var isFocused by remember { mutableStateOf(false) }
        val focusColor = SenjyaThemeTokens.colors.focus
        onFocusChanged { isFocused = it.isFocused }.drawWithContent {
            drawContent()
            if (isFocused) {
                val strokePx = strokeWidth.toPx()
                val offsetPx = offset.toPx() + strokePx / 2f
                val radiusPx = cornerRadius.toPx() + offsetPx
                drawRoundRect(
                    color = focusColor,
                    topLeft = Offset(-offsetPx, -offsetPx),
                    size = Size(size.width + offsetPx * 2f, size.height + offsetPx * 2f),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = strokePx),
                )
            }
        }
    }
