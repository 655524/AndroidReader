package com.sakana.reader.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sakana.reader.data.model.PageTurnMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Physical display corner radii in pixels (queried from Android 12+ WindowInsets.getRoundedCorner).
 */
data class ScreenCornerRadiiPx(
    val topLeft: Float,
    val topRight: Float,
    val bottomLeft: Float,
    val bottomRight: Float,
)

/**
 * Hardware-accelerated FULL-SCREEN page transition overlay powered by true GPU PixelCopy snapshots:
 * - SLIDE: Apple Books-inspired full-screen layered card slide — the entire screen (including top
 *   running header, body text, and bottom page number) glides as one unified sheet whose 4 corners
 *   match the device's physical OLED display corner curvature.
 * - CURL: Full-screen 3D cylindrical physical page curl with real crisp text on the turning page.
 * - FAST_FADE: Restrained full-screen rapid cross-fade.
 *
 * Renders seamlessly from progress = 0f..1f (never drops frame at 0f) so underlying WebView
 * page switch happens completely unseen with zero flicker.
 */
@Composable
fun PageTurnTransitionOverlay(
    snapshot: Bitmap?,
    mode: PageTurnMode,
    progress: Float,
    isForward: Boolean,
    touchYRatio: Float,
    paperBackColor: Color,
    isDark: Boolean,
    screenCorners: ScreenCornerRadiiPx,
    liftProgress: Float = 0f,
    modifier: Modifier = Modifier,
) {
    if (snapshot == null || snapshot.isRecycled) return
    val imageBitmap = remember(snapshot) { snapshot.asImageBitmap() }
    val p = progress.coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))

        when (mode) {
            PageTurnMode.FAST_FADE -> {
                val alpha = (1f - p).coerceIn(0f, 1f)
                if (alpha > 0.001f) {
                    drawImage(
                        image = imageBitmap,
                        dstSize = dstSize,
                        alpha = alpha
                    )
                }
            }

            PageTurnMode.SLIDE -> {
                // Depth dim veil over the revealed underlying full-screen page -> fades out smoothly as it rises
                val underDimMax = if (isDark) 0.48f else 0.17f
                val underDimAlpha = (underDimMax * (1f - p)).coerceIn(0f, 0.6f)
                if (underDimAlpha > 0.004f) {
                    drawRect(
                        color = Color.Black.copy(alpha = underDimAlpha),
                        topLeft = Offset.Zero,
                        size = Size(w, h)
                    )
                }

                // Shift the entire full-screen page sheet left (forward) or right (backward)
                val shiftX = if (isForward) -w * p else w * p
                val maxAllowedR = min(w, h) * 0.45f
                val rTL = screenCorners.topLeft.coerceIn(0f, maxAllowedR)
                val rTR = screenCorners.topRight.coerceIn(0f, maxAllowedR)
                val rBL = screenCorners.bottomLeft.coerceIn(0f, maxAllowedR)
                val rBR = screenCorners.bottomRight.coerceIn(0f, maxAllowedR)
                val leadingCorner = if (isForward) max(rTR, rBR) else max(rTL, rBL)

                // Soft depth shadow cast by the elevated full-screen sheet onto the lower page.
                // Starts slightly behind the curved corner arc so the shadow hugs the phone's corner radius seamlessly!
                val shadowW = 36.dp.toPx()
                val shadowFade = min(1f, p * 6f)
                val overlap = (leadingCorner * 0.55f).coerceAtMost(w * 0.2f)
                if (shadowFade > 0.004f) {
                    if (isForward) {
                        val edgeX = w + shiftX
                        if (edgeX > -shadowW && edgeX < w + 2f) {
                            val startX = edgeX - overlap
                            val endX = edgeX + shadowW
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.00f to Color.Black.copy(alpha = (if (isDark) 0.72f else 0.28f) * shadowFade),
                                    (overlap / (endX - startX).coerceAtLeast(1f)).coerceIn(0.05f, 0.75f) to
                                        Color.Black.copy(alpha = (if (isDark) 0.62f else 0.22f) * shadowFade),
                                    0.78f to Color.Black.copy(alpha = (if (isDark) 0.20f else 0.06f) * shadowFade),
                                    1.00f to Color.Transparent,
                                    startX = startX,
                                    endX = endX
                                ),
                                topLeft = Offset(startX, 0f),
                                size = Size((endX - startX).coerceAtLeast(1f), h)
                            )
                        }
                    } else {
                        val edgeX = shiftX
                        if (edgeX > 0f && edgeX < w + shadowW) {
                            val startX = edgeX - shadowW
                            val endX = edgeX + overlap
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.00f to Color.Transparent,
                                    0.22f to Color.Black.copy(alpha = (if (isDark) 0.20f else 0.06f) * shadowFade),
                                    (shadowW / (endX - startX).coerceAtLeast(1f)).coerceIn(0.25f, 0.95f) to
                                        Color.Black.copy(alpha = (if (isDark) 0.62f else 0.22f) * shadowFade),
                                    1.00f to Color.Black.copy(alpha = (if (isDark) 0.72f else 0.28f) * shadowFade),
                                    startX = startX,
                                    endX = endX
                                ),
                                topLeft = Offset(startX, 0f),
                                size = Size((endX - startX).coerceAtLeast(1f), h)
                            )
                        }
                    }
                }

                // Full-screen sliding sheet clipped to all 4 physical display corner radii!
                val cardRect = Rect(shiftX, 0f, shiftX + w, h)
                val cardRoundRect = RoundRect(
                    rect = cardRect,
                    topLeft = CornerRadius(rTL, rTL),
                    topRight = CornerRadius(rTR, rTR),
                    bottomRight = CornerRadius(rBR, rBR),
                    bottomLeft = CornerRadius(rBL, rBL),
                )
                val cardPath = Path().apply { addRoundRect(cardRoundRect) }

                clipPath(cardPath) {
                    withTransform({ translate(left = shiftX, top = 0f) }) {
                        drawImage(image = imageBitmap, dstSize = dstSize)
                    }
                    // Subtle tonal lift on dark backgrounds to express crisp front-vs-back hierarchy.
                    // Stays continuously active while finger holds/drags (even when pulled back to origin),
                    // melting smoothly back to black only when the finger releases.
                    val effectiveLift = if (isDark) max(liftProgress.coerceIn(0f, 1f), min(1f, p * 3.8f)) else 0f
                    val liftAlpha = 0.088f * effectiveLift
                    if (liftAlpha > 0.002f) {
                        drawRect(
                            color = Color.White.copy(alpha = liftAlpha),
                            topLeft = Offset(shiftX, 0f),
                            size = Size(w, h),
                            blendMode = BlendMode.Screen
                        )
                    }
                }

                // Whisper-thin rim highlight following the phone's exact rounded contour once lifted
                val rimFade = min(1f, p * 5f)
                if (rimFade > 0.01f) {
                    drawPath(
                        path = cardPath,
                        color = (if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.06f))
                            .copy(alpha = (if (isDark) 0.11f else 0.06f) * rimFade),
                        style = Stroke(width = 0.85.dp.toPx())
                    )
                }
            }

            PageTurnMode.CURL -> {
                val foldX = if (isForward) w * (1f - p) else w * p
                val env = sinLikeEnvelope(p)
                val tiltFactor = ((touchYRatio - 0.5f) * 0.18f * env).coerceIn(-0.12f, 0.12f)
                val topFoldX = (foldX - h * tiltFactor * 0.5f).coerceIn(-w * 0.2f, w * 1.15f)
                val bottomFoldX = (foldX + h * tiltFactor * 0.5f).coerceIn(-w * 0.2f, w * 1.15f)

                val frontPath = Path().apply {
                    if (isForward) {
                        moveTo(0f, 0f)
                        lineTo(topFoldX, 0f)
                        lineTo(bottomFoldX, h)
                        lineTo(0f, h)
                        close()
                    } else {
                        moveTo(topFoldX, 0f)
                        lineTo(w, 0f)
                        lineTo(w, h)
                        lineTo(bottomFoldX, h)
                        close()
                    }
                }
                clipPath(frontPath) {
                    drawImage(image = imageBitmap, dstSize = dstSize)
                }

                // Depth shadow & 3D cylindrical curled paper back for BOTH forward and backward turns!
                val shadowSpread = (w * 0.13f * env + 14f).coerceAtLeast(12f)
                val curlRadius = (w * 0.18f * env + 12f).coerceAtMost(w * 0.22f)
                if (p > 0.005f) {
                    if (isForward) {
                        // Forward turn (right -> left): shadow casts to RIGHT of fold, curl back lies to LEFT of fold
                        val shadowPath = Path().apply {
                            moveTo(topFoldX, 0f)
                            lineTo(topFoldX + shadowSpread, 0f)
                            lineTo(bottomFoldX + shadowSpread, h)
                            lineTo(bottomFoldX, h)
                            close()
                        }
                        clipPath(shadowPath) {
                            val sx = min(topFoldX, bottomFoldX)
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = if (isDark) 0.58f else 0.28f),
                                        Color.Black.copy(alpha = if (isDark) 0.18f else 0.08f),
                                        Color.Transparent,
                                    ),
                                    startX = sx,
                                    endX = sx + shadowSpread
                                ),
                                topLeft = Offset(sx, 0f),
                                size = Size(shadowSpread + abs(topFoldX - bottomFoldX), h)
                            )
                        }

                        val backLeftTop = topFoldX - curlRadius
                        val backLeftBottom = bottomFoldX - curlRadius
                        val curlBackPath = Path().apply {
                            moveTo(backLeftTop, 0f)
                            lineTo(topFoldX, 0f)
                            lineTo(bottomFoldX, h)
                            lineTo(backLeftBottom, h)
                            close()
                        }
                        clipPath(curlBackPath) {
                            val bx = min(backLeftTop, backLeftBottom)
                            val bxEnd = max(topFoldX, bottomFoldX)
                            drawRect(
                                color = if (isDark) Color(0xFF1D1D20) else paperBackColor,
                                topLeft = Offset(bx, 0f),
                                size = Size((bxEnd - bx).coerceAtLeast(1f), h)
                            )
                            withTransform({
                                translate(left = topFoldX + foldX, top = 0f)
                                scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                            }) {
                                drawImage(
                                    image = imageBitmap,
                                    dstSize = dstSize,
                                    alpha = if (isDark) 0.18f else 0.14f
                                )
                            }
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.00f to Color.Black.copy(alpha = if (isDark) 0.38f else 0.20f),
                                    0.32f to Color.White.copy(alpha = if (isDark) 0.14f else 0.42f),
                                    0.62f to Color.White.copy(alpha = if (isDark) 0.04f else 0.14f),
                                    1.00f to Color.Black.copy(alpha = if (isDark) 0.48f else 0.24f),
                                    startX = bx,
                                    endX = bxEnd.coerceAtLeast(bx + 1f)
                                ),
                                topLeft = Offset(bx, 0f),
                                size = Size((bxEnd - bx).coerceAtLeast(1f), h)
                            )
                        }
                    } else {
                        // Backward turn (left -> right): shadow casts to LEFT of fold onto revealed prev page,
                        // and 3D curled cylinder strip rises to the RIGHT of fold!
                        val shadowPath = Path().apply {
                            moveTo(topFoldX - shadowSpread, 0f)
                            lineTo(topFoldX, 0f)
                            lineTo(bottomFoldX, h)
                            lineTo(bottomFoldX - shadowSpread, h)
                            close()
                        }
                        clipPath(shadowPath) {
                            val sx = min(topFoldX, bottomFoldX) - shadowSpread
                            val sxEnd = max(topFoldX, bottomFoldX)
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = if (isDark) 0.18f else 0.08f),
                                        Color.Black.copy(alpha = if (isDark) 0.58f else 0.28f),
                                    ),
                                    startX = sx,
                                    endX = sxEnd.coerceAtLeast(sx + 1f)
                                ),
                                topLeft = Offset(sx, 0f),
                                size = Size((sxEnd - sx).coerceAtLeast(1f), h)
                            )
                        }

                        val backRightTop = topFoldX + curlRadius
                        val backRightBottom = bottomFoldX + curlRadius
                        val curlBackPath = Path().apply {
                            moveTo(topFoldX, 0f)
                            lineTo(backRightTop, 0f)
                            lineTo(backRightBottom, h)
                            lineTo(bottomFoldX, h)
                            close()
                        }
                        clipPath(curlBackPath) {
                            val bx = min(topFoldX, bottomFoldX)
                            val bxEnd = max(backRightTop, backRightBottom)
                            drawRect(
                                color = if (isDark) Color(0xFF1D1D20) else paperBackColor,
                                topLeft = Offset(bx, 0f),
                                size = Size((bxEnd - bx).coerceAtLeast(1f), h)
                            )
                            withTransform({
                                translate(left = topFoldX + foldX, top = 0f)
                                scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                            }) {
                                drawImage(
                                    image = imageBitmap,
                                    dstSize = dstSize,
                                    alpha = if (isDark) 0.18f else 0.14f
                                )
                            }
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.00f to Color.Black.copy(alpha = if (isDark) 0.48f else 0.24f),
                                    0.38f to Color.White.copy(alpha = if (isDark) 0.04f else 0.14f),
                                    0.68f to Color.White.copy(alpha = if (isDark) 0.14f else 0.42f),
                                    1.00f to Color.Black.copy(alpha = if (isDark) 0.38f else 0.20f),
                                    startX = bx,
                                    endX = bxEnd.coerceAtLeast(bx + 1f)
                                ),
                                topLeft = Offset(bx, 0f),
                                size = Size((bxEnd - bx).coerceAtLeast(1f), h)
                            )
                        }
                    }
                }
            }

            PageTurnMode.VERTICAL_SCROLL -> Unit
        }
    }
}

private fun sinLikeEnvelope(p: Float): Float {
    val clamped = p.coerceIn(0f, 1f)
    return 4f * clamped * (1f - clamped)
}
