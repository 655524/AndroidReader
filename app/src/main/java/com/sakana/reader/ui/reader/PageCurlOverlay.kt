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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
 * Shared Apple Books-style two-tier rounded-edge drop shadow cast to the RIGHT of the top page's
 * trailing rounded edge (`shiftX + w`), ensuring zero rectangular corner overhang.
 */
private fun DrawScope.drawAppleBooksRightEdgeShadow(
    shiftX: Float,
    w: Float,
    h: Float,
    rTL: Float,
    rTR: Float,
    rBL: Float,
    rBR: Float,
    coverage: Float,
    isDark: Boolean,
    shadowPath: Path,
) {
    // Smoothly fade shadow in/out at both 0% and 100% coverage so resting pages stay razor-clean
    val edgeFade = min(1f, min(coverage, 1f - coverage) * 18f).coerceIn(0f, 1f)
    if (edgeFade <= 0.004f) return

    // Tier 1: Soft ambient penumbra (22dp) feathering into the dimmed underlying page
    val ambientSpread = 22.dp.toPx()
    val ambientSteps = 6
    val ambientTotal = if (isDark) 0.26f else 0.055f
    for (step in ambientSteps downTo 1) {
        val frac = step.toFloat() / ambientSteps.toFloat()
        val dx = ambientSpread * frac * frac
        val alpha = (ambientTotal * edgeFade * (1f - frac * 0.78f) / (ambientSteps * 0.62f))
            .coerceIn(0f, 0.14f)
        if (alpha > 0.001f) {
            shadowPath.reset()
            shadowPath.addRoundRect(
                RoundRect(
                    rect = Rect(shiftX + dx, 0f, shiftX + w + dx, h),
                    topLeft = CornerRadius(rTL, rTL),
                    topRight = CornerRadius(rTR, rTR),
                    bottomRight = CornerRadius(rBR, rBR),
                    bottomLeft = CornerRadius(rBL, rBL),
                )
            )
            drawPath(path = shadowPath, color = Color.Black.copy(alpha = alpha))
        }
    }

    // Tier 2: Crisp contact shadow right along the top sheet's rounded right edge (11dp)
    val contactSpread = 11.dp.toPx()
    val contactSteps = 7
    val contactTotal = if (isDark) 0.56f else 0.115f
    for (step in contactSteps downTo 1) {
        val frac = step.toFloat() / contactSteps.toFloat()
        val dx = contactSpread * frac * frac
        val alpha = (contactTotal * edgeFade * (1f - frac * 0.72f) / (contactSteps * 0.60f))
            .coerceIn(0f, 0.22f)
        if (alpha > 0.001f) {
            shadowPath.reset()
            shadowPath.addRoundRect(
                RoundRect(
                    rect = Rect(shiftX + dx, 0f, shiftX + w + dx, h),
                    topLeft = CornerRadius(rTL, rTL),
                    topRight = CornerRadius(rTR, rTR),
                    bottomRight = CornerRadius(rBR, rBR),
                    bottomLeft = CornerRadius(rBL, rBL),
                )
            )
            drawPath(path = shadowPath, color = Color.Black.copy(alpha = alpha))
        }
    }
}

/**
 * Stationary underlying page layer used during BACKWARD `PageTurnMode.SLIDE` turns (dragging right,
 * previous page sliding IN from the left on top of the current page).
 * Renders the current page snapshot at (0, 0), applies the coverage-proportional dimming veil
 * (`0 -> 0.26` light / `0 -> 0.52` dark), and casts the incoming top card's rounded-edge shadow
 * to the right onto the stationary underlying page.
 */
@Composable
fun PageTurnBackwardUnderlay(
    snapshot: Bitmap?,
    progressProvider: () -> Float,
    isDark: Boolean,
    screenCorners: ScreenCornerRadiiPx,
    modifier: Modifier = Modifier,
) {
    if (snapshot == null || snapshot.isRecycled) return
    val imageBitmap = remember(snapshot) { snapshot.asImageBitmap() }
    val shadowPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val p = progressProvider().coerceIn(0f, 1f)
        val dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))

        // Stationary current page underneath
        drawImage(image = imageBitmap, dstSize = dstSize)

        // Coverage-proportional full-page dimming veil (darkens linearly as incoming page covers more)
        val coverage = p
        val underDimMax = if (isDark) 0.52f else 0.26f
        val underDimAlpha = (underDimMax * coverage).coerceIn(0f, 0.65f)
        if (underDimAlpha > 0.004f) {
            drawRect(
                color = Color.Black.copy(alpha = underDimAlpha),
                topLeft = Offset.Zero,
                size = Size(w, h)
            )
        }

        // Rounded-edge drop shadow cast to the RIGHT of the incoming top sheet (`shiftX = -w * (1 - p)`)
        val shiftX = -w * (1f - p)
        val maxAllowedR = min(w, h) * 0.45f
        drawAppleBooksRightEdgeShadow(
            shiftX = shiftX,
            w = w,
            h = h,
            rTL = screenCorners.topLeft.coerceIn(0f, maxAllowedR),
            rTR = screenCorners.topRight.coerceIn(0f, maxAllowedR),
            rBL = screenCorners.bottomLeft.coerceIn(0f, maxAllowedR),
            rBR = screenCorners.bottomRight.coerceIn(0f, maxAllowedR),
            coverage = coverage,
            isDark = isDark,
            shadowPath = shadowPath,
        )
    }
}

/**
 * Hardware-accelerated FULL-SCREEN page transition overlay powered by true GPU PixelCopy snapshots:
 * - SLIDE: Apple Books-style physical book-stack hierarchy — the left sheet (current page on forward
 *   turns, incoming previous page on backward turns) is ALWAYS on top with physical display rounded
 *   corners, casting a crisp two-tier drop shadow to its right onto a coverage-dimmed underlying page.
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
    progressProvider: () -> Float,
    isForwardProvider: () -> Boolean,
    touchYRatioProvider: () -> Float,
    paperBackColor: Color,
    isDark: Boolean,
    screenCorners: ScreenCornerRadiiPx,
    liftProgressProvider: () -> Float = { 0f },
    underlayCoverAlphaProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    if (snapshot == null || snapshot.isRecycled) return
    val imageBitmap = remember(snapshot) { snapshot.asImageBitmap() }
    val cardPath = remember { Path() }
    val shadowPath = remember { Path() }
    val curlFrontPath = remember { Path() }
    val curlShadowPath = remember { Path() }
    val curlBackPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val p = progressProvider().coerceIn(0f, 1f)
        val isForward = isForwardProvider()
        val touchYRatio = touchYRatioProvider()
        val liftProgress = liftProgressProvider()
        val underlayCoverAlpha = underlayCoverAlphaProvider().coerceIn(0f, 1f)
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
                val maxAllowedR = min(w, h) * 0.45f
                val rTL = screenCorners.topLeft.coerceIn(0f, maxAllowedR)
                val rTR = screenCorners.topRight.coerceIn(0f, maxAllowedR)
                val rBL = screenCorners.bottomLeft.coerceIn(0f, maxAllowedR)
                val rBR = screenCorners.bottomRight.coerceIn(0f, maxAllowedR)

                if (isForward) {
                    // Forward turn (dragging left): live WebView (next page) is stationary underneath,
                    // while snapshot (current page) slides LEFT on top (`shiftX = 0 -> -w`).
                    if (underlayCoverAlpha > 0.004f) {
                        drawRect(
                            color = paperBackColor.copy(alpha = underlayCoverAlpha),
                            topLeft = Offset.Zero,
                            size = Size(w, h)
                        )
                    }

                    // Coverage-proportional full-page dimming veil over the revealed underlying page
                    val coverage = 1f - p
                    val underDimMax = if (isDark) 0.52f else 0.26f
                    val underDimAlpha = (underDimMax * coverage).coerceIn(0f, 0.65f)
                    if (underDimAlpha > 0.004f) {
                        drawRect(
                            color = Color.Black.copy(alpha = underDimAlpha),
                            topLeft = Offset.Zero,
                            size = Size(w, h)
                        )
                    }

                    val shiftX = -w * p
                    val cardRoundRect = RoundRect(
                        rect = Rect(shiftX, 0f, shiftX + w, h),
                        topLeft = CornerRadius(rTL, rTL),
                        topRight = CornerRadius(rTR, rTR),
                        bottomRight = CornerRadius(rBR, rBR),
                        bottomLeft = CornerRadius(rBL, rBL),
                    )
                    cardPath.reset()
                    cardPath.addRoundRect(cardRoundRect)

                    drawAppleBooksRightEdgeShadow(
                        shiftX = shiftX,
                        w = w,
                        h = h,
                        rTL = rTL,
                        rTR = rTR,
                        rBL = rBL,
                        rBR = rBR,
                        coverage = coverage,
                        isDark = isDark,
                        shadowPath = shadowPath,
                    )

                    clipPath(cardPath) {
                        withTransform({ translate(left = shiftX, top = 0f) }) {
                            drawImage(image = imageBitmap, dstSize = dstSize)
                        }
                        // Subtle tonal lift on dark backgrounds to express crisp front-vs-back hierarchy.
                        val effectiveLift = if (isDark) max(liftProgress.coerceIn(0f, 1f), min(1f, p * 3.8f)) else 0f
                        val liftAlpha = 0.075f * effectiveLift
                        if (liftAlpha > 0.002f) {
                            drawRect(
                                color = Color.White.copy(alpha = liftAlpha),
                                topLeft = Offset(shiftX, 0f),
                                size = Size(w, h),
                                blendMode = BlendMode.Screen
                            )
                        }
                    }

                    // Whisper-thin rim definition following the phone's exact rounded contour
                    val rimFade = min(1f, min(coverage, 1f - coverage) * 14f).coerceIn(0f, 1f)
                    if (rimFade > 0.01f) {
                        drawPath(
                            path = cardPath,
                            color = (if (isDark) Color.White else Color.Black)
                                .copy(alpha = (if (isDark) 0.11f else 0.055f) * rimFade),
                            style = Stroke(width = 0.65.dp.toPx())
                        )
                    }
                } else {
                    // Backward turn (dragging right): Layer 0.5 already rendered the stationary dimmed
                    // current page + drop shadow, and Layer 1 (live WebView previous page) slides IN
                    // from the left on top (`shiftX = -w * (1 - p)`). Here we only add the matching
                    // dark-mode lift + whisper-thin rounded rim over Layer 1's sliding card!
                    val coverage = p
                    val shiftX = -w * (1f - p)
                    val cardRoundRect = RoundRect(
                        rect = Rect(shiftX, 0f, shiftX + w, h),
                        topLeft = CornerRadius(rTL, rTL),
                        topRight = CornerRadius(rTR, rTR),
                        bottomRight = CornerRadius(rBR, rBR),
                        bottomLeft = CornerRadius(rBL, rBL),
                    )
                    cardPath.reset()
                    cardPath.addRoundRect(cardRoundRect)

                    val effectiveLift = if (isDark) max(liftProgress.coerceIn(0f, 1f), min(1f, p * 3.8f)) else 0f
                    val liftAlpha = 0.075f * effectiveLift
                    if (liftAlpha > 0.002f) {
                        clipPath(cardPath) {
                            drawRect(
                                color = Color.White.copy(alpha = liftAlpha),
                                topLeft = Offset(shiftX, 0f),
                                size = Size(w, h),
                                blendMode = BlendMode.Screen
                            )
                        }
                    }

                    val rimFade = min(1f, min(coverage, 1f - coverage) * 14f).coerceIn(0f, 1f)
                    if (rimFade > 0.01f) {
                        drawPath(
                            path = cardPath,
                            color = (if (isDark) Color.White else Color.Black)
                                .copy(alpha = (if (isDark) 0.11f else 0.055f) * rimFade),
                            style = Stroke(width = 0.65.dp.toPx())
                        )
                    }
                }
            }

            PageTurnMode.CURL -> {
                val foldX = if (isForward) w * (1f - p) else w * p
                val env = sinLikeEnvelope(p)
                val tiltFactor = ((touchYRatio - 0.5f) * 0.18f * env).coerceIn(-0.12f, 0.12f)
                val topFoldX = (foldX - h * tiltFactor * 0.5f).coerceIn(-w * 0.2f, w * 1.15f)
                val bottomFoldX = (foldX + h * tiltFactor * 0.5f).coerceIn(-w * 0.2f, w * 1.15f)

                curlFrontPath.reset()
                if (isForward) {
                    curlFrontPath.moveTo(0f, 0f)
                    curlFrontPath.lineTo(topFoldX, 0f)
                    curlFrontPath.lineTo(bottomFoldX, h)
                    curlFrontPath.lineTo(0f, h)
                } else {
                    curlFrontPath.moveTo(topFoldX, 0f)
                    curlFrontPath.lineTo(w, 0f)
                    curlFrontPath.lineTo(w, h)
                    curlFrontPath.lineTo(bottomFoldX, h)
                }
                curlFrontPath.close()
                clipPath(curlFrontPath) {
                    drawImage(image = imageBitmap, dstSize = dstSize)
                }

                // Depth shadow & 3D cylindrical curled paper back for BOTH forward and backward turns!
                val shadowSpread = (w * 0.13f * env + 14f).coerceAtLeast(12f)
                val curlRadius = (w * 0.18f * env + 12f).coerceAtMost(w * 0.22f)
                if (p > 0.005f) {
                    if (isForward) {
                        // Forward turn (right -> left): shadow casts to RIGHT of fold, curl back lies to LEFT of fold
                        curlShadowPath.reset()
                        curlShadowPath.moveTo(topFoldX, 0f)
                        curlShadowPath.lineTo(topFoldX + shadowSpread, 0f)
                        curlShadowPath.lineTo(bottomFoldX + shadowSpread, h)
                        curlShadowPath.lineTo(bottomFoldX, h)
                        curlShadowPath.close()
                        clipPath(curlShadowPath) {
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
                        curlBackPath.reset()
                        curlBackPath.moveTo(backLeftTop, 0f)
                        curlBackPath.lineTo(topFoldX, 0f)
                        curlBackPath.lineTo(bottomFoldX, h)
                        curlBackPath.lineTo(backLeftBottom, h)
                        curlBackPath.close()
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
                        curlShadowPath.reset()
                        curlShadowPath.moveTo(topFoldX - shadowSpread, 0f)
                        curlShadowPath.lineTo(topFoldX, 0f)
                        curlShadowPath.lineTo(bottomFoldX, h)
                        curlShadowPath.lineTo(bottomFoldX - shadowSpread, h)
                        curlShadowPath.close()
                        clipPath(curlShadowPath) {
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
                        curlBackPath.reset()
                        curlBackPath.moveTo(topFoldX, 0f)
                        curlBackPath.lineTo(backRightTop, 0f)
                        curlBackPath.lineTo(backRightBottom, h)
                        curlBackPath.lineTo(bottomFoldX, h)
                        curlBackPath.close()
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
