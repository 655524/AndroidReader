package com.sakana.reader.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.BookSourceEntity
import com.sakana.reader.engine.BookSourceEngine
import com.sakana.reader.engine.OnlineBookSearchResult
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.BookCoverSnapshotBounds
import com.sakana.reader.ui.components.BookCoverView
import com.sakana.reader.ui.components.LiquidGlassCircleButton
import com.sakana.reader.ui.components.LiquidGlassSegmentedControl
import com.sakana.reader.ui.components.LocalBookCoverBoundsRegistry
import com.sakana.reader.ui.components.LocalStableStatusBarTop
import com.sakana.reader.ui.components.morphTriggerVisibility
import com.sakana.reader.ui.components.AnimatedLiquidDotsIcon
import com.sakana.reader.ui.components.LocalActiveBookActionId
import com.sakana.reader.ui.components.MorphIconMotion
import com.sakana.reader.ui.components.toAnchorBoundsPx
import com.sakana.reader.ui.sources.OnlineCoverThumbnail
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Unified Search Screen:
 * - Tab 0: Instant offline library search (title, author, series, format)
 * - Tab 1: Lightweight native Legado Book Source search with concurrent streaming results -> pack into offline EPUB3
 */
@Composable
fun SearchScreen(
    books: List<BookEntity>,
    bookSources: List<BookSourceEntity> = emptyList(),
    onOpenBook: (BookEntity) -> Unit,
    onBookMoreClick: (BookEntity, AnchorBoundsPx) -> Unit,
    onOpenBookSourceManager: (AnchorBoundsPx?) -> Unit = {},
    isBookSourceManagerExpanded: Boolean = false,
    onSelectOnlineBook: (OnlineBookSearchResult, AnchorBoundsPx?) -> Unit = { _, _ -> },
) {
    val colors = ReaderTheme.colors
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var searchTab by rememberSaveable { mutableIntStateOf(0) } // 0 = 本地书库, 1 = 网络书源
    var query by rememberSaveable { mutableStateOf("") }
    var globeAnchorBounds by remember { mutableStateOf<AnchorBoundsPx?>(null) }

    // Online book-source search state
    var onlineSearchJob by remember { mutableStateOf<Job?>(null) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var searchedSourcesDone by remember { mutableIntStateOf(0) }
    var searchedSourcesTotal by remember { mutableIntStateOf(0) }
    var lastOnlineQuery by rememberSaveable { mutableStateOf("") }
    val onlineResults = remember { mutableStateListOf<OnlineBookSearchResult>() }

    val enabledTextSources = remember(bookSources) {
        bookSources
            .filter { it.enabled && it.bookSourceType == 0 && it.searchUrl.isNotBlank() }
            // Prioritize native (non-JS) sources first so responsive hits appear immediately!
            .sortedWith(compareBy<BookSourceEntity> { it.hasJsRules }.thenBy { it.customOrder }.thenByDescending { it.weight })
    }

    DisposableEffect(Unit) {
        onDispose {
            onlineSearchJob?.cancel()
        }
    }

    fun triggerOnlineSearch(keyword: String) {
        val kw = keyword.trim()
        if (kw.isEmpty()) return
        keyboard?.hide()
        onlineSearchJob?.cancel()
        onlineResults.clear()
        lastOnlineQuery = kw
        val targets = enabledTextSources.take(40)
        if (targets.isEmpty()) {
            isSearchingOnline = false
            searchedSourcesDone = 0
            searchedSourcesTotal = 0
            return
        }
        isSearchingOnline = true
        searchedSourcesDone = 0
        searchedSourcesTotal = targets.size
        val seenKeys = HashSet<String>()
        val sem = Semaphore(5)

        onlineSearchJob = scope.launch {
            try {
                targets.map { src ->
                    async(Dispatchers.IO) {
                        sem.withPermit {
                            val hits = runCatching {
                                BookSourceEngine.searchSource(src, kw, page = 1)
                            }.getOrElse { emptyList() }
                            withContext(Dispatchers.Main) {
                                searchedSourcesDone++
                                hits.forEach { hit ->
                                    val dedupKey = "${hit.sourceUrl}|${hit.bookUrl}"
                                    if (seenKeys.add(dedupKey)) {
                                        onlineResults.add(hit)
                                    }
                                }
                            }
                        }
                    }
                }.awaitAll()
            } catch (_: CancellationException) {
                // Clean user cancellation
            } finally {
                isSearchingOnline = false
            }
        }
    }

    BackHandler(enabled = query.isNotEmpty() || isSearchingOnline) {
        if (isSearchingOnline) {
            onlineSearchJob?.cancel()
            isSearchingOnline = false
        } else {
            query = ""
        }
    }

    val matchedLocalBooks = remember(books, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else books.filter {
            it.title.lowercase().contains(q) ||
                it.author.lowercase().contains(q) ||
                (it.seriesName?.lowercase()?.contains(q) == true) ||
                it.format.lowercase().contains(q)
        }
    }

    val liveStatusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stableStatusBarTop = LocalStableStatusBarTop.current
    val statusBarTop = if (stableStatusBarTop > 0.dp) stableStatusBarTop else liveStatusBarTop

    val spacing = ReaderTheme.spacing
    val radii = ReaderTheme.radii
    val typography = ReaderTheme.typography
    val layout = ReaderTheme.layout
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(top = statusBarTop)
    ) {
        // Header Row: Large Title + Book Source Manager Orb
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = layout.margin, vertical = spacing.space150),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "搜索",
                color = colors.labelPrimary,
                style = typography.largeTitleEmphasized,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space100)
            ) {
                if (enabledTextSources.isNotEmpty()) {
                    Text(
                        text = "${enabledTextSources.size} 书源",
                        color = colors.accentBlue,
                        style = typography.caption1Emphasized,
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(CircleShape)
                            .background(colors.accentBlue.copy(alpha = if (colors.isDark) 0.20f else 0.12f))
                            .clickable { onOpenBookSourceManager(globeAnchorBounds) }
                            .padding(horizontal = spacing.space150, vertical = spacing.space100)
                    )
                }
                LiquidGlassCircleButton(
                    icon = Icons.Rounded.Public,
                    contentDescription = "网络书源管理",
                    backdrop = null,
                    size = 40.dp,
                    iconSize = spacing.iconMd,
                    onClick = { onOpenBookSourceManager(globeAnchorBounds) },
                    modifier = Modifier
                        .morphTriggerVisibility(isBookSourceManagerExpanded, MorphIconMotion.PillPress)
                        .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        globeAnchorBounds = AnchorBoundsPx(
                            left = pos.x,
                            top = pos.y,
                            width = coords.size.width.toFloat(),
                            height = coords.size.height.toFloat(),
                        )
                    }
                )
            }
        }

        // Draggable Liquid Glass Mode Switcher: 本地书库 / 网络书源
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = layout.margin)
                .padding(bottom = spacing.space150)
        ) {
            LiquidGlassSegmentedControl(
                items = listOf("本地书库", "网络书源"),
                selectedIndex = searchTab,
                onSelect = { idx -> searchTab = idx },
                cornerRadius = radii.md,
                fontSizeSp = 13f,
                itemHeight = 36.dp,
                accentPill = true,
            )
        }

        // Pill Search Field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(44.dp)
                .clip(CircleShape)
                .background(colors.cardSurface)
                .border(0.6.dp, colors.divider, CircleShape)
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.labelSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = if (searchTab == 0) "你的书库" else "搜索书源中的书名或作者…",
                        color = colors.labelSecondary,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (searchTab == 1) {
                                triggerOnlineSearch(query)
                            } else {
                                keyboard?.hide()
                            }
                        }
                    ),
                    textStyle = TextStyle(
                        color = colors.labelPrimary,
                        fontSize = 15.sp,
                    ),
                    cursorBrush = SolidColor(colors.accentBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(tween(160)) + scaleIn(tween(180), initialScale = 0.7f),
                exit = fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.7f),
            ) {
                IconButton(
                    onClick = {
                        query = ""
                        if (searchTab == 1) {
                            onlineSearchJob?.cancel()
                            isSearchingOnline = false
                            onlineResults.clear()
                            lastOnlineQuery = ""
                        }
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除",
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (searchTab == 1) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (query.isBlank() || enabledTextSources.isEmpty()) colors.accentBlue.copy(alpha = 0.35f)
                            else colors.accentBlue
                        )
                        .clickable(enabled = query.isNotBlank() && enabledTextSources.isNotEmpty()) {
                            triggerOnlineSearch(query)
                        }
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("搜书", color = colors.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Spacer(modifier = Modifier.width(6.dp))
            }
        }

        // Body Content switching cleanly between Local Library Search & Online Book Sources Search
        if (searchTab == 0) {
            val searchMode = when {
                query.isBlank() -> 0
                matchedLocalBooks.isEmpty() -> 1
                else -> 2
            }
            AnimatedContent(
                targetState = searchMode,
                transitionSpec = {
                    (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(220)) { it / 28 }) togetherWith fadeOut(tween(140))
                },
                label = "search_local_state_transition",
                modifier = Modifier.weight(1f)
            ) { mode ->
                when (mode) {
                    0 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = colors.labelTertiary.copy(alpha = 0.55f),
                                    modifier = Modifier.size(54.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "搜索书库",
                                    color = colors.labelPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "按书名、作者、丛书或格式快速查找",
                                    color = colors.labelSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                    1 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "未找到包含「$query」的图书",
                                color = colors.labelSecondary,
                                fontSize = 15.sp
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 128.dp)
                        ) {
                            items(matchedLocalBooks, key = { it.id }) { book ->
                                val registry = LocalBookCoverBoundsRegistry.current
                                var coverBounds by remember { mutableStateOf<BookCoverSnapshotBounds?>(null) }
                                Column(modifier = Modifier.animateItem()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                registry?.pinClickOrigin(book.id, coverBounds)
                                                onOpenBook(book)
                                            }
                                            .padding(horizontal = 20.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BookCoverView(
                                            book = book,
                                            modifier = Modifier
                                                .width(48.dp)
                                                .aspectRatio(0.70f),
                                            cornerRadius = 4.dp,
                                            transitionPriority = 2,
                                            onBoundsMeasured = { coverBounds = it },
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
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
                                                text = "${book.author} · ${book.format} · ${book.progressPercent}%",
                                                color = colors.labelSecondary,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        var moreAnchor by remember { mutableStateOf(AnchorBoundsPx(0f, 0f, 96f, 96f)) }
                                        IconButton(
                                            onClick = { onBookMoreClick(book, moreAnchor) },
                                            modifier = Modifier.onGloballyPositioned { coords ->
                                                val pos = coords.positionInRoot()
                                                moreAnchor = AnchorBoundsPx(
                                                    left = pos.x,
                                                    top = pos.y,
                                                    width = coords.size.width.toFloat(),
                                                    height = coords.size.height.toFloat(),
                                                )
                                            }
                                        ) {
                                            AnimatedLiquidDotsIcon(expanded = LocalActiveBookActionId.current == book.id, tint = colors.labelSecondary)
                                        }
                                    }
                                    HorizontalDivider(
                                        color = colors.divider.copy(alpha = 0.45f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = 82.dp, end = 20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Online Book Sources Search Tab
            Column(modifier = Modifier.weight(1f)) {
                // Live Search Progress / Status Banner
                AnimatedVisibility(visible = isSearchingOnline || lastOnlineQuery.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isSearchingOnline) {
                                CircularProgressIndicator(
                                    color = colors.accentBlue,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "正在搜书 $searchedSourcesDone/$searchedSourcesTotal 源 · 已找到 ${onlineResults.size} 本",
                                    color = colors.labelSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (lastOnlineQuery.isNotEmpty()) {
                                Text(
                                    text = "共找到 ${onlineResults.size} 条结果 · 轻点书籍可缓存打包为 EPUB",
                                    color = colors.labelSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (isSearchingOnline) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.destructiveRed.copy(alpha = 0.14f))
                                    .clickable {
                                        onlineSearchJob?.cancel()
                                        isSearchingOnline = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.StopCircle, null, tint = colors.destructiveRed, modifier = Modifier.size(14.dp))
                                Text("停止", color = colors.destructiveRed, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                when {
                    enabledTextSources.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 28.dp)
                                .padding(bottom = 110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    tint = colors.accentBlue.copy(alpha = 0.78f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = if (bookSources.isEmpty()) "尚未导入网络书源" else "暂无已启用的文本书源",
                                    color = colors.labelPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "支持导入开源阅读 (Legado) JSON 书源链接或本地文件，搜索后一键缓存打包成标准 EPUB 离线阅读。",
                                    color = colors.labelSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.accentBlue)
                                        .clickable { onOpenBookSourceManager(globeAnchorBounds) }
                                        .padding(horizontal = 22.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (bookSources.isEmpty()) "导入网络书源" else "管理书源开关",
                                        color = colors.onAccent,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    onlineResults.isEmpty() && !isSearchingOnline && lastOnlineQuery.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 28.dp)
                                .padding(bottom = 110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = colors.labelTertiary.copy(alpha = 0.55f),
                                    modifier = Modifier.size(50.dp)
                                )
                                Text(
                                    text = "已就绪 ${enabledTextSources.size} 条网络书源",
                                    color = colors.labelPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "输入书名或作者后点「搜书」，选中书籍即可一键缓存打包为标准 EPUB 加入书库",
                                    color = colors.labelSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }

                    onlineResults.isEmpty() && !isSearchingOnline -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 28.dp)
                                .padding(bottom = 110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "未在当前书源中搜到「$lastOnlineQuery」",
                                    color = colors.labelPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "可尝试简化关键词，或在书源管理中导入更多纯静态规则书源",
                                    color = colors.labelSecondary,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp)
                        ) {
                            items(onlineResults, key = { "${it.sourceUrl}|${it.bookUrl}" }) { hit ->
                                var arrowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                Column(modifier = Modifier.animateItem()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectOnlineBook(hit, arrowCoords.toAnchorBoundsPx()) }
                                            .padding(horizontal = 20.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OnlineCoverThumbnail(
                                            coverUrl = hit.coverUrl,
                                            title = hit.name,
                                            modifier = Modifier
                                                .width(50.dp)
                                                .aspectRatio(0.70f)
                                        )
                                        Spacer(modifier = Modifier.width(13.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = hit.name,
                                                color = colors.labelPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = hit.author,
                                                    color = colors.labelSecondary,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Text(
                                                    text = hit.sourceName,
                                                    color = colors.accentBlue,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(colors.accentBlue.copy(alpha = 0.13f))
                                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                            if (hit.latestChapter.isNotBlank() || hit.intro.isNotBlank()) {
                                                Text(
                                                    text = hit.latestChapter.ifBlank { hit.intro },
                                                    color = colors.labelTertiary,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "查看并缓存",
                                            tint = colors.labelTertiary,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .onGloballyPositioned { arrowCoords = it }
                                        )
                                    }
                                    HorizontalDivider(
                                        color = colors.divider.copy(alpha = 0.45f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = 83.dp, end = 20.dp)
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
