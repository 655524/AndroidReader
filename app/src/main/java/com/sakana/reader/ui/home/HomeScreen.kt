package com.sakana.reader.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.kyant.backdrop.Backdrop
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.LiquidGlassAnchoredMorphPopover
import com.sakana.reader.ui.components.AnimatedLiquidDotsIcon
import com.sakana.reader.ui.components.LocalActiveBookActionId
import com.sakana.reader.ui.components.MorphIconMotion
import com.sakana.reader.ui.components.SquircleShape
import com.sakana.reader.ui.components.morphTriggerVisibility
import com.sakana.reader.ui.components.toAnchorBoundsPx
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.model.AppearanceMode
import com.sakana.reader.data.model.CustomFontItem
import com.sakana.reader.data.model.DayStreakStatus
import com.sakana.reader.data.model.ReaderSettings
import com.sakana.reader.data.model.ReadingStatsSummary
import com.sakana.reader.data.model.normalizeTapZones
import com.sakana.reader.ui.components.BookCoverSnapshotBounds
import com.sakana.reader.ui.components.BookCoverView
import com.sakana.reader.ui.components.LiquidGlassCircleButton
import com.sakana.reader.ui.components.LiquidGlassSegmentedControl
import com.sakana.reader.ui.components.LocalBookCoverBoundsRegistry
import com.sakana.reader.ui.components.LocalStableStatusBarTop
import com.sakana.reader.ui.components.rememberAdaptiveCoverCardColors
import com.sakana.reader.ui.components.rememberApplePressScale
import com.sakana.reader.ui.components.rememberApplePressScaleState
import com.sakana.reader.ui.reader.CustomHighlightMiniDotsBadge
import com.sakana.reader.ui.reader.TapZonesMiniGridBadge
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun HomeScreen(
    books: List<BookEntity>,
    stats: ReadingStatsSummary,
    onOpenBook: (BookEntity) -> Unit,
    onBookMoreClick: (BookEntity, AnchorBoundsPx) -> Unit,
    onOpenSettingsClick: (AnchorBoundsPx?) -> Unit,
    onImportBooksClick: () -> Unit,
    onImportGuideClick: () -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onResetTodayReadingTime: () -> Unit,
    onUpdateYearlyGoal: (Int) -> Unit,
    onGoToLibrary: () -> Unit,
    onDarkButtonBoundsChanged: (topY: Float, bottomY: Float) -> Unit = { _, _ -> },
    isSettingsExpanded: Boolean = false,
) {
    val colors = ReaderTheme.colors
    val spacing = ReaderTheme.spacing
    val typography = ReaderTheme.typography
    val layout = ReaderTheme.layout
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showDailyGoalDialog by remember { mutableStateOf(false) }
    var showYearlyGoalDialog by remember { mutableStateOf(false) }
    var showStreakDialog by remember { mutableStateOf(false) }

    val openedBooks = remember(books) {
        books.filter { it.lastOpenedAt > 0L }.sortedByDescending { it.lastOpenedAt }
    }
    val continueBooks = remember(books, openedBooks) {
        val active = openedBooks.filter { !it.isFinished }
        if (active.isNotEmpty()) active.take(6) else books.take(6)
    }
    val previouslyReadBooks = remember(books, openedBooks, continueBooks) {
        val topTwoIds = continueBooks.take(2).map { it.id }.toSet()
        val olderOpened = openedBooks.filter { it.id !in topTwoIds }
        if (olderOpened.isNotEmpty()) {
            olderOpened.take(10)
        } else {
            val primaryId = continueBooks.firstOrNull()?.id
            val otherOpened = openedBooks.filter { it.id != primaryId }
            if (otherOpened.isNotEmpty()) {
                otherOpened.take(10)
            } else {
                books.filter { it.id != primaryId }.take(10)
            }
        }
    }
    val wantToReadBooks = remember(books) {
        books.filter { it.isWantToRead }
    }
    val finishedThisYearBooks = remember(books) {
        val year = LocalDate.now().year
        books.filter { it.isFinished && (it.finishedYear == year || it.finishedYear == null) }
            .sortedByDescending { it.finishedAt ?: it.lastOpenedAt }
    }
    val primaryContinueBook = continueBooks.firstOrNull() ?: books.firstOrNull()

    val liveStatusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stableStatusBarTop = LocalStableStatusBarTop.current
    val statusBarTop = if (stableStatusBarTop > 0.dp) stableStatusBarTop else liveStatusBarTop
    // Unified Apple Books surface palette with smooth dark/light color melt
    val homePrimarySurface by animateColorAsState(
        targetValue = if (colors.isDark) Color(0xFF000000) else Color(0xFFFFFFFF),
        animationSpec = tween(300),
        label = "home_primary_surface"
    )
    val previouslyReadBandBg by animateColorAsState(
        targetValue = if (colors.isDark) Color(0xFF141416) else Color(0xFFF3F3F7),
        animationSpec = tween(300),
        label = "home_prev_band_bg"
    )

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(homePrimarySurface),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        // Unified Top Block: Status Bar Inset + "主页" Header + "继续阅读" (zero seam, zero color difference!)
        item(key = "header_and_continue") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(homePrimarySurface)
                    .padding(top = statusBarTop)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = layout.maxContentWidth)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = layout.margin, vertical = spacing.space150),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "主页",
                        color = colors.labelPrimary,
                        style = typography.largeTitleEmphasized,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space100)
                    ) {
                        MiniReadingGoalRing(
                            todayMinutes = stats.todaySeconds / 60,
                            goalMinutes = stats.dailyGoalMinutes,
                            onClick = {
                                scope.launch { listState.animateScrollToItem(index = 2) }
                            }
                        )
                        var settingsAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
                        LiquidGlassCircleButton(
                            backdrop = null,
                            icon = Icons.Rounded.Settings,
                            contentDescription = "应用设置",
                            onClick = { onOpenSettingsClick(settingsAnchor) },
                            size = 40.dp,
                            iconSize = spacing.iconMd,
                            modifier = Modifier
                                .morphTriggerVisibility(isSettingsExpanded, MorphIconMotion.PillPress)
                                .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                settingsAnchor = AnchorBoundsPx(
                                    left = pos.x,
                                    top = pos.y,
                                    width = coords.size.width.toFloat(),
                                    height = coords.size.height.toFloat(),
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.space100))

                Column(
                    modifier = Modifier
                        .widthIn(max = layout.maxContentWidth)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "继续阅读",
                        color = colors.labelPrimary,
                        style = typography.title2Emphasized,
                        modifier = Modifier.padding(horizontal = layout.margin)
                    )
                    Spacer(modifier = Modifier.height(spacing.space150))

                    if (continueBooks.isEmpty()) {
                        EmptyHomeImportCard(
                            onImportBooks = onImportBooksClick,
                            onImportGuide = onImportGuideClick,
                            modifier = Modifier.padding(horizontal = layout.margin)
                        )
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = layout.margin),
                            horizontalArrangement = Arrangement.spacedBy(spacing.space150)
                        ) {
                            items(continueBooks, key = { it.id }) { book ->
                                ContinueReadingCard(
                                    book = book,
                                    onClick = { onOpenBook(book) },
                                    onMoreClick = { origin -> onBookMoreClick(book, origin) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 2: 之前读过 > (Always shown below 继续阅读 on a softly contrasted band, matching Screenshot 2!)
        item(key = "previously_read") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(previouslyReadBandBg)
                    .padding(top = spacing.space200, bottom = spacing.space300)
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = layout.maxContentWidth)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouchTarget)
                            .clickable(onClick = onGoToLibrary)
                            .padding(horizontal = layout.margin),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "之前读过",
                            color = colors.labelPrimary,
                            style = typography.title2Emphasized,
                        )
                        Spacer(modifier = Modifier.width(spacing.space025))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(spacing.iconLg)
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.space150))

                    if (previouslyReadBooks.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = layout.margin),
                            horizontalArrangement = Arrangement.spacedBy(spacing.space150)
                        ) {
                            items(previouslyReadBooks, key = { "prev_${it.id}" }) { book ->
                                PreviouslyReadCard(
                                    book = book,
                                    onClick = { onOpenBook(book) },
                                    onMoreClick = { origin -> onBookMoreClick(book, origin) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    } else {
                        EmptyPreviouslyReadCard(
                            onClick = if (books.isEmpty()) onImportBooksClick else onGoToLibrary,
                            hasAnyBook = books.isNotEmpty(),
                            modifier = Modifier.padding(horizontal = layout.margin)
                        )
                    }
                }
            }
        }

        // Section 2.5: 想读清单 (shown when user has added books to Want to Read)
        if (wantToReadBooks.isNotEmpty()) {
            item(key = "want_to_read") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(homePrimarySurface)
                        .padding(top = spacing.space300, bottom = spacing.space100)
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = layout.maxContentWidth)
                            .fillMaxWidth()
                            .align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "想读清单",
                            color = colors.labelPrimary,
                            style = typography.title3Emphasized,
                            modifier = Modifier.padding(horizontal = layout.margin)
                        )
                        Spacer(modifier = Modifier.height(spacing.space150))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = layout.margin),
                            horizontalArrangement = Arrangement.spacedBy(spacing.space150)
                        ) {
                        items(wantToReadBooks, key = { "want_${it.id}" }) { book ->
                            val wantRegistry = LocalBookCoverBoundsRegistry.current
                            var wantCoverBounds by remember { mutableStateOf<BookCoverSnapshotBounds?>(null) }
                            val wantInteraction = remember { MutableInteractionSource() }
                            val wantScale = rememberApplePressScale(wantInteraction, pressedScale = 0.95f)
                            Column(
                                modifier = Modifier
                                    .animateItem()
                                    .width(96.dp)
                                    .graphicsLayer {
                                        scaleX = wantScale
                                        scaleY = wantScale
                                    }
                                    .clickable(
                                        interactionSource = wantInteraction,
                                        indication = null
                                    ) {
                                        wantRegistry?.pinClickOrigin(book.id, wantCoverBounds)
                                        onOpenBook(book)
                                    }
                            ) {
                                BookCoverView(
                                    book = book,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.68f),
                                    cornerRadius = 6.dp,
                                    transitionPriority = 1,
                                    onBoundsMeasured = { wantCoverBounds = it },
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = book.title,
                                    color = colors.labelPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    }
                }
            }
        }

        // Section 3: 阅读目标 (Matches Screenshot 3 bottom + Screenshot 1 full layout)
        item(key = "reading_goals") {
            ReadingGoalsSection(
                stats = stats,
                primaryContinueBook = primaryContinueBook,
                finishedThisYearBooks = finishedThisYearBooks,
                onContinueClick = {
                    if (primaryContinueBook != null) onOpenBook(primaryContinueBook) else onImportBooksClick()
                },
                onEditDailyGoal = { showDailyGoalDialog = true },
                onEditYearlyGoal = { showYearlyGoalDialog = true },
                onOpenStreakInfo = { showStreakDialog = true },
                onOpenBook = onOpenBook,
                onDarkButtonBoundsChanged = onDarkButtonBoundsChanged,
            )
        }
    }

    if (showDailyGoalDialog) {
        GoalNumberPickerDialog(
            title = "每日阅读目标",
            subtitle = "设置每天希望坚持阅读的分钟数",
            initialValue = stats.dailyGoalMinutes,
            unit = "分钟",
            minVal = 5,
            maxVal = 240,
            step = 5,
            presets = listOf(10, 15, 30, 45, 60),
            secondaryActionLabel = if (stats.todaySeconds > 0) "重置今日计时" else null,
            onSecondaryAction = {
                onResetTodayReadingTime()
                showDailyGoalDialog = false
            },
            onDismiss = { showDailyGoalDialog = false },
            onConfirm = {
                onUpdateDailyGoal(it)
                showDailyGoalDialog = false
            }
        )
    }

    if (showYearlyGoalDialog) {
        GoalNumberPickerDialog(
            title = "年度阅读本数目标",
            subtitle = "设置今年计划读完的图书数量",
            initialValue = stats.yearlyBookGoal,
            unit = "本",
            minVal = 1,
            maxVal = 200,
            step = 1,
            presets = listOf(3, 6, 12, 24, 50),
            onDismiss = { showYearlyGoalDialog = false },
            onConfirm = {
                onUpdateYearlyGoal(it)
                showYearlyGoalDialog = false
            }
        )
    }

    if (showStreakDialog) {
        AlertDialog(
            onDismissRequest = { showStreakDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("连续阅读记录", color = colors.labelPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "当前连续达标：${stats.currentStreakDays} 天",
                        color = colors.accentBlue,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "历史最长连续：${stats.longestStreakDays} 天",
                        color = colors.labelPrimary,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "今日已阅读：${formatMinutesSeconds(stats.todaySeconds)} / 目标 ${stats.dailyGoalMinutes} 分钟",
                        color = colors.labelSecondary,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "保持每日阅读达到设定时长，即可点亮本周圆环并延续连续记录。",
                        color = colors.labelTertiary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showStreakDialog = false }) {
                    Text("好的", color = colors.accentBlue)
                }
            }
        )
    }
}

@Composable
private fun MiniReadingGoalRing(
    todayMinutes: Int,
    goalMinutes: Int,
    onClick: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val spacing = ReaderTheme.spacing
    val progress = (todayMinutes.toFloat() / goalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedRingProgressState = animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "mini_ring_progress"
    )
    val ringInteraction = remember { MutableInteractionSource() }
    val ringScaleState = rememberApplePressScaleState(ringInteraction, pressedScale = 0.92f)
    Box(
        modifier = Modifier
            .size(spacing.minTouchTarget)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "今日已阅读 $todayMinutes 分钟，目标 $goalMinutes 分钟，点击跳转阅读目标"
            }
            .clickable(interactionSource = ringInteraction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .graphicsLayer {
                    val s = ringScaleState.value
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .background(colors.cardSurface),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                drawArc(
                    color = colors.ringTrack,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                val ringProgress = animatedRingProgressState.value
                if (ringProgress > 0f) {
                    drawArc(
                        color = colors.accentBlue,
                        startAngle = -90f,
                        sweepAngle = 360f * ringProgress,
                        useCenter = false,
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = todayMinutes.toString(),
                color = colors.accentBlue,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ContinueReadingCard(
    book: BookEntity,
    onClick: () -> Unit,
    onMoreClick: (AnchorBoundsPx) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val registry = LocalBookCoverBoundsRegistry.current
    var coverBounds by remember { mutableStateOf<BookCoverSnapshotBounds?>(null) }
    var moreAnchor by remember { mutableStateOf(AnchorBoundsPx(0f, 0f, 96f, 96f)) }
    val (cardStart, cardEnd) = rememberAdaptiveCoverCardColors(book, colors.isDark)
    val cardShape = remember { SquircleShape(cornerRadius = 22.dp, cornerSmoothing = 0.65f) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberApplePressScale(interactionSource, pressedScale = 0.97f)

    Row(
        modifier = modifier
            .width(304.dp)
            .height(118.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = if (colors.isDark) 4.dp else 7.dp,
                shape = cardShape,
                ambientColor = cardStart.copy(alpha = 0.28f),
                spotColor = cardEnd.copy(alpha = 0.30f),
            )
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(cardStart, cardEnd)
                )
            )
            .border(
                0.7.dp,
                Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.20f),
                cardShape
            )
            .clickable(interactionSource = interactionSource, indication = null) {
                registry?.pinClickOrigin(book.id, coverBounds)
                onClick()
            }
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCoverView(
            book = book,
            modifier = Modifier
                .padding(vertical = 14.dp)
                .width(62.dp)
                .aspectRatio(0.68f),
            cornerRadius = 5.dp,
            transitionPriority = 3,
            onBoundsMeasured = { coverBounds = it },
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = book.title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = book.author,
                color = Color.White.copy(alpha = 0.86f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "${if (book.format == "PDF") "PDF" else "图书"} · ${book.progressPercent}%",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        val moreInteraction = remember { MutableInteractionSource() }
        val moreScale = rememberApplePressScale(moreInteraction, pressedScale = 0.84f)
        Box(
            modifier = Modifier
                .width(56.dp)
                .fillMaxHeight()
                .clickable(interactionSource = moreInteraction, indication = null) { onMoreClick(moreAnchor) },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer {
                        scaleX = moreScale
                        scaleY = moreScale
                    }
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        moreAnchor = AnchorBoundsPx(
                            left = pos.x,
                            top = pos.y,
                            width = coords.size.width.toFloat(),
                            height = coords.size.height.toFloat(),
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                AnimatedLiquidDotsIcon(
                    expanded = LocalActiveBookActionId.current == book.id,
                    tint = Color.White.copy(alpha = 0.92f),
                )
            }
        }
    }
}

@Composable
private fun PreviouslyReadCard(
    book: BookEntity,
    onClick: () -> Unit,
    onMoreClick: (AnchorBoundsPx) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val registry = LocalBookCoverBoundsRegistry.current
    var coverBounds by remember { mutableStateOf<BookCoverSnapshotBounds?>(null) }
    var moreAnchor by remember { mutableStateOf(AnchorBoundsPx(0f, 0f, 96f, 96f)) }
    val cardShape = remember { SquircleShape(cornerRadius = 22.dp, cornerSmoothing = 0.65f) }
    val cardBg by animateColorAsState(
        targetValue = if (colors.isDark) Color(0xFF202024) else Color(0xFFFFFFFF),
        animationSpec = tween(260),
        label = "prev_card_bg"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberApplePressScale(interactionSource, pressedScale = 0.97f)
    Row(
        modifier = modifier
            .width(300.dp)
            .height(106.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = if (colors.isDark) 2.dp else 6.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.10f),
            )
            .clip(cardShape)
            .background(cardBg)
            .border(
                0.6.dp,
                if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                cardShape
            )
            .clickable(interactionSource = interactionSource, indication = null) {
                registry?.pinClickOrigin(book.id, coverBounds)
                onClick()
            }
            .padding(start = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCoverView(
            book = book,
            modifier = Modifier
                .padding(vertical = 13.dp)
                .width(54.dp)
                .aspectRatio(0.68f),
            cornerRadius = 5.dp,
            transitionPriority = 2,
            onBoundsMeasured = { coverBounds = it },
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 13.dp)
        ) {
            Text(
                text = book.title,
                color = colors.labelPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = book.author,
                color = colors.labelSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${if (book.format == "PDF") "PDF" else "图书"} · ${book.progressPercent}%",
                color = colors.labelTertiary,
                fontSize = 12.sp,
            )
        }
        val prevMoreInteraction = remember { MutableInteractionSource() }
        val prevMoreScale = rememberApplePressScale(prevMoreInteraction, pressedScale = 0.84f)
        Box(
            modifier = Modifier
                .width(54.dp)
                .fillMaxHeight()
                .clickable(interactionSource = prevMoreInteraction, indication = null) { onMoreClick(moreAnchor) },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer {
                        scaleX = prevMoreScale
                        scaleY = prevMoreScale
                    }
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        moreAnchor = AnchorBoundsPx(
                            left = pos.x,
                            top = pos.y,
                            width = coords.size.width.toFloat(),
                            height = coords.size.height.toFloat(),
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                AnimatedLiquidDotsIcon(
                    expanded = LocalActiveBookActionId.current == book.id,
                    tint = colors.labelSecondary,
                )
            }
        }
    }
}

@Composable
private fun EmptyPreviouslyReadCard(
    hasAnyBook: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val cardShape = remember { SquircleShape(cornerRadius = 22.dp, cornerSmoothing = 0.65f) }
    val cardBg = if (colors.isDark) Color(0xFF202024) else Color(0xFFFFFFFF)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .shadow(
                elevation = if (colors.isDark) 2.dp else 5.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = 0.07f),
                spotColor = Color.Black.copy(alpha = 0.09f),
            )
            .clip(cardShape)
            .background(cardBg)
            .border(
                0.6.dp,
                if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                cardShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (colors.isDark) Color(0xFF2C2C30) else Color(0xFFF2F2F7)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = null,
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = if (hasAnyBook) "暂无更多历史阅读" else "还没有阅读记录",
                    color = colors.labelPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (hasAnyBook) "阅读更多图书后，之前读过的书将显示在这里" else "导入并开始阅读图书后将在此呈现",
                    color = colors.labelSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.labelTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun EmptyHomeImportCard(
    onImportBooks: () -> Unit,
    onImportGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val cardShape = remember { SquircleShape(cornerRadius = 22.dp, cornerSmoothing = 0.65f) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.cardSurface)
            .border(0.7.dp, colors.divider, cardShape)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoStories,
            contentDescription = null,
            tint = colors.labelSecondary,
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "开启离线沉浸阅读",
            color = colors.labelPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "支持导入本地流式/固定版式 EPUB 与 PDF 文档",
            color = colors.labelSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accentBlue)
                    .clickable(onClick = onImportBooks)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text("导入图书", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.elevatedSurface)
                    .clickable(onClick = onImportGuide)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text("添加示例指南", color = colors.labelPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ReadingGoalsSection(
    stats: ReadingStatsSummary,
    primaryContinueBook: BookEntity?,
    finishedThisYearBooks: List<BookEntity>,
    onContinueClick: () -> Unit,
    onEditDailyGoal: () -> Unit,
    onEditYearlyGoal: () -> Unit,
    onOpenStreakInfo: () -> Unit,
    onOpenBook: (BookEntity) -> Unit,
    onDarkButtonBoundsChanged: (topY: Float, bottomY: Float) -> Unit = { _, _ -> },
) {
    val colors = ReaderTheme.colors
    val spacing = ReaderTheme.spacing
    val typography = ReaderTheme.typography
    val layout = ReaderTheme.layout
    val targetFraction = (stats.todaySeconds.toFloat() / (stats.dailyGoalMinutes * 60).coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedSweepState = animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "goal_arc_sweep"
    )

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
    Column(
        modifier = Modifier
            .widthIn(max = layout.maxContentWidth)
            .fillMaxWidth()
            .padding(top = spacing.space400, start = layout.margin, end = layout.margin),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "阅读目标",
            color = colors.labelPrimary,
            style = typography.title2Emphasized,
        )
        Spacer(modifier = Modifier.height(spacing.space100))
        Text(
            text = "坚持每天阅读，提升你的数据，以激励你读完更多图书。",
            color = colors.labelSecondary,
            style = typography.subhead,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = spacing.space150)
        )

        Spacer(modifier = Modifier.height(spacing.space300))

        // Giant Semi-Open Reading Progress Arc (matches Screenshot 1 & 3)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(290.dp)
                    .padding(top = 12.dp)
            ) {
                val strokeWidth = 10.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.width - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val startAngle = 175f
                val totalSweep = 190f

                drawArc(
                    color = colors.ringTrack,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                if (animatedSweepState.value > 0.002f) {
                    drawArc(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                colors.accentBlue,
                                Color(0xFF47B5FF),
                                Color(0xFF30D158).takeIf { targetFraction >= 1f } ?: colors.accentBlue
                            )
                        ),
                        startAngle = startAngle,
                        sweepAngle = totalSweep * animatedSweepState.value,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 34.dp)
            ) {
                Text(
                    text = if (targetFraction >= 1f) "今日阅读目标已达成" else "今日阅读进度",
                    color = if (targetFraction >= 1f) colors.accentBlue else colors.labelPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatMinutesSeconds(stats.todaySeconds),
                    color = colors.labelPrimary,
                    fontSize = 62.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onEditDailyGoal)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "(目标 ${stats.dailyGoalMinutes} 分钟)",
                        color = colors.labelSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "编辑每日目标",
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Pill CTA Button: Solid Black in Light Mode, Bright Gray (#3E3E42) in Dark Mode (matches Apple Books!)
        val ctaBg by animateColorAsState(
            targetValue = if (colors.isDark) Color(0xFF3E3E42) else Color(0xFF000000),
            animationSpec = tween(280),
            label = "cta_bg_anim"
        )
        val ctaInteraction = remember { MutableInteractionSource() }
        val ctaScale = rememberApplePressScale(ctaInteraction, pressedScale = 0.972f)
        DisposableEffect(Unit) {
            onDispose { onDarkButtonBoundsChanged(0f, 0f) }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    onDarkButtonBoundsChanged(pos.y, pos.y + coords.size.height.toFloat())
                }
                .graphicsLayer {
                    scaleX = ctaScale
                    scaleY = ctaScale
                }
                .clip(CircleShape)
                .background(ctaBg)
                .then(
                    if (colors.isDark) {
                        Modifier.border(0.7.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clickable(interactionSource = ctaInteraction, indication = null, onClick = onContinueClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (primaryContinueBook != null) "继续阅读" else "导入第一本图书",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (primaryContinueBook != null) {
                    Text(
                        text = primaryContinueBook.title,
                        color = Color.White.copy(alpha = 0.74f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // 7-day Streak Bubbles (周日 .. 周六, matches Screenshot 1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            stats.weekDays.forEach { day ->
                StreakDayBubble(day = day)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenStreakInfo)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (stats.currentStreakDays > 0) {
                        "已连续阅读 ${stats.currentStreakDays} 天"
                    } else {
                        "开启连续阅读新记录"
                    },
                    color = colors.labelPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.labelTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (stats.longestStreakDays > 0) {
                    "历史最长连续 ${stats.longestStreakDays} 天 · 每天阅读，创造新记录。"
                } else {
                    "每天阅读，创造新记录。"
                },
                color = colors.labelSecondary,
                fontSize = 13.sp
            )
        }

        Spacer(modifier = Modifier.height(34.dp))

        // Yearly Books Read Shelf (matches Screenshot 1 bottom "今年读过的图书")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "今年读过的图书",
                color = colors.labelPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        val slotCount = maxOf(stats.yearlyBookGoal, finishedThisYearBooks.size)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(slotCount, key = { it }) { idx ->
                val finishedBook = finishedThisYearBooks.getOrNull(idx)
                if (finishedBook != null) {
                    BookCoverView(
                        book = finishedBook,
                        modifier = Modifier
                            .width(104.dp)
                            .aspectRatio(0.68f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenBook(finishedBook) },
                        cornerRadius = 8.dp,
                        showFinishedBadge = true,
                    )
                } else {
                    // Numbered placeholder slot matching Screenshot 1 ("3")
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .aspectRatio(0.68f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.bookPlaceholder)
                            .clickable(onClick = onEditYearlyGoal),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${idx + 1}",
                            color = colors.labelTertiary.copy(alpha = 0.7f),
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val remaining = (stats.yearlyBookGoal - finishedThisYearBooks.size).coerceAtLeast(0)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onEditYearlyGoal)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (remaining > 0) {
                        "再读 $remaining 本图书即可达成目标"
                    } else {
                        "已达成今年 ${stats.yearlyBookGoal} 本阅读目标"
                    },
                    color = colors.labelPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "编辑年度目标",
                    tint = colors.labelTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "继续阅读！",
                color = colors.labelSecondary,
                fontSize = 13.sp
            )
        }
    }
    }
}

@Composable
private fun StreakDayBubble(day: DayStreakStatus) {
    val colors = ReaderTheme.colors
    val bgColor = when {
        day.goalMet -> colors.accentBlue
        day.isFuture -> Color.Transparent
        else -> colors.streakUnfilled
    }
    val borderColor = when {
        day.goalMet -> Color.Transparent
        day.isToday -> colors.labelPrimary.copy(alpha = 0.65f)
        day.isFuture -> colors.divider
        else -> Color.Transparent
    }
    val textColor = when {
        day.goalMet -> Color.White
        day.isFuture -> colors.labelTertiary
        else -> colors.labelPrimary.copy(alpha = 0.85f)
    }

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.2.dp, borderColor, CircleShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.dayLabel,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun GoalNumberPickerDialog(
    title: String,
    subtitle: String,
    initialValue: Int,
    unit: String,
    minVal: Int,
    maxVal: Int,
    step: Int,
    presets: List<Int>,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val colors = ReaderTheme.colors
    var value by remember { mutableIntStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        title = {
            Column {
                Text(title, color = colors.labelPrimary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, color = colors.labelSecondary, fontSize = 13.sp)
            }
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    IconButton(
                        onClick = { value = (value - step).coerceAtLeast(minVal) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.elevatedSurface)
                    ) {
                        Icon(Icons.Rounded.Remove, null, tint = colors.labelPrimary)
                    }
                    Text(
                        text = "$value $unit",
                        color = colors.labelPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { value = (value + step).coerceAtMost(maxVal) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.elevatedSurface)
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = colors.labelPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                val nearestPresetIdx = presets.indices.minByOrNull { kotlin.math.abs(presets[it] - value) } ?: 0
                LiquidGlassSegmentedControl(
                    items = presets.map { "$it" },
                    selectedIndex = nearestPresetIdx,
                    onSelect = { idx -> value = presets[idx] },
                    cornerRadius = ReaderTheme.radii.md,
                    fontSizeSp = 13f,
                    itemHeight = 36.dp,
                    accentPill = value in presets,
                )
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    TextButton(onClick = onSecondaryAction) {
                        Text(secondaryActionLabel, color = colors.destructiveRed, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) {
                Text("保存", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = colors.labelSecondary)
            }
        }
    )
}

@Composable
fun HomeSettingsSheet(
    visible: Boolean,
    anchorBounds: AnchorBoundsPx?,
    backdrop: Backdrop?,
    appThemeMode: AppearanceMode,
    reduceTransparency: Boolean = false,
    highContrast: Boolean = false,
    readerSettings: ReaderSettings,
    customFonts: List<CustomFontItem>,
    bookSourceCount: Int = 0,
    onDismiss: () -> Unit,
    onChangeAppTheme: (AppearanceMode) -> Unit,
    onChangeReduceTransparency: (Boolean) -> Unit = {},
    onChangeHighContrast: (Boolean) -> Unit = {},
    onUpdateReaderSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onOpenTapZoneEditor: (AnchorBoundsPx?) -> Unit,
    onOpenHighlightColorEditor: (AnchorBoundsPx?) -> Unit = {},
    onOpenBookSourceManager: (AnchorBoundsPx?) -> Unit = {},
    onOpenOnboarding: (AnchorBoundsPx?) -> Unit = {},
    onImportBooks: () -> Unit,
    onImportGuide: () -> Unit,
    onImportFont: () -> Unit,
    onDeleteFont: (CustomFontItem) -> Unit,
) {
    val colors = ReaderTheme.colors
    val spacing = ReaderTheme.spacing
    val radii = ReaderTheme.radii
    val typography = ReaderTheme.typography
    val layout = ReaderTheme.layout
    val glassChipBg = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f)
    val glassChipBorder = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)
    val glassDivider = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)

    LiquidGlassAnchoredMorphPopover(
        visible = visible,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = minOf(layout.dialogMaxWidth, 344.dp),
        expandedHeight = (620 + (if (readerSettings.volumeKeyPaging) 56 else 0) + (customFonts.size.coerceAtMost(3) * 48)).coerceAtMost(680).dp,
        expandedCornerRadius = radii.xxl,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(spacing.space200),
            verticalArrangement = Arrangement.spacedBy(spacing.space150)
        ) {
            Text(
                text = "偏好与外观",
                color = colors.labelPrimary,
                style = typography.title3Emphasized,
            )

            // App Theme selector (bidirectionally synced with Reader!)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.space100)) {
                Text("应用与阅读外观（全局同步）", color = colors.labelSecondary, style = typography.footnote)
                LiquidGlassSegmentedControl(
                    items = AppearanceMode.entries.map { it.label },
                    selectedIndex = AppearanceMode.entries.indexOf(appThemeMode).coerceAtLeast(0),
                    onSelect = { idx -> onChangeAppTheme(AppearanceMode.entries[idx]) },
                    cornerRadius = radii.md,
                    fontSizeSp = 12f,
                    accentPill = true,
                )
            }

            // Display & Accessibility degradation toggles (ALG-Library v1.2.0 spec)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.space100)) {
                Text("显示与无障碍", color = colors.labelSecondary, style = typography.footnote)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clip(RoundedCornerShape(radii.md))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(radii.md))
                        .toggleable(
                            value = reduceTransparency,
                            role = Role.Switch,
                            onValueChange = onChangeReduceTransparency,
                        )
                        .padding(horizontal = spacing.space150, vertical = spacing.space100),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space100),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LayersClear,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(spacing.iconMd)
                        )
                        Column {
                            Text("降低透明度", color = colors.labelPrimary, style = typography.subheadEmphasized)
                            Text(
                                text = "关闭实时玻璃折射，切换为高不透明稳固表面",
                                color = colors.labelSecondary,
                                style = typography.caption2,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(spacing.space100))
                    Switch(checked = reduceTransparency, onCheckedChange = null)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clip(RoundedCornerShape(radii.md))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(radii.md))
                        .toggleable(
                            value = highContrast,
                            role = Role.Switch,
                            onValueChange = onChangeHighContrast,
                        )
                        .padding(horizontal = spacing.space150, vertical = spacing.space100),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space100),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(spacing.iconMd)
                        )
                        Column {
                            Text("增强对比度", color = colors.labelPrimary, style = typography.subheadEmphasized)
                            Text(
                                text = "强化文字、分隔线与液态玻璃边框对比度",
                                color = colors.labelSecondary,
                                style = typography.caption2,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(spacing.space100))
                    Switch(checked = highContrast, onCheckedChange = null)
                }
            }

            HorizontalDivider(color = glassDivider, thickness = 0.6.dp)

            Row(horizontalArrangement = Arrangement.spacedBy(spacing.space100), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = spacing.minTouchTarget)
                        .clip(RoundedCornerShape(radii.lg))
                        .background(colors.accentBlue)
                        .clickable(onClick = onImportBooks)
                        .padding(horizontal = spacing.space150, vertical = spacing.space150),
                    contentAlignment = Alignment.Center
                ) {
                    Text("导入电子书 / PDF", color = colors.onAccent, style = typography.subheadEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = spacing.minTouchTarget)
                        .clip(RoundedCornerShape(radii.lg))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(radii.lg))
                        .clickable(onClick = onImportGuide)
                        .padding(horizontal = spacing.space150, vertical = spacing.space150),
                    contentAlignment = Alignment.Center
                ) {
                    Text("生成全格式样书", color = colors.labelPrimary, style = typography.subhead.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            HorizontalDivider(color = glassDivider, thickness = 0.6.dp)

            // Reading interaction controls: 9-zone tap editor + volume key paging
            var tapZoneArrowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var highlightArrowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var bookSourceArrowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var onboardingArrowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("阅读翻页控制", color = colors.labelSecondary, fontSize = 13.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(12.dp))
                        .onGloballyPositioned { tapZoneArrowCoords = it }
                        .clickable {
                            val anchor = tapZoneArrowCoords.toAnchorBoundsPx()
                            onOpenTapZoneEditor(anchor)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "自由指定各格翻页或呼出菜单",
                                color = colors.labelSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TapZonesMiniGridBadge(zones = normalizeTapZones(readerSettings.tapZones))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.labelTertiary,
                            modifier = Modifier
                                .size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouchTarget)
                        .clip(RoundedCornerShape(radii.md))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(radii.md))
                        .toggleable(
                            value = readerSettings.volumeKeyPaging,
                            role = Role.Switch,
                            onValueChange = { c -> onUpdateReaderSettings { it.copy(volumeKeyPaging = c) } },
                        )
                        .padding(horizontal = spacing.space150, vertical = spacing.space100),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("音量键翻页", color = colors.labelPrimary, style = typography.subheadEmphasized)
                        Text(
                            text = if (readerSettings.volumeKeyInvert) "音量+ 下一页 · 音量- 上一页" else "音量+ 上一页 · 音量- 下一页",
                            color = colors.labelSecondary,
                            style = typography.caption2,
                        )
                    }
                    Spacer(modifier = Modifier.width(spacing.space100))
                    Switch(
                        checked = readerSettings.volumeKeyPaging,
                        onCheckedChange = null,
                    )
                }

                AnimatedVisibility(
                    visible = readerSettings.volumeKeyPaging,
                    enter = expandVertically(tween(180)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouchTarget)
                            .clip(RoundedCornerShape(radii.md))
                            .background(glassChipBg)
                            .border(0.7.dp, glassChipBorder, RoundedCornerShape(radii.md))
                            .toggleable(
                                value = readerSettings.volumeKeyInvert,
                                role = Role.Switch,
                                onValueChange = { c -> onUpdateReaderSettings { it.copy(volumeKeyInvert = c) } },
                            )
                            .padding(horizontal = spacing.space150, vertical = spacing.space100),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("反转音量键方向", color = colors.labelPrimary, style = typography.subheadEmphasized)
                        Spacer(modifier = Modifier.width(spacing.space100))
                        Switch(
                            checked = readerSettings.volumeKeyInvert,
                            onCheckedChange = null,
                        )
                    }
                }

                // Custom Highlight Colors manager
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(12.dp))
                        .onGloballyPositioned { highlightArrowCoords = it }
                        .clickable {
                            val anchor = highlightArrowCoords.toAnchorBoundsPx()
                            onOpenHighlightColorEditor(anchor)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (readerSettings.customHighlightColors.isEmpty()) "调配专属荧光高亮与彩色下划线" else "已添加 ${readerSettings.customHighlightColors.size} 个自定义色",
                                color = colors.labelSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CustomHighlightMiniDotsBadge(customColors = readerSettings.customHighlightColors)
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.labelTertiary,
                            modifier = Modifier
                                .size(18.dp)
                        )
                    }
                }

                // Network Book Sources manager
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(12.dp))
                        .onGloballyPositioned { bookSourceArrowCoords = it }
                        .clickable {
                            val anchor = bookSourceArrowCoords.toAnchorBoundsPx()
                            onOpenBookSourceManager(anchor)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "网络书源管理",
                                color = colors.labelPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (bookSourceCount == 0) "网络导入 Legado 书源 JSON，打包 EPUB 离线读" else "已导入 $bookSourceCount 条书源 · 点击导入或管理",
                                color = colors.labelSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier
                            .size(18.dp)
                    )
                }

                // Replay Onboarding Walkthrough
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(12.dp))
                        .onGloballyPositioned { onboardingArrowCoords = it }
                        .clickable {
                            val anchor = onboardingArrowCoords.toAnchorBoundsPx()
                            onOpenOnboarding(anchor)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "查看新手引导",
                                color = colors.labelPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "打开内置教程书，实操体验翻页、排版与高亮",
                                color = colors.labelSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier
                            .size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = glassDivider, thickness = 0.6.dp)

            // Custom fonts manager
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("自定义离线字体 (TTF / OTF)", color = colors.labelSecondary, fontSize = 13.sp)
                    Row(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(CircleShape)
                            .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                            .clickable(onClick = onImportFont)
                            .padding(horizontal = spacing.space150, vertical = spacing.space050),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.FontDownload, null, tint = colors.accentBlueSoftText, modifier = Modifier.size(spacing.iconSm))
                        Spacer(modifier = Modifier.width(spacing.space050))
                        Text("导入字体", color = colors.accentBlueSoftText, style = typography.caption1Emphasized)
                    }
                }
                if (customFonts.isEmpty()) {
                    Text("暂未导入外部字体，当前可使用内置衬线/无衬线字体。", color = colors.labelSecondary, style = typography.caption1)
                } else {
                    customFonts.forEach { font ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget)
                                .clip(RoundedCornerShape(radii.md))
                                .background(glassChipBg)
                                .border(0.7.dp, glassChipBorder, RoundedCornerShape(radii.md))
                                .padding(start = spacing.space150, end = spacing.space050, top = spacing.space050, bottom = spacing.space050),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(font.name, color = colors.labelPrimary, style = typography.subhead, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDeleteFont(font) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, "删除字体", tint = colors.destructiveRed, modifier = Modifier.size(spacing.iconMd))
                            }
                        }
                    }
                }
            }

            val ctx = LocalContext.current
            val crashLogFile = remember { java.io.File(ctx.filesDir, "last_crash.log") }
            if (crashLogFile.exists()) {
                HorizontalDivider(color = glassDivider, thickness = 0.6.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glassChipBg)
                        .border(0.7.dp, glassChipBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            val log = runCatching { crashLogFile.readText() }.getOrDefault("")
                            com.sakana.reader.ui.components.sharePlainText(ctx, "图书诊断日志", log)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("分享最近诊断日志", color = colors.labelSecondary, fontSize = 13.sp)
                }
            }
        }
    }
}

fun formatMinutesSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}
