package com.sakana.reader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Restrained Apple-style spring press feedback returning the current animated scale.
 */
@Composable
fun rememberApplePressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f,
): Float {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.66f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "apple_press_scale"
    )
    return scale
}

/**
 * Core Liquid Glass container powered by Kyant0/AndroidLiquidGlass (Backdrop):
 * - With a live [backdrop]: renders true AGSL RuntimeShader SDF lens refraction,
 *   chromatic dispersion, vibrancy, color luminance lift, Gaussian blur,
 *   directional AGSL specular rim [Highlight], sculpted concave [InnerShadow] meniscus,
 *   and touch-illuminated internal glass glow on clickable surfaces.
 * - Fallback when [backdrop] is null: multi-layered specular translucent surface.
 */
@Composable
fun LiquidGlassSurface(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    blurRadius: Dp = 6.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 24.dp,
    chromaticAberration: Boolean = true,
    strongTint: Boolean = false,
    crystalClear: Boolean = false,
    enableOuterShadow: Boolean = !crystalClear,
    highlightAngle: Float = 45f,
    elevation: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = ReaderTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale = if (onClick != null) {
        rememberApplePressScale(interactionSource, pressedScale = 0.945f)
    } else {
        1f
    }
    val pressGlow by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 1f else 0f,
        animationSpec = if (isPressed) {
            tween(durationMillis = 85, easing = FastOutSlowInEasing)
        } else {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "glass_press_glow"
    )
    val scaleModifier = if (onClick != null) {
        Modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
    } else {
        Modifier
    }
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    if (backdrop != null) {
        val isLightCrystal = !colors.isDark && crystalClear
        val surfaceTint = remember(colors.isDark, strongTint, crystalClear) {
            if (crystalClear) {
                if (colors.isDark) Color(0x20121216) else Color(0xA6FDFDFF)
            } else if (colors.isDark) {
                if (strongTint) Color(0x5A15151A) else Color(0x2C15151A)
            } else {
                if (strongTint) Color(0x88F4F5F8) else Color(0x7AEBEFF5)
            }
        }
        val topCausticSheen = remember(colors.isDark, crystalClear) {
            if (!colors.isDark && crystalClear) {
                // Airy diagonal top-left specular glow -> whisper-light bottom-right depth
                Brush.linearGradient(
                    0.00f to Color.White.copy(alpha = 0.28f),
                    0.36f to Color.Transparent,
                    0.78f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.035f),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                )
            } else {
                Brush.verticalGradient(
                    0.00f to Color.White.copy(
                        alpha = when {
                            colors.isDark && crystalClear -> 0.055f
                            colors.isDark -> 0.042f
                            else -> 0.24f
                        }
                    ),
                    0.34f to Color.Transparent,
                    0.80f to Color.Transparent,
                    1.00f to if (colors.isDark) {
                        Color.White.copy(alpha = if (crystalClear) 0.024f else 0.016f)
                    } else {
                        Color.Black.copy(alpha = 0.045f)
                    }
                )
            }
        }
        val crispBorder = remember(colors.isDark, crystalClear, strongTint) {
            if (colors.isDark) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (crystalClear) 0.17f else 0.14f),
                        Color.White.copy(alpha = 0.045f),
                        Color.White.copy(alpha = 0.018f),
                        Color.White.copy(alpha = if (crystalClear) 0.11f else 0.085f),
                    )
                )
            } else if (crystalClear) {
                // Fine airy light-black hairline matching glass popover cards, gently deepest at bottom-right
                Brush.linearGradient(
                    0.00f to Color.Black.copy(alpha = 0.13f),
                    0.45f to Color.Black.copy(alpha = 0.17f),
                    1.00f to Color.Black.copy(alpha = 0.24f),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                )
            } else {
                // Continuous delicate light-black hairline so glass cards/pills separate crisply from white backgrounds!
                Brush.linearGradient(
                    0.00f to Color.Black.copy(alpha = 0.14f),
                    0.50f to Color.Black.copy(alpha = 0.17f),
                    1.00f to Color.Black.copy(alpha = 0.24f),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                )
            }
        }
        val pressFlashColor = if (colors.isDark) {
            Color.White.copy(alpha = 0.14f * pressGlow)
        } else {
            Color.White.copy(alpha = 0.34f * pressGlow)
        }

        val backdropModifier = Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                colorControls(
                    brightness = if (colors.isDark) {
                        if (crystalClear) 0.03f else 0.02f
                    } else {
                        if (crystalClear) 0.015f else -0.01f
                    },
                    contrast = 1.025f,
                    saturation = if (colors.isDark) 1.12f else 1.08f,
                )
                blur(blurRadius.toPx())
                lens(
                    refractionHeight = refractionHeight.toPx(),
                    refractionAmount = refractionAmount.toPx(),
                    depthEffect = true,
                    chromaticAberration = chromaticAberration,
                )
            },
            highlight = if (isLightCrystal) {
                // Avoid symmetric 180-deg HighlightStyle.Default washing out the bottom-right dark rim
                null
            } else {
                {
                    if (colors.isDark) {
                        Highlight(
                            width = if (crystalClear) 0.7.dp else 0.6.dp,
                            blurRadius = 0.55.dp,
                            alpha = (0.82f + 0.14f * pressGlow).coerceAtMost(0.96f),
                            style = HighlightStyle.Default(
                                color = Color.White.copy(
                                    alpha = ((if (crystalClear) 0.24f else 0.18f) + 0.14f * pressGlow).coerceAtMost(0.42f)
                                ),
                                blendMode = BlendMode.Plus,
                                angle = highlightAngle,
                                falloff = 1.65f,
                            )
                        )
                    } else {
                        Highlight(
                            width = 0.65.dp,
                            blurRadius = 0.55.dp,
                            alpha = 0.90f,
                            style = HighlightStyle.Default(
                                color = Color.White.copy(alpha = 0.56f),
                                blendMode = BlendMode.SrcOver,
                                angle = highlightAngle,
                                falloff = 1.50f,
                            )
                        )
                    }
                }
            },
            shadow = if (enableOuterShadow) {
                {
                    Shadow(
                        radius = elevation.coerceIn(8.dp, 18.dp),
                        offset = DpOffset(0.dp, 5.dp),
                        color = Color.Black.copy(alpha = if (colors.isDark) 0.34f else 0.11f),
                    )
                }
            } else {
                null
            },
            innerShadow = {
                if (colors.isDark) {
                    InnerShadow(
                        radius = if (crystalClear) 7.dp else 10.dp,
                        offset = DpOffset(0.dp, 1.2.dp),
                        color = Color.White.copy(
                            alpha = (if (crystalClear) 0.055f else 0.038f) + 0.04f * pressGlow
                        ),
                        blendMode = BlendMode.Plus,
                    )
                } else if (crystalClear) {
                    // Whisper-light concave glass shadow hugging the bottom-right arc
                    InnerShadow(
                        radius = 7.0.dp,
                        offset = DpOffset((-1.2).dp, (-1.2).dp),
                        color = Color.Black.copy(alpha = 0.055f),
                    )
                } else {
                    InnerShadow(
                        radius = 9.5.dp,
                        offset = DpOffset(0.dp, 1.5.dp),
                        color = Color.Black.copy(alpha = 0.075f),
                    )
                }
            },
            onDrawSurface = {
                drawRect(surfaceTint)
                drawRect(topCausticSheen)
                if (pressGlow > 0.005f) {
                    drawRect(pressFlashColor)
                }
            }
        )

        Box(
            modifier = modifier
                .then(scaleModifier)
                .then(backdropModifier)
                .clip(shape)
                .border(
                    width = when {
                        isLightCrystal -> 0.85.dp
                        !colors.isDark -> 0.8.dp
                        else -> 0.6.dp
                    },
                    brush = crispBorder,
                    shape = shape
                )
                .then(clickModifier),
            content = content
        )
    } else {
        val tintColor = if (strongTint) colors.glassTintStrong else colors.glassTint
        val isLightFallbackCircle = !colors.isDark && shape == CircleShape
        val borderBrush = remember(colors.isDark, isLightFallbackCircle) {
            if (colors.isDark) {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.02f),
                        Color.White.copy(alpha = 0.10f),
                    )
                )
            } else if (isLightFallbackCircle) {
                Brush.linearGradient(
                    0.00f to Color.Black.copy(alpha = 0.13f),
                    0.45f to Color.Black.copy(alpha = 0.17f),
                    1.00f to Color.Black.copy(alpha = 0.24f),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                )
            } else {
                Brush.linearGradient(
                    0.00f to Color.Black.copy(alpha = 0.14f),
                    0.50f to Color.Black.copy(alpha = 0.17f),
                    1.00f to Color.Black.copy(alpha = 0.24f),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                )
            }
        }
        val innerSheen = remember(colors.isDark, isLightFallbackCircle) {
            if (colors.isDark) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.06f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.14f),
                    )
                )
            } else if (isLightFallbackCircle) {
                Brush.linearGradient(
                    0.00f to Color.White.copy(alpha = 0.28f),
                    0.38f to Color.Transparent,
                    0.78f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.03f),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.44f),
                        Color.White.copy(alpha = 0.08f),
                        Color.Black.copy(alpha = 0.045f),
                    )
                )
            }
        }
        val fallbackPressFlash = if (colors.isDark) {
            Color.White.copy(alpha = 0.12f * pressGlow)
        } else {
            Color.White.copy(alpha = 0.26f * pressGlow)
        }
        Box(
            modifier = modifier
                .then(scaleModifier)
                .then(
                    if (enableOuterShadow) {
                        Modifier.shadow(
                            elevation = elevation,
                            shape = shape,
                            ambientColor = if (colors.isDark) Color.Black else Color.Black.copy(alpha = 0.14f),
                            spotColor = if (colors.isDark) Color.Black else Color.Black.copy(alpha = 0.16f),
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(tintColor)
                .background(innerSheen)
                .then(if (pressGlow > 0.005f) Modifier.background(fallbackPressFlash) else Modifier)
                .border(width = if (colors.isDark) 0.6.dp else 0.85.dp, brush = borderBrush, shape = shape)
                .then(clickModifier),
            content = content
        )
    }
}

/**
 * Circular Liquid Glass icon button with true spherical lens refraction & tactile press illumination.
 */
@Composable
fun LiquidGlassCircleButton(
    backdrop: Backdrop?,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    crystalClear: Boolean = false,
    iconTint: Color = ReaderTheme.colors.labelPrimary,
) {
    LiquidGlassSurface(
        backdrop = backdrop,
        shape = CircleShape,
        blurRadius = if (crystalClear) 2.8.dp else 4.5.dp,
        refractionHeight = if (crystalClear) 15.dp else 11.dp,
        refractionAmount = if (crystalClear) 28.dp else 20.dp,
        chromaticAberration = true,
        crystalClear = crystalClear,
        elevation = 8.dp,
        onClick = onClick,
        modifier = modifier.size(size)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .size(iconSize)
                .align(Alignment.Center)
        )
    }
}

data class GlassNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
)

/**
 * Floating 3-tab iOS 26 Liquid Glass Pill Navigation Bar powered by Kyant0/AndroidLiquidGlass.
 * Supports BOTH:
 * 1) Instant tap selection on any tab
 * 2) Press-and-drag scrubbing on the inner liquid-glass oval lens across tabs with continuous
 *    optical melt (frosted pill -> crystal magnifying lens), velocity-reactive liquid inertia,
 *    dynamic AGSL specular angle shimmer, spring physics, and crisp haptic ticks!
 */
@Composable
fun LiquidGlassBottomNavBar(
    backdrop: Backdrop,
    items: List<GlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    darkUnderlayOverlap: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestSelected by rememberUpdatedState(selectedIndex)

    var isPressedOrDragging by remember { mutableStateOf(false) }
    var activePreviewIndex by remember(selectedIndex) { mutableIntStateOf(selectedIndex) }
    val pillFractionAnim = remember { Animatable(selectedIndex.toFloat()) }

    // Velocity-reactive liquid stretch & highlight shimmer (auto-settles when finger holds still)
    var rawDragVelocity by remember { mutableFloatStateOf(0f) }
    var dragMoveStamp by remember { mutableIntStateOf(0) }
    LaunchedEffect(dragMoveStamp, isPressedOrDragging) {
        if (!isPressedOrDragging) {
            rawDragVelocity = 0f
        } else if (abs(rawDragVelocity) > 0.01f) {
            delay(75L)
            rawDragVelocity = 0f
        }
    }
    val smoothVelocity by animateFloatAsState(
        targetValue = if (isPressedOrDragging) rawDragVelocity else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow),
        label = "nav_lens_velocity"
    )

    // Sync spring animation when tab changes externally (e.g., BackHandler or tap)
    LaunchedEffect(selectedIndex) {
        if (!isPressedOrDragging) {
            activePreviewIndex = selectedIndex
            pillFractionAnim.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    // Continuous spring progress (0 = calm resting frosted lens, 1 = overflowing crystal water lens!)
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressedOrDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "nav_lens_press_progress"
    )

    val stretchFactor = abs(smoothVelocity)
    val lensScaleX = lerp(1.0f, 1.15f, pressProgress) * (1f + stretchFactor * 0.055f)
    val lensScaleY = lerp(1.0f, 1.32f, pressProgress) * (1f - stretchFactor * 0.032f)

    // Smoothly adapts Light-Mode glass frosting & text contrast when dark UI (e.g. solid black
    // "继续阅读" button or dark book covers) scrolls beneath the floating Liquid Glass dock!
    val smoothDarkOverlap by animateFloatAsState(
        targetValue = if (colors.isDark) 0f else darkUnderlayOverlap.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 160),
        label = "nav_dark_underlay_overlap"
    )

    val dockSurfaceTint = if (colors.isDark) {
        Color(0x1E141418)
    } else {
        // Cool pearl frost: calm silver-white over #FFFFFF pages (never glaring!), yet lifts
        // cleanly to readable frosted silver over solid black buttons / dark covers!
        Color(0xFFECEEF3).copy(alpha = lerp(0.54f, 0.78f, smoothDarkOverlap))
    }
    val dockTopSheen = remember(colors.isDark) {
        Brush.verticalGradient(
            0.00f to Color.White.copy(alpha = if (colors.isDark) 0.055f else 0.22f),
            0.28f to Color.Transparent,
            0.84f to Color.Transparent,
            1.00f to if (colors.isDark) Color.White.copy(alpha = 0.02f) else Color.Black.copy(alpha = 0.045f),
        )
    }
    val dockBorderBrush = remember(colors.isDark) {
        if (colors.isDark) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.045f),
                    Color.White.copy(alpha = 0.018f),
                    Color.White.copy(alpha = 0.10f),
                )
            )
        } else {
            Brush.linearGradient(
                0.00f to Color.Black.copy(alpha = 0.14f),
                0.50f to Color.Black.copy(alpha = 0.17f),
                1.00f to Color.Black.copy(alpha = 0.24f),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        }
    }

    val navHorizontalPad = if (items.size >= 4) 18.dp else 36.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = navHorizontalPad, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer wrapper intentionally NOT clipped so the active glass oval smoothly overflows
        // above & below the 64dp base glass platform when held/dragged!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            contentAlignment = Alignment.Center
        ) {
            // Base floating Liquid Glass dock platform with sculpted concave meniscus & crisp rim refraction
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { CircleShape },
                        effects = {
                            vibrancy()
                            colorControls(
                                brightness = if (colors.isDark) {
                                    0.03f
                                } else {
                                    lerp(-0.02f, 0.045f, smoothDarkOverlap)
                                },
                                contrast = if (colors.isDark) 1.04f else 1.02f,
                                saturation = if (colors.isDark) 1.15f else 1.04f,
                            )
                            blur((if (colors.isDark) 3.6.dp else lerp(5.2f, 7.0f, smoothDarkOverlap).dp).toPx())
                            lens(
                                refractionHeight = (if (colors.isDark) 20.dp else 17.dp).toPx(),
                                refractionAmount = (if (colors.isDark) 38.dp else 28.dp).toPx(),
                                depthEffect = true,
                                chromaticAberration = true,
                            )
                        },
                        highlight = {
                            if (colors.isDark) {
                                Highlight(
                                    width = 0.7.dp,
                                    blurRadius = 0.55.dp,
                                    alpha = 0.85f,
                                    style = HighlightStyle.Default(
                                        color = Color.White.copy(alpha = 0.22f),
                                        blendMode = BlendMode.Plus,
                                        angle = 45f,
                                        falloff = 1.65f,
                                    )
                                )
                            } else {
                                Highlight(
                                    width = 0.7.dp,
                                    blurRadius = 0.55.dp,
                                    alpha = 0.72f,
                                    style = HighlightStyle.Default(
                                        color = Color.White.copy(alpha = 0.34f),
                                        blendMode = BlendMode.SrcOver,
                                        angle = 45f,
                                        falloff = 1.65f,
                                    )
                                )
                            }
                        },
                        shadow = {
                            Shadow(
                                radius = 18.dp,
                                offset = DpOffset(0.dp, 6.dp),
                                color = Color.Black.copy(alpha = if (colors.isDark) 0.38f else 0.12f),
                            )
                        },
                        innerShadow = {
                            if (colors.isDark) {
                                InnerShadow(
                                    radius = 8.dp,
                                    offset = DpOffset(0.dp, 1.3.dp),
                                    color = Color.White.copy(alpha = 0.045f),
                                    blendMode = BlendMode.Plus,
                                )
                            } else {
                                InnerShadow(
                                    radius = 9.dp,
                                    offset = DpOffset(0.dp, 1.5.dp),
                                    color = Color.Black.copy(alpha = 0.085f),
                                )
                            }
                        },
                        onDrawSurface = {
                            drawRect(dockSurfaceTint)
                            drawRect(dockTopSheen)
                        }
                    )
                    .clip(CircleShape)
                    .border(width = if (colors.isDark) 0.55.dp else 0.85.dp, brush = dockBorderBrush, shape = CircleShape)
            )

            // Unclipped interactive layer hosting the overflowing oval lens & tab items
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                val count = items.size.coerceAtLeast(1)
                val itemWidthDp = maxWidth / count
                val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val itemWidthPx = totalWidthPx / count

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(count, totalWidthPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startX = down.position.x
                                var totalDragX = 0f
                                var isScrubbing = false
                                var lastTickIdx = latestSelected
                                isPressedOrDragging = true
                                rawDragVelocity = 0f

                                // On press, move preview oval gently under finger without switching page yet
                                val downTabIdx = (startX / itemWidthPx).toInt().coerceIn(0, count - 1)
                                if (downTabIdx != latestSelected) {
                                    activePreviewIndex = downTabIdx
                                    lastTickIdx = downTabIdx
                                    scope.launch {
                                        pillFractionAnim.animateTo(
                                            downTabIdx.toFloat(),
                                            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                        )
                                    }
                                }

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        // Commit tab switch ONLY upon releasing the finger!
                                        val finalIdx = if (isScrubbing) {
                                            pillFractionAnim.value.roundToInt().coerceIn(0, count - 1)
                                        } else {
                                            (change.position.x / itemWidthPx).toInt().coerceIn(0, count - 1)
                                        }
                                        isPressedOrDragging = false
                                        rawDragVelocity = 0f
                                        activePreviewIndex = finalIdx
                                        if (finalIdx != latestSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnSelect(finalIdx)
                                        }
                                        scope.launch {
                                            pillFractionAnim.animateTo(
                                                targetValue = finalIdx.toFloat(),
                                                animationSpec = spring(
                                                    dampingRatio = 0.70f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                        break
                                    }

                                    val delta = change.positionChange()
                                    totalDragX += abs(delta.x)
                                    if (!isScrubbing && totalDragX > 8f) {
                                        isScrubbing = true
                                    }
                                    if (isScrubbing) {
                                        change.consume()
                                        // Smoothly track horizontal velocity for subtle water-droplet stretch
                                        val velSample = (delta.x / itemWidthPx * 6.5f).coerceIn(-1f, 1f)
                                        rawDragVelocity = (rawDragVelocity * 0.65f + velSample * 0.35f).coerceIn(-1f, 1f)
                                        dragMoveStamp++

                                        // Smoothly translate the glass lens under finger; preview highlight + tick ONLY
                                        val rawSlot = (change.position.x - itemWidthPx * 0.5f) / itemWidthPx
                                        val clampedSlot = rawSlot.coerceIn(-0.08f, (count - 1) + 0.08f)
                                        scope.launch { pillFractionAnim.snapTo(clampedSlot) }

                                        val hoveredIdx = clampedSlot.roundToInt().coerceIn(0, count - 1)
                                        if (hoveredIdx != lastTickIdx) {
                                            lastTickIdx = hoveredIdx
                                            activePreviewIndex = hoveredIdx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // Sliding active Liquid Glass magnifying oval lens (continuous optical melt + dynamic caustic rim!)
                    val offsetXPx = (pillFractionAnim.value * itemWidthPx).roundToInt()
                    val lensBlurDp = lerp(3.5f, 0.75f, pressProgress).dp
                    val lensRefractionHeightDp = lerp(14f, 26f, pressProgress).dp
                    val lensRefractionAmountDp = lerp(28f, 56f, pressProgress).dp
                    val dynamicHighlightAngle = 45f + smoothVelocity * 24f

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetXPx, 0) }
                            .width(itemWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = lensScaleX
                                scaleY = lensScaleY
                                clip = false
                            }
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { CircleShape },
                                effects = {
                                    vibrancy()
                                    colorControls(
                                        brightness = if (colors.isDark) {
                                            lerp(0.03f, 0.06f, pressProgress)
                                        } else {
                                            lerp(
                                                lerp(-0.01f, 0.04f, smoothDarkOverlap),
                                                lerp(-0.02f, 0.03f, smoothDarkOverlap),
                                                pressProgress
                                            )
                                        },
                                        contrast = if (colors.isDark) {
                                            lerp(1.03f, 1.07f, pressProgress)
                                        } else {
                                            lerp(1.02f, 1.04f, pressProgress)
                                        },
                                        saturation = if (colors.isDark) {
                                            lerp(1.10f, 1.22f, pressProgress)
                                        } else {
                                            lerp(1.05f, 1.12f, pressProgress)
                                        },
                                    )
                                    blur(lensBlurDp.toPx())
                                    lens(
                                        refractionHeight = lensRefractionHeightDp.toPx(),
                                        refractionAmount = lensRefractionAmountDp.toPx(),
                                        depthEffect = true,
                                        chromaticAberration = true,
                                    )
                                },
                                highlight = if (colors.isDark) {
                                    {
                                        Highlight(
                                            width = lerp(0.65f, 0.95f, pressProgress).dp,
                                            blurRadius = lerp(0.50f, 0.70f, pressProgress).dp,
                                            alpha = 0.88f,
                                            style = HighlightStyle.Default(
                                                color = Color.White.copy(alpha = lerp(0.22f, 0.42f, pressProgress)),
                                                blendMode = BlendMode.Plus,
                                                angle = dynamicHighlightAngle,
                                                falloff = lerp(1.60f, 1.28f, pressProgress),
                                            )
                                        )
                                    }
                                } else {
                                    null
                                },
                                shadow = null,
                                innerShadow = {
                                    if (colors.isDark) {
                                        InnerShadow(
                                            radius = lerp(6.5f, 10f, pressProgress).dp,
                                            offset = DpOffset(0.dp, lerp(1.1f, 1.8f, pressProgress).dp),
                                            color = Color.White.copy(alpha = lerp(0.045f, 0.095f, pressProgress)),
                                            blendMode = BlendMode.Plus,
                                        )
                                    } else {
                                        InnerShadow(
                                            radius = lerp(6.5f, 9.5f, pressProgress).dp,
                                            offset = DpOffset(
                                                (-lerp(1.2f, 1.8f, pressProgress)).dp,
                                                (-lerp(1.2f, 1.8f, pressProgress)).dp
                                            ),
                                            color = Color.Black.copy(alpha = lerp(0.11f, 0.14f, pressProgress)),
                                        )
                                    }
                                },
                                onDrawSurface = {
                                    if (colors.isDark) {
                                        drawRect(Color.White.copy(alpha = lerp(0.09f, 0.055f, pressProgress)))
                                    } else {
                                        // Distinctly sculpted cool slate-glass pill inside the pale dock on light pages,
                                        // smoothly brightening to crisp pearl frost when scrolling over solid black buttons!
                                        val restAlpha = lerp(0.58f, 0.86f, smoothDarkOverlap)
                                        val pressedAlpha = lerp(0.32f, 0.56f, smoothDarkOverlap)
                                        val pillBase = lerpColor(Color(0xFFC8D0DF), Color(0xFFF6F7FB), smoothDarkOverlap)
                                        drawRect(pillBase.copy(alpha = lerp(restAlpha, pressedAlpha, pressProgress)))
                                    }
                                    // Diagonal top-left catchlight -> bottom-right shade in light mode
                                    drawRect(
                                        brush = if (colors.isDark) {
                                            Brush.verticalGradient(
                                                0.00f to Color.White.copy(alpha = lerp(0.065f, 0.13f, pressProgress)),
                                                0.34f to Color.Transparent,
                                                0.84f to Color.Transparent,
                                                1.00f to Color.White.copy(alpha = lerp(0.025f, 0.07f, pressProgress)),
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                0.00f to Color.White.copy(alpha = lerp(0.32f, 0.42f, pressProgress)),
                                                0.38f to Color.Transparent,
                                                0.74f to Color.Transparent,
                                                1.00f to Color.Black.copy(alpha = lerp(0.075f, 0.105f, pressProgress)),
                                                start = Offset.Zero,
                                                end = Offset.Infinite,
                                            )
                                        }
                                    )
                                }
                            )
                            .clip(CircleShape)
                            .border(
                                width = if (colors.isDark) {
                                    lerp(0.55f, 0.80f, pressProgress).dp
                                } else {
                                    lerp(0.85f, 1.05f, pressProgress).dp
                                },
                                brush = if (colors.isDark) {
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = lerp(0.18f, 0.36f, pressProgress)),
                                            Color.White.copy(alpha = lerp(0.055f, 0.11f, pressProgress)),
                                            Color.White.copy(alpha = 0.02f),
                                            Color.White.copy(alpha = lerp(0.11f, 0.24f, pressProgress)),
                                        )
                                    )
                                } else {
                                    Brush.linearGradient(
                                        0.00f to Color.Black.copy(alpha = lerp(0.14f, 0.18f, pressProgress)),
                                        0.45f to Color.Black.copy(alpha = lerp(0.18f, 0.22f, pressProgress)),
                                        1.00f to Color.Black.copy(alpha = lerp(0.26f, 0.32f, pressProgress)),
                                        start = Offset.Zero,
                                        end = Offset.Infinite,
                                    )
                                },
                                shape = CircleShape
                            )
                    )

                    // Tab Icons & Labels
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, item ->
                            val isSelected = index == activePreviewIndex
                            val contentColor by animateColorAsState(
                                targetValue = if (isSelected) {
                                    if (colors.isDark) colors.labelPrimary else Color(0xFF0A0A0D)
                                } else {
                                    if (colors.isDark) {
                                        colors.labelSecondary
                                    } else {
                                        lerpColor(colors.labelSecondary, Color(0xFF28282E), smoothDarkOverlap)
                                    }
                                },
                                label = "nav_tint"
                            )
                            val itemScale by animateFloatAsState(
                                targetValue = if (isSelected && isPressedOrDragging) 1.09f else 1.0f,
                                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                                label = "tab_item_scale"
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        scaleX = itemScale
                                        scaleY = itemScale
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    color = contentColor,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * iOS 26-inspired Liquid Glass interactive scrubber:
 * - Track gently swells from 4dp -> 6dp while scrubbing.
 * - Sleek glossy capsule thumb smoothly blooms into a translucent crystal glass droplet while
 *   dragged, revealing the glowing accent track right through the lens with a curved specular rim!
 */
@Composable
fun AppleSlimSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
    activeTrackColor: Color = ReaderTheme.colors.accentBlue,
    trackHeightRest: Dp = 4.2.dp,
    trackHeightActive: Dp = 6.2.dp,
    thumbWidth: Dp = 24.dp,
    thumbHeight: Dp = 16.dp,
    scrollSafe: Boolean = false,
) {
    val colors = ReaderTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val clamped = value.coerceIn(0f, 1f)
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isInteracting by remember { mutableStateOf(false) }
    var isLocalDragging by remember { mutableStateOf(false) }
    var localDragValue by remember { mutableFloatStateOf(clamped) }
    val latestClamped by rememberUpdatedState(clamped)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val thumbWidthPx = with(density) { thumbWidth.toPx() }
    val thumbHitHalfPx = with(density) { 28.dp.toPx() }
    val offsetBlendDistPx = with(density) { 36.dp.toPx() }

    val displayValue = if (isLocalDragging) localDragValue else clamped

    val activeProgress by animateFloatAsState(
        targetValue = if (isInteracting) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "slider_droplet_progress"
    )
    val trackHeightDp = lerp(trackHeightRest.value, trackHeightActive.value, activeProgress).dp
    val thumbScaleX = lerp(1.0f, 1.24f, activeProgress)
    val thumbScaleY = lerp(1.0f, 1.30f, activeProgress)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(scrollSafe, thumbWidthPx) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.isConsumed) return@awaitEachGesture

                    val travelPx = (widthPx - thumbWidthPx).coerceAtLeast(1f)
                    val startX = down.position.x
                    val startY = down.position.y
                    val startVal = latestClamped
                    val currentThumbCenterX = thumbWidthPx * 0.5f + startVal * travelPx
                    val initialThumbOffset = startX - currentThumbCenterX
                    val startedNearThumb = abs(initialThumbOffset) <= thumbHitHalfPx

                    var isDragging = false
                    var dragAnchorX = startX
                    var dragAnchorVal = startVal
                    var exceededSlop = false
                    var lastHitEdge = -1

                    fun emitNorm(rawNorm: Float) {
                        val next = rawNorm.coerceIn(0f, 1f)
                        localDragValue = next
                        val edge = when {
                            next <= 0.002f -> 0
                            next >= 0.998f -> 1
                            else -> -1
                        }
                        if (edge != -1 && edge != lastHitEdge) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastHitEdge = edge
                        latestOnChange(next)
                    }

                    fun computeDragNorm(x: Float): Float {
                        return if (!scrollSafe) {
                            (x - thumbWidthPx * 0.5f) / travelPx
                        } else if (startedNearThumb) {
                            // Zero-jump start when grabbing thumb, smoothly aligning to finger center over 36dp
                            val blend = (abs(x - startX) / offsetBlendDistPx).coerceIn(0f, 1f)
                            val targetCenterX = x - initialThumbOffset * (1f - blend)
                            (targetCenterX - thumbWidthPx * 0.5f) / travelPx
                        } else {
                            // Started away from thumb in scrollSafe mode: relative fine-tune without teleporting!
                            dragAnchorVal + (x - dragAnchorX) / travelPx
                        }
                    }

                    if (!scrollSafe && startedNearThumb) {
                        isInteracting = true
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break

                            if (!change.pressed) {
                                if (isDragging) {
                                    isInteracting = false
                                    isLocalDragging = false
                                    latestOnFinished()
                                } else if (!scrollSafe && !exceededSlop && !change.isConsumed) {
                                    // Intentional tap on non-scrollable bars (progress / brightness)
                                    emitNorm((change.position.x - thumbWidthPx * 0.5f) / travelPx)
                                    latestOnFinished()
                                    isInteracting = false
                                } else {
                                    isInteracting = false
                                }
                                break
                            }

                            if (!isDragging) {
                                if (change.isConsumed) {
                                    isInteracting = false
                                    break
                                }
                                val dx = change.position.x - startX
                                val dy = change.position.y - startY
                                val absDx = abs(dx)
                                val absDy = abs(dy)

                                val vertThreshold = if (scrollSafe) touchSlop * 0.55f else touchSlop * 0.85f
                                val horizThreshold = if (scrollSafe) {
                                    if (startedNearThumb) touchSlop * 0.65f else touchSlop * 1.10f
                                } else {
                                    touchSlop * 0.45f
                                }

                                if (absDy > vertThreshold && absDy >= absDx * (if (scrollSafe) 0.85f else 1.15f)) {
                                    // Vertical scroll intent: immediately yield to parent scrollable!
                                    exceededSlop = true
                                    isInteracting = false
                                    break
                                }

                                if (absDx > horizThreshold && absDx > absDy * (if (scrollSafe) 1.30f else 1.05f)) {
                                    exceededSlop = true
                                    isDragging = true
                                    isInteracting = true
                                    isLocalDragging = true
                                    dragAnchorX = change.position.x
                                    dragAnchorVal = startVal
                                    localDragValue = startVal
                                    change.consume()
                                    if (scrollSafe) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    emitNorm(computeDragNorm(change.position.x))
                                }
                            } else {
                                if (change.positionChange() != Offset.Zero) {
                                    change.consume()
                                    emitNorm(computeDragNorm(change.position.x))
                                }
                            }
                        }
                    } finally {
                        isInteracting = false
                        isLocalDragging = false
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Recessed translucent track background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeightDp)
                .clip(CircleShape)
                .background(
                    if (colors.isDark) Color.White.copy(alpha = lerp(0.18f, 0.24f, activeProgress))
                    else Color.Black.copy(alpha = lerp(0.12f, 0.16f, activeProgress))
                )
        )
        // Active accent progress fill with subtle top luminous gloss
        Box(
            modifier = Modifier
                .fillMaxWidth(displayValue.coerceAtLeast(0.006f))
                .height(trackHeightDp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        0.0f to activeTrackColor.copy(alpha = 0.92f),
                        0.45f to activeTrackColor,
                        1.0f to activeTrackColor,
                    )
                )
        )
        // Liquid Glass interactive droplet thumb
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val thumbW = thumbWidth
            val thumbH = thumbHeight
            val maxTravel = (maxWidth - thumbW).coerceAtLeast(0.dp)
            val coreAlpha = if (colors.isDark) {
                lerp(0.95f, 0.22f, activeProgress)
            } else {
                lerp(0.98f, 0.26f, activeProgress)
            }
            val rimBrush = Brush.linearGradient(
                colors = if (colors.isDark) {
                    listOf(
                        Color.White.copy(alpha = lerp(0.36f, 0.62f, activeProgress)),
                        Color.White.copy(alpha = lerp(0.12f, 0.20f, activeProgress)),
                        Color.Black.copy(alpha = 0.18f),
                        Color.White.copy(alpha = lerp(0.22f, 0.44f, activeProgress)),
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.85f),
                        Color.White.copy(alpha = lerp(0.48f, 0.65f, activeProgress)),
                        Color.Black.copy(alpha = lerp(0.10f, 0.14f, activeProgress)),
                        Color.White.copy(alpha = lerp(0.65f, 0.78f, activeProgress)),
                    )
                }
            )
            Box(
                modifier = Modifier
                    .offset(x = maxTravel * displayValue)
                    .size(width = thumbW, height = thumbH)
                    .graphicsLayer {
                        scaleX = thumbScaleX
                        scaleY = thumbScaleY
                    }
                    .shadow(
                        elevation = lerp(4.5f, 8.5f, activeProgress).dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.18f),
                        spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.50f else 0.22f),
                    )
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = coreAlpha))
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.White.copy(alpha = lerp(0.50f, 0.62f, activeProgress)),
                            0.38f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1.00f to if (colors.isDark) {
                                Color.White.copy(alpha = lerp(0.12f, 0.28f, activeProgress))
                            } else {
                                Color.Black.copy(alpha = lerp(0.05f, 0.09f, activeProgress))
                            }
                        )
                    )
                    .border(
                        width = lerp(0.7f, 1.25f, activeProgress).dp,
                        brush = rimBrush,
                        shape = CircleShape
                    )
            )
        }
    }
}

/**
 * iOS 26-style Draggable Liquid Glass Segmented Control:
 * Supports BOTH instant tap AND press-and-drag scrubbing across parallel options!
 * While held or dragged, the active glass capsule elastically swells slightly past the track,
 * melts into a crystal translucent droplet with velocity-reactive stretch & luminous refraction rim,
 * emits subtle haptic ticks as it glides over each option, and commits on finger release.
 */
@Composable
fun LiquidGlassSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    fontSizeSp: Float = 13f,
    itemHeight: Dp = 34.dp,
    accentPill: Boolean = false,
) {
    val colors = ReaderTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val count = items.size.coerceAtLeast(1)
    val safeSelected = selectedIndex.coerceIn(0, count - 1)
    val latestSelected by rememberUpdatedState(safeSelected)
    val latestOnSelect by rememberUpdatedState(onSelect)

    var isPressedOrDragging by remember { mutableStateOf(false) }
    var previewIndex by remember(safeSelected) { mutableIntStateOf(safeSelected) }
    val slideAnim = remember { Animatable(safeSelected.toFloat()) }

    // Velocity-reactive liquid stretch while dragging (auto-settles when finger holds still)
    var rawDragVelocity by remember { mutableFloatStateOf(0f) }
    var dragMoveStamp by remember { mutableIntStateOf(0) }
    LaunchedEffect(dragMoveStamp, isPressedOrDragging) {
        if (!isPressedOrDragging) {
            rawDragVelocity = 0f
        } else if (abs(rawDragVelocity) > 0.01f) {
            delay(70L)
            rawDragVelocity = 0f
        }
    }
    val smoothVelocity by animateFloatAsState(
        targetValue = if (isPressedOrDragging) rawDragVelocity else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "seg_drag_velocity"
    )

    LaunchedEffect(safeSelected) {
        if (!isPressedOrDragging) {
            previewIndex = safeSelected
            slideAnim.animateTo(
                targetValue = safeSelected.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val pressProgress by animateFloatAsState(
        targetValue = if (isPressedOrDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "seg_lens_press"
    )
    val stretchFactor = abs(smoothVelocity)
    val pillScaleX = lerp(1.0f, 1.07f, pressProgress) * (1f + stretchFactor * 0.055f)
    val pillScaleY = lerp(1.0f, 1.18f, pressProgress) * (1f - stretchFactor * 0.032f)

    val trackShape = RoundedCornerShape(cornerRadius)
    val pillShape = RoundedCornerShape((cornerRadius - 2.5.dp).coerceAtLeast(8.dp))
    val trackBg = if (colors.isDark) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.065f)
    val trackBorder = if (colors.isDark) Color.White.copy(alpha = 0.075f) else Color.Black.copy(alpha = 0.14f)

    val pillFill = when {
        accentPill -> colors.accentBlue.copy(alpha = lerp(0.96f, 0.72f, pressProgress))
        colors.isDark -> Color.White.copy(alpha = lerp(0.20f, 0.13f, pressProgress))
        else -> Color.White.copy(alpha = lerp(0.84f, 0.42f, pressProgress))
    }
    val pillRim = when {
        accentPill -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = lerp(0.26f, 0.56f, pressProgress)),
                Color.White.copy(alpha = lerp(0.08f, 0.18f, pressProgress)),
                Color.White.copy(alpha = lerp(0.16f, 0.42f, pressProgress)),
            )
        )
        colors.isDark -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = lerp(0.20f, 0.44f, pressProgress)),
                Color.White.copy(alpha = lerp(0.06f, 0.14f, pressProgress)),
                Color.White.copy(alpha = lerp(0.12f, 0.30f, pressProgress)),
            )
        )
        else -> Brush.linearGradient(
            0.00f to Color.Black.copy(alpha = lerp(0.13f, 0.17f, pressProgress)),
            0.55f to Color.Black.copy(alpha = lerp(0.16f, 0.20f, pressProgress)),
            1.00f to Color.Black.copy(alpha = lerp(0.22f, 0.26f, pressProgress)),
            start = Offset.Zero,
            end = Offset.Infinite,
        )
    }
    val pillSheen = Brush.verticalGradient(
        0.00f to Color.White.copy(
            alpha = when {
                accentPill -> lerp(0.20f, 0.36f, pressProgress)
                colors.isDark -> lerp(0.13f, 0.24f, pressProgress)
                else -> lerp(0.38f, 0.52f, pressProgress)
            }
        ),
        0.42f to Color.Transparent,
        0.82f to Color.Transparent,
        1.00f to if (colors.isDark || accentPill) {
            Color.White.copy(alpha = lerp(0.03f, 0.14f, pressProgress))
        } else {
            Color.Black.copy(alpha = lerp(0.03f, 0.07f, pressProgress))
        },
    )

    // Outer Box is intentionally UNCLIPPED so the crystal glass pill smoothly overflows above/below when dragged!
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(itemHeight + 6.dp),
        contentAlignment = Alignment.Center
    ) {
        // Recessed translucent track background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(trackShape)
                .background(trackBg)
                .border(0.65.dp, trackBorder, trackShape)
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            val itemWidthDp = maxWidth / count
            val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val itemWidthPx = totalWidthPx / count
            val offsetXPx = (slideAnim.value * itemWidthPx).roundToInt()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(count, totalWidthPx) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (down.isConsumed) return@awaitEachGesture
                            val startX = down.position.x
                            val startY = down.position.y
                            var isScrubbing = false
                            var cancelledByScroll = false
                            var movedPastSlop = false
                            var lastTickIdx = latestSelected
                            rawDragVelocity = 0f

                            // Only swell glass lens immediately if pressing the active pill; avoid jumping on vertical scroll!
                            val downIdx = (startX / itemWidthPx).toInt().coerceIn(0, count - 1)
                            if (downIdx == latestSelected) {
                                isPressedOrDragging = true
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        isPressedOrDragging = false
                                        rawDragVelocity = 0f
                                        if (!cancelledByScroll && !change.isConsumed) {
                                            val finalIdx = if (isScrubbing) {
                                                slideAnim.value.roundToInt().coerceIn(0, count - 1)
                                            } else if (!movedPastSlop) {
                                                (change.position.x / itemWidthPx).toInt().coerceIn(0, count - 1)
                                            } else {
                                                latestSelected
                                            }
                                            previewIndex = finalIdx
                                            if (finalIdx != latestSelected) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                latestOnSelect(finalIdx)
                                            }
                                            scope.launch {
                                                slideAnim.animateTo(
                                                    targetValue = finalIdx.toFloat(),
                                                    animationSpec = spring(
                                                        dampingRatio = 0.70f,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        } else {
                                            previewIndex = latestSelected
                                            scope.launch {
                                                slideAnim.animateTo(
                                                    targetValue = latestSelected.toFloat(),
                                                    animationSpec = spring(
                                                        dampingRatio = 0.72f,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                        break
                                    }

                                    val dx = change.position.x - startX
                                    val dy = change.position.y - startY
                                    if (!isScrubbing) {
                                        if (change.isConsumed || (abs(dy) > touchSlop * 0.65f && abs(dy) > abs(dx) * 1.05f)) {
                                            // Parent vertical scroll claimed gesture: restore committed selection & yield!
                                            cancelledByScroll = true
                                            movedPastSlop = true
                                            isPressedOrDragging = false
                                            previewIndex = latestSelected
                                            scope.launch {
                                                slideAnim.animateTo(
                                                    targetValue = latestSelected.toFloat(),
                                                    animationSpec = spring(
                                                        dampingRatio = 0.72f,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                            break
                                        }
                                        if (abs(dx) > touchSlop * 0.65f && abs(dx) > abs(dy) * 1.25f) {
                                            isScrubbing = true
                                            movedPastSlop = true
                                            isPressedOrDragging = true
                                        }
                                    }
                                    if (isScrubbing) {
                                        val delta = change.positionChange()
                                        change.consume()
                                        val velSample = (delta.x / itemWidthPx * 6.5f).coerceIn(-1f, 1f)
                                        rawDragVelocity = (rawDragVelocity * 0.65f + velSample * 0.35f).coerceIn(-1f, 1f)
                                        dragMoveStamp++

                                        val rawSlot = (change.position.x - itemWidthPx * 0.5f) / itemWidthPx
                                        val clampedSlot = rawSlot.coerceIn(-0.08f, (count - 1) + 0.08f)
                                        scope.launch { slideAnim.snapTo(clampedSlot) }

                                        val hoveredIdx = clampedSlot.roundToInt().coerceIn(0, count - 1)
                                        if (hoveredIdx != lastTickIdx) {
                                            lastTickIdx = hoveredIdx
                                            previewIndex = hoveredIdx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            } finally {
                                isPressedOrDragging = false
                                rawDragVelocity = 0f
                            }
                        }
                    }
            ) {
                // Sliding & elastically blooming Liquid Glass indicator capsule
                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetXPx, 0) }
                        .width(itemWidthDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = pillScaleX
                            scaleY = pillScaleY
                            clip = false
                        }
                        .shadow(
                            elevation = lerp(1.5f, 7.5f, pressProgress).dp,
                            shape = pillShape,
                            ambientColor = if (accentPill) colors.accentBlue.copy(alpha = 0.36f) else Color.Black.copy(alpha = 0.16f),
                            spotColor = if (accentPill) colors.accentBlue.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.22f),
                        )
                        .clip(pillShape)
                        .background(pillFill)
                        .background(pillSheen)
                        .border(lerp(0.7f, 1.05f, pressProgress).dp, pillRim, pillShape)
                )

                // Segment labels
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { idx, label ->
                        val selected = idx == previewIndex
                        val textColor by animateColorAsState(
                            targetValue = when {
                                selected && accentPill -> Color.White
                                selected -> colors.labelPrimary
                                else -> colors.labelSecondary
                            },
                            animationSpec = tween(160),
                            label = "seg_text_color"
                        )
                        val labelScale by animateFloatAsState(
                            targetValue = if (selected && isPressedOrDragging) 1.06f else 1.0f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                            label = "seg_label_scale"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = labelScale
                                    scaleY = labelScale
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = textColor,
                                fontSize = fontSizeSp.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * iOS 26-style seamless Progressive Variable Blur at the top edge (status bar + soft feather zone).
 * Stacks 3 smoothly alpha-masked RenderEffect blur bands (6dp -> 14dp -> 24dp) via Offscreen DstIn
 * masking so scrolled content melts naturally into creamy blur behind the status bar with zero hard edge!
 */
@Composable
fun TopProgressiveBlurEdge(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    extraFeatherHeight: Dp = 24.dp,
    tintColor: Color = ReaderTheme.colors.background,
) {
    val colors = ReaderTheme.colors
    val liveStatusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stableStatusBarHeight = LocalStableStatusBarTop.current
    val statusBarHeight = if (stableStatusBarHeight > 0.dp) stableStatusBarHeight else liveStatusBarHeight
    val totalHeight = statusBarHeight + extraFeatherHeight

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
    ) {
        // Band 1: Full height gentle blur (7dp) fading smoothly to zero before static header titles
        ProgressiveBlurBand(
            backdrop = backdrop,
            blurRadius = 7.dp,
            height = totalHeight,
            maskStops = arrayOf(
                0.00f to Color.Black,
                0.50f to Color.Black,
                0.76f to Color.Black.copy(alpha = 0.48f),
                1.00f to Color.Transparent,
            )
        )

        // Band 2: Upper 82% medium creamy blur (15dp) fading smoothly
        ProgressiveBlurBand(
            backdrop = backdrop,
            blurRadius = 15.dp,
            height = totalHeight * 0.82f,
            maskStops = arrayOf(
                0.00f to Color.Black,
                0.46f to Color.Black,
                0.74f to Color.Black.copy(alpha = 0.42f),
                1.00f to Color.Transparent,
            )
        )

        // Band 3: Status-bar zone dense blur (24dp) melting seamlessly into band 2
        ProgressiveBlurBand(
            backdrop = backdrop,
            blurRadius = 24.dp,
            height = totalHeight * 0.64f,
            maskStops = arrayOf(
                0.00f to Color.Black,
                0.48f to Color.Black,
                0.78f to Color.Black.copy(alpha = 0.32f),
                1.00f to Color.Transparent,
            )
        )

        // Subtle atmospheric top tint keeping status bar clock & icons crisp on any book cover
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to tintColor.copy(alpha = if (colors.isDark) 0.52f else 0.44f),
                        0.52f to tintColor.copy(alpha = if (colors.isDark) 0.22f else 0.18f),
                        0.82f to tintColor.copy(alpha = if (colors.isDark) 0.05f else 0.04f),
                        1.00f to Color.Transparent,
                    )
                )
        )
    }
}

@Composable
private fun ProgressiveBlurBand(
    backdrop: Backdrop,
    blurRadius: Dp,
    height: Dp,
    maskStops: Array<Pair<Float, Color>>,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(colorStops = maskStops),
                    blendMode = BlendMode.DstIn
                )
            }
            .drawPlainBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    blur(blurRadius.toPx())
                }
            )
    )
}

/**
 * In-window iOS 26 Liquid Glass Bottom Sheet rendered directly inside the Activity window's
 * root Box so Kyant0/AndroidLiquidGlass [Backdrop] refracts & blurs real page pixels live
 * at 120 FPS via GPU-only [layerBlock] transforms (zero per-frame recomposition or shader rebuild).
 * Supports tap-outside scrim dismiss, swipe-down drag handle dismiss, and IME keyboard avoidance.
 */
@Composable
fun LiquidGlassBottomSheet(
    visible: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    expandOrigin: TransformOrigin = TransformOrigin(0.5f, 0.92f),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReaderTheme.colors
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val dragOffsetPx = remember { Animatable(0f) }
    val sheetAnim = remember { Animatable(if (visible) 1f else 0f) }
    var keepMounted by remember { mutableStateOf(visible) }
    if (visible && !keepMounted) {
        keepMounted = true
    }
    var isDraggingHandle by remember { mutableStateOf(false) }
    val latestVisible = rememberUpdatedState(visible)
    val dismissThresholdPx = with(density) { 78.dp.toPx() }
    val slideTravelPx = with(density) { 120.dp.toPx() }
    val handleExpandProgress by animateFloatAsState(
        targetValue = if (isDraggingHandle) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "sheet_grabber_expand"
    )

    LaunchedEffect(visible) {
        if (visible) {
            isDraggingHandle = false
            dragOffsetPx.snapTo(0f)
            sheetAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 460f,
                    visibilityThreshold = 0.001f,
                )
            )
        } else {
            keyboardController?.hide()
            if (keepMounted) {
                sheetAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.90f,
                        stiffness = 620f,
                        visibilityThreshold = 0.002f,
                    )
                )
                dragOffsetPx.snapTo(0f)
                keepMounted = false
            }
        }
    }

    if (!keepMounted) return

    val scrimMaxAlpha = if (colors.isDark) 0.28f else 0.09f
    val sheetShape = remember { RoundedCornerShape(32.dp) }
    val surfaceTint = remember(colors.isDark) {
        if (colors.isDark) Color(0x68121216) else Color(0x6EFFFFFF)
    }
    val rimBrush = remember(colors.isDark) {
        if (colors.isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.045f),
                    Color.White.copy(alpha = 0.018f),
                    Color.White.copy(alpha = 0.10f),
                )
            )
        } else {
            // Continuous delicate light-black hairline around entire glass bottom sheet in Light Mode
            Brush.linearGradient(
                0.00f to Color.Black.copy(alpha = 0.15f),
                0.50f to Color.Black.copy(alpha = 0.18f),
                1.00f to Color.Black.copy(alpha = 0.25f),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        }
    }
    val topSheenBrush = remember(colors.isDark) {
        Brush.verticalGradient(
            0.00f to Color.White.copy(alpha = if (colors.isDark) 0.055f else 0.18f),
            0.18f to Color.Transparent,
            0.88f to Color.Transparent,
            1.00f to if (colors.isDark) Color.White.copy(alpha = 0.02f) else Color.Black.copy(alpha = 0.02f),
        )
    }

    val sheetLayerBlock: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
        val p = sheetAnim.value.coerceAtLeast(0f)
        val clamped = p.coerceIn(0f, 1f)
        val scale = (0.86f + 0.14f * p).coerceAtLeast(0.75f)
        transformOrigin = expandOrigin
        scaleX = scale
        scaleY = scale
        translationY = (1f - clamped) * slideTravelPx + dragOffsetPx.value
        alpha = if (latestVisible.value) {
            (p / 0.22f).coerceIn(0f, 1f)
        } else {
            (p / 0.32f).coerceIn(0f, 1f)
        }
    }

    val baseGlassModifier = if (backdrop != null) {
        Modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { sheetShape },
                effects = {
                    vibrancy()
                    colorControls(
                        brightness = if (colors.isDark) 0.02f else 0.025f,
                        contrast = 1.025f,
                        saturation = if (colors.isDark) 1.12f else 1.08f,
                    )
                    blur(10.dp.toPx())
                    lens(
                        refractionHeight = 20.dp.toPx(),
                        refractionAmount = 36.dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = true,
                    )
                },
                highlight = if (colors.isDark) {
                    {
                        Highlight(
                            width = 0.7.dp,
                            blurRadius = 0.55.dp,
                            alpha = 0.85f,
                            style = HighlightStyle.Default(
                                color = Color.White.copy(alpha = 0.22f),
                                blendMode = BlendMode.Plus,
                                angle = 45f,
                                falloff = 1.65f,
                            )
                        )
                    }
                } else {
                    null
                },
                shadow = null,
                innerShadow = {
                    if (colors.isDark) {
                        InnerShadow(
                            radius = 10.dp,
                            offset = DpOffset(0.dp, 1.5.dp),
                            color = Color.White.copy(alpha = 0.042f),
                            blendMode = BlendMode.Plus,
                        )
                    } else {
                        InnerShadow(
                            radius = 10.dp,
                            offset = DpOffset(0.dp, 1.6.dp),
                            color = Color.Black.copy(alpha = 0.065f),
                        )
                    }
                },
                layerBlock = sheetLayerBlock,
                onDrawSurface = {
                    drawRect(surfaceTint)
                    drawRect(topSheenBrush)
                }
            )
            .clip(sheetShape)
            .border(if (colors.isDark) 0.55.dp else 0.85.dp, rimBrush, sheetShape)
    } else {
        Modifier
            .graphicsLayer(sheetLayerBlock)
            .clip(sheetShape)
            .background(if (colors.isDark) Color(0xD816161A) else Color(0xE0F7F7FA))
            .background(topSheenBrush)
            .border(if (colors.isDark) 0.55.dp else 0.85.dp, rimBrush, sheetShape)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Airy translucent tap-to-dismiss scrim drawn directly in draw phase (zero recomposition!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val dragFade = (1f - dragOffsetPx.value / 420f).coerceIn(0f, 1f)
                    val a = scrimMaxAlpha * sheetAnim.value.coerceIn(0f, 1f) * dragFade
                    if (a > 0.002f) {
                        drawRect(Color.Black.copy(alpha = a))
                    }
                }
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                    } else {
                        Modifier
                    }
                )
        )

        // Floating Liquid Glass Sheet Card anchored at bottom with IME & system bar insets
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(top = 6.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(baseGlassModifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                // Interactive drag handle for swipe-down dismissal (widens & brightens when pulled!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { isDraggingHandle = true },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val next = (dragOffsetPx.value + dragAmount).coerceAtLeast(0f)
                                    scope.launch { dragOffsetPx.snapTo(next) }
                                },
                                onDragEnd = {
                                    isDraggingHandle = false
                                    if (dragOffsetPx.value > dismissThresholdPx) {
                                        onDismiss()
                                    } else {
                                        scope.launch {
                                            dragOffsetPx.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    isDraggingHandle = false
                                    scope.launch {
                                        dragOffsetPx.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                        )
                                    }
                                }
                            )
                        }
                        .padding(top = 11.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(lerp(38f, 52f, handleExpandProgress).dp)
                            .height(lerp(4.5f, 5.2f, handleExpandProgress).dp)
                            .clip(CircleShape)
                            .background(
                                if (colors.isDark) Color.White.copy(alpha = lerp(0.36f, 0.62f, handleExpandProgress))
                                else Color.Black.copy(alpha = lerp(0.22f, 0.38f, handleExpandProgress))
                            )
                    )
                }

                content()
            }
        }
    }
}

/**
 * High-FPS (120Hz) GPU-accelerated Liquid Glass surface builder used by morphing buttons & popovers:
 * Keeps layout size, shape, AGSL RenderEffect, Highlight layer, and InnerShadow layer 100% STATIC
 * across animation frames while delegating all scale/translation/alpha motion to `layerBlock`,
 * where `kyant0/backdrop`'s `InverseLayerScope` automatically keeps background refraction locked!
 */
@Composable
fun LiquidGlassMorphCard(
    backdrop: Backdrop?,
    shape: Shape,
    layerBlock: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 13.dp,
    refractionHeight: Dp = 20.dp,
    refractionAmount: Dp = 36.dp,
    darkSurfaceAlpha: Float = 0.76f,
    lightSurfaceAlpha: Float = 0.78f,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ReaderTheme.colors
    val isLightOrb = !colors.isDark && shape == CircleShape
    val surfaceTint = remember(colors.isDark, darkSurfaceAlpha, lightSurfaceAlpha, isLightOrb) {
        when {
            colors.isDark -> Color(0xFF141418).copy(alpha = darkSurfaceAlpha)
            isLightOrb -> Color(0xFFFDFDFF).copy(alpha = lightSurfaceAlpha.coerceAtLeast(0.65f))
            else -> Color(0xFFFDFDFF).copy(alpha = lightSurfaceAlpha)
        }
    }
    val topCausticSheen = remember(colors.isDark, isLightOrb) {
        if (isLightOrb) {
            Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.28f),
                0.36f to Color.Transparent,
                0.78f to Color.Transparent,
                1.00f to Color.Black.copy(alpha = 0.035f),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        } else {
            Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = if (colors.isDark) 0.048f else 0.17f),
                0.30f to Color.Transparent,
                0.80f to Color.Transparent,
                1.00f to if (colors.isDark) Color.White.copy(alpha = 0.018f) else Color.Black.copy(alpha = 0.025f),
            )
        }
    }
    val rimBrush = remember(colors.isDark, isLightOrb) {
        if (colors.isDark) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.045f),
                    Color.White.copy(alpha = 0.018f),
                    Color.White.copy(alpha = 0.10f),
                )
            )
        } else if (isLightOrb) {
            // Exact match to LiquidGlassCircleButton & glass popover cards: airy pale hairline -> gently deepest at bottom-right
            Brush.linearGradient(
                0.00f to Color.Black.copy(alpha = 0.13f),
                0.45f to Color.Black.copy(alpha = 0.17f),
                1.00f to Color.Black.copy(alpha = 0.24f),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        } else {
            // Continuous delicate light-black hairline around all Light-Mode Liquid Glass popovers & setting cards!
            Brush.linearGradient(
                0.00f to Color.Black.copy(alpha = 0.15f),
                0.50f to Color.Black.copy(alpha = 0.18f),
                1.00f to Color.Black.copy(alpha = 0.25f),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        }
    }

    val glassModifier = if (backdrop != null) {
        Modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    colorControls(
                        brightness = when {
                            colors.isDark -> 0.02f
                            isLightOrb -> 0.015f
                            else -> 0.02f
                        },
                        contrast = if (isLightOrb) 1.025f else 1.03f,
                        saturation = if (colors.isDark) 1.12f else 1.08f,
                    )
                    blur(blurRadius.toPx())
                    lens(
                        refractionHeight = refractionHeight.toPx(),
                        refractionAmount = refractionAmount.toPx(),
                        depthEffect = true,
                        chromaticAberration = true,
                    )
                },
                highlight = if (colors.isDark) {
                    {
                        Highlight(
                            width = 0.7.dp,
                            blurRadius = 0.55.dp,
                            alpha = 0.84f,
                            style = HighlightStyle.Default(
                                color = Color.White.copy(alpha = 0.20f),
                                blendMode = BlendMode.Plus,
                                angle = 45f,
                                falloff = 1.65f,
                            )
                        )
                    }
                } else {
                    null
                },
                shadow = null,
                innerShadow = {
                    if (colors.isDark) {
                        InnerShadow(
                            radius = 9.5.dp,
                            offset = DpOffset(0.dp, 1.4.dp),
                            color = Color.White.copy(alpha = 0.04f),
                            blendMode = BlendMode.Plus,
                        )
                    } else if (isLightOrb) {
                        InnerShadow(
                            radius = 7.0.dp,
                            offset = DpOffset((-1.2).dp, (-1.2).dp),
                            color = Color.Black.copy(alpha = 0.055f),
                        )
                    } else {
                        InnerShadow(
                            radius = 9.5.dp,
                            offset = DpOffset(0.dp, 1.5.dp),
                            color = Color.Black.copy(alpha = 0.065f),
                        )
                    }
                },
                layerBlock = layerBlock,
                onDrawSurface = {
                    drawRect(surfaceTint)
                    drawRect(topCausticSheen)
                }
            )
            .clip(shape)
            .border(
                width = when {
                    isLightOrb -> 0.85.dp
                    !colors.isDark -> 0.85.dp
                    else -> 0.55.dp
                },
                brush = rimBrush,
                shape = shape
            )
    } else {
        Modifier
            .graphicsLayer(layerBlock)
            .clip(shape)
            .background(
                when {
                    colors.isDark -> Color(0xE818181C)
                    isLightOrb -> Color(0xDCFDFDFF)
                    else -> Color(0xF0F8F8FC)
                }
            )
            .background(topCausticSheen)
            .border(
                width = when {
                    isLightOrb -> 0.85.dp
                    !colors.isDark -> 0.85.dp
                    else -> 0.55.dp
                },
                brush = rimBrush,
                shape = shape
            )
    }

    Box(
        modifier = modifier.then(glassModifier),
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * iOS 26-style Liquid Glass Circular Button that morphs IN-PLACE into a floating glass popover
 * menu directly out of the circular button at locked 120 FPS (zero relayout, zero shader rebuild!).
 */
@Composable
fun LiquidGlassMorphButton(
    expanded: Boolean,
    onToggle: () -> Unit,
    backdrop: Backdrop?,
    icon: ImageVector,
    contentDescription: String,
    expandedWidth: Dp,
    expandedHeight: Dp,
    modifier: Modifier = Modifier,
    collapsedSize: Dp = 42.dp,
    expandedCornerRadius: Dp = 26.dp,
    anchorAlignment: Alignment = Alignment.TopEnd,
    iconTint: Color = ReaderTheme.colors.labelPrimary,
    expandedContent: @Composable BoxScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val buttonInteraction = remember { MutableInteractionSource() }
    val buttonPressScale = rememberApplePressScale(buttonInteraction, pressedScale = 0.90f)
    val latestPressScale = rememberUpdatedState(buttonPressScale)
    val latestExpanded = rememberUpdatedState(expanded)

    val morphAnim = remember { Animatable(if (expanded) 1f else 0f) }
    var keepExpandedMounted by remember { mutableStateOf(expanded) }
    if (expanded && !keepExpandedMounted) {
        keepExpandedMounted = true
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            morphAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 490f,
                    visibilityThreshold = 0.001f,
                )
            )
        } else if (keepExpandedMounted) {
            morphAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 680f,
                    visibilityThreshold = 0.002f,
                )
            )
            keepExpandedMounted = false
        }
    }

    val pivotOrigin = remember(anchorAlignment, collapsedSize, expandedWidth, expandedHeight) {
        val halfBtn = collapsedSize.value * 0.5f
        val px = when (anchorAlignment) {
            Alignment.TopStart, Alignment.BottomStart -> (halfBtn / expandedWidth.value).coerceIn(0.06f, 0.94f)
            else -> (1f - halfBtn / expandedWidth.value).coerceIn(0.06f, 0.94f)
        }
        val py = when (anchorAlignment) {
            Alignment.BottomStart, Alignment.BottomEnd -> (1f - halfBtn / expandedHeight.value).coerceIn(0.06f, 0.94f)
            else -> (halfBtn / expandedHeight.value).coerceIn(0.06f, 0.94f)
        }
        TransformOrigin(px, py)
    }
    val startScale = remember(collapsedSize, expandedWidth, expandedHeight) {
        min(collapsedSize.value / expandedWidth.value, collapsedSize.value / expandedHeight.value)
            .coerceIn(0.14f, 0.24f)
    }
    val popoverShape = remember(expandedCornerRadius) { RoundedCornerShape(expandedCornerRadius) }

    Box(
        modifier = modifier,
        contentAlignment = anchorAlignment
    ) {
        // Layer 1: Fixed-size 42dp resting circular Liquid Glass orb (GPU-only dissolve into popover)
        LiquidGlassMorphCard(
            backdrop = backdrop,
            shape = CircleShape,
            blurRadius = 2.8.dp,
            refractionHeight = 15.dp,
            refractionAmount = 28.dp,
            darkSurfaceAlpha = 0.20f,
            lightSurfaceAlpha = 0.22f,
            contentAlignment = Alignment.Center,
            layerBlock = {
                val p = morphAnim.value.coerceAtLeast(0f)
                val dissolve = (p / 0.26f).coerceIn(0f, 1f)
                val s = (if (p < 0.02f) latestPressScale.value else 1f) * (1f + 0.20f * dissolve)
                scaleX = s
                scaleY = s
                alpha = 1f - dissolve
            },
            modifier = Modifier
                .size(collapsedSize)
                .clickable(
                    enabled = !expanded,
                    interactionSource = buttonInteraction,
                    indication = null
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle()
                }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }

        // Layer 2: Fixed-size popover glass card blooming directly from the button orb center at 120 FPS!
        if (keepExpandedMounted) {
            LiquidGlassMorphCard(
                backdrop = backdrop,
                shape = popoverShape,
                blurRadius = 13.dp,
                refractionHeight = 20.dp,
                refractionAmount = 36.dp,
                layerBlock = {
                    val p = morphAnim.value.coerceAtLeast(0f)
                    val clamped = p.coerceIn(0f, 1f)
                    val fluidPulse = sin(clamped * PI).toFloat() * 0.032f
                    val sX = (startScale + (1f - startScale) * p * (1f + fluidPulse)).coerceAtLeast(0.10f)
                    val sY = (startScale + (1f - startScale) * p * (1f - fluidPulse * 0.35f)).coerceAtLeast(0.10f)
                    transformOrigin = pivotOrigin
                    scaleX = sX
                    scaleY = sY
                    alpha = if (latestExpanded.value) {
                        (p / 0.14f).coerceIn(0f, 1f)
                    } else {
                        (p / 0.24f).coerceIn(0f, 1f)
                    }
                },
                modifier = Modifier
                    .size(width = expandedWidth, height = expandedHeight)
                    .clickable(
                        enabled = expanded,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = morphAnim.value
                            alpha = if (latestExpanded.value) {
                                ((p - 0.08f) / 0.38f).coerceIn(0f, 1f)
                            } else {
                                ((p - 0.20f) / 0.34f).coerceIn(0f, 1f)
                            }
                        },
                    content = expandedContent
                )
            }
        }
    }
}

/**
 * Exact root-window bounds (in pixels) of a small trigger button so a Liquid Glass popover
 * can bloom directly out of that exact button and collapse right back into it (iOS 26 style).
 */
data class AnchorBoundsPx(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * Safely captures the live root-window bounds of any trigger button or chevron arrow (`>`)
 * right at tap time using `positionInRoot()` + unclipped `size`, so scrollable or animated
 * parent menus always report exact, unclipped pixel coordinates.
 */
fun LayoutCoordinates?.toAnchorBoundsPx(): AnchorBoundsPx? {
    val coords = this?.takeIf { it.isAttached } ?: return null
    val w = coords.size.width.toFloat()
    val h = coords.size.height.toFloat()
    if (w <= 0.5f || h <= 0.5f) return null
    val pos = coords.positionInRoot()
    return AnchorBoundsPx(
        left = pos.x,
        top = pos.y,
        width = w,
        height = h,
    )
}

/**
 * High-FPS (120Hz) iOS 26 Anchored Liquid Glass Morph Popover:
 * Mounts once at final layout size with static AGSL RenderEffect/Highlight/InnerShadow layers,
 * and drives the entire elastic bloom-out / collapse-back directly from the tapped button's or
 * chevron arrow's exact root-window center via GPU-only `layerBlock` (0 recompositions, 0 relayouts,
 * 0 shader rebuilds!).
 */
@Composable
fun LiquidGlassAnchoredMorphPopover(
    visible: Boolean,
    anchorBounds: AnchorBoundsPx?,
    backdrop: Backdrop?,
    expandedWidth: Dp,
    expandedHeight: Dp,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    expandedCornerRadius: Dp = 28.dp,
    preferHorizontalCenter: Boolean = false,
    preferVerticalCenter: Boolean = false,
    dismissOnOutsideTap: Boolean = true,
    scrimAlphaBoost: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ReaderTheme.colors
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val latestVisible = rememberUpdatedState(visible)

    var latchedAnchor by remember { mutableStateOf(anchorBounds) }
    var lastOpenedAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    if (visible && anchorBounds != null) {
        latchedAnchor = anchorBounds
    }

    var keepMounted by remember { mutableStateOf(visible) }
    if (visible && !keepMounted) {
        keepMounted = true
    }
    val morphAnim = remember { Animatable(if (visible) 1f else 0f) }

    LaunchedEffect(visible) {
        if (visible) {
            if (morphAnim.value <= 0.05f || (anchorBounds != null && anchorBounds != lastOpenedAnchor && morphAnim.value < 0.85f)) {
                morphAnim.snapTo(0f)
            }
            lastOpenedAnchor = anchorBounds
            morphAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 490f,
                    visibilityThreshold = 0.001f,
                )
            )
        } else {
            keyboardController?.hide()
            if (keepMounted) {
                morphAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = 680f,
                        visibilityThreshold = 0.002f,
                    )
                )
                keepMounted = false
            }
        }
    }

    if (!keepMounted) return

    val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    val navBarBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
    val imeBottomPx = with(density) { WindowInsets.ime.asPaddingValues().calculateBottomPadding().toPx() }
    val popoverShape = remember(expandedCornerRadius) { RoundedCornerShape(expandedCornerRadius) }
    val scrimMaxAlpha = when {
        scrimAlphaBoost && colors.isDark -> 0.34f
        scrimAlphaBoost -> 0.14f
        colors.isDark -> 0.24f
        else -> 0.06f
    }
    var hostOriginX by remember { mutableFloatStateOf(0f) }
    var hostOriginY by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val p = coords.positionInRoot()
                hostOriginX = p.x
                hostOriginY = p.y
            }
    ) {
        val rootWPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val rootHPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val edgePadPx = with(density) { 12.dp.toPx() }
        val topSafePx = statusBarTopPx + with(density) { 8.dp.toPx() }
        val bottomSafePx = max(navBarBottomPx, imeBottomPx) + with(density) { 14.dp.toPx() }

        val targetWPx = min(with(density) { expandedWidth.toPx() }, rootWPx - edgePadPx * 2f).coerceAtLeast(120f)
        val targetHPx = min(with(density) { expandedHeight.toPx() }, (rootHPx - topSafePx - bottomSafePx).coerceAtLeast(140f))

        val fallbackSizePx = with(density) { 36.dp.toPx() }
        val anchor = latchedAnchor?.let { raw ->
            AnchorBoundsPx(
                left = raw.left - hostOriginX,
                top = raw.top - hostOriginY,
                width = raw.width,
                height = raw.height,
            )
        } ?: AnchorBoundsPx(
            left = rootWPx - with(density) { 56.dp.toPx() },
            top = topSafePx + with(density) { 16.dp.toPx() },
            width = fallbackSizePx,
            height = fallbackSizePx,
        )
        val rawCx = anchor.left + anchor.width * 0.5f
        val rawCy = anchor.top + anchor.height * 0.5f
        val aW = anchor.width.coerceIn(with(density) { 18.dp.toPx() }, targetWPx)
        val aH = anchor.height.coerceIn(with(density) { 18.dp.toPx() }, targetHPx)
        val anchorCx = rawCx.coerceIn(edgePadPx + aW * 0.5f, (rootWPx - edgePadPx - aW * 0.5f).coerceAtLeast(edgePadPx))
        val anchorCy = rawCy.coerceIn(topSafePx + aH * 0.5f, (rootHPx - bottomSafePx - aH * 0.5f).coerceAtLeast(topSafePx))
        val aL = anchorCx - aW * 0.5f
        val aT = anchorCy - aH * 0.5f

        val targetLeft = if (preferHorizontalCenter) {
            ((rootWPx - targetWPx) * 0.5f).coerceIn(edgePadPx, (rootWPx - targetWPx - edgePadPx).coerceAtLeast(edgePadPx))
        } else {
            // Align popover right edge slightly past the tapped button (exact Video 1 placement!)
            val rawTargetLeft = aL + aW + with(density) { 10.dp.toPx() } - targetWPx
            rawTargetLeft.coerceIn(edgePadPx, (rootWPx - targetWPx - edgePadPx).coerceAtLeast(edgePadPx))
        }

        val usableHPx = (rootHPx - topSafePx - bottomSafePx).coerceAtLeast(targetHPx)
        val maxTargetTop = (rootHPx - bottomSafePx - targetHPx).coerceAtLeast(topSafePx)
        val centeredTop = (topSafePx + (usableHPx - targetHPx) * 0.5f).coerceIn(topSafePx, maxTargetTop)
        val nearTopEdgePx = with(density) { 88.dp.toPx() }
        val targetTop = when {
            preferVerticalCenter -> centeredTop
            preferHorizontalCenter && (aT - topSafePx) > nearTopEdgePx -> {
                // For mid-screen menu triggers (e.g. '>' arrows inside a parent menu), keep the expanded
                // secondary sheet balanced near vertical center while strictly enclosing the trigger arrow
                // so the bloom radiates naturally from the exact arrow with 0 residual jump!
                val minCoveringTop = (anchorCy - targetHPx * 0.86f).coerceIn(topSafePx, maxTargetTop)
                val maxCoveringTop = (anchorCy - targetHPx * 0.14f).coerceIn(topSafePx, maxTargetTop)
                if (minCoveringTop <= maxCoveringTop) {
                    centeredTop.coerceIn(minCoveringTop, maxCoveringTop)
                } else {
                    centeredTop
                }
            }
            else -> {
                // Open downward right over/below top-edge trigger if space permits; otherwise flip cleanly upward
                val spaceBelow = (rootHPx - bottomSafePx) - aT
                val spaceAbove = (aT + aH) - topSafePx
                val openDownward = spaceBelow >= targetHPx || spaceBelow >= spaceAbove
                val verticalNudgePx = with(density) { 2.dp.toPx() }
                if (openDownward) {
                    (aT - verticalNudgePx).coerceIn(topSafePx, maxTargetTop)
                } else {
                    (aT + aH + verticalNudgePx - targetHPx).coerceIn(topSafePx, maxTargetTop)
                }
            }
        }

        // Exact normalized pivot at the tapped button / chevron arrow center + residual offset
        // so frame-0 sits 100% pixel-centered right on the small chevron arrow with zero jump!
        val pivotX = ((anchorCx - targetLeft) / targetWPx).coerceIn(0f, 1f)
        val pivotY = ((anchorCy - targetTop) / targetHPx).coerceIn(0f, 1f)
        val residualDx = anchorCx - (targetLeft + pivotX * targetWPx)
        val residualDy = anchorCy - (targetTop + pivotY * targetHPx)
        val startScale = min(aW / targetWPx, aH / targetHPx).coerceIn(0.05f, 0.20f)

        val latestPivotX = rememberUpdatedState(pivotX)
        val latestPivotY = rememberUpdatedState(pivotY)
        val latestResidualDx = rememberUpdatedState(residualDx)
        val latestResidualDy = rememberUpdatedState(residualDy)
        val latestStartScale = rememberUpdatedState(startScale)

        val targetWDp = with(density) { targetWPx.toDp() }
        val targetHDp = with(density) { targetHPx.toDp() }

        // Subtle tap-outside scrim drawn strictly in draw phase (0 recompositions!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val a = scrimMaxAlpha * morphAnim.value.coerceIn(0f, 1f)
                    if (a > 0.002f) {
                        drawRect(Color.Black.copy(alpha = a))
                    }
                }
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (dismissOnOutsideTap) onDismiss() }
                        )
                    } else {
                        Modifier
                    }
                )
        )

        // Single fixed-size GPU-composited Liquid Glass Popover blooming straight from the small trigger!
        LiquidGlassMorphCard(
            backdrop = backdrop,
            shape = popoverShape,
            blurRadius = 13.dp,
            refractionHeight = 20.dp,
            refractionAmount = 36.dp,
            darkSurfaceAlpha = 0.78f,
            lightSurfaceAlpha = 0.80f,
            layerBlock = {
                val p = morphAnim.value.coerceAtLeast(0f)
                val clamped = p.coerceIn(0f, 1f)
                val s0 = latestStartScale.value
                val fluidPulse = sin(clamped * PI).toFloat() * 0.032f
                val sX = (s0 + (1f - s0) * p * (1f + fluidPulse)).coerceAtLeast(0.04f)
                val sY = (s0 + (1f - s0) * p * (1f - fluidPulse * 0.35f)).coerceAtLeast(0.04f)
                transformOrigin = TransformOrigin(latestPivotX.value, latestPivotY.value)
                scaleX = sX
                scaleY = sY
                translationX = latestResidualDx.value * (1f - clamped)
                translationY = latestResidualDy.value * (1f - clamped)
                alpha = if (latestVisible.value) {
                    (p / 0.14f).coerceIn(0f, 1f)
                } else {
                    (p / 0.24f).coerceIn(0f, 1f)
                }
            },
            modifier = Modifier
                .offset { IntOffset(targetLeft.roundToInt(), targetTop.roundToInt()) }
                .size(width = targetWDp, height = targetHDp)
                .clickable(
                    enabled = visible,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            // Unified content fade-in right inside the scaling lens (matches Video 1 & Video 2 00:01!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = morphAnim.value
                        alpha = if (latestVisible.value) {
                            ((p - 0.08f) / 0.38f).coerceIn(0f, 1f)
                        } else {
                            ((p - 0.20f) / 0.34f).coerceIn(0f, 1f)
                        }
                    },
                content = content
            )
        }
    }
}

/**
 * Analytically exact Apple iOS G2-continuous smooth rounded rectangle (Squircle):
 * - C0 position, C1 tangent, and strict G2 curvature continuity (kappa = 0 at straight edges,
 *   kappa = 1/r at central circular arc joins) matching iOS `CALayerCornerCurve.continuous`.
 * - Works cleanly with `.clip()`, `.border()`, and `.shadow()` on Android hardware layers.
 */
class SquircleShape(
    private val cornerRadius: Dp,
    private val cornerSmoothing: Float = 0.65f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            return Outline.Rectangle(Rect(0f, 0f, w.coerceAtLeast(0f), h.coerceAtLeast(0f)))
        }
        val halfMin = min(w, h) * 0.5f
        val r = with(density) { cornerRadius.toPx() }.coerceIn(0f, halfMin)
        if (r <= 0.01f) {
            return Outline.Rectangle(Rect(0f, 0f, w, h))
        }
        val smoothing = cornerSmoothing.coerceIn(0f, 1f)
        val p = min(r * (1f + smoothing), halfMin)
        val effectiveSmoothing = ((p / r) - 1f).coerceIn(0f, 1f)
        if (effectiveSmoothing < 0.005f) {
            return Outline.Rounded(RoundRect(0f, 0f, w, h, r, r))
        }

        val alphaRad = (PI * 0.25 * effectiveSmoothing).toFloat()
        val halfAlpha = alphaRad * 0.5f
        val alphaDeg = 45f * effectiveSmoothing
        val betaDeg = 90f * (1f - effectiveSmoothing)

        val sinA = sin(alphaRad)
        val cosA = cos(alphaRad)
        val sinHalf = sin(halfAlpha)
        val cosHalf = cos(halfAlpha)
        val tanHalf = tan(halfAlpha)

        val dEdge = r * (1f - cosA)
        val dArc = r * (1f - sinA)
        val tInt = r * (1f - tanHalf)
        val g2Delta = (3f * r * sinHalf) / (4f * cosHalf * cosHalf * cosHalf)
        val t1 = min(tInt + g2Delta, p)

        val path = Path().apply {
            // Top straight edge -> Top-Right G2 continuous corner
            moveTo(p, 0f)
            lineTo(w - p, 0f)
            cubicTo(w - t1, 0f, w - tInt, 0f, w - dArc, dEdge)
            if (betaDeg > 0.05f) {
                arcTo(
                    rect = Rect(w - 2f * r, 0f, w, 2f * r),
                    startAngleDegrees = 270f + alphaDeg,
                    sweepAngleDegrees = betaDeg,
                    forceMoveTo = false,
                )
            }
            cubicTo(w, tInt, w, t1, w, p)

            // Right straight edge -> Bottom-Right G2 continuous corner
            lineTo(w, h - p)
            cubicTo(w, h - t1, w, h - tInt, w - dEdge, h - dArc)
            if (betaDeg > 0.05f) {
                arcTo(
                    rect = Rect(w - 2f * r, h - 2f * r, w, h),
                    startAngleDegrees = alphaDeg,
                    sweepAngleDegrees = betaDeg,
                    forceMoveTo = false,
                )
            }
            cubicTo(w - tInt, h, w - t1, h, w - p, h)

            // Bottom straight edge -> Bottom-Left G2 continuous corner
            lineTo(p, h)
            cubicTo(t1, h, tInt, h, dArc, h - dEdge)
            if (betaDeg > 0.05f) {
                arcTo(
                    rect = Rect(0f, h - 2f * r, 2f * r, h),
                    startAngleDegrees = 90f + alphaDeg,
                    sweepAngleDegrees = betaDeg,
                    forceMoveTo = false,
                )
            }
            cubicTo(0f, h - tInt, 0f, h - t1, 0f, h - p)

            // Left straight edge -> Top-Left G2 continuous corner
            lineTo(0f, p)
            cubicTo(0f, t1, 0f, tInt, dEdge, dArc)
            if (betaDeg > 0.05f) {
                arcTo(
                    rect = Rect(0f, 0f, 2f * r, 2f * r),
                    startAngleDegrees = 180f + alphaDeg,
                    sweepAngleDegrees = betaDeg,
                    forceMoveTo = false,
                )
            }
            cubicTo(tInt, 0f, t1, 0f, p, 0f)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SquircleShape) return false
        return cornerRadius == other.cornerRadius && cornerSmoothing == other.cornerSmoothing
    }

    override fun hashCode(): Int = 31 * cornerRadius.hashCode() + cornerSmoothing.hashCode()
}
