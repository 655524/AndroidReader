package com.sakana.reader.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.LiquidGlassAnchoredMorphPopover
import com.sakana.reader.ui.components.MorphTriggerStyle
import com.sakana.reader.ui.components.LiquidGlassSurface
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.delay
import kotlin.math.abs

private data class TutorialMissionSpec(
    val shortTitle: String,
    val title: String,
    val instruction: String,
    val hint: String,
    val icon: ImageVector,
)

private val TutorialMissions = listOf(
    TutorialMissionSpec(
        shortTitle = "翻页手感",
        title = "第 1 步 · 亲自翻一页",
        instruction = "轻点屏幕右侧或向左滑动，翻到下一页",
        hint = "在阅读中也可按音量键或在设置里自定义 9 宫格翻页区",
        icon = Icons.AutoMirrored.Rounded.MenuBook,
    ),
    TutorialMissionSpec(
        shortTitle = "呼出菜单",
        title = "第 2 步 · 呼出液态玻璃菜单",
        instruction = "轻点屏幕中央区域，唤出顶部与底部悬浮控制栏",
        hint = "再次轻点中央即可收起菜单，回归沉浸阅读",
        icon = Icons.Rounded.TouchApp,
    ),
    TutorialMissionSpec(
        shortTitle = "主题排版",
        title = "第 3 步 · 体验主题与排版",
        instruction = "点击右下角悬浮球，打开「主题与设置」或切换纸色 / 导读线",
        hint = "6 套主题只改背景色不改字排；「自定义」可调字号、字体与边距",
        icon = Icons.Rounded.Palette,
    ),
    TutorialMissionSpec(
        shortTitle = "高亮书签",
        title = "第 4 步 · 划词高亮或加书签",
        instruction = "长按正文任意文字添加高亮，或点击右上角书签图标",
        hint = "支持 5 种预设高亮、红下划线与自定义色板，批注可导出 Markdown",
        icon = Icons.Rounded.BookmarkAdd,
    ),
    TutorialMissionSpec(
        shortTitle = "目录搜索",
        title = "第 5 步 · 打开目录或全书搜索",
        instruction = "在右下角菜单中打开「目录」或「搜索」体验快速跳转",
        hint = "跳转后底部会出现「返回原位置」胶囊，左右滑动即可消除",
        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
    ),
)

@Composable
fun OnboardingOverlay(
    visible: Boolean,
    backdrop: Backdrop?,
    anchorBounds: AnchorBoundsPx? = null,
    onFinish: () -> Unit,
    onStartInteractiveTutorial: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val mistTeal = Color(0xFF4A777D)
    val koiCoral = Color(0xFFFF7868)
    var useAnchoredPopover by remember { mutableStateOf(anchorBounds != null) }
    if (visible) {
        useAnchoredPopover = anchorBounds != null
    }

    BackHandler(enabled = visible) {
        onFinish()
    }

    val onboardingCardContent: @Composable (Modifier) -> Unit = { cardModifier ->
        Column(
            modifier = cardModifier
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "实操上手教程 · 5 步体验",
                    color = colors.labelSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                Text(
                    text = "跳过",
                    color = colors.labelSecondary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onFinish)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hero header banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        if (colors.isDark) Color.White.copy(alpha = 0.06f)
                        else Color.White.copy(alpha = 0.62f)
                    )
                    .border(
                        0.7.dp,
                        if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
                        RoundedCornerShape(22.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(mistTeal.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(size.width * 0.28f, size.height * 0.45f),
                            radius = size.height * 0.72f
                        ),
                        radius = size.height * 0.72f,
                        center = Offset(size.width * 0.28f, size.height * 0.45f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(koiCoral.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(size.width * 0.74f, size.height * 0.56f),
                            radius = size.height * 0.64f
                        ),
                        radius = size.height * 0.64f,
                        center = Offset(size.width * 0.74f, size.height * 0.56f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(mistTeal, Color(0xFF253E42))))
                            .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoStories, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "《静读之道》教程书已内置",
                            color = colors.labelPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "直接在真实阅读器中边操作边熟悉核心功能",
                            color = colors.labelSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.5.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5 hands-on missions preview
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TutorialMissions.forEachIndexed { idx, mission ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (colors.isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.52f))
                            .border(
                                0.6.dp,
                                if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                                RoundedCornerShape(13.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                color = colors.accentBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mission.shortTitle,
                                color = colors.labelPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = mission.instruction,
                                color = colors.labelSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary CTA: Open built-in tutorial EPUB and start guided practice
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.accentBlue)
                    .clickable(onClick = onStartInteractiveTutorial)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "打开教程书，开始实操",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Text(
                text = "随时可在「偏好与外观 → 查看新手引导」中重放",
                color = colors.labelTertiary,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }

    if (useAnchoredPopover) {
        LiquidGlassAnchoredMorphPopover(
            visible = visible,
            anchorBounds = anchorBounds,
            backdrop = backdrop,
            expandedWidth = 368.dp,
            expandedHeight = 568.dp,
            expandedCornerRadius = 32.dp,
            triggerStyle = MorphTriggerStyle.RowCard,
            preferHorizontalCenter = true,
            preferVerticalCenter = true,
            scrimAlphaBoost = true,
            onDismiss = onFinish,
        ) {
            onboardingCardContent(Modifier.fillMaxSize())
        }
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                scaleIn(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.94f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.95f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (colors.isDark) 0.56f else 0.24f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassSurface(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(32.dp),
                    blurRadius = 6.dp,
                    refractionHeight = 16.dp,
                    refractionAmount = 26.dp,
                    chromaticAberration = true,
                    crystalClear = true,
                    elevation = 20.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 368.dp)
                ) {
                    onboardingCardContent(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/**
 * Non-blocking, real-time hands-on tutorial capsule + subtle pulsing target cues inside EpubReaderScreen.
 * Detects actual user actions (page turn, menu reveal, theme/settings, highlight/bookmark, TOC/search)
 * and automatically advances through all 5 steps.
 *
 * Strictly uses elevation = 0.dp to comply with HyperOS 4 / Compose floating glass zero-shadow rule.
 */
@Composable
fun ReaderInteractiveTutorialOverlay(
    active: Boolean,
    backdrop: Backdrop?,
    topBarVisible: Boolean,
    currentChapterIndex: Int,
    currentPageInChapter: Int,
    scrollFraction: Float,
    showChrome: Boolean,
    isThemeOrCustomizeOpen: Boolean,
    settingsSignature: Int,
    annotationCount: Int,
    bookmarkCount: Int,
    isTocOrSearchOpen: Boolean,
    onFinishTutorial: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    var stepIndex by remember(active) { mutableIntStateOf(0) }
    var justCompletedStep by remember(active) { mutableStateOf(false) }

    // Baselines captured synchronously before entering each step
    var baseChapter by remember(active) { mutableIntStateOf(currentChapterIndex) }
    var basePage by remember(active) { mutableIntStateOf(currentPageInChapter) }
    var baseScroll by remember(active) { mutableStateOf(scrollFraction) }
    var baseSettingsSig by remember(active) { mutableIntStateOf(settingsSignature) }
    var baseAnnotations by remember(active) { mutableIntStateOf(annotationCount) }
    var baseBookmarks by remember(active) { mutableIntStateOf(bookmarkCount) }

    fun advanceToStep(next: Int) {
        baseChapter = currentChapterIndex
        basePage = currentPageInChapter
        baseScroll = scrollFraction
        baseSettingsSig = settingsSignature
        baseAnnotations = annotationCount
        baseBookmarks = bookmarkCount
        justCompletedStep = false
        stepIndex = next
    }

    // Live action detection per step (NOTE: do NOT depend on justCompletedStep, otherwise setting
    // justCompletedStep = true would flip this key and cancel the LaunchedEffect before advancing!)
    val rawStepSatisfied = active && when (stepIndex) {
        0 -> currentChapterIndex != baseChapter ||
            currentPageInChapter != basePage ||
            abs(scrollFraction - baseScroll) > 0.04f
        1 -> showChrome
        2 -> isThemeOrCustomizeOpen || settingsSignature != baseSettingsSig
        3 -> annotationCount > baseAnnotations || bookmarkCount > baseBookmarks
        4 -> isTocOrSearchOpen
        else -> false
    }

    LaunchedEffect(active, stepIndex, rawStepSatisfied) {
        if (active && rawStepSatisfied && stepIndex < TutorialMissions.size) {
            justCompletedStep = true
            delay(850L)
            advanceToStep(stepIndex + 1)
        }
    }

    val topOffset by animateDpAsState(
        targetValue = if (topBarVisible) 66.dp else 12.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
        label = "tutorial_banner_top_offset"
    )

    // Subtle non-blocking pulsing visual target cues for each active step
    if (active && !justCompletedStep && stepIndex < TutorialMissions.size) {
        val pulseTransition = rememberInfiniteTransition(label = "tutorial_cue_pulse")
        val pulse by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tutorial_pulse_val"
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val accent = colors.accentBlue
            val ringCenter = when (stepIndex) {
                0 -> Offset(size.width * 0.86f, size.height * 0.54f) // Right edge tap/swipe zone
                1 -> Offset(size.width * 0.50f, size.height * 0.50f) // Center menu tap zone
                2 -> Offset(size.width - 42.dp.toPx(), size.height - 62.dp.toPx()) // Bottom-right glass orb
                3 -> Offset(size.width - 36.dp.toPx(), 64.dp.toPx()) // Top-right bookmark button
                4 -> Offset(size.width - 42.dp.toPx(), size.height - 62.dp.toPx()) // Bottom-right menu for TOC/Search
                else -> null
            }
            if (ringCenter != null) {
                val baseR = 16.dp.toPx()
                val expandR = baseR + 28.dp.toPx() * pulse
                val alpha = (1f - pulse).coerceIn(0f, 1f) * 0.55f
                drawCircle(
                    color = accent.copy(alpha = alpha),
                    radius = expandR,
                    center = ringCenter,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx())
                )
                drawCircle(
                    color = accent.copy(alpha = 0.24f),
                    radius = baseR * 0.65f,
                    center = ringCenter,
                )
            }
        }
    }

    AnimatedVisibility(
        visible = active,
        enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { -it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it / 2 },
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = topOffset, start = 16.dp, end = 16.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LiquidGlassSurface(
                backdrop = backdrop,
                shape = RoundedCornerShape(22.dp),
                blurRadius = 6.dp,
                refractionHeight = 12.dp,
                refractionAmount = 18.dp,
                chromaticAberration = false,
                crystalClear = true,
                elevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
            ) {
                val isFinished = stepIndex >= TutorialMissions.size
                val progressFraction by animateFloatAsState(
                    targetValue = (stepIndex.coerceAtMost(TutorialMissions.size)).toFloat() / TutorialMissions.size.toFloat(),
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
                    label = "tutorial_progress"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Top status row: badge + skip/close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isFinished || justCompletedStep) Color(0xFF30D158) else colors.accentBlue)
                            )
                            Text(
                                text = if (isFinished) "实操教程已完成" else "上手实操 · ${stepIndex + 1} / ${TutorialMissions.size}",
                                color = colors.labelSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!isFinished) {
                                Text(
                                    text = "跳过此步",
                                    color = colors.accentBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { advanceToStep(stepIndex + 1) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f))
                                    .clickable(onClick = onFinishTutorial),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "退出实操教程",
                                    tint = colors.labelSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    // Slim animated progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (justCompletedStep) ((stepIndex + 1).toFloat() / TutorialMissions.size).coerceAtMost(1f) else progressFraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(if (isFinished || justCompletedStep) Color(0xFF30D158) else colors.accentBlue)
                        )
                    }

                    AnimatedContent(
                        targetState = Triple(stepIndex, justCompletedStep, isFinished),
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "tutorial_step_content"
                    ) { (idx, completed, finished) ->
                        when {
                            finished -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "全部 5 项核心功能已上手！",
                                            color = colors.labelPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "书库与搜索页还支持网络书源打包和全屏 PDF 批注",
                                            color = colors.labelSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.accentBlue)
                                            .clickable(onClick = onFinishTutorial)
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "完成",
                                            color = Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            completed -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF30D158).copy(alpha = 0.20f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF30D158),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "太棒了！这一步已完成，即将进入下一步…",
                                        color = colors.labelPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            else -> {
                                val spec = TutorialMissions[idx.coerceIn(0, TutorialMissions.lastIndex)]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.22f else 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = null,
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = spec.title,
                                            color = colors.labelPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = spec.instruction,
                                            color = colors.labelPrimary.copy(alpha = 0.88f),
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        )
                                        Text(
                                            text = spec.hint,
                                            color = colors.labelSecondary,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp
                                        )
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
