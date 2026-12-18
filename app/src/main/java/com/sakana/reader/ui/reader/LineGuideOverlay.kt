package com.sakana.reader.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Apple Books-style Line Guide overlay: highlights 1-3 lines of text and softly dims
 * the upper and lower regions to prevent line-skipping and reduce eye strain.
 * Users can smoothly drag the side handle vertically along the page.
 */
@Composable
fun LineGuideOverlay(
    enabled: Boolean,
    visibleLines: Int,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    dimAlpha: Float,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val density = LocalDensity.current
    val singleLineHeightPx = with(density) { (fontSizeSp * lineHeightMultiplier).dp.toPx() }
    val windowHeightPx = (singleLineHeightPx * visibleLines.coerceIn(1, 3) + with(density) { 10.dp.toPx() })
        .coerceAtLeast(with(density) { 32.dp.toPx() })

    var centerFraction by remember { mutableFloatStateOf(0.42f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val halfWin = windowHeightPx / 2f
        val centerY = (centerFraction * totalHeightPx).coerceIn(halfWin + 48f, (totalHeightPx - halfWin - 48f).coerceAtLeast(halfWin + 48f))
        val topShadeHeightDp = with(density) { (centerY - halfWin).coerceAtLeast(0f).toDp() }
        val winHeightDp = with(density) { windowHeightPx.toDp() }
        val shadeColor = if (isDark) {
            Color.Black.copy(alpha = dimAlpha.coerceIn(0.25f, 0.85f))
        } else {
            Color(0xFF141418).copy(alpha = (dimAlpha * 0.72f).coerceIn(0.18f, 0.68f))
        }

        // Top dimmed veil (non-blocking for underlying taps)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(topShadeHeightDp)
                .align(Alignment.TopCenter)
                .background(shadeColor)
        )

        // Highlighted reading band borders
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(winHeightDp)
                .offset { IntOffset(0, (centerY - halfWin).roundToInt()) }
                .border(
                    width = 0.8.dp,
                    color = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.14f)
                )
        ) {
            // Right-edge draggable glass thumb pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .width(24.dp)
                    .height(winHeightDp.coerceAtLeast(36.dp))
                    .pointerInput(totalHeightPx) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            centerFraction = (centerFraction + dragAmount / totalHeightPx).coerceIn(0.10f, 0.90f)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.62f)
                            else Color(0xFF007AFF).copy(alpha = 0.72f)
                        )
                )
            }
        }

        // Bottom dimmed veil
        val bottomTopPx = (centerY + halfWin).roundToInt()
        val bottomHeightDp = with(density) { (totalHeightPx - bottomTopPx).coerceAtLeast(0f).toDp() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bottomHeightDp)
                .align(Alignment.BottomCenter)
                .background(shadeColor)
        )
    }
}
