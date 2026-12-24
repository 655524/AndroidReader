package com.sakana.reader.ui.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.DailyBookReadingEntity
import com.sakana.reader.data.local.DailyReadingEntity
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.morphTriggerVisibility
import com.sakana.reader.ui.components.MorphIconMotion
import com.sakana.reader.ui.components.BookCoverView
import com.sakana.reader.ui.components.LiquidGlassCircleButton
import com.sakana.reader.ui.components.LocalStableStatusBarTop
import com.sakana.reader.ui.theme.ReaderTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    books: List<BookEntity>,
    dailyReadings: List<DailyReadingEntity>,
    dailyBookReadings: List<DailyBookReadingEntity>,
    totalAnnotationsCount: Int,
    onOpenBook: (BookEntity) -> Unit,
    onOpenSettingsClick: (AnchorBoundsPx?) -> Unit,
    isSettingsExpanded: Boolean = false,
) {
    val colors = ReaderTheme.colors
    val spacing = ReaderTheme.spacing
    val typography = ReaderTheme.typography
    val layout = ReaderTheme.layout
    val today = remember { LocalDate.now() }
    val currentMonth = remember(today) { YearMonth.from(today) }
    var selectedMonth by remember { mutableStateOf(currentMonth) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var selectedDayOfMonth by remember(selectedMonth) { mutableStateOf<Int?>(null) }
    var displayMode by remember { mutableIntStateOf(0) } // 0 = charts dashboard, 1 = reading records list

    val liveStatusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stableStatusBarTop = LocalStableStatusBarTop.current
    val statusBarTop = if (stableStatusBarTop > 0.dp) stableStatusBarTop else liveStatusBarTop

    val pageBg by animateColorAsState(
        targetValue = colors.background,
        animationSpec = tween(280),
        label = "stats_page_bg"
    )
    val cardBg = if (colors.isDark) Color(0xFF141518) else Color(0xFFFFFFFF)
    val cardBorder = if (colors.isDark) Color.White.copy(alpha = 0.065f) else Color.Black.copy(alpha = 0.055f)
    val chartAccent = if (colors.isDark) Color(0xFF8CB6FF) else Color(0xFF2B7CFF)

    // Aggregate lifetime KPIs
    val totalBooksCount = books.size
    val readingBooksCount = remember(books) {
        books.count { !it.isFinished && (it.progressPercent > 0 || it.lastOpenedAt > 0L) }
    }
    val finishedBooksCount = remember(books) {
        books.count { it.isFinished }
    }
    val totalSecondsAllTime = remember(dailyReadings) {
        dailyReadings.sumOf { it.secondsRead.coerceAtLeast(0) }
    }
    val activeDaysAllTime = remember(dailyReadings) {
        dailyReadings.count { it.secondsRead > 0 }
    }
    val avgSecondsPerActiveDay = remember(totalSecondsAllTime, activeDaysAllTime) {
        if (activeDaysAllTime > 0) totalSecondsAllTime / activeDaysAllTime else 0
    }

    // Monthly sliced series for calendar & charts
    val isoFmt = remember { DateTimeFormatter.ISO_LOCAL_DATE }
    val dayMap = remember(dailyReadings) { dailyReadings.associateBy { it.dateKey } }
    val booksByDate = remember(dailyBookReadings) {
        dailyBookReadings
            .filter { it.secondsRead > 0 || it.wordsRead > 0 }
            .groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sortedByDescending { it.secondsRead } }
    }
    val bookLookup = remember(books) { books.associateBy { it.id } }

    val daysInMonth = selectedMonth.lengthOfMonth()
    val effectiveEndDay = remember(selectedMonth, today, daysInMonth) {
        when {
            selectedMonth.isBefore(currentMonth) -> daysInMonth
            selectedMonth == currentMonth -> today.dayOfMonth.coerceIn(1, daysInMonth)
            else -> 0
        }
    }

    val monthDailySeconds = remember(selectedMonth, dayMap, daysInMonth) {
        IntArray(daysInMonth) { idx ->
            val key = selectedMonth.atDay(idx + 1).format(isoFmt)
            dayMap[key]?.secondsRead?.coerceAtLeast(0) ?: 0
        }
    }
    val monthDailyWords = remember(selectedMonth, dayMap, daysInMonth) {
        IntArray(daysInMonth) { idx ->
            val key = selectedMonth.atDay(idx + 1).format(isoFmt)
            dayMap[key]?.wordsRead?.coerceAtLeast(0) ?: 0
        }
    }
    val monthCumulativeSeconds = remember(monthDailySeconds, effectiveEndDay) {
        if (effectiveEndDay <= 0) IntArray(0)
        else IntArray(effectiveEndDay).also { arr ->
            var acc = 0
            for (i in 0 until effectiveEndDay) {
                acc += monthDailySeconds[i]
                arr[i] = acc
            }
        }
    }
    val monthCumulativeWords = remember(monthDailyWords, effectiveEndDay) {
        if (effectiveEndDay <= 0) IntArray(0)
        else IntArray(effectiveEndDay).also { arr ->
            var acc = 0
            for (i in 0 until effectiveEndDay) {
                acc += monthDailyWords[i]
                arr[i] = acc
            }
        }
    }
    val monthAvgDailySeconds = remember(monthDailySeconds, effectiveEndDay) {
        if (effectiveEndDay <= 0) 0
        else {
            var sum = 0
            for (i in 0 until effectiveEndDay) sum += monthDailySeconds[i]
            sum / effectiveEndDay
        }
    }
    val monthTotalWords = remember(monthCumulativeWords) {
        monthCumulativeWords.lastOrNull() ?: 0
    }
    val monthTotalSeconds = remember(monthCumulativeSeconds) {
        monthCumulativeSeconds.lastOrNull() ?: 0
    }

    var settingsBtnBounds by remember { mutableStateOf<AnchorBoundsPx?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg),
        contentPadding = PaddingValues(
            start = layout.margin,
            end = layout.margin,
            top = statusBarTop + spacing.space100,
            bottom = 128.dp
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.space150)
    ) {
        // 1. Header Bar: "统计" + Chart/List Toggle Pill + Settings Orb
        item(key = "stats_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.space050, vertical = spacing.space050),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "统计",
                    color = colors.labelPrimary,
                    style = typography.largeTitleEmphasized,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space100)
                ) {
                    StatsModeTogglePill(
                        mode = displayMode,
                        onSelect = { displayMode = it }
                    )
                    LiquidGlassCircleButton(
                        backdrop = null,
                        icon = Icons.Rounded.Settings,
                        contentDescription = "应用设置",
                        size = 40.dp,
                        iconSize = 20.dp,
                        onClick = { onOpenSettingsClick(settingsBtnBounds) },
                        modifier = Modifier
                            .morphTriggerVisibility(isSettingsExpanded, MorphIconMotion.PillPress)
                            .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            settingsBtnBounds = AnchorBoundsPx(
                                left = pos.x,
                                top = pos.y,
                                width = coords.size.width.toFloat(),
                                height = coords.size.height.toFloat(),
                            )
                        }
                    )
                }
            }
        }

        // 2. 2x3 KPI Overview Grid (exact 6 cards from screenshot!)
        item(key = "stats_kpi_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatsKpiCard(
                        title = "书籍数量",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        badgeBg = if (colors.isDark) Color(0xFF1D2C44) else Color(0xFFE7F1FF),
                        badgeTint = if (colors.isDark) Color(0xFF6BA5FF) else Color(0xFF2575FC),
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = totalBooksCount.toString(),
                            color = colors.labelPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    StatsKpiCard(
                        title = "在读书籍",
                        icon = Icons.Rounded.AutoStories,
                        badgeBg = if (colors.isDark) Color(0xFF332618) else Color(0xFFFFF1DF),
                        badgeTint = if (colors.isDark) Color(0xFFE8A054) else Color(0xFFD97706),
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = readingBooksCount.toString(),
                            color = colors.labelPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatsKpiCard(
                        title = "已读书籍",
                        icon = Icons.Rounded.CheckCircleOutline,
                        badgeBg = if (colors.isDark) Color(0xFF193226) else Color(0xFFE6F7EE),
                        badgeTint = if (colors.isDark) Color(0xFF4CC38A) else Color(0xFF16A34A),
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = finishedBooksCount.toString(),
                            color = colors.labelPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    StatsKpiCard(
                        title = "笔记数量",
                        icon = Icons.Rounded.EditNote,
                        badgeBg = if (colors.isDark) Color(0xFF371E2C) else Color(0xFFFDEBF4),
                        badgeTint = if (colors.isDark) Color(0xFFE56BA8) else Color(0xFFDB2777),
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = totalAnnotationsCount.toString(),
                            color = colors.labelPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatsKpiCard(
                        title = "累计时间",
                        icon = Icons.Rounded.Schedule,
                        badgeBg = if (colors.isDark) Color(0xFF28203B) else Color(0xFFF1ECFF),
                        badgeTint = if (colors.isDark) Color(0xFFA28BFF) else Color(0xFF7C3AED),
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        modifier = Modifier.weight(1f),
                    ) {
                        RichDurationMetricText(
                            totalSeconds = totalSecondsAllTime,
                            primaryColor = colors.labelPrimary,
                            unitColor = colors.labelSecondary,
                        )
                    }
                    StatsKpiCard(
                        title = "平均时间",
                        icon = Icons.Rounded.Speed,
                        badgeBg = if (colors.isDark) Color(0xFF182F36) else Color(0xFFE4F6FA),
                        badgeTint = if (colors.isDark) Color(0xFF59C3DC) else Color(0xFF0891B2),
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        modifier = Modifier.weight(1f),
                    ) {
                        RichDurationMetricText(
                            totalSeconds = avgSecondsPerActiveDay,
                            primaryColor = colors.labelPrimary,
                            unitColor = colors.labelSecondary,
                        )
                    }
                }
            }
        }

        if (displayMode == 0) {
            // 3. Monthly Reading Calendar Card
            item(key = "stats_calendar") {
                MonthlyReadingCalendarCard(
                    selectedMonth = selectedMonth,
                    currentMonth = currentMonth,
                    today = today,
                    showMonthPicker = showMonthPicker,
                    selectedDayOfMonth = selectedDayOfMonth,
                    dayMap = dayMap,
                    booksByDate = booksByDate,
                    bookLookup = bookLookup,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    accentColor = chartAccent,
                    onPrevMonth = {
                        selectedMonth = selectedMonth.minusMonths(1)
                        showMonthPicker = false
                    },
                    onNextMonth = {
                        if (selectedMonth.isBefore(currentMonth)) {
                            selectedMonth = selectedMonth.plusMonths(1)
                            showMonthPicker = false
                        }
                    },
                    onToggleMonthPicker = { showMonthPicker = !showMonthPicker },
                    onPickMonth = { ym ->
                        selectedMonth = ym
                        showMonthPicker = false
                    },
                    onSelectDay = { day ->
                        selectedDayOfMonth = if (selectedDayOfMonth == day) null else day
                    },
                    onOpenBook = onOpenBook,
                )
            }

            // 4. 每日时长 Bar Chart Card
            item(key = "stats_daily_duration") {
                DailyDurationBarChartCard(
                    selectedMonth = selectedMonth,
                    dailySeconds = monthDailySeconds,
                    averageSeconds = monthAvgDailySeconds,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    accentColor = chartAccent,
                )
            }

            // 5. 累计时长 Area/Line Chart Card
            item(key = "stats_cumulative_duration") {
                CumulativeDurationChartCard(
                    daysInMonth = daysInMonth,
                    cumulativeSeconds = monthCumulativeSeconds,
                    monthTotalSeconds = monthTotalSeconds,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    accentColor = chartAccent,
                )
            }

            // 6. 累计字数 Area/Line Chart Card
            item(key = "stats_cumulative_words") {
                CumulativeWordsChartCard(
                    daysInMonth = daysInMonth,
                    cumulativeWords = monthCumulativeWords,
                    monthTotalWords = monthTotalWords,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    accentColor = chartAccent,
                )
            }
        } else {
            // Records List Mode (☰): Book reading leaderboard + Daily reading log
            item(key = "stats_records_list") {
                StatsRecordsListSection(
                    books = books,
                    dailyReadings = dailyReadings,
                    dailyBookReadings = dailyBookReadings,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    accentColor = chartAccent,
                    onOpenBook = onOpenBook,
                )
            }
        }
    }
}

@Composable
private fun StatsModeTogglePill(
    mode: Int,
    onSelect: (Int) -> Unit,
) {
    val colors = ReaderTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val shellBg = if (colors.isDark) Color(0xFF1C1D22) else Color(0xFFF3F5F8)
    val shellBorder = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.15f)
    val activeBg = if (colors.isDark) Color.White.copy(alpha = 0.16f) else Color.White
    val activeBorder = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.10f)

    val slotWidthDp = 42.dp
    val padDp = 3.dp
    val slotWidthPx = with(density) { slotWidthDp.toPx() }
    val padPx = with(density) { padDp.toPx() }

    val thumbFraction = remember { Animatable(mode.coerceIn(0, 1).toFloat()) }
    var isPressed by remember { mutableStateOf(false) }
    var previewMode by remember { mutableIntStateOf(mode.coerceIn(0, 1)) }
    val latestMode by rememberUpdatedState(mode.coerceIn(0, 1))
    val latestOnSelect by rememberUpdatedState(onSelect)

    LaunchedEffect(mode) {
        if (!isPressed) {
            previewMode = mode.coerceIn(0, 1)
            thumbFraction.animateTo(
                targetValue = mode.coerceIn(0, 1).toFloat(),
                animationSpec = spring(dampingRatio = 0.74f, stiffness = 460f)
            )
        }
    }

    val thumbScaleXState = animateFloatAsState(
        targetValue = if (isPressed) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 480f),
        label = "stats_pill_sx"
    )
    val thumbScaleYState = animateFloatAsState(
        targetValue = if (isPressed) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 480f),
        label = "stats_pill_sy"
    )

    val items = listOf(
        0 to (Icons.Rounded.BarChart to "图表统计"),
        1 to (Icons.AutoMirrored.Rounded.FormatListBulleted to "阅读记录"),
    )

    Box(
        modifier = Modifier
            .width(slotWidthDp * 2 + padDp * 2)
            .height(40.dp)
            .clip(CircleShape)
            .background(shellBg)
            .border(0.75.dp, shellBorder, CircleShape)
            .padding(padDp)
            .pointerInput(slotWidthPx) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    val initialIdx = latestMode
                    val startFrac = thumbFraction.value
                    var draggingHoriz = false
                    var cancelledByScroll = false
                    var lastPreview = initialIdx
                    isPressed = true

                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) {
                                ch.consume()
                                break
                            }
                            val dx = ch.position.x - startPos.x
                            val dy = ch.position.y - startPos.y
                            if (!draggingHoriz) {
                                if (abs(dy) > touchSlop * 0.65f && abs(dy) > abs(dx) * 1.1f) {
                                    cancelledByScroll = true
                                    break
                                }
                                if (abs(dx) > touchSlop * 0.35f) {
                                    draggingHoriz = true
                                }
                            }
                            if (draggingHoriz) {
                                ch.consume()
                                val nextFrac = (startFrac + dx / slotWidthPx).coerceIn(0f, 1f)
                                scope.launch { thumbFraction.snapTo(nextFrac) }
                                val hovered = if (nextFrac >= 0.5f) 1 else 0
                                if (hovered != lastPreview) {
                                    lastPreview = hovered
                                    previewMode = hovered
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    } finally {
                        isPressed = false
                        val finalTarget = when {
                            cancelledByScroll -> initialIdx
                            draggingHoriz -> if (thumbFraction.value >= 0.5f) 1 else 0
                            else -> {
                                val tappedSlot = if (startPos.x < slotWidthPx) 0 else 1
                                tappedSlot
                            }
                        }
                        previewMode = finalTarget
                        if (!cancelledByScroll && finalTarget != initialIdx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnSelect(finalTarget)
                        }
                        scope.launch {
                            thumbFraction.animateTo(
                                targetValue = finalTarget.toFloat(),
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
                            )
                        }
                    }
                }
            }
    ) {
        // Draggable Liquid Glass sliding thumb
        Box(
            modifier = Modifier
                .width(slotWidthDp)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = thumbFraction.value * slotWidthPx
                    scaleX = thumbScaleXState.value
                    scaleY = thumbScaleYState.value
                }
                .clip(CircleShape)
                .background(activeBg)
                .border(0.75.dp, activeBorder, CircleShape)
        )

        // Foreground icons
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (idx, pair) ->
                val active = previewMode == idx
                val iconTint by animateColorAsState(
                    targetValue = if (active) colors.labelPrimary else colors.labelSecondary,
                    animationSpec = tween(160),
                    label = "stats_pill_tint_$idx"
                )
                Box(
                    modifier = Modifier
                        .width(slotWidthDp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = pair.first,
                        contentDescription = pair.second,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsKpiCard(
    title: String,
    icon: ImageVector,
    badgeBg: Color,
    badgeTint: Color,
    cardBg: Color,
    cardBorder: Color,
    modifier: Modifier = Modifier,
    valueContent: @Composable () -> Unit,
) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(cardBg)
            .border(0.7.dp, cardBorder, shape)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            color = colors.labelSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeTint,
                    modifier = Modifier.size(17.dp)
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                valueContent()
            }
        }
    }
}

@Composable
private fun RichDurationMetricText(
    totalSeconds: Int,
    primaryColor: Color,
    unitColor: Color,
) {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    Text(
        text = buildAnnotatedString {
            when {
                hours > 0 -> {
                    withStyle(SpanStyle(color = primaryColor, fontSize = 23.sp, fontWeight = FontWeight.Bold)) {
                        append(hours.toString())
                    }
                    withStyle(SpanStyle(color = unitColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)) {
                        append(" 时 ")
                    }
                    withStyle(SpanStyle(color = primaryColor, fontSize = 21.sp, fontWeight = FontWeight.Bold)) {
                        append(mins.toString())
                    }
                    withStyle(SpanStyle(color = unitColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)) {
                        append(" 分")
                    }
                }
                mins > 0 -> {
                    withStyle(SpanStyle(color = primaryColor, fontSize = 23.sp, fontWeight = FontWeight.Bold)) {
                        append(mins.toString())
                    }
                    withStyle(SpanStyle(color = unitColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)) {
                        append(" 分 ")
                    }
                    withStyle(SpanStyle(color = primaryColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)) {
                        append(secs.toString())
                    }
                    withStyle(SpanStyle(color = unitColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)) {
                        append(" 秒")
                    }
                }
                else -> {
                    withStyle(SpanStyle(color = primaryColor, fontSize = 23.sp, fontWeight = FontWeight.Bold)) {
                        append(secs.toString())
                    }
                    withStyle(SpanStyle(color = unitColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)) {
                        append(" 秒")
                    }
                }
            }
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun MonthlyReadingCalendarCard(
    selectedMonth: YearMonth,
    currentMonth: YearMonth,
    today: LocalDate,
    showMonthPicker: Boolean,
    selectedDayOfMonth: Int?,
    dayMap: Map<String, DailyReadingEntity>,
    booksByDate: Map<String, List<DailyBookReadingEntity>>,
    bookLookup: Map<String, BookEntity>,
    cardBg: Color,
    cardBorder: Color,
    accentColor: Color,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleMonthPicker: () -> Unit,
    onPickMonth: (YearMonth) -> Unit,
    onSelectDay: (Int) -> Unit,
    onOpenBook: (BookEntity) -> Unit,
) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val isoFmt = remember { DateTimeFormatter.ISO_LOCAL_DATE }
    val pillBg = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)
    val gridLineColor = if (colors.isDark) Color.White.copy(alpha = 0.075f) else Color.Black.copy(alpha = 0.07f)
    val cellFill = if (colors.isDark) Color(0xFF1A1B1F) else Color(0xFFF8F9FB)
    val canGoNext = selectedMonth.isBefore(currentMonth)

    val daysInMonth = selectedMonth.lengthOfMonth()
    // Monday = 1 .. Sunday = 7 -> leading blanks 0..6
    val leadingBlanks = selectedMonth.atDay(1).dayOfWeek.value - 1
    val totalSlots = leadingBlanks + daysInMonth
    val rowCount = ((totalSlots + 6) / 7).coerceAtLeast(4)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.7.dp, cardBorder, shape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Month Switcher Bar: <  [ 2026年12月 v ]  >
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPrevMonth),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "上个月",
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .clickable(onClick = onToggleMonthPicker)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${selectedMonth.year}年${selectedMonth.monthValue}月",
                    color = colors.labelPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "选择月份",
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(enabled = canGoNext, onClick = onNextMonth),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "下个月",
                    tint = if (canGoNext) accentColor else colors.labelTertiary.copy(alpha = 0.45f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Quick 12-month horizontal picker strip
        AnimatedVisibility(
            visible = showMonthPicker,
            enter = expandVertically(tween(200)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(170)) + fadeOut(tween(120)),
        ) {
            val recentMonths = remember(currentMonth) {
                (0 until 12).map { offset -> currentMonth.minusMonths(offset.toLong()) }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(recentMonths, key = { it.toString() }) { ym ->
                    val active = ym == selectedMonth
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) accentColor else pillBg)
                            .clickable { onPickMonth(ym) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (ym.year == currentMonth.year) "${ym.monthValue}月" else "${ym.year}/${ym.monthValue}",
                            color = if (active) Color.White else colors.labelPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Weekday Header: 周一 .. 周日
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日").forEach { dayLabel ->
                Text(
                    text = dayLabel,
                    color = colors.labelSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 7-Column Calendar Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .border(0.6.dp, gridLineColor, RoundedCornerShape(10.dp))
        ) {
            for (row in 0 until rowCount) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(70.dp)
                ) {
                    for (col in 0 until 7) {
                        val slot = row * 7 + col
                        val dayNum = slot - leadingBlanks + 1
                        val inMonth = dayNum in 1..daysInMonth
                        val date = if (inMonth) selectedMonth.atDay(dayNum) else null
                        val dateKey = date?.format(isoFmt)
                        val isToday = date == today
                        val isSelected = inMonth && selectedDayOfMonth == dayNum
                        val dayBooks = if (dateKey != null) booksByDate[dateKey].orEmpty() else emptyList()
                        val dayAgg = if (dateKey != null) dayMap[dateKey] else null
                        val hasActivity = dayBooks.isNotEmpty() || (dayAgg?.secondsRead ?: 0) > 0

                        val borderCol = when {
                            isToday -> accentColor
                            isSelected -> accentColor.copy(alpha = 0.72f)
                            else -> gridLineColor
                        }
                        val borderW = if (isToday || isSelected) 1.25.dp else 0.5.dp

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(
                                    when {
                                        !inMonth -> Color.Transparent
                                        isSelected -> accentColor.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
                                        else -> cellFill
                                    }
                                )
                                .border(borderW, borderCol)
                                .then(
                                    if (inMonth) {
                                        Modifier.clickable { onSelectDay(dayNum) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 3.dp, vertical = 3.dp)
                        ) {
                            if (inMonth) {
                                // Book activity micro-badges (matches reference calendar cells!)
                                if (dayBooks.isNotEmpty()) {
                                    val leadBook = dayBooks.first()
                                    val baseSwatch = Color(leadBook.coverColorArgb)
                                    val badgeFill = if (colors.isDark) {
                                        lerpColor(baseSwatch, Color(0xFF2B2C32), 0.58f).copy(alpha = 0.85f)
                                    } else {
                                        lerpColor(baseSwatch, Color(0xFFFFFFFF), 0.72f)
                                    }
                                    val badgeText = if (colors.isDark) Color(0xFFF3F4F8) else Color(0xFF1C1C22)
                                    val extraCount = dayBooks.size - 1
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.TopCenter)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(badgeFill)
                                            .padding(horizontal = 3.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (extraCount > 0) {
                                                "${leadBook.bookTitle.take(3)}\n+$extraCount"
                                            } else {
                                                leadBook.bookTitle.take(4)
                                            },
                                            color = badgeText,
                                            fontSize = 11.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else if (hasActivity && dayAgg != null) {
                                    // Historical reading recorded before per-book tracking
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.TopCenter)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(accentColor.copy(alpha = if (colors.isDark) 0.24f else 0.16f))
                                            .padding(horizontal = 3.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = formatCompactDuration(dayAgg.secondsRead),
                                            color = if (colors.isDark) Color(0xFFDCE9FF) else accentColor,
                                            fontSize = 11.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                // Day number pinned bottom-left
                                Text(
                                    text = dayNum.toString(),
                                    color = when {
                                        isToday -> accentColor
                                        hasActivity -> colors.labelPrimary
                                        else -> colors.labelSecondary
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 2.dp, bottom = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expandable Selected-Day Breakdown Drawer
        AnimatedVisibility(
            visible = selectedDayOfMonth != null,
            enter = expandVertically(tween(200)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
        ) {
            val day = selectedDayOfMonth ?: return@AnimatedVisibility
            val dateKey = selectedMonth.atDay(day.coerceIn(1, daysInMonth)).format(isoFmt)
            val agg = dayMap[dateKey]
            val entries = booksByDate[dateKey].orEmpty()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (colors.isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.035f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedMonth.monthValue}月${day}日阅读详情",
                        color = colors.labelPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if ((agg?.secondsRead ?: 0) > 0) {
                            buildString {
                                append(formatHumanDuration(agg!!.secondsRead))
                                if (agg.wordsRead > 0) append(" · ${formatWordCountShort(agg.wordsRead)}")
                            }
                        } else {
                            "暂无阅读记录"
                        },
                        color = colors.labelSecondary,
                        fontSize = 12.sp
                    )
                }

                if (entries.isNotEmpty()) {
                    entries.forEach { rec ->
                        val liveBook = bookLookup[rec.bookId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (liveBook != null) Modifier.clickable { onOpenBook(liveBook) }
                                    else Modifier
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 8.dp, height = 26.dp)
                                    .clip(CircleShape)
                                    .background(Color(rec.coverColorArgb))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = liveBook?.title ?: rec.bookTitle,
                                    color = colors.labelPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(formatHumanDuration(rec.secondsRead))
                                        if (rec.wordsRead > 0) append(" · ${formatWordCountShort(rec.wordsRead)}")
                                    },
                                    color = colors.labelSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            if (liveBook != null) {
                                Text(
                                    text = "打开",
                                    color = accentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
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
private fun DailyDurationBarChartCard(
    selectedMonth: YearMonth,
    dailySeconds: IntArray,
    averageSeconds: Int,
    cardBg: Color,
    cardBorder: Color,
    accentColor: Color,
) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val daysCount = dailySeconds.size.coerceAtLeast(1)
    var inspectedDayIndex by remember(selectedMonth) { mutableStateOf<Int?>(null) }

    val maxSec = remember(dailySeconds) { dailySeconds.maxOrNull() ?: 0 }
    val scale = remember(maxSec) { computeDurationAxisScale(maxSec) }
    val gridColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val barTopColor = if (colors.isDark) Color(0xFFA7C7FF) else Color(0xFF4C8DFF)
    val barBotColor = if (colors.isDark) Color(0xFF77A5FF) else Color(0xFF2563EB)
    val avgLineColor = if (colors.isDark) Color(0xFF9AC0FF).copy(alpha = 0.72f) else Color(0xFF2563EB).copy(alpha = 0.65f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.7.dp, cardBorder, shape)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (colors.isDark) Color(0xFF222A38) else Color(0xFFE7F0FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    text = "每日时长",
                    color = colors.labelPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            inspectedDayIndex?.let { idx ->
                val sec = dailySeconds.getOrElse(idx) { 0 }
                Text(
                    text = "${selectedMonth.monthValue}月${idx + 1}日 · ${formatHumanDuration(sec)}",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            val density = LocalDensity.current
            val yAxisWidthDp = 58.dp
            val plotWidthDp = (maxWidth - yAxisWidthDp).coerceAtLeast(120.dp)
            val plotHeightDp = 148.dp
            val plotHeightPx = with(density) { plotHeightDp.toPx() }
            val avgRatio = (averageSeconds.toFloat() / scale.maxSeconds.toFloat()).coerceIn(0f, 1f)
            val avgYDp = with(density) { (plotHeightPx * (1f - avgRatio)).toDp() }

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(plotHeightDp)
                ) {
                    // Bar Plot Area
                    Box(
                        modifier = Modifier
                            .width(plotWidthDp)
                            .fillMaxHeight()
                            .pointerInput(daysCount, selectedMonth) {
                                detectTapGestures { offset ->
                                    val idx = ((offset.x / size.width.coerceAtLeast(1)) * daysCount)
                                        .toInt().coerceIn(0, daysCount - 1)
                                    inspectedDayIndex = if (inspectedDayIndex == idx) null else idx
                                }
                            }
                            .pointerInput(daysCount, selectedMonth) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {},
                                    onHorizontalDrag = { change, _ ->
                                        val idx = ((change.position.x / size.width.coerceAtLeast(1)) * daysCount)
                                            .toInt().coerceIn(0, daysCount - 1)
                                        inspectedDayIndex = idx
                                    }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val dashGrid = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                            // 4 horizontal grid lines (top, 2/3, 1/3, bottom)
                            for (i in 0..3) {
                                val y = h * (i / 3f)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 0.8.dp.toPx(),
                                    pathEffect = if (i < 3) dashGrid else null
                                )
                            }

                            // Daily rounded vertical bars
                            val slotW = w / daysCount.toFloat()
                            val barW = (slotW * 0.56f).coerceIn(3.dp.toPx(), 10.dp.toPx())
                            for (i in 0 until daysCount) {
                                val sec = dailySeconds[i]
                                if (sec <= 0) continue
                                val frac = (sec.toFloat() / scale.maxSeconds.toFloat()).coerceIn(0.02f, 1f)
                                val barH = (h * frac).coerceAtLeast(barW)
                                val cx = (i + 0.5f) * slotW
                                val left = cx - barW * 0.5f
                                val top = h - barH
                                val isSelected = inspectedDayIndex == i
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = if (isSelected) listOf(Color.White, barTopColor) else listOf(barTopColor, barBotColor),
                                        startY = top,
                                        endY = h
                                    ),
                                    topLeft = Offset(left, top),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                                )
                            }

                            // Dashed horizontal average line
                            val avgY = h * (1f - avgRatio)
                            drawLine(
                                color = avgLineColor,
                                start = Offset(0f, avgY),
                                end = Offset(w, avgY),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f))
                            )
                        }

                        // Average label sitting directly above the dashed average line (exact match to screenshot!)
                        Text(
                            text = "平均 ${formatHumanDuration(averageSeconds)}",
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(y = (avgYDp - 20.dp).coerceIn(2.dp, plotHeightDp - 22.dp))
                        )
                    }

                    // Right-aligned Y-Axis Labels
                    Column(
                        modifier = Modifier
                            .width(yAxisWidthDp)
                            .fillMaxHeight()
                            .padding(start = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        scale.labelsTopToBottom.forEach { lbl ->
                            Text(
                                text = lbl,
                                color = colors.labelSecondary,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // X-Axis Day Ticks: 1, 5, 9, 13, 17, 21, 25, 29
                ChartDayXAxis(
                    daysInMonth = daysCount,
                    plotWidth = plotWidthDp,
                    labelColor = colors.labelSecondary,
                )
            }
        }
    }
}

@Composable
private fun CumulativeDurationChartCard(
    daysInMonth: Int,
    cumulativeSeconds: IntArray,
    monthTotalSeconds: Int,
    cardBg: Color,
    cardBorder: Color,
    accentColor: Color,
) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val scale = remember(monthTotalSeconds) { computeDurationAxisScale(monthTotalSeconds) }
    val normalizedPoints = remember(cumulativeSeconds, scale) {
        FloatArray(cumulativeSeconds.size) { i ->
            (cumulativeSeconds[i].toFloat() / scale.maxSeconds.toFloat()).coerceIn(0f, 1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.7.dp, cardBorder, shape)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (colors.isDark) Color(0xFF222A38) else Color(0xFFE7F0FF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = "累计时长",
                color = colors.labelPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }

        CumulativeAreaLinePlot(
            daysInMonth = daysInMonth,
            normalizedValues = normalizedPoints,
            yLabelsTopToBottom = scale.labelsTopToBottom,
            endpointBadgeText = formatCompactDuration(monthTotalSeconds),
            cardBg = cardBg,
            accentColor = accentColor,
        )
    }
}

@Composable
private fun CumulativeWordsChartCard(
    daysInMonth: Int,
    cumulativeWords: IntArray,
    monthTotalWords: Int,
    cardBg: Color,
    cardBorder: Color,
    accentColor: Color,
) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val scale = remember(monthTotalWords) { computeWordsAxisScale(monthTotalWords) }
    val normalizedPoints = remember(cumulativeWords, scale) {
        FloatArray(cumulativeWords.size) { i ->
            (cumulativeWords[i].toFloat() / scale.maxWords.toFloat()).coerceIn(0f, 1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.7.dp, cardBorder, shape)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (colors.isDark) Color(0xFF222A38) else Color(0xFFE7F0FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "AA",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "累计字数",
                    color = colors.labelPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (monthTotalWords > 0) "本月" else "—",
                color = colors.labelSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Bold Headline Word Count (matches "0 字" in screenshot!)
        val (numPart, unitPart) = remember(monthTotalWords) { splitWordCountParts(monthTotalWords) }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.labelPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)) {
                    append(numPart)
                }
                withStyle(SpanStyle(color = colors.labelSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)) {
                    append(" $unitPart")
                }
            }
        )

        CumulativeAreaLinePlot(
            daysInMonth = daysInMonth,
            normalizedValues = normalizedPoints,
            yLabelsTopToBottom = scale.labelsTopToBottom,
            endpointBadgeText = formatWordCountShort(monthTotalWords),
            cardBg = cardBg,
            accentColor = accentColor,
        )
    }
}

@Composable
private fun CumulativeAreaLinePlot(
    daysInMonth: Int,
    normalizedValues: FloatArray,
    yLabelsTopToBottom: List<String>,
    endpointBadgeText: String,
    cardBg: Color,
    accentColor: Color,
) {
    val colors = ReaderTheme.colors
    val gridColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val badgeBg = if (colors.isDark) Color(0xFF2B2E36) else Color(0xFFECF1FA)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp)
    ) {
        val density = LocalDensity.current
        val yAxisWidthDp = 58.dp
        val plotWidthDp = (maxWidth - yAxisWidthDp).coerceAtLeast(120.dp)
        val plotHeightDp = 150.dp
        val plotWidthPx = with(density) { plotWidthDp.toPx() }.coerceAtLeast(1f)
        val plotHeightPx = with(density) { plotHeightDp.toPx() }.coerceAtLeast(1f)
        val topPadPx = with(density) { 18.dp.toPx() }
        val usableHPx = (plotHeightPx - topPadPx).coerceAtLeast(1f)
        val safeDays = (daysInMonth - 1).coerceAtLeast(1)

        val endIdx = normalizedValues.lastIndex
        val endXRatio = if (endIdx >= 0) (endIdx.toFloat() / safeDays.toFloat()).coerceIn(0f, 1f) else 0f
        val endYNorm = if (endIdx >= 0) normalizedValues[endIdx].coerceIn(0f, 1f) else 0f
        val endXPx = endXRatio * plotWidthPx
        val endYPx = topPadPx + usableHPx * (1f - endYNorm)

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(plotHeightDp)
            ) {
                Box(
                    modifier = Modifier
                        .width(plotWidthDp)
                        .fillMaxHeight()
                ) {
                    val linePath = remember { Path() }
                    val fillPath = remember { Path() }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                        val steps = (yLabelsTopToBottom.size - 1).coerceAtLeast(1)
                        for (i in 0..steps) {
                            val y = topPadPx + usableHPx * (i.toFloat() / steps.toFloat())
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 0.8.dp.toPx(),
                                pathEffect = if (i < steps) dash else null
                            )
                        }

                        if (normalizedValues.isNotEmpty()) {
                            linePath.reset()
                            fillPath.reset()

                            fun ptX(i: Int): Float = (i.toFloat() / safeDays.toFloat()) * w
                            fun ptY(i: Int): Float = topPadPx + usableHPx * (1f - normalizedValues[i].coerceIn(0f, 1f))

                            val startX = ptX(0)
                            val startY = ptY(0)
                            linePath.moveTo(startX, startY)
                            fillPath.moveTo(startX, h)
                            fillPath.lineTo(startX, startY)

                            for (i in 1 until normalizedValues.size) {
                                val prevX = ptX(i - 1)
                                val prevY = ptY(i - 1)
                                val curX = ptX(i)
                                val curY = ptY(i)
                                val midX = (prevX + curX) * 0.5f
                                linePath.cubicTo(midX, prevY, midX, curY, curX, curY)
                                fillPath.cubicTo(midX, prevY, midX, curY, curX, curY)
                            }
                            val lastX = ptX(normalizedValues.lastIndex)
                            fillPath.lineTo(lastX, h)
                            fillPath.close()

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = if (colors.isDark) 0.24f else 0.20f),
                                        accentColor.copy(alpha = 0.02f),
                                        Color.Transparent,
                                    ),
                                    startY = topPadPx,
                                    endY = h
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = accentColor,
                                style = Stroke(
                                    width = 2.4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )

                            // Endpoint hollow ring marker
                            val endPt = Offset(lastX, ptY(normalizedValues.lastIndex))
                            drawCircle(
                                color = cardBg,
                                radius = 4.5.dp.toPx(),
                                center = endPt
                            )
                            drawCircle(
                                color = accentColor,
                                radius = 4.5.dp.toPx(),
                                center = endPt,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }

                    // Floating pill badge hovering right above the curve endpoint
                    if (normalizedValues.isNotEmpty()) {
                        val badgeWApproxPx = with(density) { 58.dp.toPx() }
                        val badgeX = (endXPx - badgeWApproxPx * 0.5f)
                            .coerceIn(0f, (plotWidthPx - badgeWApproxPx).coerceAtLeast(0f))
                        val badgeY = (endYPx - with(density) { 34.dp.toPx() })
                            .coerceIn(0f, (plotHeightPx - with(density) { 26.dp.toPx() }).coerceAtLeast(0f))
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(badgeX.roundToInt(), badgeY.roundToInt()) }
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeBg)
                                .border(0.6.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = endpointBadgeText,
                                color = colors.labelPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Right-aligned Y-Axis
                Column(
                    modifier = Modifier
                        .width(yAxisWidthDp)
                        .fillMaxHeight()
                        .padding(start = 8.dp, top = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    yLabelsTopToBottom.forEach { lbl ->
                        Text(
                            text = lbl,
                            color = colors.labelSecondary,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ChartDayXAxis(
                daysInMonth = daysInMonth,
                plotWidth = plotWidthDp,
                labelColor = colors.labelSecondary,
            )
        }
    }
}

@Composable
private fun ChartDayXAxis(
    daysInMonth: Int,
    plotWidth: androidx.compose.ui.unit.Dp,
    labelColor: Color,
) {
    val ticks = remember(daysInMonth) {
        listOf(1, 5, 9, 13, 17, 21, 25, 29).filter { it <= daysInMonth }
    }
    Row(
        modifier = Modifier.width(plotWidth),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        ticks.forEach { day ->
            Text(
                text = day.toString(),
                color = labelColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun StatsRecordsListSection(
    books: List<BookEntity>,
    dailyReadings: List<DailyReadingEntity>,
    dailyBookReadings: List<DailyBookReadingEntity>,
    cardBg: Color,
    cardBorder: Color,
    accentColor: Color,
    onOpenBook: (BookEntity) -> Unit,
) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val bookLookup = remember(books) { books.associateBy { it.id } }

    // Aggregate per-book total reading time & words
    data class BookReadingAgg(
        val bookId: String,
        val title: String,
        val colorArgb: Int,
        val totalSeconds: Int,
        val totalWords: Int,
        val liveBook: BookEntity?,
    )
    val bookLeaderboard = remember(dailyBookReadings, bookLookup) {
        dailyBookReadings
            .groupBy { it.bookId }
            .map { (id, rows) ->
                val live = bookLookup[id]
                BookReadingAgg(
                    bookId = id,
                    title = live?.title ?: rows.first().bookTitle,
                    colorArgb = live?.dominantColorArgb ?: rows.first().coverColorArgb,
                    totalSeconds = rows.sumOf { it.secondsRead },
                    totalWords = rows.sumOf { it.wordsRead },
                    liveBook = live,
                )
            }
            .filter { it.totalSeconds > 0 || it.totalWords > 0 }
            .sortedByDescending { it.totalSeconds }
    }
    val activeDays = remember(dailyReadings) {
        dailyReadings.filter { it.secondsRead > 0 || it.wordsRead > 0 }.take(30)
    }
    val booksByDate = remember(dailyBookReadings) {
        dailyBookReadings.groupBy { it.dateKey }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Card 1: Per-book duration ranking
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(cardBg)
                .border(0.7.dp, cardBorder, shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "书籍阅读时长排行",
                color = colors.labelPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            if (bookLeaderboard.isEmpty()) {
                Text(
                    text = "开始阅读图书后，这里会自动统计每本书的阅读时长与字数。",
                    color = colors.labelSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            } else {
                val maxBookSec = bookLeaderboard.maxOf { it.totalSeconds }.coerceAtLeast(1)
                bookLeaderboard.forEachIndexed { idx, item ->
                    val ratio = (item.totalSeconds.toFloat() / maxBookSec.toFloat()).coerceIn(0.05f, 1f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (item.liveBook != null) Modifier.clickable { onOpenBook(item.liveBook) }
                                else Modifier
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (item.liveBook != null) {
                            BookCoverView(
                                book = item.liveBook,
                                cornerRadius = 6.dp,
                                modifier = Modifier.size(width = 38.dp, height = 54.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(width = 38.dp, height = 54.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(item.colorArgb))
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    color = colors.labelPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formatHumanDuration(item.totalSeconds),
                                    color = accentColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(accentColor)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (item.totalWords > 0) "累计阅读 ${formatWordCountShort(item.totalWords)}" else "按阅读时长记录",
                                    color = colors.labelSecondary,
                                    fontSize = 12.sp
                                )
                                item.liveBook?.let { b ->
                                    Text(
                                        text = if (b.isFinished) "已读完" else "${b.progressPercent}%",
                                        color = colors.labelTertiary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                    if (idx < bookLeaderboard.lastIndex) {
                        HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                }
            }
        }

        // Card 2: Chronological Daily Log
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(cardBg)
                .border(0.7.dp, cardBorder, shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "近期每日记录",
                color = colors.labelPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            if (activeDays.isEmpty()) {
                Text(
                    text = "暂无阅读记录。",
                    color = colors.labelSecondary,
                    fontSize = 14.sp
                )
            } else {
                activeDays.forEachIndexed { idx, day ->
                    val dayBooks = booksByDate[day.dateKey].orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = day.dateKey,
                                color = colors.labelPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = buildString {
                                    append(formatHumanDuration(day.secondsRead))
                                    if (day.wordsRead > 0) append(" · ${formatWordCountShort(day.wordsRead)}")
                                },
                                color = colors.labelSecondary,
                                fontSize = 13.sp
                            )
                        }
                        if (dayBooks.isNotEmpty()) {
                            Text(
                                text = dayBooks.joinToString("、") { b ->
                                    val title = bookLookup[b.bookId]?.title ?: b.bookTitle
                                    "《$title》"
                                },
                                color = colors.labelTertiary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (idx < activeDays.lastIndex) {
                        HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

private data class DurationAxisScale(
    val maxSeconds: Int,
    val labelsTopToBottom: List<String>,
)

private fun computeDurationAxisScale(maxSeconds: Int): DurationAxisScale {
    val maxHours = maxSeconds / 3600f
    // Use neat 3-step hour ticks (0, step, 2*step, 3*step 小时) matching reference screenshots (0.05 / 0.1 / 0.15 小时, 0.1 / 0.2 / 0.3 小时)
    val niceHourCeils = listOf(0.15f, 0.30f, 0.60f, 0.90f, 1.5f, 3.0f, 4.5f, 6.0f, 9.0f, 12.0f, 18.0f, 24.0f, 36.0f, 60.0f)
    val chosenMaxHours = niceHourCeils.firstOrNull { it >= maxHours * 1.12f }
        ?: (ceil(maxHours / 3f).coerceAtLeast(1f) * 3f)
    val step = chosenMaxHours / 3f
    fun fmtHr(v: Float): String {
        val rounded = (v * 100f).roundToInt() / 100f
        return when {
            rounded == 0f -> "0"
            rounded == rounded.toInt().toFloat() -> "${rounded.toInt()}"
            (rounded * 10f).roundToInt() / 10f == rounded -> String.format(Locale.US, "%.1f", rounded)
            else -> String.format(Locale.US, "%.2f", rounded)
        }
    }
    return DurationAxisScale(
        maxSeconds = max(1, (chosenMaxHours * 3600f).roundToInt()),
        labelsTopToBottom = listOf(
            "${fmtHr(chosenMaxHours)} 小时",
            fmtHr(step * 2f),
            fmtHr(step),
            "0"
        )
    )
}

private data class WordsAxisScale(
    val maxWords: Int,
    val labelsTopToBottom: List<String>,
)

private fun computeWordsAxisScale(maxWords: Int): WordsAxisScale {
    if (maxWords <= 0) {
        return WordsAxisScale(
            maxWords = 4,
            labelsTopToBottom = listOf("4 字", "3", "2", "1", "0")
        )
    }
    val niceCeils = listOf(400, 800, 1_200, 2_000, 4_000, 8_000, 12_000, 20_000, 40_000, 80_000, 120_000, 200_000, 400_000, 800_000, 1_200_000)
    val ceilVal = niceCeils.firstOrNull { it >= (maxWords * 1.15f).roundToInt() }
        ?: (ceil(maxWords / 40_000f).toInt().coerceAtLeast(1) * 40_000)
    val step = ceilVal / 4
    return if (ceilVal >= 40_000) {
        fun fmtW(v: Int): String {
            val w = v / 10_000f
            return if (w == w.toInt().toFloat()) "${w.toInt()}" else String.format(Locale.US, "%.1f", w)
        }
        WordsAxisScale(
            maxWords = ceilVal,
            labelsTopToBottom = listOf("${fmtW(ceilVal)} 万字", fmtW(step * 3), fmtW(step * 2), fmtW(step), "0")
        )
    } else {
        WordsAxisScale(
            maxWords = ceilVal,
            labelsTopToBottom = listOf("$ceilVal 字", "${step * 3}", "${step * 2}", "$step", "0")
        )
    }
}

private fun formatHumanDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return when {
        h > 0 && m > 0 -> "${h} 时 ${m} 分"
        h > 0 -> "${h} 小时"
        m > 0 && s > 0 -> "${m} 分 ${s} 秒"
        m > 0 -> "${m} 分"
        else -> "${s} 秒"
    }
}

private fun formatCompactDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    return when {
        h > 0 && m > 0 -> "${h}时${m}分"
        h > 0 -> "${h}小时"
        m > 0 -> "${m} 分"
        safe > 0 -> "${safe} 秒"
        else -> "0 分"
    }
}

private fun splitWordCountParts(words: Int): Pair<String, String> {
    val safe = words.coerceAtLeast(0)
    return if (safe >= 10_000) {
        String.format(Locale.US, "%.1f", safe / 10_000f) to "万字"
    } else {
        String.format(Locale.US, "%,d", safe) to "字"
    }
}

private fun formatWordCountShort(words: Int): String {
    val (n, u) = splitWordCountParts(words)
    return "$n $u"
}
