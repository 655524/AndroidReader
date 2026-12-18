package com.sakana.reader.ui.library

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlin.math.abs
import com.sakana.reader.data.local.BookCollectionCrossRef
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.CollectionEntity
import com.sakana.reader.data.model.LibraryFilter
import com.sakana.reader.data.model.LibrarySortMode
import com.sakana.reader.data.model.LibraryViewMode
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.BookCoverSnapshotBounds
import com.sakana.reader.ui.components.BookCoverView
import com.sakana.reader.ui.components.LiquidGlassAnchoredMorphPopover
import com.sakana.reader.ui.components.LiquidGlassCircleButton
import com.sakana.reader.ui.components.LiquidGlassMorphButton
import com.sakana.reader.ui.components.LiquidGlassSegmentedControl
import com.sakana.reader.ui.components.LiquidGlassSurface
import com.sakana.reader.ui.components.LocalBookCoverBoundsRegistry
import com.sakana.reader.ui.components.LocalStableStatusBarTop
import com.sakana.reader.ui.components.rememberApplePressScale
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.sakana.reader.ui.theme.ReaderTheme

/**
 * Bulletproof long-press drag detector operating in [PointerEventPass.Initial]:
 * - Normal taps and scrolls pass straight through untouched to child clickables & Lazy scrolling.
 * - Once held stationary past [longPressTimeoutMillis], consumes all subsequent MOVE & UP events
 *   in the Initial pass so neither Lazy scrolling nor child clickable can ever hijack or trigger!
 */
private suspend fun PointerInputScope.detectInitialLongPressDrag(
    onDragStart: (Offset) -> Boolean,
    onDrag: (position: Offset, dragAmount: Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    val touchSlop = viewConfiguration.touchSlop
    val longPressMs = viewConfiguration.longPressTimeoutMillis
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val downPos = down.position
        var cancelled = false
        var lifted = false

        val timedOut = withTimeoutOrNull(longPressMs) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    lifted = true
                    break
                }
                if ((change.position - downPos).getDistance() > touchSlop) {
                    cancelled = true
                    break
                }
            }
            false
        } == null

        if (!timedOut || cancelled || lifted) return@awaitEachGesture
        if (!onDragStart(downPos)) return@awaitEachGesture

        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null) {
                onDragEnd()
                break
            }
            if (!change.pressed) {
                change.consume()
                onDragEnd()
                break
            }
            val delta = change.positionChange()
            change.consume()
            if (delta != Offset.Zero) {
                onDrag(change.position, delta)
            }
        }
    }
}

private sealed interface LibraryDisplayEntry {
    data class SingleBook(val book: BookEntity) : LibraryDisplayEntry
    data class SeriesFolder(val seriesName: String, val books: List<BookEntity>) : LibraryDisplayEntry
}

private fun LibraryDisplayEntry.entryKey(): String = when (this) {
    is LibraryDisplayEntry.SingleBook -> "book_${book.id}"
    is LibraryDisplayEntry.SeriesFolder -> "series_${seriesName}"
}

@Composable
fun LibraryScreen(
    books: List<BookEntity>,
    allBooksCount: Int,
    collections: List<CollectionEntity>,
    selectedCollectionId: String?,
    selectedFilter: LibraryFilter,
    viewMode: LibraryViewMode,
    sortMode: LibrarySortMode,
    groupSeries: Boolean,
    onOpenBook: (BookEntity) -> Unit,
    onBookMoreClick: (BookEntity, AnchorBoundsPx) -> Unit,
    onOpenCollectionsClick: (AnchorBoundsPx?) -> Unit,
    onSelectCollection: (String?) -> Unit,
    onSelectFilter: (LibraryFilter) -> Unit,
    onChangeViewMode: (LibraryViewMode) -> Unit,
    onChangeSortMode: (LibrarySortMode) -> Unit,
    onToggleGroupSeries: (Boolean) -> Unit,
    onImportBooks: () -> Unit,
    onDeleteBooks: (List<BookEntity>) -> Unit,
    onReorderManualBooks: (Int, Int) -> Unit,
    onCommitManualOrder: (List<String>) -> Unit = {},
) {
    val colors = ReaderTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var showOverflowGlassMenu by remember { mutableStateOf(false) }
    var activeSeriesName by remember { mutableStateOf<String?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedBookIds by remember { mutableStateOf(setOf<String>()) }
    var manualReorderMode by remember { mutableStateOf(false) }

    // Direct Long-Press Drag-to-Reorder state (works seamlessly in BOTH List & Grid views!)
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragPointerInContainer by remember { mutableStateOf(Offset.Zero) }
    var localDragEntries by remember { mutableStateOf<List<LibraryDisplayEntry>?>(null) }
    var pendingCommittedEntries by remember { mutableStateOf<List<LibraryDisplayEntry>?>(null) }
    var dragHasMoved by remember { mutableStateOf(false) }
    var lastSwapElapsedMs by remember { mutableLongStateOf(0L) }
    var suppressClickUntilMs by remember { mutableLongStateOf(0L) }
    var listContainerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var gridContainerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val listItemRects = remember { mutableMapOf<String, ComposeRect>() }
    val gridItemRects = remember { mutableMapOf<String, ComposeRect>() }

    LaunchedEffect(selectedCollectionId) {
        activeSeriesName = null
    }

    // Hierarchical Android back-gesture handling inside Library
    BackHandler(
        enabled = showOverflowGlassMenu ||
            selectionMode ||
            manualReorderMode ||
            activeSeriesName != null ||
            selectedCollectionId != null
    ) {
        when {
            showOverflowGlassMenu -> showOverflowGlassMenu = false
            selectionMode -> {
                selectionMode = false
                selectedBookIds = emptySet()
            }
            manualReorderMode -> manualReorderMode = false
            activeSeriesName != null -> activeSeriesName = null
            selectedCollectionId != null -> onSelectCollection(null)
        }
    }

    // Dedicated LayerBackdrop capturing the scrollable library content so top-right circular buttons
    // AND the floating popup menu refract real book covers & text underneath via AGSL RuntimeShader!
    val bgColor = colors.background
    val libraryBackdrop = rememberLayerBackdrop {
        drawRect(bgColor)
        drawContent()
    }

    val activeCollection = remember(collections, selectedCollectionId) {
        collections.firstOrNull { it.id == selectedCollectionId }
    }

    val displayEntries: List<LibraryDisplayEntry> = remember(books, groupSeries, activeSeriesName, manualReorderMode) {
        if (activeSeriesName != null) {
            books.filter { it.seriesName == activeSeriesName }
                .sortedBy { it.seriesIndex ?: Float.MAX_VALUE }
                .map { LibraryDisplayEntry.SingleBook(it) }
        } else if (!groupSeries || manualReorderMode) {
            books.map { LibraryDisplayEntry.SingleBook(it) }
        } else {
            val grouped = books.filter { !it.seriesName.isNullOrBlank() }.groupBy { it.seriesName!! }
            val emittedSeries = mutableSetOf<String>()
            buildList {
                for (b in books) {
                    val sName = b.seriesName
                    if (!sName.isNullOrBlank() && (grouped[sName]?.size ?: 0) >= 2) {
                        if (emittedSeries.add(sName)) {
                            add(
                                LibraryDisplayEntry.SeriesFolder(
                                    seriesName = sName,
                                    books = grouped[sName]!!.sortedBy { it.seriesIndex ?: Float.MAX_VALUE }
                                )
                            )
                        }
                    } else {
                        add(LibraryDisplayEntry.SingleBook(b))
                    }
                }
            }
        }
    }

    val activeEntries: List<LibraryDisplayEntry> = localDragEntries ?: pendingCommittedEntries ?: displayEntries
    val latestDisplayEntries by rememberUpdatedState(displayEntries)
    val latestCanDragReorder by rememberUpdatedState(!selectionMode && !manualReorderMode && activeSeriesName == null)
    val latestOnCommitManualOrder by rememberUpdatedState(onCommitManualOrder)

    LaunchedEffect(displayEntries) {
        if (draggingKey == null && pendingCommittedEntries != null) {
            pendingCommittedEntries = null
        }
    }
    LaunchedEffect(pendingCommittedEntries) {
        if (pendingCommittedEntries != null) {
            delay(450L)
            pendingCommittedEntries = null
        }
    }
    LaunchedEffect(viewMode, selectedCollectionId, selectedFilter, activeSeriesName) {
        draggingKey = null
        dragOffsetX = 0f
        dragOffsetY = 0f
        localDragEntries = null
        listItemRects.clear()
        gridItemRects.clear()
    }

    fun trySwapDraggedItem(itemRects: MutableMap<String, ComposeRect>, isGrid: Boolean) {
        val key = draggingKey ?: return
        val curList = localDragEntries ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - lastSwapElapsedMs < 155L) return
        val fromIdx = curList.indexOfFirst { it.entryKey() == key }
        if (fromIdx < 0) return

        val ptr = dragPointerInContainer
        var targetKey: String? = null
        var targetRect: ComposeRect? = null
        for (entry in curList) {
            val k = entry.entryKey()
            if (k == key) continue
            val r = itemRects[k] ?: continue
            val padX = r.width * 0.10f
            val padY = r.height * 0.12f
            val hit = if (isGrid) {
                ptr.x in (r.left + padX)..(r.right - padX) && ptr.y in (r.top + padY)..(r.bottom - padY)
            } else {
                ptr.y in (r.top + padY)..(r.bottom - padY)
            }
            if (hit) {
                targetKey = k
                targetRect = r
                break
            }
        }
        val tKey = targetKey ?: return
        val tRect = targetRect ?: return
        val toIdx = curList.indexOfFirst { it.entryKey() == tKey }
        if (toIdx < 0 || toIdx == fromIdx) return

        val fromRect = itemRects[key]
        val updated = curList.toMutableList()
        val moved = updated.removeAt(fromIdx)
        updated.add(toIdx, moved)
        localDragEntries = updated
        if (fromRect != null) {
            if (isGrid) {
                dragOffsetX += fromRect.left - tRect.left
            }
            dragOffsetY += fromRect.top - tRect.top
        }
        itemRects[key] = tRect
        lastSwapElapsedMs = now
        dragHasMoved = true
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun finishDragReorder() {
        val finalEntries = localDragEntries
        val moved = dragHasMoved
        draggingKey = null
        dragOffsetX = 0f
        dragOffsetY = 0f
        dragHasMoved = false
        localDragEntries = null
        suppressClickUntilMs = SystemClock.elapsedRealtime() + 180L
        if (moved && finalEntries != null) {
            pendingCommittedEntries = finalEntries
            val orderedIds = finalEntries.flatMap { entry ->
                when (entry) {
                    is LibraryDisplayEntry.SingleBook -> listOf(entry.book.id)
                    is LibraryDisplayEntry.SeriesFolder -> entry.books.map { it.id }
                }
            }
            latestOnCommitManualOrder(orderedIds)
        }
    }

    // Smooth edge auto-scrolling when dragging a book near the top or bottom of the Library viewport
    LaunchedEffect(draggingKey, viewMode) {
        if (draggingKey == null) return@LaunchedEffect
        val edgeZonePx = with(density) { 86.dp.toPx() }
        val maxStepPx = with(density) { 11.dp.toPx() }
        while (draggingKey != null) {
            val isGrid = viewMode == LibraryViewMode.GRID
            val coords = if (isGrid) gridContainerCoords else listContainerCoords
            val viewportH = coords?.size?.height?.toFloat() ?: 0f
            if (viewportH > 0f) {
                val py = dragPointerInContainer.y
                val scrollDelta = when {
                    py < edgeZonePx -> -maxStepPx * ((edgeZonePx - py) / edgeZonePx).coerceIn(0f, 1f)
                    py > viewportH - edgeZonePx -> maxStepPx * ((py - (viewportH - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f)
                    else -> 0f
                }
                if (abs(scrollDelta) > 0.5f) {
                    val consumed = if (isGrid) {
                        gridState.scrollBy(scrollDelta)
                    } else {
                        listState.scrollBy(scrollDelta)
                    }
                    if (abs(consumed) > 0.2f) {
                        dragOffsetY += consumed
                        trySwapDraggedItem(if (isGrid) gridItemRects else listItemRects, isGrid = isGrid)
                    }
                }
            }
            delay(16L)
        }
    }

    val liveStatusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stableStatusBarTop = LocalStableStatusBarTop.current
    val statusBarTop = if (stableStatusBarTop > 0.dp) stableStatusBarTop else liveStatusBarTop

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Scrollable library layer extends behind status bar so books smoothly pass under the
        // progressive top blur AND the two circular Liquid Glass buttons!
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(libraryBackdrop)
        ) {
            // Draggable Liquid Glass Filter Segmented Bar (smooth expand/collapse when filter or collection activates)
            AnimatedVisibility(
                visible = selectedFilter != LibraryFilter.ALL || selectedCollectionId != null,
                enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(150)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = statusBarTop + 70.dp, bottom = 6.dp)
                ) {
                    LiquidGlassSegmentedControl(
                        items = LibraryFilter.entries.map { it.label },
                        selectedIndex = LibraryFilter.entries.indexOf(selectedFilter).coerceAtLeast(0),
                        onSelect = { idx -> onSelectFilter(LibraryFilter.entries[idx]) },
                        cornerRadius = 15.dp,
                        fontSizeSp = 12f,
                        itemHeight = 32.dp,
                        accentPill = true,
                    )
                }
            }

            // Fluid transition across Empty / List / Grid / Series Drill-down!
            AnimatedContent(
                targetState = Triple(displayEntries.isEmpty(), viewMode, activeSeriesName),
                transitionSpec = {
                    (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        scaleIn(tween(250, easing = FastOutSlowInEasing), initialScale = 0.97f)) togetherWith
                        (fadeOut(tween(150)) + scaleOut(tween(180), targetScale = 0.985f))
                },
                label = "library_body_transition",
                modifier = Modifier.weight(1f)
            ) { (isEmptyState, activeViewMode, _) ->
                if (isEmptyState) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 110.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.CollectionsBookmark,
                                contentDescription = null,
                                tint = colors.labelTertiary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (allBooksCount == 0) "书库空空如也" else "当前筛选下暂无图书",
                                color = colors.labelPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "导入本地 EPUB 或 PDF 即可离线畅读",
                                color = colors.labelSecondary,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accentBlue)
                                    .clickable(onClick = onImportBooks)
                                    .padding(horizontal = 22.dp, vertical = 11.dp)
                            ) {
                                Text("导入本地图书", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else if (activeViewMode == LibraryViewMode.LIST) {
                    // List View with native long-press drag-to-reorder & animated item placement
                    val hasFilterBar = selectedFilter != LibraryFilter.ALL || selectedCollectionId != null
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = draggingKey == null,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { listContainerCoords = it }
                            .pointerInput(Unit) {
                                detectInitialLongPressDrag(
                                    onDragStart = { startOffset ->
                                        if (!latestCanDragReorder) return@detectInitialLongPressDrag false
                                        val entriesNow = latestDisplayEntries
                                        if (entriesNow.size < 2) return@detectInitialLongPressDrag false
                                        val hitKey = entriesNow.firstOrNull { entry ->
                                            val r = listItemRects[entry.entryKey()]
                                            r != null && startOffset.y in r.top..r.bottom
                                        }?.entryKey() ?: return@detectInitialLongPressDrag false
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        localDragEntries = entriesNow.toList()
                                        draggingKey = hitKey
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                        dragHasMoved = false
                                        dragPointerInContainer = startOffset
                                        lastSwapElapsedMs = 0L
                                        true
                                    },
                                    onDrag = { pos, dragAmount ->
                                        if (draggingKey == null) return@detectInitialLongPressDrag
                                        dragOffsetY += dragAmount.y
                                        dragPointerInContainer = pos
                                        trySwapDraggedItem(listItemRects, isGrid = false)
                                    },
                                    onDragEnd = { finishDragReorder() },
                                )
                            },
                        contentPadding = PaddingValues(
                            top = if (hasFilterBar) 4.dp else statusBarTop + 70.dp,
                            bottom = 128.dp
                        )
                    ) {
                        itemsIndexed(
                            items = activeEntries,
                            key = { _, item -> item.entryKey() }
                        ) { index, entry ->
                            val eKey = entry.entryKey()
                            val isBeingDragged = draggingKey == eKey
                            val dragScale by animateFloatAsState(
                                targetValue = if (isBeingDragged) 1.028f else 1f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                                label = "list_drag_scale"
                            )
                            val itemDragModifier = Modifier
                                .then(if (!isBeingDragged) Modifier.animateItem() else Modifier)
                                .zIndex(if (isBeingDragged) 10f else 0f)
                                .onGloballyPositioned { coords ->
                                    val parent = listContainerCoords
                                    if (!isBeingDragged && parent != null && parent.isAttached && coords.isAttached) {
                                        listItemRects[eKey] = parent.localBoundingBoxOf(coords, clipBounds = false)
                                    }
                                }
                                .graphicsLayer {
                                    translationY = if (isBeingDragged) dragOffsetY else 0f
                                    scaleX = dragScale
                                    scaleY = dragScale
                                }
                                .then(
                                    if (isBeingDragged) {
                                        Modifier
                                            .padding(horizontal = 8.dp)
                                            .shadow(14.dp, RoundedCornerShape(16.dp))
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(colors.cardSurface.copy(alpha = 0.96f))
                                            .border(
                                                0.8.dp,
                                                if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                                                RoundedCornerShape(16.dp)
                                            )
                                    } else {
                                        Modifier
                                    }
                                )

                            when (entry) {
                                is LibraryDisplayEntry.SingleBook -> {
                                    val book = entry.book
                                    val isSelected = book.id in selectedBookIds
                                    LibraryListRow(
                                        book = book,
                                        selectionMode = selectionMode,
                                        isSelected = isSelected,
                                        reorderMode = manualReorderMode,
                                        canMoveUp = index > 0,
                                        canMoveDown = index < activeEntries.lastIndex,
                                        onMoveUp = { onReorderManualBooks(index, index - 1) },
                                        onMoveDown = { onReorderManualBooks(index, index + 1) },
                                        onClick = {
                                            if (draggingKey != null || SystemClock.elapsedRealtime() < suppressClickUntilMs) return@LibraryListRow
                                            if (selectionMode) {
                                                selectedBookIds = if (isSelected) selectedBookIds - book.id else selectedBookIds + book.id
                                            } else {
                                                onOpenBook(book)
                                            }
                                        },
                                        onMoreClick = { origin ->
                                            if (draggingKey != null || SystemClock.elapsedRealtime() < suppressClickUntilMs) return@LibraryListRow
                                            onBookMoreClick(book, origin)
                                        },
                                        modifier = itemDragModifier,
                                    )
                                }
                                is LibraryDisplayEntry.SeriesFolder -> {
                                    SeriesListRow(
                                        seriesName = entry.seriesName,
                                        books = entry.books,
                                        onClick = {
                                            if (draggingKey != null || SystemClock.elapsedRealtime() < suppressClickUntilMs) return@SeriesListRow
                                            activeSeriesName = entry.seriesName
                                        },
                                        modifier = itemDragModifier,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Grid View with native 2D long-press drag-to-reorder & animated item placement
                    val hasFilterBar = selectedFilter != LibraryFilter.ALL || selectedCollectionId != null
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        userScrollEnabled = draggingKey == null,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { gridContainerCoords = it }
                            .pointerInput(Unit) {
                                detectInitialLongPressDrag(
                                    onDragStart = { startOffset ->
                                        if (!latestCanDragReorder) return@detectInitialLongPressDrag false
                                        val entriesNow = latestDisplayEntries
                                        if (entriesNow.size < 2) return@detectInitialLongPressDrag false
                                        val hitKey = entriesNow.firstOrNull { entry ->
                                            val r = gridItemRects[entry.entryKey()]
                                            r != null && startOffset.x in r.left..r.right && startOffset.y in r.top..r.bottom
                                        }?.entryKey() ?: return@detectInitialLongPressDrag false
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        localDragEntries = entriesNow.toList()
                                        draggingKey = hitKey
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                        dragHasMoved = false
                                        dragPointerInContainer = startOffset
                                        lastSwapElapsedMs = 0L
                                        true
                                    },
                                    onDrag = { pos, dragAmount ->
                                        if (draggingKey == null) return@detectInitialLongPressDrag
                                        dragOffsetX += dragAmount.x
                                        dragOffsetY += dragAmount.y
                                        dragPointerInContainer = pos
                                        trySwapDraggedItem(gridItemRects, isGrid = true)
                                    },
                                    onDragEnd = { finishDragReorder() },
                                )
                            },
                        contentPadding = PaddingValues(
                            start = 18.dp,
                            end = 18.dp,
                            top = if (hasFilterBar) 8.dp else statusBarTop + 74.dp,
                            bottom = 128.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        items(
                            items = activeEntries,
                            key = { item -> item.entryKey() }
                        ) { entry ->
                            val eKey = entry.entryKey()
                            val isBeingDragged = draggingKey == eKey
                            val dragScale by animateFloatAsState(
                                targetValue = if (isBeingDragged) 1.07f else 1f,
                                animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium),
                                label = "grid_drag_scale"
                            )
                            val gridDragModifier = Modifier
                                .then(if (!isBeingDragged) Modifier.animateItem() else Modifier)
                                .zIndex(if (isBeingDragged) 10f else 0f)
                                .onGloballyPositioned { coords ->
                                    val parent = gridContainerCoords
                                    if (!isBeingDragged && parent != null && parent.isAttached && coords.isAttached) {
                                        gridItemRects[eKey] = parent.localBoundingBoxOf(coords, clipBounds = false)
                                    }
                                }
                                .graphicsLayer {
                                    translationX = if (isBeingDragged) dragOffsetX else 0f
                                    translationY = if (isBeingDragged) dragOffsetY else 0f
                                    scaleX = dragScale
                                    scaleY = dragScale
                                    alpha = if (isBeingDragged) 0.95f else 1f
                                }

                            when (entry) {
                                is LibraryDisplayEntry.SingleBook -> {
                                    val book = entry.book
                                    val isSelected = book.id in selectedBookIds
                                    LibraryGridItem(
                                        book = book,
                                        selectionMode = selectionMode,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (draggingKey != null || SystemClock.elapsedRealtime() < suppressClickUntilMs) return@LibraryGridItem
                                            if (selectionMode) {
                                                selectedBookIds = if (isSelected) selectedBookIds - book.id else selectedBookIds + book.id
                                            } else {
                                                onOpenBook(book)
                                            }
                                        },
                                        onMoreClick = { origin ->
                                            if (draggingKey != null || SystemClock.elapsedRealtime() < suppressClickUntilMs) return@LibraryGridItem
                                            onBookMoreClick(book, origin)
                                        },
                                        modifier = gridDragModifier,
                                    )
                                }
                                is LibraryDisplayEntry.SeriesFolder -> {
                                    SeriesGridItem(
                                        seriesName = entry.seriesName,
                                        books = entry.books,
                                        onClick = {
                                            if (draggingKey != null || SystemClock.elapsedRealtime() < suppressClickUntilMs) return@SeriesGridItem
                                            activeSeriesName = entry.seriesName
                                        },
                                        modifier = gridDragModifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Top Bar over libraryBackdrop so scrolled books refract beneath the two glass buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = statusBarTop)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                AnimatedVisibility(
                    visible = activeSeriesName != null || selectedCollectionId != null,
                    enter = fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.8f),
                    exit = fadeOut(tween(150)) + scaleOut(tween(160), targetScale = 0.8f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (activeSeriesName != null) activeSeriesName = null
                                else onSelectCollection(null)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回书库",
                                tint = colors.labelPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                }
                AnimatedContent(
                    targetState = activeSeriesName ?: activeCollection?.name ?: "书库",
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 4 }) togetherWith
                            (fadeOut(tween(140)) + slideOutVertically(tween(180)) { -it / 4 })
                    },
                    label = "library_header_title"
                ) { headerTitle ->
                    Text(
                        text = headerTitle,
                        color = colors.labelPrimary,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (selectionMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (selectedBookIds.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                val toDelete = books.filter { it.id in selectedBookIds }
                                onDeleteBooks(toDelete)
                                selectedBookIds = emptySet()
                                selectionMode = false
                            }
                        ) {
                            Text("删除(${selectedBookIds.size})", color = colors.destructiveRed, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    TextButton(
                        onClick = {
                            selectionMode = false
                            selectedBookIds = emptySet()
                        }
                    ) {
                        Text("完成", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else if (manualReorderMode) {
                TextButton(onClick = { manualReorderMode = false }) {
                    Text("完成排序", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var collectionsAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
                    AnimatedVisibility(
                        visible = !showOverflowGlassMenu,
                        enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.78f, stiffness = 380f), initialScale = 0.72f),
                        exit = fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.72f),
                    ) {
                        LiquidGlassCircleButton(
                            backdrop = libraryBackdrop,
                            icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = "合集与筛选",
                            crystalClear = true,
                            onClick = { onOpenCollectionsClick(collectionsAnchor) },
                            modifier = Modifier.onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                collectionsAnchor = AnchorBoundsPx(
                                    left = pos.x,
                                    top = pos.y,
                                    width = coords.size.width.toFloat(),
                                    height = coords.size.height.toFloat(),
                                )
                            }
                        )
                    }
                    // Reserve exact 42dp slot for the single-container morphing overflow button overlaid at TopEnd
                    Spacer(modifier = Modifier.size(42.dp))
                }
            }
        }

        // Tap-outside dismiss scrim while overflow glass popover is expanded
        if (showOverflowGlassMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showOverflowGlassMenu = false }
            )
        }

        // Single-container iOS 26 Liquid Glass Morph Button: Top-Right "···" orb morphs IN-PLACE into Popover Menu!
        if (!selectionMode && !manualReorderMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = statusBarTop + 15.dp, end = 20.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                LiquidGlassMorphButton(
                    expanded = showOverflowGlassMenu,
                    onToggle = { showOverflowGlassMenu = !showOverflowGlassMenu },
                    backdrop = libraryBackdrop,
                    icon = Icons.Rounded.MoreHoriz,
                    contentDescription = "视图与排序菜单",
                    collapsedSize = 42.dp,
                    expandedWidth = 264.dp,
                    expandedHeight = 342.dp,
                    expandedCornerRadius = 26.dp,
                    anchorAlignment = Alignment.TopEnd,
                ) {
                    LibraryLiquidGlassMenuContent(
                        viewMode = viewMode,
                        sortMode = sortMode,
                        groupSeries = groupSeries,
                        onSelectMode = {
                            showOverflowGlassMenu = false
                            selectionMode = true
                        },
                        onChangeViewMode = {
                            onChangeViewMode(it)
                            showOverflowGlassMenu = false
                        },
                        onChangeSortMode = { mode ->
                            onChangeSortMode(mode)
                            if (mode == LibrarySortMode.MANUAL && viewMode == LibraryViewMode.LIST) {
                                manualReorderMode = true
                            }
                            showOverflowGlassMenu = false
                        },
                        onToggleGroupSeries = {
                            onToggleGroupSeries(!groupSeries)
                            showOverflowGlassMenu = false
                        },
                        onImportBooks = {
                            showOverflowGlassMenu = false
                            onImportBooks()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryListRow(
    book: BookEntity,
    selectionMode: Boolean,
    isSelected: Boolean,
    reorderMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onClick: () -> Unit,
    onMoreClick: (AnchorBoundsPx) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val registry = LocalBookCoverBoundsRegistry.current
    var coverBounds by remember { mutableStateOf<BookCoverSnapshotBounds?>(null) }
    var moreAnchor by remember { mutableStateOf(AnchorBoundsPx(0f, 0f, 96f, 96f)) }
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    registry?.pinClickOrigin(book.id, coverBounds)
                    onClick()
                }
                .padding(start = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) colors.accentBlue else colors.labelTertiary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            BookCoverView(
                book = book,
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(56.dp)
                    .aspectRatio(0.70f),
                cornerRadius = 5.dp,
                transitionPriority = 2,
                onBoundsMeasured = { coverBounds = it },
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = book.title,
                    color = colors.labelPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = book.author,
                    color = colors.labelSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))

                // Matches Screenshot 4: blue capsule "新增" or percentage / finished
                if (book.isNew && book.progressPercent == 0 && !book.isFinished) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentBlueSoftBg)
                            .padding(horizontal = 9.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "新增",
                            color = colors.accentBlueSoftText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Text(
                        text = when {
                            book.isFinished -> "已读完 · ${book.format}"
                            else -> "${book.progressPercent}%"
                        },
                        color = if (book.isFinished) colors.accentBlue else colors.labelSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (book.isFinished) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }

            if (reorderMode) {
                Row(modifier = Modifier.padding(end = 16.dp)) {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = "上移",
                            tint = if (canMoveUp) colors.labelPrimary else colors.labelTertiary.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.ArrowDownward,
                            contentDescription = "下移",
                            tint = if (canMoveDown) colors.labelPrimary else colors.labelTertiary.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else if (!selectionMode) {
                // Full-row-height, edge-reaching hit target around "···" so users never
                // accidentally tap through to open the book when aiming for the action menu.
                val moreInteraction = remember { MutableInteractionSource() }
                val moreScale = rememberApplePressScale(moreInteraction, pressedScale = 0.84f)
                Box(
                    modifier = Modifier
                        .width(78.dp)
                        .heightIn(min = 104.dp)
                        .clickable(
                            interactionSource = moreInteraction,
                            indication = null
                        ) { onMoreClick(moreAnchor) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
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
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "书籍操作",
                            tint = colors.labelSecondary
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(20.dp))
            }
        }
        HorizontalDivider(
            color = colors.divider.copy(alpha = 0.45f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 92.dp, end = 20.dp)
        )
    }
}

@Composable
private fun SeriesListRow(
    seriesName: String,
    books: List<BookEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stacked cover visual for Series grouping
            Box(
                modifier = Modifier
                    .width(58.dp)
                    .height(80.dp)
            ) {
                books.getOrNull(1)?.let { second ->
                    BookCoverView(
                        book = second,
                        modifier = Modifier
                            .width(48.dp)
                            .aspectRatio(0.70f)
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp),
                        cornerRadius = 4.dp,
                        trackForTransition = false,
                    )
                }
                BookCoverView(
                    book = books.first(),
                    modifier = Modifier
                        .width(52.dp)
                        .aspectRatio(0.70f)
                        .align(Alignment.BottomStart),
                    cornerRadius = 5.dp,
                    trackForTransition = false,
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = seriesName,
                    color = colors.labelPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = books.first().author,
                    color = colors.labelSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "丛书 · ${books.size} 册",
                    color = colors.accentBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.labelTertiary
            )
        }
        HorizontalDivider(
            color = colors.divider.copy(alpha = 0.45f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 92.dp, end = 20.dp)
        )
    }
}

@Composable
private fun LibraryGridItem(
    book: BookEntity,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onMoreClick: (AnchorBoundsPx) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val registry = LocalBookCoverBoundsRegistry.current
    var coverBounds by remember { mutableStateOf<BookCoverSnapshotBounds?>(null) }
    var moreAnchor by remember { mutableStateOf(AnchorBoundsPx(0f, 0f, 72f, 72f)) }
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberApplePressScale(interaction, pressedScale = 0.955f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null) {
                registry?.pinClickOrigin(book.id, coverBounds)
                onClick()
            }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            BookCoverView(
                book = book,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f),
                cornerRadius = 7.dp,
                showFinishedBadge = true,
                transitionPriority = 2,
                onBoundsMeasured = { coverBounds = it },
            )
            if (selectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) colors.accentBlue else Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    color = colors.labelPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (book.isNew && book.progressPercent == 0) "新增" else "${book.progressPercent}%",
                    color = if (book.isNew && book.progressPercent == 0) colors.accentBlue else colors.labelSecondary,
                    fontSize = 11.sp,
                )
            }
            if (!selectionMode) {
                val gridMoreInteraction = remember { MutableInteractionSource() }
                val gridMoreScale = rememberApplePressScale(gridMoreInteraction, pressedScale = 0.84f)
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(36.dp)
                        .clickable(
                            interactionSource = gridMoreInteraction,
                            indication = null
                        ) { onMoreClick(moreAnchor) },
                    contentAlignment = Alignment.TopEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .graphicsLayer {
                                scaleX = gridMoreScale
                                scaleY = gridMoreScale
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
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "更多",
                            tint = colors.labelTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesGridItem(
    seriesName: String,
    books: List<BookEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberApplePressScale(interaction, pressedScale = 0.955f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
        ) {
            books.getOrNull(1)?.let { second ->
                BookCoverView(
                    book = second,
                    modifier = Modifier
                        .fillMaxSize(0.92f)
                        .align(Alignment.TopEnd),
                    cornerRadius = 6.dp,
                    trackForTransition = false,
                )
            }
            BookCoverView(
                book = books.first(),
                modifier = Modifier
                    .fillMaxSize(0.92f)
                    .align(Alignment.BottomStart),
                cornerRadius = 7.dp,
                trackForTransition = false,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text("${books.size} 册", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = seriesName,
            color = colors.labelPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "丛书合集",
            color = colors.accentBlue,
            fontSize = 11.sp,
        )
    }
}

/**
 * Matches Screenshot 5 & Video 00:02: popover content inside the single-container Liquid Glass Morph Button.
 */
@Composable
private fun LibraryLiquidGlassMenuContent(
    viewMode: LibraryViewMode,
    sortMode: LibrarySortMode,
    groupSeries: Boolean,
    onSelectMode: () -> Unit,
    onChangeViewMode: (LibraryViewMode) -> Unit,
    onChangeSortMode: (LibrarySortMode) -> Unit,
    onToggleGroupSeries: () -> Unit,
    onImportBooks: () -> Unit,
) {
    val colors = ReaderTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
            GlassMenuRow(
                label = "选择",
                leadingIcon = Icons.Rounded.CheckCircleOutline,
                checked = false,
                onClick = onSelectMode
            )

            HorizontalDivider(
                color = colors.divider.copy(alpha = 0.65f),
                thickness = 0.6.dp,
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp)
            )

            // Draggable Liquid Glass View Mode Switcher (网格 / 列表)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "显示方式",
                    color = colors.labelSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 4.dp)
                )
                LiquidGlassSegmentedControl(
                    items = listOf("网格", "列表"),
                    selectedIndex = if (viewMode == LibraryViewMode.GRID) 0 else 1,
                    onSelect = { idx ->
                        onChangeViewMode(if (idx == 0) LibraryViewMode.GRID else LibraryViewMode.LIST)
                    },
                    cornerRadius = 12.dp,
                    fontSizeSp = 12.5f,
                    itemHeight = 32.dp,
                    accentPill = true,
                )
            }

            // Draggable Liquid Glass Sort Mode Switcher (最近 / 书名 / 作者 / 手动)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "排序方式",
                    color = colors.labelSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 4.dp)
                )
                LiquidGlassSegmentedControl(
                    items = listOf("最近", "书名", "作者", "手动"),
                    selectedIndex = LibrarySortMode.entries.indexOf(sortMode).coerceAtLeast(0),
                    onSelect = { idx ->
                        onChangeSortMode(LibrarySortMode.entries[idx])
                    },
                    cornerRadius = 12.dp,
                    fontSizeSp = 11.5f,
                    itemHeight = 32.dp,
                    accentPill = true,
                )
            }

            HorizontalDivider(
                color = colors.divider.copy(alpha = 0.65f),
                thickness = 0.6.dp,
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp)
            )

            GlassMenuRow(
                label = "丛书自动归档",
                leadingIcon = Icons.Rounded.CollectionsBookmark,
                checked = groupSeries,
                onClick = onToggleGroupSeries
            )

            GlassMenuRow(
                label = "导入本地图书",
                leadingIcon = Icons.Rounded.UploadFile,
                checked = false,
                trailingArrow = true,
                onClick = onImportBooks
            )
    }
}

@Composable
private fun GlassMenuRow(
    label: String,
    leadingIcon: ImageVector?,
    checked: Boolean,
    trailingArrow: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = ReaderTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = colors.labelPrimary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(11.dp))
        }
        Text(
            text = label,
            color = colors.labelPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (trailingArrow) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.labelTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun CollectionsAndFilterSheet(
    visible: Boolean,
    anchorBounds: AnchorBoundsPx?,
    backdrop: Backdrop?,
    collections: List<CollectionEntity>,
    books: List<BookEntity>,
    allBooksCount: Int,
    crossRefs: List<BookCollectionCrossRef>,
    selectedCollectionId: String?,
    selectedFilter: LibraryFilter,
    onDismiss: () -> Unit,
    onSelectCollection: (String?) -> Unit,
    onSelectFilter: (LibraryFilter) -> Unit,
    onCreateCollection: (String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onImportBooks: () -> Unit,
) {
    val colors = ReaderTheme.colors
    var showNewColDialog by remember { mutableStateOf(false) }
    val glassChipBg = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f)
    val glassChipBorder = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)
    val glassDivider = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)

    LiquidGlassAnchoredMorphPopover(
        visible = visible,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = 322.dp,
        expandedHeight = 440.dp,
        expandedCornerRadius = 28.dp,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("合集与筛选", color = colors.labelPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(glassChipBg)
                            .border(0.7.dp, glassChipBorder, CircleShape)
                            .clickable(onClick = onImportBooks)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("+ 导入", color = colors.accentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(glassChipBg)
                            .border(0.7.dp, glassChipBorder, CircleShape)
                            .clickable { showNewColDialog = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("新建合集", color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Draggable Liquid Glass Type Filter Segmented Bar
            LiquidGlassSegmentedControl(
                items = LibraryFilter.entries.map { it.label },
                selectedIndex = LibraryFilter.entries.indexOf(selectedFilter).coerceAtLeast(0),
                onSelect = { idx -> onSelectFilter(LibraryFilter.entries[idx]) },
                cornerRadius = 13.dp,
                fontSizeSp = 11.5f,
                itemHeight = 32.dp,
                accentPill = true,
            )

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = glassDivider, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // All Books item
            CollectionRowItem(
                name = "全部图书",
                count = allBooksCount,
                selected = selectedCollectionId == null,
                canDelete = false,
                onClick = { onSelectCollection(null) },
                onDelete = {}
            )

            collections.forEach { col ->
                val count = when (col.id) {
                    "sys_want_to_read" -> books.count { it.isWantToRead }
                    "sys_finished" -> books.count { it.isFinished }
                    "sys_epub" -> books.count { it.format == "EPUB" }
                    "sys_pdf" -> books.count { it.format == "PDF" }
                    else -> crossRefs.count { it.collectionId == col.id }
                }
                CollectionRowItem(
                    name = col.name,
                    count = count,
                    selected = selectedCollectionId == col.id,
                    canDelete = !col.isSystem,
                    onClick = { onSelectCollection(col.id) },
                    onDelete = { onDeleteCollection(col.id) }
                )
            }
        }
    }

    if (showNewColDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewColDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("新建自定义合集", color = colors.labelPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("例如：哲学、专业课、待读") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateCollection(name.trim())
                            showNewColDialog = false
                        }
                    }
                ) {
                    Text("创建", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewColDialog = false }) {
                    Text("取消", color = colors.labelSecondary)
                }
            }
        )
    }
}

@Composable
private fun CollectionRowItem(
    name: String,
    count: Int,
    selected: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = ReaderTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) colors.accentBlue.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Folder,
            contentDescription = null,
            tint = if (selected) colors.accentBlue else colors.labelSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = name,
            color = if (selected) colors.accentBlue else colors.labelPrimary,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = count.toString(),
            color = colors.labelSecondary,
            fontSize = 14.sp
        )
        if (canDelete) {
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.DeleteOutline, "删除合集", tint = colors.labelTertiary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
