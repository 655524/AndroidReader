package com.sakana.reader.ui.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.AppleSlimSlider
import com.sakana.reader.ui.components.LiquidGlassAnchoredMorphPopover
import com.sakana.reader.ui.components.MorphTriggerStyle
import com.sakana.reader.ui.components.LiquidGlassDynamicMorphCard
import com.sakana.reader.ui.components.LiquidGlassMorphCard
import com.sakana.reader.ui.components.cachedRoundedCornerShape
import com.sakana.reader.ui.components.applyMorphContentBlur
import com.sakana.reader.ui.components.blockChildPointerEvents
import com.sakana.reader.ui.components.morphHeightProgress
import com.sakana.reader.ui.components.morphWidthProgress
import com.sakana.reader.ui.components.LiquidGlassSegmentedControl
import com.sakana.reader.ui.components.rememberApplePressScale
import com.sakana.reader.ui.components.rememberApplePressScaleState
import com.sakana.reader.ui.components.toAnchorBoundsPx
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.sakana.reader.data.local.AnnotationEntity
import com.sakana.reader.data.local.BookmarkEntity
import com.sakana.reader.data.model.AppearanceMode
import com.sakana.reader.data.model.BookSearchMatch
import com.sakana.reader.data.model.BuiltInFonts
import com.sakana.reader.data.model.CuratedHighlightSwatches
import com.sakana.reader.data.model.CustomFontItem
import com.sakana.reader.data.model.CustomHighlightColor
import com.sakana.reader.data.model.EpubChapterInfo
import com.sakana.reader.data.model.EpubTocEntry
import com.sakana.reader.data.model.PageTurnMode
import com.sakana.reader.data.model.ReaderPresetTheme
import com.sakana.reader.data.model.ReaderSettings
import com.sakana.reader.data.model.ResolvedHighlightStyle
import com.sakana.reader.data.model.TapZoneAction
import com.sakana.reader.data.model.TapZonePreset
import com.sakana.reader.data.model.allHighlightStyles
import com.sakana.reader.data.model.buildCustomHighlightId
import com.sakana.reader.data.model.normalizeHexColor
import com.sakana.reader.data.model.normalizeTapZones
import com.sakana.reader.data.model.parseColorFromHex
import com.sakana.reader.data.model.resolveBuiltInFont
import com.sakana.reader.data.model.resolveHighlightStyle
import com.sakana.reader.ui.components.LiquidGlassSurface
import com.sakana.reader.ui.theme.ReaderTheme
import com.kyant.backdrop.Backdrop
import kotlin.math.min
import kotlin.math.roundToInt
import java.util.Locale

/**
 * Floating Liquid Glass selection annotation toolbar:
 * built-in + custom highlight colors + quick custom-color (+) button + search + note + copy + share.
 */
@Composable
fun SelectionAnnotationGlassBar(
    backdrop: Backdrop?,
    customColors: List<CustomHighlightColor> = emptyList(),
    onHighlight: (ResolvedHighlightStyle) -> Unit,
    onAddCustomColor: (AnchorBoundsPx?) -> Unit = {},
    onSearchInBook: (AnchorBoundsPx?) -> Unit,
    onAddNote: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val styles = remember(customColors) { allHighlightStyles(customColors) }
    var addColorCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var searchBtnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val rainbowRing = remember {
        Brush.sweepGradient(
            listOf(
                Color(0xFFFF453A),
                Color(0xFFFFD60A),
                Color(0xFF30D158),
                Color(0xFF0A84FF),
                Color(0xFFBF5AF2),
                Color(0xFFFF453A),
            )
        )
    }

    LiquidGlassSurface(
        backdrop = backdrop,
        shape = RoundedCornerShape(24.dp),
        blurRadius = 3.5.dp,
        refractionHeight = 16.dp,
        refractionAmount = 30.dp,
        chromaticAberration = true,
        crystalClear = true,
        elevation = 18.dp,
        modifier = modifier.padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Scrollable highlight colors (built-in + custom) + add custom color (+) + pinned dismiss
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    styles.forEach { style ->
                        HighlightSwatchButton(
                            style = style,
                            selected = false,
                            sizeDp = 28.dp,
                            onClick = { onHighlight(style) }
                        )
                    }
                    // Add Custom Highlight Color (+) pill
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .onGloballyPositioned { addColorCoords = it }
                            .clip(CircleShape)
                            .background(colors.elevatedSurface)
                            .border(1.6.dp, rainbowRing, CircleShape)
                            .clickable { onAddCustomColor(addColorCoords.toAnchorBoundsPx()) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "自定义高亮颜色",
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, "关闭", tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
                }
            }

            HorizontalDivider(color = colors.divider.copy(alpha = 0.6f), thickness = 0.5.dp)

            // Row 2: Search in book, Note, Copy, Share
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniGlassAction(
                    icon = Icons.Rounded.Search,
                    label = "查询",
                    onClick = { onSearchInBook(searchBtnCoords.toAnchorBoundsPx()) },
                    modifier = Modifier.onGloballyPositioned { searchBtnCoords = it }
                )
                MiniGlassAction(Icons.Rounded.EditNote, "笔记", onAddNote)
                MiniGlassAction(Icons.Rounded.ContentCopy, "复制", onCopy)
                MiniGlassAction(Icons.Rounded.Share, "分享", onShare)
            }
        }
    }
}

internal fun isColorBright(color: Color): Boolean {
    val luma = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
    return luma > 0.62f
}

@Composable
fun HighlightSwatchButton(
    style: ResolvedHighlightStyle,
    selected: Boolean,
    sizeDp: androidx.compose.ui.unit.Dp = 28.dp,
    onClick: () -> Unit,
) {
    val colors = ReaderTheme.colors
    if (style.isUnderline) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(colors.elevatedSurface)
                .border(
                    width = if (selected) 2.2.dp else 0.9.dp,
                    color = if (selected) colors.labelPrimary else style.composeColor.copy(alpha = 0.55f),
                    shape = CircleShape
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FormatUnderlined,
                contentDescription = style.displayName,
                tint = style.composeColor,
                modifier = Modifier.size((sizeDp.value * 0.62f).dp)
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(style.composeColor)
                .border(
                    width = if (selected) 2.2.dp else 1.3.dp,
                    color = if (selected) colors.labelPrimary else Color.White.copy(alpha = 0.70f),
                    shape = CircleShape
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (isColorBright(style.composeColor)) Color.Black else Color.White,
                    modifier = Modifier.size((sizeDp.value * 0.56f).dp)
                )
            }
        }
    }
}

@Composable
private fun MiniGlassAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = colors.labelPrimary, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(label, color = colors.labelPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/**
 * 4-stage continuous Liquid Glass morph state for the bottom-right EPUB reader floating button:
 * BUTTON (50dp glass orb) <-> QUICK_MENU (popover) <-> THEME_SETTINGS (Apple Books card) <-> CUSTOMIZE (fine typography).
 */
enum class ReaderMenuStage {
    BUTTON,
    QUICK_MENU,
    THEME_SETTINGS,
    CUSTOMIZE,
}

/**
 * 1:1 iOS 26 Apple Books Liquid Glass 120 FPS GPU morphing control:
 * Uses fixed-size AGSL [LiquidGlassMorphCard] layers driven strictly via GPU `layerBlock`
 * (zero per-frame recomposition, zero relayout, zero RenderEffect/Highlight/InnerShadow rebuild!)
 * across:
 *   50dp bottom-right orb <-> Quick Action popover <-> "主题与设置" card <-> "自定义" view!
 */
@Composable
fun ReaderMorphGlassControl(
    stage: ReaderMenuStage,
    backdrop: Backdrop?,
    settings: ReaderSettings,
    resolvedDark: Boolean,
    customFonts: List<CustomFontItem>,
    onChangeStage: (ReaderMenuStage) -> Unit,
    onToggleLineGuide: () -> Unit,
    onShareBook: () -> Unit,
    onOpenToc: (AnchorBoundsPx?) -> Unit,
    onOpenSearch: (AnchorBoundsPx?) -> Unit,
    onApplyPreset: (ReaderPresetTheme) -> Unit,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onImportFont: () -> Unit,
    onOpenTapZoneEditor: (AnchorBoundsPx?) -> Unit = {},
    onOpenHighlightColorEditor: (AnchorBoundsPx?) -> Unit = {},
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val haptic = LocalHapticFeedback.current
    var inlineSubPanel by remember { mutableIntStateOf(0) } // 0 = none, 1 = page turn, 2 = appearance
    LaunchedEffect(stage) {
        if (stage != ReaderMenuStage.THEME_SETTINGS) {
            inlineSubPanel = 0
        }
    }

    val density = LocalDensity.current
    val isThemeFamily = stage == ReaderMenuStage.THEME_SETTINGS || stage == ReaderMenuStage.CUSTOMIZE
    var lastThemeStage by remember { mutableStateOf(ReaderMenuStage.THEME_SETTINGS) }
    if (isThemeFamily) {
        lastThemeStage = stage
    }

    val targetVisualStage = when (stage) {
        ReaderMenuStage.BUTTON -> 0
        ReaderMenuStage.QUICK_MENU -> 1
        ReaderMenuStage.THEME_SETTINGS, ReaderMenuStage.CUSTOMIZE -> 2
    }

    val buttonInteraction = remember { MutableInteractionSource() }
    val menuNoOpInteraction = remember { MutableInteractionSource() }
    val buttonPressScale = rememberApplePressScale(buttonInteraction, pressedScale = 0.90f)
    val latestPressScale = rememberUpdatedState(buttonPressScale)

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomEnd
    ) {
        val fullCardWidth = (maxWidth - 24.dp).coerceAtLeast(280.dp)
        val quickMenuWidth = 252.dp
        val quickMenuHeight = 244.dp
        val buttonSize = 50.dp

        val desiredThemeHeight = when {
            lastThemeStage == ReaderMenuStage.CUSTOMIZE -> 504.dp
            inlineSubPanel != 0 -> 496.dp
            else -> 434.dp
        }
        val themeCardHeight by animateDpAsState(
            targetValue = desiredThemeHeight,
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
            label = "theme_card_height"
        )

        fun stageWidth(vs: Int): Float = when (vs) {
            0 -> buttonSize.value
            1 -> quickMenuWidth.value
            else -> fullCardWidth.value
        }
        fun stageHeight(vs: Int): Float = when (vs) {
            0 -> buttonSize.value
            1 -> quickMenuHeight.value
            else -> themeCardHeight.value
        }
        fun stageRadius(vs: Int): Float = when (vs) {
            0 -> buttonSize.value * 0.5f
            1 -> 28f
            else -> 34f
        }
        fun stageEndPad(vs: Int): Float = when (vs) {
            0 -> 20f
            1 -> 16f
            else -> 12f
        }
        fun stageBottomPad(vs: Int): Float = when (vs) {
            0 -> 14f
            1 -> 14f
            else -> 10f
        }

        // Single-spring continuous Liquid Morph state between 0 (Orb) <-> 1 (Quick Menu) <-> 2 (Theme/Customize)
        var fromStage by remember { mutableIntStateOf(targetVisualStage) }
        var toStage by remember { mutableIntStateOf(targetVisualStage) }
        var startW by remember { mutableFloatStateOf(stageWidth(targetVisualStage)) }
        var startH by remember { mutableFloatStateOf(stageHeight(targetVisualStage)) }
        var startR by remember { mutableFloatStateOf(stageRadius(targetVisualStage)) }
        var startEnd by remember { mutableFloatStateOf(stageEndPad(targetVisualStage)) }
        var startBottom by remember { mutableFloatStateOf(stageBottomPad(targetVisualStage)) }
        val progressAnim = remember { Animatable(1f) }
        var isMorphAnimating by remember { mutableStateOf(false) }
        val latestTargetVisualStage = rememberUpdatedState(targetVisualStage)

        LaunchedEffect(targetVisualStage) {
            if (targetVisualStage != toStage) {
                val curT = progressAnim.value
                val curClamped = curT.coerceIn(0f, 1f)
                startW = lerp(startW, stageWidth(toStage), curT).coerceAtLeast(buttonSize.value)
                startH = lerp(startH, stageHeight(toStage), curT).coerceAtLeast(buttonSize.value)
                startR = lerp(startR, stageRadius(toStage), curClamped)
                startEnd = lerp(startEnd, stageEndPad(toStage), curClamped)
                startBottom = lerp(startBottom, stageBottomPad(toStage), curClamped)
                fromStage = toStage
                toStage = targetVisualStage
                progressAnim.snapTo(0f)
                val isExpanding = targetVisualStage > fromStage
                isMorphAnimating = true
                try {
                    progressAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = if (isExpanding) 0.68f else 0.84f,
                            stiffness = if (isExpanding) 215f else 260f,
                            visibilityThreshold = 0.001f,
                        )
                    )
                } finally {
                    isMorphAnimating = false
                }
                if (latestTargetVisualStage.value == toStage) {
                    fromStage = toStage
                    if (toStage == 0) {
                        lastThemeStage = ReaderMenuStage.THEME_SETTINGS
                    }
                }
            }
        }

        val isRestingOrb = fromStage == 0 && toStage == 0
        val endW = stageWidth(toStage)
        val endH = stageHeight(toStage)
        val endR = stageRadius(toStage)
        val endPadVal = stageEndPad(toStage)
        val endBotVal = stageBottomPad(toStage)
        val maxContentBlurPx = with(density) { 5.dp.toPx() }
        val exitBlurPx = with(density) { 5.5.dp.toPx() }
        val driftYPx = with(density) { 10.dp.toPx() }
        val driftXPx = with(density) { 4.dp.toPx() }

        // Zero-recomposition 120Hz FlClash-style single-spring Liquid Morph container
        LiquidGlassDynamicMorphCard(
            backdrop = backdrop,
            shapeProvider = {
                if (isRestingOrb) {
                    CircleShape
                } else {
                    val t = progressAnim.value
                    val clampedT = t.coerceIn(0f, 1f)
                    val useFluid = fromStage == 0 && toStage > 0
                    val tx = if (useFluid) morphWidthProgress(t, true) else t
                    val ty = if (useFluid) morphHeightProgress(t, true) else t
                    val curW = if (fromStage == toStage) endW else lerp(startW, endW, tx).coerceAtLeast(buttonSize.value)
                    val curH = if (fromStage == toStage) endH else lerp(startH, endH, ty).coerceAtLeast(buttonSize.value)
                    val capsuleR = min(curW, curH) * 0.5f
                    val r = if (fromStage == toStage) {
                        endR
                    } else if (fromStage == 0 || toStage == 0) {
                        val openProgress = if (toStage == 0) 1f - clampedT else tx.coerceIn(0f, 1f)
                        val radiusBlend = ((openProgress - 0.18f) / 0.72f).coerceIn(0f, 1f)
                        val menuTargetR = if (toStage == 0) startR else endR
                        lerp(capsuleR, menuTargetR, radiusBlend)
                    } else {
                        lerp(startR, endR, clampedT)
                    }
                    cachedRoundedCornerShape(r)
                }
            },
            surfaceAlphaProvider = {
                val clampedT = progressAnim.value.coerceIn(0f, 1f)
                val glassMenuFactor = when {
                    fromStage == 0 && toStage == 0 -> 0f
                    fromStage == 0 && toStage > 0 -> clampedT
                    fromStage > 0 && toStage == 0 -> (1f - clampedT) * (1f - clampedT)
                    else -> 1f
                }
                if (colors.isDark) lerp(0.20f, 0.78f, glassMenuFactor) else lerp(0.22f, 0.80f, glassMenuFactor)
            },
            morphSheenProgressProvider = if (fromStage != toStage) {
                { progressAnim.value.coerceIn(0f, 1f) }
            } else {
                null
            },
            blurRadius = if (isRestingOrb) 2.8.dp else 13.2.dp,
            refractionHeight = if (isRestingOrb) 15.dp else 21.dp,
            refractionAmount = if (isRestingOrb) 28.dp else 37.dp,
            isActivelyMorphing = isMorphAnimating,
            layerBlock = {
                if (isRestingOrb) {
                    val s = latestPressScale.value
                    scaleX = s
                    scaleY = s
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .layout { measurable, _ ->
                    val t = progressAnim.value
                    val clampedT = t.coerceIn(0f, 1f)
                    val useFluid = fromStage == 0 && toStage > 0
                    val tx = if (useFluid) morphWidthProgress(t, true) else t
                    val ty = if (useFluid) morphHeightProgress(t, true) else t
                    val curW = if (fromStage == toStage) endW else lerp(startW, endW, tx).coerceAtLeast(buttonSize.value)
                    val curH = if (fromStage == toStage) endH else lerp(startH, endH, ty).coerceAtLeast(buttonSize.value)
                    val curEnd = if (fromStage == toStage) endPadVal else lerp(startEnd, endPadVal, clampedT).coerceAtLeast(0f)
                    val curBot = if (fromStage == toStage) endBotVal else lerp(startBottom, endBotVal, clampedT).coerceAtLeast(0f)
                    val wPx = curW.dp.roundToPx().coerceAtLeast(1)
                    val hPx = curH.dp.roundToPx().coerceAtLeast(1)
                    val endPadPx = curEnd.dp.roundToPx()
                    val botPadPx = curBot.dp.roundToPx()
                    val placeable = measurable.measure(Constraints.fixed(wPx, hPx))
                    layout(wPx + endPadPx, hPx + botPadPx) {
                        placeable.place(0, 0)
                    }
                }
                .clickable(
                    interactionSource = if (stage == ReaderMenuStage.BUTTON) buttonInteraction else menuNoOpInteraction,
                    indication = null
                ) {
                    if (stage == ReaderMenuStage.BUTTON) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChangeStage(ReaderMenuStage.QUICK_MENU)
                    }
                }
        ) {
            // Layer 0: Orb Glyph anchored at BottomEnd (animated strictly in graphicsLayer)
            val showOrbGlyph = fromStage == 0 || toStage == 0
            if (showOrbGlyph) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(buttonSize)
                        .graphicsLayer {
                            val rawT = progressAnim.value
                            val clampedT = rawT.coerceIn(0f, 1f)
                            alpha = when {
                                fromStage == 0 && toStage == 0 -> 1f
                                toStage == 0 -> ((clampedT - 0.56f) / 0.34f).coerceIn(0f, 1f)
                                else -> (1f - clampedT / 0.18f).coerceIn(0f, 1f)
                            }
                            val s = when {
                                fromStage == 0 && toStage == 0 -> 1f
                                toStage == 0 -> lerp(0.82f, 1f, rawT.coerceAtLeast(0f))
                                else -> lerp(1f, 0.86f, clampedT)
                            }
                            scaleX = s
                            scaleY = s
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AppleBooksMenuOrbGlyph(
                        color = colors.labelPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // Layer 1: Level-1 Quick Action Menu (BottomEnd-pinned pre-layout, 0 recompositions)
            val showQuickContent = fromStage == 1 || toStage == 1
            if (showQuickContent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .wrapContentSize(align = Alignment.BottomEnd, unbounded = true)
                        .size(width = quickMenuWidth, height = quickMenuHeight)
                        .blockChildPointerEvents(toStage != 1)
                        .graphicsLayer {
                            val rawT = progressAnim.value
                            val clampedT = rawT.coerceIn(0f, 1f)
                            val useFluid = fromStage == 0 && toStage == 1
                            val tx = if (useFluid) morphWidthProgress(rawT, true) else rawT
                            val ty = if (useFluid) morphHeightProgress(rawT, true) else rawT
                            val revealT = min(tx, ty).coerceIn(0f, 1f)
                            val collapseProgress = (clampedT / 0.34f).coerceIn(0f, 1f)
                            alpha = when {
                                fromStage == 1 && toStage == 1 -> 1f
                                toStage == 1 -> {
                                    val p = ((revealT - 0.10f) / 0.52f).coerceIn(0f, 1f)
                                    p * (2f - p)
                                }
                                else -> {
                                    val rem = 1f - collapseProgress
                                    rem * rem
                                }
                            }
                            transformOrigin = TransformOrigin(1f, 1f)
                            scaleX = when {
                                fromStage == 1 && toStage == 1 -> 1f
                                toStage == 1 -> lerp(0.44f, 1f, tx)
                                else -> lerp(1f, 0.90f, clampedT)
                            }
                            scaleY = when {
                                fromStage == 1 && toStage == 1 -> 1f
                                toStage == 1 -> lerp(0.44f, 1f, ty)
                                else -> lerp(1f, 0.90f, clampedT)
                            }
                            val driftFactor = when {
                                fromStage == 1 && toStage == 1 -> 0f
                                toStage == 1 -> 1f - rawT
                                else -> rawT
                            }
                            translationX = driftFactor * driftXPx
                            translationY = driftFactor * driftYPx
                            val blur = when {
                                fromStage == 1 && toStage == 1 -> 0f
                                toStage == 1 -> {
                                    val bp = ((revealT - 0.08f) / 0.60f).coerceIn(0f, 1f)
                                    lerp(maxContentBlurPx, 0f, bp * (2f - bp))
                                }
                                else -> lerp(0f, exitBlurPx, (collapseProgress * 1.65f).coerceIn(0f, 1f))
                            }
                            applyMorphContentBlur(blur)
                        }
                ) {
                        ReaderQuickActionPopoverContent(
                            lineGuideEnabled = settings.lineGuideEnabled,
                            onToggleLineGuide = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleLineGuide()
                            },
                            onShareBook = {
                                onChangeStage(ReaderMenuStage.BUTTON)
                                onShareBook()
                            },
                            onOpenToc = { anchor ->
                                onOpenToc(anchor)
                            },
                            onOpenSearch = { anchor ->
                                onOpenSearch(anchor)
                            },
                            onOpenThemeSettings = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onChangeStage(ReaderMenuStage.THEME_SETTINGS)
                            },
                        )
                    }
                }

            // Layer 2: Level-2 Theme & Settings / Customize Panel (BottomEnd-pinned pre-layout, 0 recompositions)
            val showThemeContent = fromStage == 2 || toStage == 2
            if (showThemeContent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .wrapContentSize(align = Alignment.BottomEnd, unbounded = true)
                        .size(width = fullCardWidth, height = themeCardHeight)
                        .blockChildPointerEvents(toStage != 2)
                        .graphicsLayer {
                            val rawT = progressAnim.value
                            val clampedT = rawT.coerceIn(0f, 1f)
                            val collapseProgress = (clampedT / 0.34f).coerceIn(0f, 1f)
                            alpha = when {
                                fromStage == 2 && toStage == 2 -> 1f
                                toStage == 2 -> {
                                    val p = ((clampedT - 0.10f) / 0.52f).coerceIn(0f, 1f)
                                    p * (2f - p)
                                }
                                else -> {
                                    val rem = 1f - collapseProgress
                                    rem * rem
                                }
                            }
                            transformOrigin = TransformOrigin(1f, 1f)
                            scaleX = when {
                                fromStage == 2 && toStage == 2 -> 1f
                                toStage == 2 -> lerp(0.76f, 1f, rawT)
                                else -> lerp(1f, 0.90f, clampedT)
                            }
                            scaleY = when {
                                fromStage == 2 && toStage == 2 -> 1f
                                toStage == 2 -> lerp(0.76f, 1f, rawT)
                                else -> lerp(1f, 0.90f, clampedT)
                            }
                            val driftFactor = when {
                                fromStage == 2 && toStage == 2 -> 0f
                                toStage == 2 -> 1f - rawT
                                else -> rawT
                            }
                            translationX = driftFactor * driftXPx
                            translationY = driftFactor * driftYPx
                            val blur = when {
                                fromStage == 2 && toStage == 2 -> 0f
                                toStage == 2 -> {
                                    val bp = ((clampedT - 0.08f) / 0.60f).coerceIn(0f, 1f)
                                    lerp(maxContentBlurPx, 0f, bp * (2f - bp))
                                }
                                else -> lerp(0f, exitBlurPx, (collapseProgress * 1.65f).coerceIn(0f, 1f))
                            }
                            applyMorphContentBlur(blur)
                        }
                ) {
                        AnimatedContent(
                            targetState = lastThemeStage,
                            transitionSpec = {
                                if (initialState == ReaderMenuStage.THEME_SETTINGS && targetState == ReaderMenuStage.CUSTOMIZE) {
                                    (fadeIn(tween(190)) + slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 8 }) togetherWith
                                        (fadeOut(tween(130)) + slideOutHorizontally(tween(190)) { -it / 10 })
                                } else {
                                    (fadeIn(tween(190)) + slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 8 }) togetherWith
                                        (fadeOut(tween(130)) + slideOutHorizontally(tween(190)) { it / 10 })
                                }
                            },
                            label = "reader_theme_customize_stage"
                        ) { activeStage ->
                            when (activeStage) {
                                ReaderMenuStage.CUSTOMIZE -> {
                                    ReaderCustomizeCardContent(
                                        settings = settings,
                                        customFonts = customFonts,
                                        onBack = { onChangeStage(ReaderMenuStage.THEME_SETTINGS) },
                                        onClose = { onChangeStage(ReaderMenuStage.BUTTON) },
                                        onApplyPreset = onApplyPreset,
                                        onUpdateSettings = onUpdateSettings,
                                        onImportFont = onImportFont,
                                        onOpenTapZoneEditor = onOpenTapZoneEditor,
                                        onOpenHighlightColorEditor = onOpenHighlightColorEditor,
                                        onShowMessage = onShowMessage,
                                    )
                                }

                                else -> {
                                    ReaderThemeAndSettingsCardContent(
                                        settings = settings,
                                        resolvedDark = resolvedDark,
                                        inlineSubPanel = inlineSubPanel,
                                        onToggleInlineSubPanel = { target ->
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            inlineSubPanel = if (inlineSubPanel == target) 0 else target
                                        },
                                        onClose = { onChangeStage(ReaderMenuStage.BUTTON) },
                                        onApplyPreset = { theme ->
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onApplyPreset(theme)
                                        },
                                        onUpdateSettings = onUpdateSettings,
                                        onOpenCustomize = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onChangeStage(ReaderMenuStage.CUSTOMIZE)
                                        },
                                        onShowMessage = onShowMessage,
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
 * Crisp 3-line Apple Books floating orb menu glyph (matches the bottom-right glass orb in video 00:03).
 */
@Composable
private fun AppleBooksMenuOrbGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 2.0.dp.toPx()
        val w = size.width
        val h = size.height
        val ys = listOf(h * 0.24f, h * 0.50f, h * 0.76f)
        val widths = listOf(w * 0.72f, w * 0.86f, w * 0.62f)
        ys.forEachIndexed { idx, y ->
            val startX = (w - widths[idx]) * 0.5f
            drawLine(
                color = color,
                start = Offset(startX, y),
                end = Offset(startX + widths[idx], y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Custom crisp "导读线" (Line Guide) icon matching video 00:02: subtle top/bottom dim bars + glowing focus bar.
 */
@Composable
private fun LineGuideMenuGlyph(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val thinStroke = 1.6.dp.toPx()
        val midAlpha = if (active) 1f else 0.95f
        val edgeAlpha = if (active) 0.50f else 0.34f
        // Top dim text line
        drawLine(
            color = color.copy(alpha = edgeAlpha),
            start = Offset(w * 0.16f, h * 0.22f),
            end = Offset(w * 0.84f, h * 0.22f),
            strokeWidth = thinStroke,
            cap = StrokeCap.Round
        )
        // Highlighted focus reading band
        drawRoundRect(
            color = color.copy(alpha = midAlpha),
            topLeft = Offset(w * 0.08f, h * 0.40f),
            size = Size(w * 0.84f, h * 0.20f),
            cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
        )
        // Bottom dim text line
        drawLine(
            color = color.copy(alpha = edgeAlpha),
            start = Offset(w * 0.16f, h * 0.78f),
            end = Offset(w * 0.70f, h * 0.78f),
            strokeWidth = thinStroke,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Video 00:02 floating popover menu content:
 * Top quick icons row (导读线 / 共享) + divider + 3 clean rows (目录 / 在图书中搜索 / 大小 主题与设置).
 */
@Composable
private fun ReaderQuickActionPopoverContent(
    lineGuideEnabled: Boolean,
    onToggleLineGuide: () -> Unit,
    onShareBook: () -> Unit,
    onOpenToc: (AnchorBoundsPx?) -> Unit,
    onOpenSearch: (AnchorBoundsPx?) -> Unit,
    onOpenThemeSettings: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.08f)
    val activeTileBg = colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Quick Action Icons Row (导读线 / 共享)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickPopoverTile(
                label = "导读线",
                active = lineGuideEnabled,
                activeBg = activeTileBg,
                onClick = onToggleLineGuide,
                modifier = Modifier.weight(1f)
            ) { tint ->
                LineGuideMenuGlyph(
                    color = tint,
                    active = lineGuideEnabled,
                    modifier = Modifier.size(22.dp)
                )
            }
            QuickPopoverTile(
                label = "共享",
                active = false,
                activeBg = activeTileBg,
                onClick = onShareBook,
                modifier = Modifier.weight(1f)
            ) { tint ->
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = "共享",
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        HorizontalDivider(
            color = dividerColor,
            thickness = 0.6.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        // Vertical Action List (目录 / 在图书中搜索 / 大小 主题与设置)
        var tocRowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var searchRowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        Column(modifier = Modifier.fillMaxWidth()) {
            QuickPopoverListRow(
                label = "目录",
                onClick = { onOpenToc(tocRowCoords.toAnchorBoundsPx()) },
                modifier = Modifier.onGloballyPositioned { tocRowCoords = it },
                leading = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        contentDescription = null,
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
            QuickPopoverListRow(
                label = "在图书中搜索",
                onClick = { onOpenSearch(searchRowCoords.toAnchorBoundsPx()) },
                modifier = Modifier.onGloballyPositioned { searchRowCoords = it },
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
            QuickPopoverListRow(
                label = "主题与设置",
                onClick = onOpenThemeSettings,
                leading = {
                    // Authentic Chinese Apple Books "大小" glyph (matches video 00:02!)
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)) {
                                append("大")
                            }
                            withStyle(SpanStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)) {
                                append("小")
                            }
                        },
                        color = colors.labelPrimary,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

@Composable
private fun QuickPopoverTile(
    label: String,
    active: Boolean,
    activeBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconContent: @Composable (tint: Color) -> Unit,
) {
    val colors = ReaderTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberApplePressScale(interaction, pressedScale = 0.92f)
    val tint = if (active) colors.accentBlue else colors.labelPrimary
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) activeBg else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        iconContent(tint)
        Text(
            text = label,
            color = if (active) colors.accentBlue else colors.labelPrimary.copy(alpha = 0.90f),
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickPopoverListRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
) {
    val colors = ReaderTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberApplePressScale(interaction, pressedScale = 0.97f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(47.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(30.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            leading()
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            color = colors.labelPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 1:1 recreation of Video 00:05 "主题与设置" floating Liquid Glass card:
 * - Header: circular glass "×" + "主题与设置"
 * - Quick row: [ 小 | 大 ] pill + [ PageTurn | Appearance(☾✨) ] pill (with smooth inline selectors)
 * - Brightness bar: low sun -- bright slim slider -- high sun (tap low sun for system auto)
 * - 3x2 Theme Preset Grid: 原始 / 安静 / 纸质 / 粗体 / 平静 / 专注 with "大小" preview & "*" badge
 * - Full-width glass "⚙ 自定义" pill button
 */
@Composable
private fun ReaderThemeAndSettingsCardContent(
    settings: ReaderSettings,
    resolvedDark: Boolean,
    inlineSubPanel: Int,
    onToggleInlineSubPanel: (Int) -> Unit,
    onClose: () -> Unit,
    onApplyPreset: (ReaderPresetTheme) -> Unit,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onOpenCustomize: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = ReaderTheme.colors
    val haptic = LocalHapticFeedback.current
    val pillBg = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
    val pillBorder = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)
    val activeIconBg = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.92f)
    val selectedOutline = if (colors.isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF1C1C1E)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Header Row: Circular Glass Close Button + "主题与设置"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val closeInteraction = remember { MutableInteractionSource() }
            val closeScale = rememberApplePressScale(closeInteraction, pressedScale = 0.88f)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                        scaleX = closeScale
                        scaleY = closeScale
                    }
                    .clip(CircleShape)
                    .background(pillBg)
                    .border(0.75.dp, pillBorder, CircleShape)
                    .clickable(interactionSource = closeInteraction, indication = null, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭主题与设置",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "主题与设置",
                color = colors.labelPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        // 2. Quick Control Dual Pills Row: [ 小 | 大 ]  +  [ 翻页样式 | 亮暗外观 ]
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Font-Size Pill: 小 / 大
                Row(
                    modifier = Modifier
                        .weight(1.08f)
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.75.dp, pillBorder, CircleShape),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val canShrink = settings.fontSizeSp > 12.1f
                    val canGrow = settings.fontSizeSp < 33.9f
                    val shrinkInteraction = remember { MutableInteractionSource() }
                    val shrinkScale = rememberApplePressScale(shrinkInteraction, pressedScale = 0.90f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = shrinkScale
                                scaleY = shrinkScale
                            }
                            .clickable(
                                enabled = canShrink,
                                interactionSource = shrinkInteraction,
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(12f)) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "小",
                            color = colors.labelPrimary.copy(alpha = if (canShrink) 0.94f else 0.34f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(0.6.dp)
                            .height(18.dp)
                            .background(if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f))
                    )
                    val growInteraction = remember { MutableInteractionSource() }
                    val growScale = rememberApplePressScale(growInteraction, pressedScale = 0.90f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = growScale
                                scaleY = growScale
                            }
                            .clickable(
                                enabled = canGrow,
                                interactionSource = growInteraction,
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(34f)) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "大",
                            color = colors.labelPrimary.copy(alpha = if (canGrow) 0.98f else 0.34f),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Right Page-Turn & Appearance Dual Icon Pill
                Row(
                    modifier = Modifier
                        .weight(0.92f)
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.75.dp, pillBorder, CircleShape)
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val pageActive = inlineSubPanel == 1
                    val pageInteraction = remember { MutableInteractionSource() }
                    val pageScale = rememberApplePressScale(pageInteraction, pressedScale = 0.90f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = pageScale
                                scaleY = pageScale
                            }
                            .clip(CircleShape)
                            .background(if (pageActive) activeIconBg else Color.Transparent)
                            .clickable(interactionSource = pageInteraction, indication = null) {
                                onToggleInlineSubPanel(1)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = "翻页与滚动效果",
                            tint = if (pageActive) colors.accentBlue else colors.labelPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val appearActive = inlineSubPanel == 2
                    val appearInteraction = remember { MutableInteractionSource() }
                    val appearScale = rememberApplePressScale(appearInteraction, pressedScale = 0.90f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = appearScale
                                scaleY = appearScale
                            }
                            .clip(CircleShape)
                            .background(if (appearActive) activeIconBg else Color.Transparent)
                            .clickable(interactionSource = appearInteraction, indication = null) {
                                onToggleInlineSubPanel(2)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NightsStay,
                            contentDescription = "外观与深色模式",
                            tint = if (appearActive) colors.accentBlue else colors.labelPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Smooth Inline Selector Strip (only visible when user taps PageTurn or Appearance icon!)
            AnimatedVisibility(
                visible = inlineSubPanel != 0,
                enter = expandVertically(spring(dampingRatio = 0.80f, stiffness = 380f)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(130)),
            ) {
                when (inlineSubPanel) {
                    1 -> {
                        val shortLabels = listOf("层次覆盖", "仿真卷页", "淡入淡出", "滚动")
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("翻页与滚动方式", color = colors.labelSecondary, fontSize = 11.5.sp)
                            LiquidGlassSegmentedControl(
                                items = shortLabels,
                                selectedIndex = PageTurnMode.entries.indexOf(settings.pageTurnMode).coerceAtLeast(0),
                                onSelect = { idx ->
                                    val chosen = PageTurnMode.entries[idx]
                                    onUpdateSettings { it.copy(pageTurnMode = chosen) }
                                },
                                cornerRadius = 12.dp,
                                fontSizeSp = 11.5f,
                                itemHeight = 32.dp,
                                accentPill = true,
                            )
                        }
                    }
                    2 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("外观模式（与主页同步）", color = colors.labelSecondary, fontSize = 11.5.sp)
                            LiquidGlassSegmentedControl(
                                items = AppearanceMode.entries.map { it.label },
                                selectedIndex = AppearanceMode.entries.indexOf(settings.appearanceMode).coerceAtLeast(0),
                                onSelect = { idx ->
                                    val chosen = AppearanceMode.entries[idx]
                                    onUpdateSettings { it.copy(appearanceMode = chosen) }
                                },
                                cornerRadius = 12.dp,
                                fontSizeSp = 11.5f,
                                itemHeight = 32.dp,
                                accentPill = true,
                            )
                        }
                    }
                }
            }
        }

        // 3. Minimalist Brightness Slider Row (Video 00:05: small sun -- white bar + orb -- big sun)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.BrightnessLow,
                contentDescription = "点击恢复跟随系统亮度",
                tint = colors.labelSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onUpdateSettings { it.copy(brightnessOverride = -1f) }
                        onShowMessage("亮度已恢复跟随系统")
                    }
            )
            AppleSlimSlider(
                value = if (settings.brightnessOverride < 0f) 0.45f else settings.brightnessOverride,
                onValueChange = { v ->
                    onUpdateSettings { it.copy(brightnessOverride = v.coerceIn(0f, 1f)) }
                },
                activeTrackColor = if (colors.isDark) Color.White else Color(0xFF1C1C1E),
                trackHeightRest = 5.dp,
                trackHeightActive = 7.dp,
                thumbWidth = 22.dp,
                thumbHeight = 22.dp,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.BrightnessHigh,
                contentDescription = "最大阅读亮度",
                tint = colors.labelSecondary,
                modifier = Modifier.size(21.dp)
            )
        }

        // 4. 6 Pure-Background Theme Cards in 3x2 Grid (原始 / 安静 / 纸质 / 护眼 / 平静 / 专注)
        // Switching theme ONLY changes page background/color palette without modifying font or typography!
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Ordered by correlated color temperature (cool -> warm): 专注 -> 安静 -> 原始 -> 护眼 -> 纸质 -> 平静
            val themesByColorTemp = listOf(
                ReaderPresetTheme.FOCUS,
                ReaderPresetTheme.QUIET,
                ReaderPresetTheme.ORIGINAL,
                ReaderPresetTheme.EYE_CARE,
                ReaderPresetTheme.PAPER,
                ReaderPresetTheme.CALM,
            )
            themesByColorTemp.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { theme ->
                        val selected = settings.presetTheme == theme
                        val previewBg = theme.bgColor(resolvedDark)
                        val previewFg = theme.textColor(resolvedDark)
                        val interaction = remember { MutableInteractionSource() }
                        val pressScaleState = rememberApplePressScaleState(interaction, pressedScale = 0.94f)
                        val selScaleState = animateFloatAsState(
                            targetValue = if (selected) 1.02f else 1.0f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                            label = "preset_card_sel"
                        )
                        val cardShape = remember { RoundedCornerShape(18.dp) }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(82.dp)
                                .graphicsLayer {
                                    val s = pressScaleState.value * selScaleState.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(cardShape)
                                .background(previewBg)
                                .border(
                                    width = if (selected) 2.2.dp else 0.75.dp,
                                    color = if (selected) selectedOutline else pillBorder,
                                    shape = cardShape
                                )
                                .clickable(interactionSource = interaction, indication = null) {
                                    onApplyPreset(theme)
                                }
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "当前主题",
                                    tint = previewFg.copy(alpha = 0.82f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 7.dp, end = 7.dp)
                                        .size(14.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(
                                            SpanStyle(
                                                fontSize = 23.sp,
                                                fontWeight = if (settings.boldText) FontWeight.Bold else FontWeight.Medium,
                                            )
                                        ) {
                                            append("大")
                                        }
                                        withStyle(
                                            SpanStyle(
                                                fontSize = 18.sp,
                                                fontWeight = if (settings.boldText) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        ) {
                                            append("小")
                                        }
                                    },
                                    color = previewFg,
                                    maxLines = 1
                                )
                                Text(
                                    text = theme.displayName,
                                    color = previewFg.copy(alpha = 0.74f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Full-width Bottom "⚙ 自定义" Glass Pill Button (Video 00:05)
        val customInteraction = remember { MutableInteractionSource() }
        val customScale = rememberApplePressScale(customInteraction, pressedScale = 0.965f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .graphicsLayer {
                    scaleX = customScale
                    scaleY = customScale
                }
                .clip(CircleShape)
                .background(pillBg)
                .border(0.75.dp, pillBorder, CircleShape)
                .clickable(interactionSource = customInteraction, indication = null, onClick = onOpenCustomize),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = colors.labelPrimary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "自定义",
                color = colors.labelPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Secondary view inside the same morphing Liquid Glass card when tapping "自定义":
 * Houses fonts, custom TTF/OTF import, page turn, appearance, bold/justify/2-col, spacing & line guide!
 */
@Composable
private fun ReaderCustomizeCardContent(
    settings: ReaderSettings,
    customFonts: List<CustomFontItem>,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onApplyPreset: (ReaderPresetTheme) -> Unit,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onImportFont: () -> Unit,
    onOpenTapZoneEditor: (AnchorBoundsPx?) -> Unit = {},
    onOpenHighlightColorEditor: (AnchorBoundsPx?) -> Unit = {},
    onShowMessage: (String) -> Unit,
) {
    val colors = ReaderTheme.colors
    val glassChipBg = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.055f)
    val glassChipBorder = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        // Header: Circular Back (<) + "自定义" + Circular Close (×)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val backInteraction = remember { MutableInteractionSource() }
                val backScale = rememberApplePressScale(backInteraction, pressedScale = 0.88f)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .graphicsLayer {
                            scaleX = backScale
                            scaleY = backScale
                        }
                        .clip(CircleShape)
                        .background(glassChipBg)
                        .border(0.75.dp, glassChipBorder, CircleShape)
                        .clickable(interactionSource = backInteraction, indication = null, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回主题与设置",
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "自定义",
                    color = colors.labelPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            val closeInteraction = remember { MutableInteractionSource() }
            val closeScale = rememberApplePressScale(closeInteraction, pressedScale = 0.88f)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                        scaleX = closeScale
                        scaleY = closeScale
                    }
                    .clip(CircleShape)
                    .background(glassChipBg)
                    .border(0.75.dp, glassChipBorder, CircleShape)
                    .clickable(interactionSource = closeInteraction, indication = null, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Fonts selector + import custom TTF/OTF
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("字体", color = colors.labelSecondary, fontSize = 13.sp)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                        .clickable(onClick = onImportFont)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FontDownload, null, tint = colors.accentBlueSoftText, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("导入 TTF/OTF", color = colors.accentBlueSoftText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            val resolvedActiveBuiltInId = remember(settings.fontFamilyId, customFonts) {
                if (customFonts.any { it.id == settings.fontFamilyId }) null
                else resolveBuiltInFont(settings.fontFamilyId).id
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BuiltInFonts, key = { it.id }) { f ->
                    val selected = resolvedActiveBuiltInId == f.id
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (selected) colors.accentBlue else glassChipBg)
                            .border(
                                width = if (selected) 0.dp else 0.7.dp,
                                color = if (selected) Color.Transparent else glassChipBorder,
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable { onUpdateSettings { it.copy(fontFamilyId = f.id) } }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = f.name,
                            color = if (selected) Color.White else colors.labelPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = f.category,
                            color = if (selected) Color.White.copy(alpha = 0.80f) else colors.labelSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
                items(customFonts, key = { it.id }) { cf ->
                    val selected = settings.fontFamilyId == cf.id
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (selected) colors.accentBlue else glassChipBg)
                            .border(
                                width = if (selected) 0.dp else 0.7.dp,
                                color = if (selected) Color.Transparent else glassChipBorder,
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable { onUpdateSettings { it.copy(fontFamilyId = cf.id) } }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = cf.name,
                            color = if (selected) Color.White else colors.labelPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = "自导入",
                            color = if (selected) Color.White.copy(alpha = 0.80f) else colors.labelSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
            }

            // One-tap Simplified / Traditional Chinese conversion
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("简繁转换", color = colors.labelSecondary, fontSize = 13.sp)
                LiquidGlassSegmentedControl(
                    items = listOf("原文", "简体", "繁体"),
                    selectedIndex = settings.chineseScriptMode.coerceIn(0, 2),
                    onSelect = { idx ->
                        onUpdateSettings { it.copy(chineseScriptMode = idx) }
                    },
                    cornerRadius = 12.dp,
                    fontSizeSp = 12f,
                )
            }

            // Fine typography toggles
            ToggleSettingRow(
                label = "粗体字",
                checked = settings.boldText || settings.fontWeightValue >= 600,
                onCheckedChange = { c ->
                    onUpdateSettings {
                        it.copy(
                            boldText = c,
                            fontWeightValue = if (c) 600 else 400,
                        )
                    }
                }
            )
            ToggleSettingRow(
                label = "两端对齐",
                checked = settings.justifyText,
                onCheckedChange = { c -> onUpdateSettings { it.copy(justifyText = c) } }
            )
            ToggleSettingRow(
                label = "中英文自动加空格",
                checked = settings.cjkLatinAutoSpacing,
                onCheckedChange = { c -> onUpdateSettings { it.copy(cjkLatinAutoSpacing = c) } }
            )
            ToggleSettingRow(
                label = "中文标点挤压（避头尾）",
                checked = settings.cjkPunctuationCompression,
                onCheckedChange = { c -> onUpdateSettings { it.copy(cjkPunctuationCompression = c) } }
            )
            ToggleSettingRow(
                label = "首行缩进（2em）",
                checked = settings.firstLineIndent,
                onCheckedChange = { c -> onUpdateSettings { it.copy(firstLineIndent = c) } }
            )
            ToggleSettingRow(
                label = "横屏双栏显示",
                checked = settings.twoColumnLandscape,
                onCheckedChange = { c -> onUpdateSettings { it.copy(twoColumnLandscape = c) } }
            )

            // Fine spacing & weight sliders
            SliderSettingRow(
                label = "字号",
                valueText = "${settings.fontSizeSp.roundToInt()} sp",
                value = settings.fontSizeSp,
                range = 12f..34f,
                onChange = { v -> onUpdateSettings { it.copy(fontSizeSp = v) } }
            )
            val weightLabel = when ((settings.fontWeightValue / 100) * 100) {
                300 -> "细体 300"
                400 -> "常规 400"
                500 -> "中等 500"
                600 -> "半粗 600"
                else -> "粗体 700"
            }
            SliderSettingRow(
                label = "字重 (Weight)",
                valueText = weightLabel,
                value = settings.fontWeightValue.toFloat(),
                range = 300f..700f,
                onChange = { v ->
                    val snapped = ((v / 100f).roundToInt() * 100).coerceIn(300, 700)
                    onUpdateSettings {
                        it.copy(
                            fontWeightValue = snapped,
                            boldText = snapped >= 600,
                        )
                    }
                }
            )
            SliderSettingRow(
                label = "行距",
                valueText = String.format(Locale.US, "%.2fx", settings.lineHeight),
                value = settings.lineHeight,
                range = 1.2f..2.4f,
                onChange = { v -> onUpdateSettings { it.copy(lineHeight = v) } }
            )
            SliderSettingRow(
                label = "段距",
                valueText = String.format(Locale.US, "%.2fem", settings.paragraphSpacingEm),
                value = settings.paragraphSpacingEm,
                range = 0f..2.0f,
                onChange = { v -> onUpdateSettings { it.copy(paragraphSpacingEm = v) } }
            )
            SliderSettingRow(
                label = "字距",
                valueText = String.format(Locale.US, "%.2fem", settings.letterSpacingEm),
                value = settings.letterSpacingEm,
                range = -0.02f..0.20f,
                onChange = { v -> onUpdateSettings { it.copy(letterSpacingEm = v) } }
            )
            SliderSettingRow(
                label = "词距",
                valueText = String.format(Locale.US, "%.2fem", settings.wordSpacingEm),
                value = settings.wordSpacingEm,
                range = 0f..0.40f,
                onChange = { v -> onUpdateSettings { it.copy(wordSpacingEm = v) } }
            )
            SliderSettingRow(
                label = "左右边距",
                valueText = "${settings.marginHorizontalDp.roundToInt()} dp",
                value = settings.marginHorizontalDp,
                range = 8f..72f,
                onChange = { v -> onUpdateSettings { it.copy(marginHorizontalDp = v) } }
            )
            SliderSettingRow(
                label = "上下边距",
                valueText = "${settings.marginVerticalDp.roundToInt()} dp",
                value = settings.marginVerticalDp,
                range = 0f..64f,
                onChange = { v -> onUpdateSettings { it.copy(marginVerticalDp = v) } }
            )

            // Page Turn Mode draggable Liquid Glass segmented bar + active mode description
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("翻页与滚动效果", color = colors.labelSecondary, fontSize = 13.sp)
                    Text(
                        text = settings.pageTurnMode.subtitle,
                        color = colors.labelTertiary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LiquidGlassSegmentedControl(
                    items = listOf("层次覆盖", "仿真卷页", "淡入淡出", "滚动"),
                    selectedIndex = PageTurnMode.entries.indexOf(settings.pageTurnMode).coerceAtLeast(0),
                    onSelect = { idx ->
                        val chosen = PageTurnMode.entries[idx]
                        onUpdateSettings { it.copy(pageTurnMode = chosen) }
                    },
                    cornerRadius = 12.dp,
                    fontSizeSp = 11.5f,
                    itemHeight = 34.dp,
                    accentPill = true,
                )
            }

            // Customizable 9-Zone Tap Grid + Volume Key Page Turning
            var tapZoneArrowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var highlightArrowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f))
                    .border(
                        0.7.dp,
                        if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f),
                        RoundedCornerShape(12.dp)
                    )
                    .onGloballyPositioned { tapZoneArrowCoords = it }
                    .clickable { onOpenTapZoneEditor(tapZoneArrowCoords.toAnchorBoundsPx()) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "点击区域划分（9 宫格）",
                            color = colors.labelPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "自定义每格翻页或呼出菜单",
                            color = colors.labelSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TapZonesMiniGridBadge(zones = normalizeTapZones(settings.tapZones))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier
                            .size(18.dp)
                    )
                }
            }

            ToggleSettingRow(
                label = "音量键翻页",
                checked = settings.volumeKeyPaging,
                onCheckedChange = { c -> onUpdateSettings { it.copy(volumeKeyPaging = c) } }
            )
            AnimatedVisibility(
                visible = settings.volumeKeyPaging,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(150)) + fadeOut(tween(120)),
            ) {
                ToggleSettingRow(
                    label = "反转音量键（音量+ 下一页）",
                    checked = settings.volumeKeyInvert,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(volumeKeyInvert = c) } }
                )
            }

            // Custom Highlight Colors manager row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f))
                    .border(
                        0.7.dp,
                        if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f),
                        RoundedCornerShape(12.dp)
                    )
                    .onGloballyPositioned { highlightArrowCoords = it }
                    .clickable { onOpenHighlightColorEditor(highlightArrowCoords.toAnchorBoundsPx()) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "自定义高亮颜色",
                            color = colors.labelPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (settings.customHighlightColors.isEmpty()) "自由调配专属高亮与下划线" else "已添加 ${settings.customHighlightColors.size} 个自定义色",
                            color = colors.labelSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CustomHighlightMiniDotsBadge(customColors = settings.customHighlightColors)
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier
                            .size(18.dp)
                    )
                }
            }

            // Appearance Mode (synced with Home)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("浅色与深色模式（与主页同步）", color = colors.labelSecondary, fontSize = 13.sp)
                LiquidGlassSegmentedControl(
                    items = AppearanceMode.entries.map { it.label },
                    selectedIndex = AppearanceMode.entries.indexOf(settings.appearanceMode).coerceAtLeast(0),
                    onSelect = { idx ->
                        val chosen = AppearanceMode.entries[idx]
                        onUpdateSettings { it.copy(appearanceMode = chosen) }
                    },
                    cornerRadius = 12.dp,
                    fontSizeSp = 11.5f,
                    accentPill = true,
                )
            }

            // Line Guide (导读线) Detailed Controls
            ToggleSettingRow(
                label = "启用导读线（行导引）",
                checked = settings.lineGuideEnabled,
                onCheckedChange = { c -> onUpdateSettings { it.copy(lineGuideEnabled = c) } }
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("导读线高亮行数", color = colors.labelSecondary, fontSize = 13.sp)
                LiquidGlassSegmentedControl(
                    items = listOf("1 行", "2 行", "3 行"),
                    selectedIndex = (settings.lineGuideLines - 1).coerceIn(0, 2),
                    onSelect = { idx ->
                        onUpdateSettings { it.copy(lineGuideLines = idx + 1, lineGuideEnabled = true) }
                    },
                    cornerRadius = 12.dp,
                    fontSizeSp = 12.5f,
                    itemHeight = 34.dp,
                    accentPill = true,
                )
            }
            SliderSettingRow(
                label = "周围遮罩暗度",
                valueText = "${(settings.lineGuideDimAlpha * 100).roundToInt()}%",
                value = settings.lineGuideDimAlpha,
                range = 0.25f..0.85f,
                onChange = { v -> onUpdateSettings { it.copy(lineGuideDimAlpha = v) } }
            )

            // Reset typography & brightness button (keeps current background color theme untouched!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(glassChipBg)
                    .border(0.7.dp, glassChipBorder, CircleShape)
                    .clickable {
                        onUpdateSettings {
                            it.copy(
                                fontFamilyId = "serif",
                                boldText = false,
                                fontWeightValue = 400,
                                justifyText = true,
                                cjkLatinAutoSpacing = true,
                                cjkPunctuationCompression = true,
                                firstLineIndent = false,
                                chineseScriptMode = 0,
                                fontSizeSp = 18f,
                                lineHeight = 1.65f,
                                paragraphSpacingEm = 0.60f,
                                letterSpacingEm = 0.02f,
                                wordSpacingEm = 0f,
                                marginHorizontalDp = 43f,
                                marginVerticalDp = 32f,
                                brightnessOverride = -1f,
                            )
                        }
                        onShowMessage("已恢复默认排版与系统亮度")
                    }
                    .padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.RestartAlt, null, tint = colors.labelSecondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("还原默认排版与系统亮度", color = colors.labelSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = ReaderTheme.colors
    val rowBg = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f)
    val rowBorder = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .border(0.7.dp, rowBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderSettingRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val colors = ReaderTheme.colors
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val norm = ((value - range.start) / span).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = colors.labelSecondary, fontSize = 13.sp)
            Text(valueText, color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        AppleSlimSlider(
            value = norm,
            onValueChange = { f ->
                onChange((range.start + f * span).coerceIn(range.start, range.endInclusive))
            },
            scrollSafe = true,
        )
    }
}

/**
 * Combined Directory (TOC with estimated page numbers), Annotations & Notes (with color filter & export),
 * and Bookmarks Liquid Glass Bottom Sheet.
 */
@Composable
fun ReaderTocAndAnnotationsSheet(
    visible: Boolean,
    backdrop: Backdrop?,
    bookTitle: String,
    chapters: List<EpubChapterInfo>,
    tocEntries: List<EpubTocEntry> = emptyList(),
    currentChapterIndex: Int,
    annotations: List<AnnotationEntity>,
    bookmarks: List<BookmarkEntity>,
    customColors: List<CustomHighlightColor> = emptyList(),
    initialTab: Int = 0,
    anchorBounds: AnchorBoundsPx? = null,
    onDismiss: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onSelectTocEntry: ((EpubTocEntry) -> Unit)? = null,
    onSelectAnnotation: (AnnotationEntity) -> Unit,
    onEditAnnotation: (AnnotationEntity) -> Unit,
    onDeleteAnnotation: (String) -> Unit,
    onExportAnnotations: () -> Unit,
    onSelectBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (String) -> Unit,
) {
    val colors = ReaderTheme.colors
    val glassCardBg = if (colors.isDark) Color.White.copy(alpha = 0.095f) else Color.White.copy(alpha = 0.54f)
    val glassCardBorder = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)
    val glassDivider = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)

    val displayToc = remember(tocEntries, chapters) {
        if (tocEntries.isNotEmpty()) {
            tocEntries
        } else {
            chapters.map { ch ->
                EpubTocEntry(
                    title = ch.title,
                    chapterIndex = ch.index,
                    anchorId = null,
                    depth = 0,
                    estimatedStartPage = ch.estimatedStartPage,
                )
            }
        }
    }

    // Resolve the exact TOC row matching the chapter currently being read (handles multi-file split chapters!)
    val activeTocListIndex = remember(displayToc, currentChapterIndex) {
        val exact = displayToc.indexOfFirst { it.chapterIndex == currentChapterIndex }
        if (exact >= 0) exact
        else displayToc.indexOfLast { it.chapterIndex <= currentChapterIndex }.coerceAtLeast(0)
    }

    LiquidGlassAnchoredMorphPopover(
        visible = visible,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = 364.dp,
        expandedHeight = 568.dp,
        expandedCornerRadius = 30.dp,
        triggerStyle = MorphTriggerStyle.CircleGlass,
        preferHorizontalCenter = true,
        scrimAlphaBoost = true,
        onDismiss = onDismiss,
    ) {
        var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
        var colorFilterKey by remember { mutableStateOf<String?>(null) }
        val tocListState = rememberLazyListState()

        LaunchedEffect(visible, initialTab) {
            if (visible) {
                activeTab = initialTab
            }
        }

        // Auto-jump to current reading chapter position whenever TOC sheet opens or switches to 目录 tab!
        LaunchedEffect(visible, activeTab, activeTocListIndex, displayToc.size) {
            if (visible && activeTab == 0 && displayToc.isNotEmpty() && activeTocListIndex in displayToc.indices) {
                val targetScrollIdx = (activeTocListIndex - 2).coerceAtLeast(0)
                tocListState.scrollToItem(targetScrollIdx)
            }
        }

        val availableFilterStyles = remember(customColors, annotations) {
            val base = allHighlightStyles(customColors).toMutableList()
            val existingKeys = base.mapTo(HashSet()) { it.storageKey }
            annotations.forEach { ann ->
                val resolved = resolveHighlightStyle(ann.colorName, customColors)
                if (existingKeys.add(resolved.storageKey)) {
                    base.add(resolved)
                }
            }
            base
        }

        val filteredAnnotations = remember(annotations, colorFilterKey, customColors) {
            if (colorFilterKey == null) annotations
            else annotations.filter { resolveHighlightStyle(it.colorName, customColors).storageKey == colorFilterKey }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bookTitle,
                    color = colors.labelPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (activeTab == 1 && annotations.isNotEmpty()) {
                        TextButton(onClick = onExportAnnotations) {
                            Icon(Icons.Rounded.Share, null, tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("导出", color = colors.accentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, "关闭", tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LiquidGlassSegmentedControl(
                items = listOf("目录 (${displayToc.size})", "批注 (${annotations.size})", "书签 (${bookmarks.size})"),
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                cornerRadius = 13.dp,
            )

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { w -> if (forward) w / 10 else -w / 10 }) togetherWith
                        (fadeOut(tween(140)) +
                            slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { w -> if (forward) -w / 12 else w / 12 })
                },
                label = "toc_sheet_tabs",
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) { tab ->
            Column(modifier = Modifier.fillMaxWidth()) {
            when (tab) {
                0 -> {
                    LazyColumn(
                        state = tocListState,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    ) {
                        itemsIndexed(
                            items = displayToc,
                            key = { idx, item -> "${idx}_${item.chapterIndex}_${item.anchorId.orEmpty()}" }
                        ) { idx, entry ->
                            val isCurrent = idx == activeTocListIndex
                            val startIndent = (10 + entry.depth.coerceIn(0, 3) * 14).dp
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isCurrent) colors.accentBlue.copy(alpha = if (colors.isDark) 0.20f else 0.13f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        if (onSelectTocEntry != null) {
                                            onSelectTocEntry(entry)
                                        } else {
                                            onSelectChapter(entry.chapterIndex)
                                        }
                                        onDismiss()
                                    }
                                    .padding(start = startIndent, end = 10.dp, top = 13.dp, bottom = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.title,
                                    color = if (isCurrent) colors.accentBlue else colors.labelPrimary,
                                    fontSize = if (entry.depth > 0) 14.sp else 15.sp,
                                    fontWeight = when {
                                        isCurrent -> FontWeight.SemiBold
                                        entry.depth == 0 -> FontWeight.Medium
                                        else -> FontWeight.Normal
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "第 ${entry.estimatedStartPage} 页",
                                    color = colors.labelSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            HorizontalDivider(color = glassDivider, thickness = 0.5.dp)
                        }
                    }
                }

                1 -> {
                    // Color filter strip
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        item {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (colorFilterKey == null) colors.accentBlue else glassCardBg)
                                    .border(
                                        width = if (colorFilterKey == null) 0.dp else 0.7.dp,
                                        color = if (colorFilterKey == null) Color.Transparent else glassCardBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { colorFilterKey = null }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("全部", color = if (colorFilterKey == null) Color.White else colors.labelPrimary, fontSize = 12.sp)
                            }
                        }
                        items(availableFilterStyles, key = { it.storageKey }) { style ->
                            val sel = colorFilterKey == style.storageKey
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (sel) colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
                                        else glassCardBg
                                    )
                                    .border(if (sel) 1.dp else 0.7.dp, if (sel) colors.accentBlue else glassCardBorder, CircleShape)
                                    .clickable { colorFilterKey = if (sel) null else style.storageKey }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(style.composeColor)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(style.displayName, color = colors.labelPrimary, fontSize = 12.sp)
                            }
                        }
                    }

                    if (filteredAnnotations.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("长按选中正文即可添加高亮、下划线与笔记", color = colors.labelSecondary, fontSize = 14.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredAnnotations, key = { it.id }) { ann ->
                                val hc = resolveHighlightStyle(ann.colorName, customColors)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(glassCardBg)
                                        .border(0.7.dp, glassCardBorder, RoundedCornerShape(14.dp))
                                        .clickable {
                                            onSelectAnnotation(ann)
                                            onDismiss()
                                        }
                                        .padding(12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(18.dp)
                                                .clip(CircleShape)
                                                .background(hc.composeColor)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = ann.chapterTitle.ifBlank { "第 ${ann.pageIndex + 1} 页" },
                                            color = colors.labelSecondary,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(onClick = { onEditAnnotation(ann) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.EditNote, "编辑笔记", tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteAnnotation(ann.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, "删除", tint = colors.destructiveRed, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = ann.selectedText,
                                        color = colors.labelPrimary,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (ann.noteText.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "笔记：${ann.noteText}",
                                            color = colors.accentBlue,
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (bookmarks.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("点击阅读器右上角书签图标即可快速标记页面", color = colors.labelSecondary, fontSize = 14.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(bookmarks, key = { it.id }) { bm ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(glassCardBg)
                                        .border(0.7.dp, glassCardBorder, RoundedCornerShape(14.dp))
                                        .clickable {
                                            onSelectBookmark(bm)
                                            onDismiss()
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Bookmark, null, tint = Color(0xFFFF453A), modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bm.chapterTitle.ifBlank { "第 ${bm.pageIndex + 1} 页" },
                                            color = colors.labelPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (bm.previewText.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = bm.previewText,
                                                color = colors.labelSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeleteBookmark(bm.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, "删除书签", tint = colors.labelTertiary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
            }
        }
    }
}

/**
 * In-book Full-Text Search Liquid Glass Bottom Sheet:
 * - Safe below status bar & above soft keyboard (never overlaps status bar clock/icons).
 * - Focus-reactive glass search field with IME Search action, inline spinner & animated clear pill.
 * - Full-book / Current-chapter scope switcher with live match count badges.
 * - Polished idle state (recent searches + book search overview) & multi-occurrence highlighted cards.
 */
@Composable
fun ReaderSearchSheet(
    visible: Boolean,
    backdrop: Backdrop?,
    bookTitle: String,
    chapters: List<EpubChapterInfo>,
    totalEstimatedPages: Int,
    currentChapterIndex: Int,
    query: String,
    isSearching: Boolean,
    results: List<BookSearchMatch>,
    recentQueries: List<String>,
    anchorBounds: AnchorBoundsPx? = null,
    onQueryChange: (String) -> Unit,
    onCommitQuery: (String) -> Unit,
    onClearRecentQueries: () -> Unit,
    onSelectMatch: (BookSearchMatch) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val keyboardController = LocalSoftwareKeyboardController.current
    var searchScope by remember { mutableIntStateOf(0) } // 0 = 全书, 1 = 本章
    var isInputFocused by remember { mutableStateOf(false) }

    val glassInputBg = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.68f)
    val glassCardBg = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.58f)
    val glassBorder = if (colors.isDark) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.06f)
    val glassCardSheen = remember(colors.isDark) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.36f),
            0.45f to Color.Transparent,
            1.0f to Color.Transparent,
        )
    }
    val inputBorderColor by animateColorAsState(
        targetValue = if (isInputFocused) {
            colors.accentBlue.copy(alpha = if (colors.isDark) 0.72f else 0.62f)
        } else {
            glassBorder
        },
        animationSpec = tween(180),
        label = "search_input_border"
    )
    val searchIconTint by animateColorAsState(
        targetValue = if (isInputFocused || query.isNotBlank()) colors.accentBlue else colors.labelSecondary,
        animationSpec = tween(180),
        label = "search_icon_tint"
    )

    val currentChapter = chapters.getOrNull(currentChapterIndex)
    val currentChapterMatches = remember(results, currentChapterIndex) {
        results.filter { it.chapterIndex == currentChapterIndex }
    }
    val displayedResults = if (searchScope == 1) currentChapterMatches else results
    val matchedChapterCount = remember(displayedResults) {
        displayedResults.map { it.chapterIndex }.distinct().size
    }

    LiquidGlassAnchoredMorphPopover(
        visible = visible,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = 364.dp,
        expandedHeight = 548.dp,
        expandedCornerRadius = 30.dp,
        triggerStyle = MorphTriggerStyle.CircleGlass,
        preferHorizontalCenter = true,
        scrimAlphaBoost = true,
        onDismiss = {
            keyboardController?.hide()
            onDismiss()
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            // Header row: Title + book context subtitle + translucent close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "书内全文搜索",
                        color = colors.labelPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    if (bookTitle.isNotBlank()) {
                        Text(
                            text = buildString {
                                append("《")
                                append(bookTitle)
                                append("》")
                                if (chapters.isNotEmpty()) {
                                    append(" · ")
                                    append(chapters.size)
                                    append(" 章")
                                }
                            },
                            color = colors.labelSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                val closeInteraction = remember { MutableInteractionSource() }
                val closeScale = rememberApplePressScale(closeInteraction, pressedScale = 0.90f)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .graphicsLayer {
                            scaleX = closeScale
                            scaleY = closeScale
                        }
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.065f))
                        .border(0.7.dp, glassBorder, CircleShape)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null
                        ) {
                            keyboardController?.hide()
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭搜索",
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Focus-reactive Liquid Glass pill search input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(glassInputBg)
                    .background(glassCardSheen)
                    .border(if (isInputFocused) 1.15.dp else 0.75.dp, inputBorderColor, CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = searchIconTint,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = if (searchScope == 1) "在本章内搜索关键词" else "输入关键词搜索全书内容",
                            color = colors.labelSecondary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                val trimmed = query.trim()
                                if (trimmed.isNotEmpty()) {
                                    onCommitQuery(trimmed)
                                }
                                keyboardController?.hide()
                            }
                        ),
                        textStyle = TextStyle(color = colors.labelPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(colors.accentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isInputFocused = it.isFocused }
                    )
                }
                if (isSearching) {
                    Spacer(modifier = Modifier.width(6.dp))
                    CircularProgressIndicator(
                        color = colors.accentBlue,
                        strokeWidth = 1.8.dp,
                        modifier = Modifier.size(16.dp)
                    )
                }
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = fadeIn(tween(140)) + scaleIn(tween(160), initialScale = 0.7f),
                    exit = fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.7f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (colors.isDark) Color.White.copy(alpha = 0.20f)
                                    else Color.Black.copy(alpha = 0.14f)
                                )
                                .clickable { onQueryChange("") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除",
                                tint = if (colors.isDark) Color.White else Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Scope Segmented Switcher: 全书 / 本章 (with live result counters when active)
            val hasCompletedQuery = query.isNotBlank() && !isSearching
            val scopeLabels = remember(hasCompletedQuery, results.size, currentChapterMatches.size) {
                if (hasCompletedQuery) {
                    listOf("全书 (${results.size})", "本章 (${currentChapterMatches.size})")
                } else {
                    listOf("全书", "本章")
                }
            }
            LiquidGlassSegmentedControl(
                items = scopeLabels,
                selectedIndex = searchScope,
                onSelect = { searchScope = it },
                cornerRadius = 12.dp,
                fontSizeSp = 12.5f,
                itemHeight = 30.dp,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Dynamic Content Area (Idle Guide / Searching / Empty / Highlighted Results)
            when {
                query.isBlank() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Recent Searches Chips (if any)
                        if (recentQueries.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "最近搜索",
                                    color = colors.labelSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "清空",
                                    color = colors.accentBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onClearRecentQueries)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(recentQueries, key = { it }) { past ->
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(glassCardBg)
                                            .background(glassCardSheen)
                                            .border(0.7.dp, glassBorder, CircleShape)
                                            .clickable { onQueryChange(past) }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = colors.labelTertiary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = past,
                                            color = colors.labelPrimary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                        } else {
                            Spacer(modifier = Modifier.height(22.dp))
                        }

                        // Restrained Apple Books-style Idle Search Overview
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(glassCardBg)
                                .background(glassCardSheen)
                                .border(0.75.dp, glassBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.labelSecondary,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "搜索书内正文与章节",
                            color = colors.labelPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (chapters.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "全书共 ${chapters.size} 章 · 约 ${totalEstimatedPages.coerceAtLeast(1)} 页",
                                color = colors.labelSecondary,
                                fontSize = 12.5.sp,
                            )
                        }
                        if (currentChapter != null && currentChapter.title.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(glassCardBg)
                                    .border(0.65.dp, glassBorder, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "当前：${currentChapter.title}",
                                    color = colors.labelSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "点选结果可直达对应段落，并支持一键返回原阅读位置",
                            color = colors.labelTertiary,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                isSearching && displayedResults.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = colors.accentBlue,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(24.dp)
                            )
                            Text("正在检索书内全文…", color = colors.labelSecondary, fontSize = 13.5.sp)
                        }
                    }
                }

                displayedResults.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(glassCardBg)
                                    .border(0.7.dp, glassBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = colors.labelSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (searchScope == 1) {
                                    "本章未找到「${query.trim()}」"
                                } else {
                                    "未找到与「${query.trim()}」相关的内容"
                                },
                                color = colors.labelPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (searchScope == 1 && results.isNotEmpty()) {
                                Text(
                                    text = "全书其他章节共有 ${results.size} 处匹配",
                                    color = colors.labelSecondary,
                                    fontSize = 12.sp,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                        .border(0.7.dp, colors.accentBlue.copy(alpha = 0.40f), CircleShape)
                                        .clickable { searchScope = 0 }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "切换到全书查看",
                                        color = colors.accentBlueSoftText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            } else {
                                Text(
                                    text = "试试更换关键词或缩短搜索词句",
                                    color = colors.labelTertiary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (searchScope == 1) {
                                "本章共找到 ${displayedResults.size} 处匹配"
                            } else {
                                "在 $matchedChapterCount 个章节中找到 ${displayedResults.size} 处匹配"
                            },
                            color = colors.labelSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        if (searchScope == 0 && results.size >= 150) {
                            Text(
                                text = "显示前 150 处",
                                color = colors.labelTertiary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        items(
                            items = displayedResults,
                            key = { "${it.chapterIndex}_${it.occurrenceInChapter}" }
                        ) { match ->
                            val cardInteraction = remember { MutableInteractionSource() }
                            val cardScale = rememberApplePressScale(cardInteraction, pressedScale = 0.975f)
                            val isCurrentChapter = match.chapterIndex == currentChapterIndex
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = cardScale
                                        scaleY = cardScale
                                    }
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(glassCardBg)
                                    .background(glassCardSheen)
                                    .border(0.75.dp, glassBorder, RoundedCornerShape(15.dp))
                                    .clickable(
                                        interactionSource = cardInteraction,
                                        indication = null
                                    ) {
                                        val trimmed = query.trim()
                                        if (trimmed.isNotEmpty()) onCommitQuery(trimmed)
                                        keyboardController?.hide()
                                        onSelectMatch(match)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 13.dp, vertical = 11.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = match.chapterTitle,
                                            color = colors.accentBlue,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isCurrentChapter) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                            ) {
                                                Text(
                                                    text = "本章",
                                                    color = colors.accentBlueSoftText,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "约第 ${match.estimatedPage} 页",
                                        color = colors.labelTertiary,
                                        fontSize = 11.sp,
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                val highlighted = remember(match.snippet, query) {
                                    buildAnnotatedString {
                                        val raw = match.snippet
                                        val lowerSnippet = raw.lowercase()
                                        val lowerQ = query.trim().lowercase()
                                        if (lowerQ.isEmpty()) {
                                            append(raw)
                                        } else {
                                            var cursor = 0
                                            while (cursor < raw.length) {
                                                val found = lowerSnippet.indexOf(lowerQ, cursor)
                                                if (found < 0) {
                                                    append(raw.substring(cursor))
                                                    break
                                                }
                                                if (found > cursor) {
                                                    append(raw.substring(cursor, found))
                                                }
                                                withStyle(
                                                    SpanStyle(
                                                        color = colors.accentBlueSoftText,
                                                        fontWeight = FontWeight.Bold,
                                                        background = colors.accentBlue.copy(alpha = if (colors.isDark) 0.26f else 0.17f)
                                                    )
                                                ) {
                                                    append(raw.substring(found, found + lowerQ.length))
                                                }
                                                cursor = found + lowerQ.length
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = highlighted,
                                    color = colors.labelPrimary,
                                    fontSize = 14.sp,
                                    lineHeight = 21.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteEditorDialog(
    selectedText: String,
    initialNote: String,
    initialColorName: String,
    customColors: List<CustomHighlightColor> = emptyList(),
    onAddCustomColor: ((CustomHighlightColor) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val colors = ReaderTheme.colors
    var note by remember { mutableStateOf(initialNote) }
    val initialResolved = remember(initialColorName, customColors) {
        resolveHighlightStyle(initialColorName, customColors)
    }
    var chosenColorKey by remember(initialResolved.storageKey) { mutableStateOf(initialResolved.storageKey) }
    var showInlinePicker by remember { mutableStateOf(false) }
    var inlineHue by remember { mutableFloatStateOf(187f) } // Default 雾海青
    var inlineSat by remember { mutableFloatStateOf(0.41f) }
    var inlineVal by remember { mutableFloatStateOf(0.49f) }
    var inlineHex by remember { mutableStateOf("#4A777D") }
    var inlineUnderline by remember { mutableStateOf(false) }

    val availableStyles = remember(customColors, initialResolved) {
        val list = allHighlightStyles(customColors).toMutableList()
        if (list.none { it.storageKey == initialResolved.storageKey }) {
            list.add(initialResolved)
        }
        list
    }
    val rainbowRing = remember {
        Brush.sweepGradient(
            listOf(
                Color(0xFFFF453A),
                Color(0xFFFFD60A),
                Color(0xFF30D158),
                Color(0xFF0A84FF),
                Color(0xFFBF5AF2),
                Color(0xFFFF453A),
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        title = { Text("批注与笔记", color = colors.labelPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "“$selectedText”",
                    color = colors.labelSecondary,
                    fontSize = 13.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.elevatedSurface)
                        .padding(10.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    availableStyles.forEach { style ->
                        HighlightSwatchButton(
                            style = style,
                            selected = chosenColorKey == style.storageKey,
                            sizeDp = 28.dp,
                            onClick = { chosenColorKey = style.storageKey }
                        )
                    }
                    if (onAddCustomColor != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(colors.elevatedSurface)
                                .border(1.6.dp, rainbowRing, CircleShape)
                                .clickable { showInlinePicker = !showInlinePicker },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showInlinePicker) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = "自定义颜色",
                                tint = colors.labelPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showInlinePicker && onAddCustomColor != null,
                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(150)) + fadeOut(tween(120)),
                ) {
                    val liveColor = remember(inlineHue, inlineSat, inlineVal) {
                        Color(android.graphics.Color.HSVToColor(floatArrayOf(inlineHue, inlineSat, inlineVal)))
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.elevatedSurface)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Curated quick swatches
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            CuratedHighlightSwatches.forEach { (_, swHex) ->
                                val swColor = parseColorFromHex(swHex) ?: Color(0xFF4A777D)
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(swColor)
                                        .border(
                                            width = if (inlineHex.equals(swHex, ignoreCase = true)) 2.dp else 0.8.dp,
                                            color = if (inlineHex.equals(swHex, ignoreCase = true)) colors.labelPrimary else Color.White.copy(alpha = 0.6f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            val hsv = FloatArray(3)
                                            android.graphics.Color.colorToHSV(android.graphics.Color.parseColor(swHex), hsv)
                                            inlineHue = hsv[0]
                                            inlineSat = hsv[1]
                                            inlineVal = hsv[2]
                                            inlineHex = swHex
                                        }
                                )
                            }
                        }
                        // Compact Hue bar
                        HueSpectrumBar(
                            hue = inlineHue,
                            onHueChange = { h ->
                                inlineHue = h
                                val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, inlineSat, inlineVal))
                                inlineHex = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(liveColor)
                                    .border(1.dp, colors.divider, CircleShape)
                            )
                            BasicTextField(
                                value = inlineHex,
                                onValueChange = { txt ->
                                    val filtered = txt.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                                    inlineHex = filtered
                                    normalizeHexColor(filtered)?.let { norm ->
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(android.graphics.Color.parseColor(norm), hsv)
                                        inlineHue = hsv[0]
                                        inlineSat = hsv[1]
                                        inlineVal = hsv[2]
                                    }
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.labelPrimary, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.cardSurface)
                                    .border(0.7.dp, colors.divider, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (inlineUnderline) colors.accentBlue.copy(alpha = 0.18f) else colors.cardSurface)
                                    .border(0.7.dp, if (inlineUnderline) colors.accentBlue else colors.divider, RoundedCornerShape(8.dp))
                                    .clickable { inlineUnderline = !inlineUnderline }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (inlineUnderline) "下划线" else "高亮",
                                    color = if (inlineUnderline) colors.accentBlue else colors.labelSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.accentBlue)
                                    .clickable {
                                        val norm = normalizeHexColor(inlineHex) ?: return@clickable
                                        val label = CuratedHighlightSwatches.firstOrNull { it.second.equals(norm, ignoreCase = true) }?.first ?: norm
                                        val created = CustomHighlightColor(
                                            id = buildCustomHighlightId(norm, inlineUnderline),
                                            name = label,
                                            hex = norm,
                                            isUnderline = inlineUnderline,
                                        )
                                        onAddCustomColor?.invoke(created)
                                        chosenColorKey = created.id
                                        showInlinePicker = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("选用", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("写下你的思考与感悟…") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(note.trim(), chosenColorKey) }) {
                Text("保存", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("删除", color = colors.destructiveRed)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("取消", color = colors.labelSecondary)
                }
            }
        }
    )
}

private fun tapZoneAccentColor(action: TapZoneAction, isDark: Boolean): Color = when (action) {
    TapZoneAction.PREV_PAGE -> if (isDark) Color(0xFFFF9F43) else Color(0xFFE67E22)
    TapZoneAction.NEXT_PAGE -> if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
    TapZoneAction.TOGGLE_MENU -> if (isDark) Color(0xFF6BA6AE) else Color(0xFF4A777D)
    TapZoneAction.NONE -> if (isDark) Color(0xFF636366) else Color(0xFFA0A0A8)
}

/**
 * Tiny live 3x3 color-coded preview badge reflecting the user's current 9-zone tap layout.
 */
@Composable
fun TapZonesMiniGridBadge(
    zones: List<TapZoneAction>,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val normalized = normalizeTapZones(zones)
    Column(
        modifier = modifier
            .size(26.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
            .padding(2.5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (r in 0..2) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                for (c in 0..2) {
                    val act = normalized[r * 3 + c]
                    val tileColor = tapZoneAccentColor(act, colors.isDark).copy(
                        alpha = if (act == TapZoneAction.NONE) 0.25f else 0.85f
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(tileColor)
                    )
                }
            }
        }
    }
}

/**
 * Interactive 9-Zone Tap Area Liquid Glass Bottom Sheet:
 * Lets the user customize each of the 3x3 screen cells independently (上一页 / 下一页 / 呼出菜单 / 无操作),
 * apply 1-tap presets (默认对称 / 左手单手 / 右手单手 / 全屏翻下), and enforces keeping at least 1 Menu zone.
 */
@Composable
fun TapZoneEditorSheet(
    visible: Boolean,
    backdrop: Backdrop?,
    zones: List<TapZoneAction>,
    anchorBounds: AnchorBoundsPx? = null,
    onUpdateZones: (List<TapZoneAction>) -> Unit,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit = {},
) {
    val colors = ReaderTheme.colors
    val haptic = LocalHapticFeedback.current
    val normalized = normalizeTapZones(zones)
    val cellLabels = remember {
        listOf("左上", "中上", "右上", "左中", "正中", "右中", "左下", "中下", "右下")
    }
    var hintMessage by remember(visible) { mutableStateOf<String?>(null) }

    LiquidGlassAnchoredMorphPopover(
        visible = visible,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = 356.dp,
        expandedHeight = 568.dp,
        expandedCornerRadius = 30.dp,
        triggerStyle = MorphTriggerStyle.RowCard,
        preferHorizontalCenter = true,
        scrimAlphaBoost = true,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "自定义点击翻页区域",
                        color = colors.labelPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "轻点任意格子循环切换：上页 → 下页 → 菜单 → 无操作",
                        color = colors.labelSecondary,
                        fontSize = 11.5.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (colors.isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.06f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                hintMessage = null
                                onUpdateZones(TapZonePreset.CLASSIC.zones)
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "重置",
                            color = colors.accentBlue,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, "关闭", tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Quick 1-Tap Presets
            val matchedPresetIdx = remember(normalized) {
                TapZonePreset.entries.indexOfFirst { it.zones == normalized }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TapZonePreset.entries.forEachIndexed { idx, preset ->
                    val active = idx == matchedPresetIdx
                    val interaction = remember { MutableInteractionSource() }
                    val scale = rememberApplePressScale(interaction, pressedScale = 0.94f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) colors.accentBlue
                                else if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.055f)
                            )
                            .border(
                                width = 0.7.dp,
                                color = if (active) Color.Transparent else if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable(interactionSource = interaction, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                hintMessage = null
                                onUpdateZones(preset.zones)
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            color = if (active) Color.White else colors.labelPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Interactive Phone-Frame 3x3 Grid
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(306.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(if (colors.isDark) Color(0xFF0E0F12) else Color(0xFFF4F5F8))
                        .border(
                            width = 1.6.dp,
                            color = if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(26.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Subtle phone top ear-piece / island pill for spatial orientation
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.16f))
                    )

                    // 3x3 Interactive Cells
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        for (row in 0..2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                for (col in 0..2) {
                                    val cellIdx = row * 3 + col
                                    val action = normalized[cellIdx]
                                    val accent = tapZoneAccentColor(action, colors.isDark)
                                    val tileInteraction = remember { MutableInteractionSource() }
                                    val tileScale = rememberApplePressScale(tileInteraction, pressedScale = 0.93f)
                                    val tileBg by animateColorAsState(
                                        targetValue = accent.copy(
                                            alpha = when {
                                                action == TapZoneAction.NONE -> if (colors.isDark) 0.12f else 0.08f
                                                colors.isDark -> 0.24f
                                                else -> 0.15f
                                            }
                                        ),
                                        animationSpec = tween(160),
                                        label = "tap_zone_tile_bg_$cellIdx"
                                    )
                                    val tileBorder by animateColorAsState(
                                        targetValue = accent.copy(
                                            alpha = if (action == TapZoneAction.NONE) 0.22f else 0.52f
                                        ),
                                        animationSpec = tween(160),
                                        label = "tap_zone_tile_border_$cellIdx"
                                    )
                                    val tileIcon = when (action) {
                                        TapZoneAction.PREV_PAGE -> Icons.AutoMirrored.Rounded.ArrowBack
                                        TapZoneAction.NEXT_PAGE -> Icons.AutoMirrored.Rounded.ArrowForward
                                        TapZoneAction.TOGGLE_MENU -> Icons.Rounded.Tune
                                        TapZoneAction.NONE -> Icons.Rounded.Block
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .graphicsLayer {
                                                scaleX = tileScale
                                                scaleY = tileScale
                                            }
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(tileBg)
                                            .border(1.dp, tileBorder, RoundedCornerShape(14.dp))
                                            .clickable(
                                                interactionSource = tileInteraction,
                                                indication = null
                                            ) {
                                                val nextAction = action.nextCycle()
                                                val menuCount = normalized.count { it == TapZoneAction.TOGGLE_MENU }
                                                if (action == TapZoneAction.TOGGLE_MENU && menuCount <= 1) {
                                                    val msg = "请至少保留 1 个「呼出菜单」区域，避免无法打开设置"
                                                    hintMessage = msg
                                                    onShowMessage(msg)
                                                    return@clickable
                                                }
                                                hintMessage = null
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val updated = normalized.toMutableList()
                                                updated[cellIdx] = nextAction
                                                onUpdateZones(updated)
                                            }
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = cellLabels[cellIdx],
                                            color = colors.labelTertiary,
                                            fontSize = 9.5.sp,
                                            modifier = Modifier.align(Alignment.TopStart)
                                        )
                                        Column(
                                            modifier = Modifier.align(Alignment.Center),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = tileIcon,
                                                contentDescription = action.label,
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = action.shortLabel,
                                                color = if (action == TapZoneAction.NONE) colors.labelSecondary else colors.labelPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom home bar indicator
                    Box(
                        modifier = Modifier
                            .width(68.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.18f))
                    )
                }
            }

            // Optional safety hint
            AnimatedVisibility(visible = hintMessage != null) {
                Text(
                    text = hintMessage.orEmpty(),
                    color = colors.destructiveRed,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Compact legend + Done CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TapZoneAction.entries.forEach { act ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(tapZoneAccentColor(act, colors.isDark))
                        )
                        Text(
                            text = act.label,
                            color = colors.labelSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.accentBlue)
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "完成",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Tiny color-dots preview badge for custom highlight colors shown inside settings rows.
 */
@Composable
fun CustomHighlightMiniDotsBadge(
    customColors: List<CustomHighlightColor>,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val previewColors = remember(customColors) {
        if (customColors.isNotEmpty()) {
            customColors.take(4).map { it.toResolvedStyle().composeColor }
        } else {
            listOf(Color(0xFF4A777D), Color(0xFFFF7868), Color(0xFFFFD60A))
        }
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy((-4).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        previewColors.forEach { dotColor ->
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(
                        width = 1.2.dp,
                        color = if (colors.isDark) Color(0xFF1C1C1E) else Color.White,
                        shape = CircleShape
                    )
            )
        }
    }
}

/**
 * Smooth 360-degree rainbow Hue spectrum bar (touch-drag & tap, consumes pointer cleanly inside verticalScroll).
 */
@Composable
private fun HueSpectrumBar(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnHue = rememberUpdatedState(onHueChange)
    val rainbowColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
        )
    }

    Canvas(
        modifier = modifier
            .clip(CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    latestOnHue.value(((down.position.x / w).coerceIn(0f, 1f)) * 360f)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        latestOnHue.value(((ch.position.x / w).coerceIn(0f, 1f)) * 360f)
                    }
                }
            }
    ) {
        val radius = size.height / 2f
        drawRoundRect(
            brush = Brush.horizontalGradient(rainbowColors),
            cornerRadius = CornerRadius(radius, radius)
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.12f),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 0.8.dp.toPx())
        )
        val thumbX = ((hue.coerceIn(0f, 360f) / 360f) * (size.width - size.height) + radius)
            .coerceIn(radius, (size.width - radius).coerceAtLeast(radius))
        val thumbCenter = Offset(thumbX, size.height / 2f)
        val thumbColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), 1f, 1f)))
        drawCircle(
            color = Color.Black.copy(alpha = 0.25f),
            radius = radius - 0.5.dp.toPx(),
            center = thumbCenter + Offset(0f, 0.8.dp.toPx())
        )
        drawCircle(
            color = Color.White,
            radius = radius - 1.dp.toPx(),
            center = thumbCenter
        )
        drawCircle(
            color = thumbColor,
            radius = (radius - 3.2.dp.toPx()).coerceAtLeast(3.dp.toPx()),
            center = thumbCenter
        )
    }
}

/**
 * Interactive 2D Saturation (X) x Value (Y) palette for exact color picking.
 */
@Composable
private fun SaturationValuePalette(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnChange = rememberUpdatedState(onChange)
    val pureHueColor = remember(hue) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), 1f, 1f)))
    }
    val selectedColor = remember(hue, saturation, value) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    latestOnChange.value(
                        (down.position.x / w).coerceIn(0f, 1f),
                        1f - (down.position.y / h).coerceIn(0f, 1f)
                    )
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        latestOnChange.value(
                            (ch.position.x / w).coerceIn(0f, 1f),
                            1f - (ch.position.y / h).coerceIn(0f, 1f)
                        )
                    }
                }
            }
    ) {
        val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
        // Horizontal white -> pure hue
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)),
            cornerRadius = corner
        )
        // Vertical transparent -> black
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
            cornerRadius = corner
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.12f),
            cornerRadius = corner,
            style = Stroke(width = 0.8.dp.toPx())
        )
        val cx = (saturation.coerceIn(0f, 1f) * size.width).coerceIn(0f, size.width)
        val cy = ((1f - value.coerceIn(0f, 1f)) * size.height).coerceIn(0f, size.height)
        val reticleCenter = Offset(cx, cy)
        drawCircle(
            color = Color.Black.copy(alpha = 0.35f),
            radius = 10.dp.toPx(),
            center = reticleCenter,
            style = Stroke(width = 2.6.dp.toPx())
        )
        drawCircle(
            color = Color.White,
            radius = 9.2.dp.toPx(),
            center = reticleCenter,
            style = Stroke(width = 2.2.dp.toPx())
        )
        drawCircle(
            color = selectedColor,
            radius = 7.dp.toPx(),
            center = reticleCenter
        )
    }
}

/**
 * Liquid Glass Custom Highlight Color Picker & Palette Manager Sheet:
 * - Interactive 2D HSV saturation/value canvas + 360° Hue bar
 * - Curated reading color swatches (including 雾海青 & 锦鲤橙)
 * - Direct Hex input (#RRGGBB) + optional custom name + Highlight/Underline toggle
 * - Live reading text preview on current theme background
 * - Saved custom colors strip with 1-tap edit & delete
 */
@Composable
fun CustomHighlightColorEditorSheet(
    visible: Boolean,
    backdrop: Backdrop?,
    customColors: List<CustomHighlightColor>,
    anchorBounds: AnchorBoundsPx? = null,
    confirmLabel: String = "保存颜色",
    previewBgColor: Color? = null,
    previewTextColor: Color? = null,
    onSaveColor: (CustomHighlightColor) -> Unit,
    onDeleteColor: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val haptic = LocalHapticFeedback.current
    val glassCardBg = if (colors.isDark) Color.White.copy(alpha = 0.095f) else Color.White.copy(alpha = 0.56f)
    val glassCardBorder = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)

    var hue by remember { mutableFloatStateOf(187f) }
    var sat by remember { mutableFloatStateOf(0.41f) }
    var value by remember { mutableFloatStateOf(0.49f) }
    var hexInput by remember { mutableStateOf("#4A777D") }
    var nameInput by remember { mutableStateOf("雾海青") }
    var isUnderline by remember { mutableStateOf(false) }

    fun applyHexToHsv(normHex: String, suggestedName: String? = null) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(android.graphics.Color.parseColor(normHex), hsv)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        hexInput = normHex
        if (suggestedName != null) {
            nameInput = suggestedName
        }
    }

    fun syncHexFromHsv(nextH: Float, nextS: Float, nextV: Float) {
        hue = nextH
        sat = nextS
        value = nextV
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(nextH, nextS, nextV))
        val norm = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)
        hexInput = norm
        val matched = CuratedHighlightSwatches.firstOrNull { it.second.equals(norm, ignoreCase = true) }?.first
        if (matched != null) {
            nameInput = matched
        } else if (CuratedHighlightSwatches.any { it.first == nameInput } || nameInput.startsWith("#")) {
            nameInput = ""
        }
    }

    val liveColor = remember(hue, sat, value) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))
    }
    val liveHex = remember(hue, sat, value) {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
        String.format(Locale.US, "#%06X", argb and 0xFFFFFF)
    }

    LiquidGlassAnchoredMorphPopover(
        visible = visible,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = 356.dp,
        expandedHeight = 610.dp,
        expandedCornerRadius = 30.dp,
        triggerStyle = MorphTriggerStyle.RowCard,
        preferHorizontalCenter = true,
        scrimAlphaBoost = true,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "自定义高亮颜色",
                        color = colors.labelPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "调配专属荧光高亮或彩色下划线，支持全书与批注筛选",
                        color = colors.labelSecondary,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, "关闭", tint = colors.labelSecondary, modifier = Modifier.size(19.dp))
                }
            }

            // Live reading text preview card
            val paperBg = previewBgColor ?: if (colors.isDark) Color(0xFF141416) else Color(0xFFFDFCF9)
            val inkColor = previewTextColor ?: if (colors.isDark) Color(0xFFE5E5EA) else Color(0xFF1A1A1D)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(paperBg)
                    .border(0.7.dp, glassCardBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                val previewAnnotated = remember(liveColor, isUnderline, inkColor) {
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = inkColor)) {
                            append("清晨的微光掠过书脊，")
                        }
                        if (isUnderline) {
                            withStyle(
                                SpanStyle(
                                    color = inkColor,
                                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                                    background = liveColor.copy(alpha = 0.08f)
                                )
                            ) {
                                append("在字句间停驻片刻")
                            }
                        } else {
                            withStyle(
                                SpanStyle(
                                    color = inkColor,
                                    background = liveColor.copy(alpha = 0.36f)
                                )
                            ) {
                                append("在字句间停驻片刻")
                            }
                        }
                        withStyle(SpanStyle(color = inkColor)) {
                            append("。")
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = previewAnnotated,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Normal,
                    )
                    if (isUnderline) {
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(liveColor.copy(alpha = 0.92f))
                        )
                    }
                }
            }

            // Style Switcher: Highlight vs Underline
            LiquidGlassSegmentedControl(
                items = listOf("荧光高亮", "彩色下划线"),
                selectedIndex = if (isUnderline) 1 else 0,
                onSelect = { idx -> isUnderline = idx == 1 },
                cornerRadius = 12.dp,
                fontSizeSp = 12.5f,
                itemHeight = 32.dp,
                accentPill = true,
            )

            // 2D Saturation-Value Canvas
            SaturationValuePalette(
                hue = hue,
                saturation = sat,
                value = value,
                onChange = { nextS, nextV -> syncHexFromHsv(hue, nextS, nextV) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
            )

            // 360-degree Hue Spectrum Bar
            HueSpectrumBar(
                hue = hue,
                onHueChange = { nextH -> syncHexFromHsv(nextH, sat, value) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            )

            // Curated aesthetic quick swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CuratedHighlightSwatches.forEach { (swName, swHex) ->
                    val swColor = parseColorFromHex(swHex) ?: Color(0xFF4A777D)
                    val isSel = liveHex.equals(swHex, ignoreCase = true)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                applyHexToHsv(swHex, swName)
                            }
                            .padding(horizontal = 3.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(swColor)
                                .border(
                                    width = if (isSel) 2.2.dp else 1.dp,
                                    color = if (isSel) colors.labelPrimary else Color.White.copy(alpha = 0.7f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSel) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = if (isColorBright(swColor)) Color.Black else Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = swName,
                            color = if (isSel) colors.labelPrimary else colors.labelSecondary,
                            fontSize = 10.sp,
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            // Hex + Custom Name input row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(liveColor)
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                )
                // Hex field
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(glassCardBg)
                        .border(0.7.dp, glassCardBorder, RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    BasicTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val cleaned = raw.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                            hexInput = cleaned
                            normalizeHexColor(cleaned)?.let { norm ->
                                applyHexToHsv(norm)
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.labelPrimary,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(colors.accentBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                // Optional name field
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(glassCardBg)
                        .border(0.7.dp, glassCardBorder, RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    if (nameInput.isEmpty()) {
                        Text(
                            text = "名称（可选）",
                            color = colors.labelTertiary,
                            fontSize = 13.sp
                        )
                    }
                    BasicTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(10) },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.labelPrimary,
                            fontSize = 13.sp,
                        ),
                        cursorBrush = SolidColor(colors.accentBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Existing saved custom colors management strip
            if (customColors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "已保存的自定义颜色（轻点载入，点 × 移除）",
                        color = colors.labelSecondary,
                        fontSize = 11.5.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        customColors.forEach { item ->
                            val st = item.toResolvedStyle()
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(glassCardBg)
                                    .border(0.7.dp, glassCardBorder, CircleShape)
                                    .clickable {
                                        applyHexToHsv(item.hex, item.name)
                                        isUnderline = item.isUnderline
                                    }
                                    .padding(start = 8.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (item.isUnderline) {
                                    Icon(
                                        imageVector = Icons.Rounded.FormatUnderlined,
                                        contentDescription = null,
                                        tint = st.composeColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(st.composeColor)
                                    )
                                }
                                Text(
                                    text = st.displayName,
                                    color = colors.labelPrimary,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable { onDeleteColor(item.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "删除颜色",
                                        tint = colors.labelTertiary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Save / Save & Highlight CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.accentBlue)
                    .clickable {
                        val normHex = normalizeHexColor(hexInput) ?: liveHex
                        val finalLabel = nameInput.trim().ifBlank {
                            if (isUnderline) "下划线 $normHex" else normHex
                        }
                        val created = CustomHighlightColor(
                            id = buildCustomHighlightId(normHex, isUnderline),
                            name = finalLabel,
                            hex = normHex,
                            isUnderline = isUnderline,
                        )
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSaveColor(created)
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = confirmLabel,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
