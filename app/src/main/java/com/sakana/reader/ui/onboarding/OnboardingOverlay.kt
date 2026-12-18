package com.sakana.reader.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.sakana.reader.ui.components.LiquidGlassSurface
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.launch

private data class OnboardingPageSpec(
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
)

private val OnboardingPages = listOf(
    OnboardingPageSpec(
        title = "欢迎使用「图书」",
        subtitle = "克制而温润的液态玻璃离线阅读器",
        highlights = listOf(
            "原生支持流式 / 固定版式 EPUB 与高清全屏 PDF 阅读",
            "PDF 支持自动切白边、连续滚动、真实缩略图与目录跳转",
            "全局浅色 / 深色模式同步，纸面与悬浮玻璃自然融合",
        ),
    ),
    OnboardingPageSpec(
        title = "自由书库与网络书源",
        subtitle = "本地收藏与网文打包一站打通",
        highlights = listOf(
            "书库支持「拟物木纹书架 / 网格 / 列表」切换与长按拖拽排序",
            "点击「搜索 → 网络书源」可网络导入 Legado 书源 JSON",
            "搜到书籍后可自选章节范围，一键打包标准 EPUB 离线畅读",
        ),
    ),
    OnboardingPageSpec(
        title = "趁手翻页与精细排版",
        subtitle = "按你的握持与审美自由定制",
        highlights = listOf(
            "轻点屏幕中央呼出菜单，内置 4 种翻页与滚动动效",
            "支持自由划分 9 宫格点击翻页区域，以及物理音量键翻页",
            "内置 12 款精选书刊字体，可导入本地 TTF/OTF 与精调边距",
        ),
    ),
    OnboardingPageSpec(
        title = "划词自定义高亮与专注阅读",
        subtitle = "记录每一处灵光与思考",
        highlights = listOf(
            "正文长按划词可添加高亮、彩色下划线、笔记与书内查询",
            "调色盘支持任意色码自定义专属高亮色，批注可导出 Markdown",
            "可开启「行导引」高亮聚焦 1～3 行，减少长文串行疲劳",
        ),
    ),
    OnboardingPageSpec(
        title = "阅读目标与多维统计",
        subtitle = "让每日阅读看得见、可持续",
        highlights = listOf(
            "精准统计前台专注阅读时长与字数，自动记录连续打卡天数",
            "「统计」页支持拖拽切换图表与记录视图，按月回顾阅读日历",
            "随时可在右上角齿轮「偏好与外观」中再次查看本引导",
        ),
    ),
)

@Composable
fun OnboardingOverlay(
    visible: Boolean,
    backdrop: Backdrop?,
    hasBooksInLibrary: Boolean,
    onFinish: () -> Unit,
    onFinishAndImportGuide: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0) { OnboardingPages.size }

    LaunchedEffect(visible) {
        if (visible) {
            pagerState.scrollToPage(0)
        }
    }

    BackHandler(enabled = visible) {
        if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        } else {
            onFinish()
        }
    }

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
                    onClick = {} // Intercept touches behind onboarding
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header: Step badge + Skip button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "新手引导 · ${pagerState.currentPage + 1} / ${OnboardingPages.size}",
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

                    // Swipeable 5-page walkthrough
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(352.dp)
                    ) { pageIndex ->
                        val spec = OnboardingPages[pageIndex]
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Bespoke minimalist illustration card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp)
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
                                OnboardingIllustration(pageIndex = pageIndex)
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Text(
                                text = spec.title,
                                color = colors.labelPrimary,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = spec.subtitle,
                                color = colors.labelSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                spec.highlights.forEach { bullet ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentBlue)
                                        )
                                        Text(
                                            text = bullet,
                                            color = colors.labelPrimary.copy(alpha = 0.90f),
                                            fontSize = 13.sp,
                                            lineHeight = 18.5.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Animated pill indicator dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(OnboardingPages.size) { idx ->
                            val selected = pagerState.currentPage == idx
                            val dotW by animateDpAsState(
                                targetValue = if (selected) 20.dp else 6.dp,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f),
                                label = "onb_dot_w_$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .width(dotW)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) colors.accentBlue
                                        else colors.labelTertiary.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Bottom Navigation CTA Row
                    val isLast = pagerState.currentPage == OnboardingPages.lastIndex
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pagerState.currentPage > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f))
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("上一步", color = colors.labelPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(colors.accentBlue)
                                .clickable {
                                    if (isLast) {
                                        onFinish()
                                    } else {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isLast) "开始阅读" else "下一步",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // Helpful optional quick-start sample guide when library is empty on last page
                    AnimatedVisibility(visible = isLast && !hasBooksInLibrary) {
                        Text(
                            text = "或导入内置《静读之道》体验指南",
                            color = colors.accentBlue,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .padding(top = 10.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onFinishAndImportGuide)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingIllustration(pageIndex: Int) {
    val colors = ReaderTheme.colors
    val mistTeal = Color(0xFF4A777D)
    val koiCoral = Color(0xFFFF7868)

    when (pageIndex) {
        0 -> {
            // Hero welcome: stylized floating book + Liquid Glass pill dock
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(mistTeal.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.34f, size.height * 0.44f),
                            radius = size.height * 0.62f
                        ),
                        radius = size.height * 0.62f,
                        center = Offset(size.width * 0.34f, size.height * 0.44f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(koiCoral.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(size.width * 0.68f, size.height * 0.52f),
                            radius = size.height * 0.56f
                        ),
                        radius = size.height * 0.56f,
                        center = Offset(size.width * 0.68f, size.height * 0.52f)
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(mistTeal, Color(0xFF2B4B50))))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoStories, null, tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.85f))
                            .border(0.7.dp, if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("EPUB", color = colors.labelPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("·", color = colors.labelTertiary, fontSize = 11.sp)
                        Text("PDF 全屏", color = colors.accentBlue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("·", color = colors.labelTertiary, fontSize = 11.sp)
                        Text("液态玻璃", color = colors.labelPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        1 -> {
            // Bookshelf + Network Source -> EPUB3 packaging flow
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 18.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accentBlue.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.Public, null, tint = colors.accentBlue, modifier = Modifier.size(26.dp))
                    Text("JSON 书源", color = colors.accentBlue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(mistTeal.copy(alpha = 0.18f))
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.CloudDownload, null, tint = if (colors.isDark) Color(0xFF7CB9C0) else mistTeal, modifier = Modifier.size(26.dp))
                    Text("打包 EPUB3", color = if (colors.isDark) Color(0xFF7CB9C0) else mistTeal, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFC89B6E).copy(alpha = 0.22f))
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.AutoStories, null, tint = Color(0xFFB57F4A), modifier = Modifier.size(26.dp))
                    Text("拟物书架", color = Color(0xFFB57F4A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        2 -> {
            // Interactive-style miniature 3x3 Tap Zone Phone Illustration
            val tileLabels = listOf(
                listOf("上页", "菜单", "下页"),
                listOf("上页", "菜单", "下页"),
                listOf("下页", "下页", "下页"),
            )
            Column(
                modifier = Modifier
                    .width(126.dp)
                    .height(126.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (colors.isDark) Color(0xFF1A1A1E) else Color.White)
                    .border(1.2.dp, if (colors.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tileLabels.forEach { row ->
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        row.forEach { lbl ->
                            val c = when (lbl) {
                                "上页" -> Color(0xFFE67E22)
                                "下页" -> colors.accentBlue
                                else -> mistTeal
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(c.copy(alpha = if (colors.isDark) 0.28f else 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = c, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        3 -> {
            // Custom Highlight Preview + Swatches + Rainbow (+) Ring
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val sample = remember(colors.labelPrimary) {
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = colors.labelPrimary)) { append("微风拂过书页，") }
                        withStyle(SpanStyle(color = colors.labelPrimary, background = mistTeal.copy(alpha = 0.36f))) {
                            append("记录此刻感悟")
                        }
                        withStyle(SpanStyle(color = colors.labelPrimary)) { append("，或") }
                        withStyle(SpanStyle(color = colors.labelPrimary, background = koiCoral.copy(alpha = 0.34f))) {
                            append("调配专属高亮")
                        }
                        withStyle(SpanStyle(color = colors.labelPrimary)) { append("。") }
                    }
                }
                Text(
                    text = sample,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(Color(0xFFFFD60A), Color(0xFF30D158), Color(0xFF0A84FF), mistTeal, koiCoral).forEach { sw ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(sw)
                                .border(1.2.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                        )
                    }
                    val ring = Brush.sweepGradient(listOf(Color(0xFFFF453A), Color(0xFFFFD60A), Color(0xFF30D158), Color(0xFF0A84FF), Color(0xFFBF5AF2), Color(0xFFFF453A)))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(colors.cardSurface)
                            .border(1.5.dp, ring, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = colors.labelPrimary, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }

        else -> {
            // Reading Goal Ring + Bar Chart Illustration
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = 8.dp.toPx()
                        val pad = sw / 2f
                        drawArc(
                            color = colors.accentBlue.copy(alpha = 0.16f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = Size(size.width - sw, size.height - sw),
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = colors.accentBlue,
                            startAngle = -90f,
                            sweepAngle = 258f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = Size(size.width - sw, size.height - sw),
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("22", color = colors.labelPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("/30分", color = colors.labelSecondary, fontSize = 10.sp)
                    }
                }

                // Mini reading bars
                Canvas(modifier = Modifier.width(88.dp).height(66.dp)) {
                    val heights = listOf(0.42f, 0.76f, 0.58f, 0.94f, 0.68f)
                    val barW = 10.dp.toPx()
                    val gap = (size.width - barW * heights.size) / (heights.size - 1)
                    heights.forEachIndexed { idx, frac ->
                        val bh = size.height * frac
                        val x = idx * (barW + gap)
                        drawRoundRect(
                            color = if (idx == 3) colors.accentBlue else mistTeal.copy(alpha = 0.65f),
                            topLeft = Offset(x, size.height - bh),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }
            }
        }
    }
}
