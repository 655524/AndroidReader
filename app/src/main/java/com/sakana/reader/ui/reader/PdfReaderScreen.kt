package com.sakana.reader.ui.reader

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.sakana.reader.data.local.AnnotationEntity
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.BookmarkEntity
import com.sakana.reader.data.local.PdfInkStrokeEntity
import com.sakana.reader.data.model.CustomHighlightColor
import com.sakana.reader.data.model.EpubChapterInfo
import com.sakana.reader.data.model.HighlightColor
import com.sakana.reader.data.model.ReaderSettings
import com.sakana.reader.data.model.TapZoneAction
import com.sakana.reader.data.model.allHighlightStyles
import com.sakana.reader.data.model.resolveHighlightStyle
import com.sakana.reader.data.repository.BookRepository
import com.sakana.reader.engine.NormalizedPoint
import com.sakana.reader.engine.PdfEngine
import com.sakana.reader.engine.PdfRectLocator
import com.sakana.reader.ui.components.AppleSlimSlider
import com.sakana.reader.ui.components.LiquidGlassBottomSheet
import com.sakana.reader.ui.components.LiquidGlassCircleButton
import com.sakana.reader.ui.components.LiquidGlassSegmentedControl
import com.sakana.reader.ui.components.LiquidGlassSurface
import com.sakana.reader.ui.components.sharePlainText
import com.sakana.reader.ui.theme.AndroidReaderTheme
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class PdfToolMode(val label: String) {
    VIEW("浏览"),
    PEN("钢笔"),
    HIGHLIGHTER("荧光笔"),
    AREA_NOTE("区域批注"),
}

@Composable
fun PdfReaderScreen(
    book: BookEntity,
    repo: BookRepository,
    isDarkTheme: Boolean,
    settings: ReaderSettings = ReaderSettings(),
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit = {},
    onToggleDarkTheme: (Boolean) -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    suppressSystemBarHide: Boolean = false,
    onRegisterVolumeKeyHandler: (((Boolean) -> Boolean)?) -> Unit = {},
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val scope = rememberCoroutineScope()

    val pdfFile = remember(book.filePath) { File(book.filePath) }
    val totalPages = book.totalPages.coerceAtLeast(1)
    var currentPage by remember { mutableIntStateOf(book.currentPage.coerceIn(0, totalPages - 1)) }
    val invertDark = isDarkTheme

    var showChrome by remember { mutableStateOf(false) }
    var markupMode by remember { mutableStateOf(false) }
    var toolMode by remember { mutableStateOf(PdfToolMode.VIEW) }
    var activePenColor by remember { mutableStateOf(Color(0xFFFF3B30)) }
    var activeHighlightColorKey by remember { mutableStateOf(HighlightColor.YELLOW.name) }
    val activeHighlightStyle = remember(activeHighlightColorKey, settings.customHighlightColors) {
        resolveHighlightStyle(activeHighlightColorKey, settings.customHighlightColors)
    }
    var isExporting by remember { mutableStateOf(false) }
    var showOverviewSheet by remember { mutableStateOf(false) }
    var showAnnotationsSheet by remember { mutableStateOf(false) }
    var showHighlightColorSheet by remember { mutableStateOf(false) }

    fun upsertCustomHighlightColor(custom: CustomHighlightColor) {
        onUpdateSettings { cur ->
            val next = cur.customHighlightColors.filterNot { it.id.equals(custom.id, ignoreCase = true) } + custom
            cur.copy(customHighlightColors = next.takeLast(16))
        }
    }

    fun removeCustomHighlightColor(id: String) {
        onUpdateSettings { cur ->
            cur.copy(customHighlightColors = cur.customHighlightColors.filterNot { it.id.equals(id, ignoreCase = true) })
        }
        if (activeHighlightColorKey.equals(id, ignoreCase = true)) {
            activeHighlightColorKey = HighlightColor.YELLOW.name
        }
    }

    val showPdfSystemTopBar = suppressSystemBarHide || showChrome || markupMode || showOverviewSheet || showAnnotationsSheet || showHighlightColorSheet
    DisposableEffect(showPdfSystemTopBar, invertDark) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, hostView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = !invertDark
            if (showPdfSystemTopBar) {
                controller.show(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.statusBars())
            }
        }
        onDispose {}
    }
    DisposableEffect(Unit) {
        onDispose {
            val window = (context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, hostView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Zoom & pan in View mode
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Active ink drawing points
    val liveStrokePoints = remember { mutableStateListOf<NormalizedPoint>() }
    var liveBoxStart by remember { mutableStateOf<NormalizedPoint?>(null) }
    var liveBoxEnd by remember { mutableStateOf<NormalizedPoint?>(null) }
    var pendingBoxLocator by remember { mutableStateOf<PdfRectLocator?>(null) }
    var editingAnnotation by remember { mutableStateOf<AnnotationEntity?>(null) }

    // Hierarchical Android back-gesture navigation inside PDF Reader
    BackHandler(enabled = true) {
        when {
            pendingBoxLocator != null -> pendingBoxLocator = null
            editingAnnotation != null -> editingAnnotation = null
            showHighlightColorSheet -> showHighlightColorSheet = false
            showOverviewSheet -> showOverviewSheet = false
            showAnnotationsSheet -> showAnnotationsSheet = false
            markupMode -> {
                markupMode = false
                toolMode = PdfToolMode.VIEW
            }
            else -> onBack()
        }
    }

    // Observe persistent PDF strokes, annotations & bookmarks
    val allStrokes by repo.observePdfStrokes(book.id).collectAsState(initial = emptyList())
    val annotations by repo.observeAnnotations(book.id).collectAsState(initial = emptyList())
    val bookmarks by repo.observeBookmarks(book.id).collectAsState(initial = emptyList())

    val pageStrokes = remember(allStrokes, currentPage) { allStrokes.filter { it.pageIndex == currentPage } }
    val pageAnnotations = remember(annotations, currentPage) { annotations.filter { it.pageIndex == currentPage } }
    val isBookmarkedHere = remember(bookmarks, currentPage) { bookmarks.any { it.pageIndex == currentPage } }

    // Accurate foreground-only active reading timer
    var lastInteractionElapsedMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    fun markPdfActive() {
        lastInteractionElapsedMs = SystemClock.elapsedRealtime()
    }
    ActiveReadingTracker(
        bookId = book.id,
        bookTitle = book.title,
        coverColorArgb = book.dominantColorArgb,
        lastInteractionElapsedMs = lastInteractionElapsedMs,
        repo = repo,
        onGoalCrossed = {
            onShowMessage("今日阅读目标已达成！")
        }
    )

    val latestSettings by rememberUpdatedState(settings)
    val latestCurrentPage by rememberUpdatedState(currentPage)
    val pdfVolumeKeyCanTurn = settings.volumeKeyPaging &&
        !showChrome && !markupMode && !showOverviewSheet && !showAnnotationsSheet && !showHighlightColorSheet &&
        pendingBoxLocator == null && editingAnnotation == null
    DisposableEffect(pdfVolumeKeyCanTurn, settings.volumeKeyInvert) {
        if (pdfVolumeKeyCanTurn) {
            onRegisterVolumeKeyHandler { isVolumeUp ->
                markPdfActive()
                val forward = if (latestSettings.volumeKeyInvert) isVolumeUp else !isVolumeUp
                val cur = latestCurrentPage
                if (forward && cur < totalPages - 1) {
                    currentPage = cur + 1
                } else if (!forward && cur > 0) {
                    currentPage = cur - 1
                }
                true
            }
        } else {
            onRegisterVolumeKeyHandler(null)
        }
        onDispose {
            onRegisterVolumeKeyHandler(null)
        }
    }

    val pdfSurfaceBg by animateColorAsState(
        targetValue = if (invertDark) Color(0xFF0A0A0C) else Color(0xFFE5E5EA),
        animationSpec = tween(260),
        label = "pdf_surface_bg"
    )
    val pdfBackdrop = rememberLayerBackdrop {
        drawRect(pdfSurfaceBg)
        drawContent()
    }

    // Persist reading progress (debounced while flipping + guaranteed flush on dispose)
    val appScope = remember(context) {
        (context.applicationContext as? com.sakana.reader.ReaderApplication)?.applicationScope
    }
    LaunchedEffect(currentPage) {
        val pct = if (totalPages <= 1) 100 else (((currentPage + 1).toFloat() / totalPages) * 100f).roundToInt()
        repo.updateReadingProgress(
            bookId = book.id,
            chapterIndex = 0,
            pageIndex = currentPage,
            scrollFraction = currentPage.toFloat() / (totalPages - 1).coerceAtLeast(1),
            progressPercent = pct,
        )
    }

    // Reusable PdfRenderSession with 3-page LRU cache + silent next-page prefetch!
    val renderSession = remember(book.filePath) { PdfEngine.openSession(pdfFile) }
    DisposableEffect(renderSession) {
        onDispose {
            val s = renderSession
            if (appScope != null) {
                appScope.launch { s.close() }
            } else {
                s.close()
            }
        }
    }

    // Render current page bitmap & prefetch adjacent page
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(true) }

    val density = LocalDensity.current
    val targetRenderWidthPx = remember(density) {
        with(density) { 460.dp.toPx().roundToInt().coerceIn(900, 1800) }
    }
    LaunchedEffect(currentPage, invertDark, renderSession, targetRenderWidthPx) {
        val cached = renderSession.getCached(currentPage, targetRenderWidthPx, invertDark)
        zoomScale = 1f
        panOffset = Offset.Zero
        if (cached != null) {
            pageBitmap = cached
            isRendering = false
        } else {
            isRendering = true
            val rendered = renderSession.renderPage(
                pageIndex = currentPage,
                targetWidthPx = targetRenderWidthPx,
                invertForDarkMode = invertDark,
            )
            pageBitmap = rendered
            isRendering = false
        }
        // Silently prefetch next page into LRU cache so the next turn is instantaneous
        if (currentPage + 1 < totalPages) {
            renderSession.renderPage(
                pageIndex = currentPage + 1,
                targetWidthPx = targetRenderWidthPx,
                invertForDarkMode = invertDark,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pageBitmap = null
        }
    }

    // Pre-decode saved strokes & annotation rects off the Canvas draw hot path!
    val decodedPageStrokes = remember(pageStrokes) {
        pageStrokes.map { stroke -> stroke to PdfEngine.decodePoints(stroke.pointsJson) }
    }
    val decodedPageAnnotations = remember(pageAnnotations, settings.customHighlightColors) {
        pageAnnotations.mapNotNull { ann ->
            val rect = PdfEngine.parseRectLocator(ann.locatorData) ?: return@mapNotNull null
            val hc = resolveHighlightStyle(ann.colorName, settings.customHighlightColors)
            Triple(ann, rect, hc)
        }
    }

    AndroidReaderTheme(darkTheme = invertDark) {
        val colors = ReaderTheme.colors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pdfSurfaceBg)
        ) {
            // Pure-Compose PDF page canvas recorded directly by Kyant0 Backdrop for live AGSL Liquid Glass!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(pdfBackdrop)
                    .background(pdfSurfaceBg)
                .then(
                    if (!markupMode || toolMode == PdfToolMode.VIEW) {
                        Modifier
                            .pointerInput(currentPage, totalPages) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (zoomScale * zoom).coerceIn(1f, 4f)
                                    zoomScale = nextScale
                                    panOffset = if (nextScale > 1.02f) {
                                        Offset(
                                            (panOffset.x + pan.x).coerceIn(-600f * nextScale, 600f * nextScale),
                                            (panOffset.y + pan.y).coerceIn(-900f * nextScale, 900f * nextScale)
                                        )
                                    } else {
                                        Offset.Zero
                                    }
                                }
                            }
                            .pointerInput(currentPage, totalPages, zoomScale) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (zoomScale > 1.2f) {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        } else {
                                            zoomScale = 2.2f
                                        }
                                    },
                                    onTap = { pos ->
                                        markPdfActive()
                                        if (showChrome) {
                                            showChrome = false
                                        } else if (zoomScale <= 1.05f) {
                                            val rx = pos.x / size.width.coerceAtLeast(1)
                                            val ry = pos.y / size.height.coerceAtLeast(1)
                                            when (latestSettings.resolveTapAction(rx, ry)) {
                                                TapZoneAction.PREV_PAGE -> if (currentPage > 0) currentPage--
                                                TapZoneAction.NEXT_PAGE -> if (currentPage < totalPages - 1) currentPage++
                                                TapZoneAction.TOGGLE_MENU -> showChrome = true
                                                TapZoneAction.NONE -> Unit
                                            }
                                        } else {
                                            showChrome = true
                                        }
                                    }
                                )
                            }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            val bmp = pageBitmap
            if (isRendering && bmp == null) {
                CircularProgressIndicator(color = colors.accentBlue)
            } else if (bmp != null && !bmp.isRecycled) {
                val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.4f, 2.2f)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (invertDark) Color(0xFF18181B) else Color.White)
                    ) {
                        Crossfade(
                            targetState = bmp,
                            animationSpec = tween(170),
                            label = "pdf_page_crossfade"
                        ) { targetBmp ->
                            if (!targetBmp.isRecycled) {
                                Image(
                                    bitmap = targetBmp.asImageBitmap(),
                                    contentDescription = "PDF 第 ${currentPage + 1} 页",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Annotations + Ink Overlay Canvas
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (markupMode && toolMode != PdfToolMode.VIEW) {
                                        Modifier.pointerInput(toolMode, activePenColor, activeHighlightStyle, currentPage) {
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    val nx = (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    val ny = (start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    if (toolMode == PdfToolMode.AREA_NOTE) {
                                                        liveBoxStart = NormalizedPoint(nx, ny)
                                                        liveBoxEnd = NormalizedPoint(nx, ny)
                                                    } else {
                                                        liveStrokePoints.clear()
                                                        liveStrokePoints.add(NormalizedPoint(nx, ny))
                                                    }
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    if (toolMode == PdfToolMode.AREA_NOTE) {
                                                        liveBoxEnd = NormalizedPoint(nx, ny)
                                                    } else {
                                                        liveStrokePoints.add(NormalizedPoint(nx, ny))
                                                    }
                                                },
                                                onDragEnd = {
                                                    if (toolMode == PdfToolMode.AREA_NOTE) {
                                                        val s = liveBoxStart
                                                        val e = liveBoxEnd
                                                        liveBoxStart = null
                                                        liveBoxEnd = null
                                                        if (s != null && e != null) {
                                                            val rect = PdfRectLocator(
                                                                left = min(s.x, e.x),
                                                                top = min(s.y, e.y),
                                                                right = max(s.x, e.x),
                                                                bottom = max(s.y, e.y),
                                                            )
                                                            if (rect.right - rect.left > 0.03f && rect.bottom - rect.top > 0.015f) {
                                                                pendingBoxLocator = rect
                                                            }
                                                        }
                                                    } else if (liveStrokePoints.size >= 2) {
                                                        val isHl = toolMode == PdfToolMode.HIGHLIGHTER
                                                        val strokeColor = if (isHl) activeHighlightStyle.composeColor else activePenColor
                                                        val pts = liveStrokePoints.toList()
                                                        liveStrokePoints.clear()
                                                        scope.launch {
                                                            repo.addPdfStroke(
                                                                PdfInkStrokeEntity(
                                                                    id = UUID.randomUUID().toString(),
                                                                    bookId = book.id,
                                                                    pageIndex = currentPage,
                                                                    colorArgb = strokeColor.toArgb(),
                                                                    strokeWidthRatio = if (isHl) 0.028f else 0.006f,
                                                                    isHighlighter = isHl,
                                                                    pointsJson = PdfEngine.encodePoints(pts),
                                                                )
                                                            )
                                                        }
                                                    } else {
                                                        liveStrokePoints.clear()
                                                    }
                                                },
                                                onDragCancel = {
                                                    liveStrokePoints.clear()
                                                    liveBoxStart = null
                                                    liveBoxEnd = null
                                                }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            val w = size.width
                            val h = size.height

                            // 1. Saved highlight / note rectangles (pre-parsed outside draw loop!)
                            decodedPageAnnotations.forEach { (_, rect, hc) ->
                                val left = rect.left * w
                                val top = rect.top * h
                                val rw = (rect.right - rect.left) * w
                                val rh = (rect.bottom - rect.top) * h
                                if (hc.isUnderline) {
                                    drawLine(
                                        color = hc.composeColor,
                                        start = Offset(left, top + rh),
                                        end = Offset(left + rw, top + rh),
                                        strokeWidth = 3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                } else {
                                    drawRoundRect(
                                        color = hc.composeColor.copy(alpha = 0.36f),
                                        topLeft = Offset(left, top),
                                        size = Size(rw, rh),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                    )
                                }
                            }

                            // 2. Saved ink strokes (pre-decoded points!)
                            decodedPageStrokes.forEach { (stroke, pts) ->
                                if (pts.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(pts[0].x * w, pts[0].y * h)
                                        for (k in 1 until pts.size) {
                                            lineTo(pts[k].x * w, pts[k].y * h)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(stroke.colorArgb).copy(alpha = if (stroke.isHighlighter) 0.36f else 0.92f),
                                        style = Stroke(
                                            width = (stroke.strokeWidthRatio * w).coerceAtLeast(2f),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }

                            // 3. Live drawing stroke
                            if (liveStrokePoints.size >= 2) {
                                val path = Path().apply {
                                    moveTo(liveStrokePoints[0].x * w, liveStrokePoints[0].y * h)
                                    for (k in 1 until liveStrokePoints.size) {
                                        lineTo(liveStrokePoints[k].x * w, liveStrokePoints[k].y * h)
                                    }
                                }
                                val isHl = toolMode == PdfToolMode.HIGHLIGHTER
                                val c = if (isHl) activeHighlightStyle.composeColor else activePenColor
                                drawPath(
                                    path = path,
                                    color = c.copy(alpha = if (isHl) 0.38f else 0.92f),
                                    style = Stroke(
                                        width = ((if (isHl) 0.028f else 0.006f) * w).coerceAtLeast(2f),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            // 4. Live selection box
                            val s = liveBoxStart
                            val e = liveBoxEnd
                            if (s != null && e != null) {
                                val l = min(s.x, e.x) * w
                                val t = min(s.y, e.y) * h
                                val rw = (max(s.x, e.x) - min(s.x, e.x)) * w
                                val rh = (max(s.y, e.y) - min(s.y, e.y)) * h
                                drawRoundRect(
                                    color = activeHighlightStyle.composeColor.copy(alpha = 0.35f),
                                    topLeft = Offset(l, t),
                                    size = Size(rw, rh),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Liquid Glass Chrome Bar
        AnimatedVisibility(
            visible = showChrome || markupMode,
            enter = fadeIn(tween(190)) +
                slideInVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)) { -it / 2 } +
                scaleIn(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.96f),
            exit = fadeOut(tween(150)) +
                slideOutVertically(tween(180)) { -it / 2 } +
                scaleOut(tween(160), targetScale = 0.97f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LiquidGlassCircleButton(
                    backdrop = pdfBackdrop,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    crystalClear = true,
                    onClick = onBack,
                )

                LiquidGlassSurface(
                    backdrop = pdfBackdrop,
                    shape = CircleShape,
                    blurRadius = 3.2.dp,
                    refractionHeight = 16.dp,
                    refractionAmount = 30.dp,
                    chromaticAberration = true,
                    crystalClear = true,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = book.title,
                            color = colors.labelPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "第 ${currentPage + 1} / $totalPages 页",
                            color = colors.labelSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassCircleButton(
                        backdrop = pdfBackdrop,
                        icon = Icons.Rounded.Draw,
                        contentDescription = "标记批注模式",
                        crystalClear = true,
                        iconTint = if (markupMode) colors.accentBlue else colors.labelPrimary,
                        onClick = {
                            markupMode = !markupMode
                            toolMode = if (markupMode) PdfToolMode.PEN else PdfToolMode.VIEW
                            if (markupMode) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            }
                        }
                    )
                    LiquidGlassCircleButton(
                        backdrop = pdfBackdrop,
                        icon = Icons.Rounded.DarkMode,
                        contentDescription = "深色护眼模式",
                        crystalClear = true,
                        iconTint = if (invertDark) colors.accentBlue else colors.labelPrimary,
                        onClick = { onToggleDarkTheme(!invertDark) }
                    )
                    LiquidGlassCircleButton(
                        backdrop = pdfBackdrop,
                        icon = if (isBookmarkedHere) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "书签",
                        crystalClear = true,
                        iconTint = if (isBookmarkedHere) Color(0xFFFF453A) else colors.labelPrimary,
                        onClick = {
                            scope.launch {
                                if (isBookmarkedHere) {
                                    repo.deleteBookmarkAt(book.id, 0, currentPage)
                                    onShowMessage("已移除本页书签")
                                } else {
                                    repo.insertBookmark(
                                        BookmarkEntity(
                                            id = UUID.randomUUID().toString(),
                                            bookId = book.id,
                                            chapterIndex = 0,
                                            chapterTitle = "第 ${currentPage + 1} 页",
                                            pageIndex = currentPage,
                                            previewText = "${book.title} · 第 ${currentPage + 1} 页",
                                        )
                                    )
                                    onShowMessage("已添加第 ${currentPage + 1} 页书签")
                                }
                            }
                        }
                    )
                    LiquidGlassCircleButton(
                        backdrop = pdfBackdrop,
                        icon = Icons.Rounded.IosShare,
                        contentDescription = "导出带批注 PDF",
                        crystalClear = true,
                        onClick = {
                            if (isExporting) return@LiquidGlassCircleButton
                            scope.launch {
                                isExporting = true
                                onShowMessage("正在生成带批注的 PDF…")
                                runCatching {
                                    val strokes = repo.getPdfStrokesOnce(book.id)
                                    val anns = repo.getAnnotationsOnce(book.id)
                                    val outFile = File(context.cacheDir, "exported_${book.title.take(24)}_${System.currentTimeMillis()}.pdf")
                                    PdfEngine.exportAnnotatedPdf(pdfFile, outFile, strokes, anns)
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "导出带批注的 PDF"))
                                }.onFailure {
                                    onShowMessage("导出失败：${it.message}")
                                }
                                isExporting = false
                            }
                        }
                    )
                }
            }
        }

        // Bottom Liquid Glass Markup Palette OR Page Scrubber Dock
        AnimatedVisibility(
            visible = showChrome || markupMode,
            enter = fadeIn(tween(190)) +
                slideInVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)) { it / 2 } +
                scaleIn(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.96f),
            exit = fadeOut(tween(150)) +
                slideOutVertically(tween(180)) { it / 2 } +
                scaleOut(tween(160), targetScale = 0.97f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
            AnimatedContent(
                targetState = markupMode,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 360f),
                        initialScale = 0.72f,
                        transformOrigin = TransformOrigin(0.75f, 1f)
                    )) togetherWith
                        (fadeOut(tween(130)) + scaleOut(
                            animationSpec = tween(150),
                            targetScale = 0.84f,
                            transformOrigin = TransformOrigin(0.75f, 1f)
                        ))
                },
                label = "pdf_bottom_dock_mode"
            ) { isMarkup ->
            if (isMarkup) {
                LiquidGlassSurface(
                    backdrop = pdfBackdrop,
                    shape = RoundedCornerShape(26.dp),
                    blurRadius = 3.5.dp,
                    refractionHeight = 18.dp,
                    refractionAmount = 34.dp,
                    chromaticAberration = true,
                    crystalClear = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Draggable Liquid Glass tool selector bar
                        val pdfModes = listOf(
                            PdfToolMode.VIEW to "浏览",
                            PdfToolMode.PEN to "钢笔",
                            PdfToolMode.HIGHLIGHTER to "荧光",
                            PdfToolMode.AREA_NOTE to "框注",
                        )
                        LiquidGlassSegmentedControl(
                            items = pdfModes.map { it.second },
                            selectedIndex = pdfModes.indexOfFirst { it.first == toolMode }.coerceAtLeast(0),
                            onSelect = { idx -> toolMode = pdfModes[idx].first },
                            cornerRadius = 13.dp,
                            fontSizeSp = 12.5f,
                            itemHeight = 32.dp,
                            accentPill = true,
                        )

                        // Color dots + Undo + Clear page
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (toolMode == PdfToolMode.PEN) {
                                    listOf(
                                        Color(0xFFFF3B30),
                                        Color(0xFF0A84FF),
                                        Color(0xFF30D158),
                                        Color(0xFFFF9F0A),
                                        if (invertDark) Color.White else Color.Black,
                                    ).forEach { c ->
                                        val sel = activePenColor == c
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                                .border(if (sel) 2.5.dp else 0.8.dp, colors.labelPrimary, CircleShape)
                                                .clickable { activePenColor = c }
                                        )
                                    }
                                } else {
                                    val pdfHighlightStyles = remember(settings.customHighlightColors) {
                                        allHighlightStyles(settings.customHighlightColors)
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
                                    pdfHighlightStyles.forEach { st ->
                                        HighlightSwatchButton(
                                            style = st,
                                            selected = activeHighlightStyle.storageKey == st.storageKey,
                                            sizeDp = 25.dp,
                                            onClick = { activeHighlightColorKey = st.storageKey }
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(25.dp)
                                            .clip(CircleShape)
                                            .background(colors.elevatedSurface)
                                            .border(1.5.dp, rainbowRing, CircleShape)
                                            .clickable { showHighlightColorSheet = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "自定义高亮颜色",
                                            tint = colors.labelPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            Row {
                                IconButton(
                                    onClick = {
                                        val last = pageStrokes.lastOrNull() ?: return@IconButton
                                        scope.launch { repo.deletePdfStroke(last.id) }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, "撤销笔迹", tint = colors.labelPrimary, modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            repo.clearPdfStrokesOnPage(book.id, currentPage)
                                            onShowMessage("已清空本页手绘")
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, "清空本页", tint = colors.destructiveRed, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                LiquidGlassSurface(
                    backdrop = pdfBackdrop,
                    shape = RoundedCornerShape(26.dp),
                    blurRadius = 3.5.dp,
                    refractionHeight = 18.dp,
                    refractionAmount = 34.dp,
                    chromaticAberration = true,
                    crystalClear = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        if (totalPages > 1) {
                            AppleSlimSlider(
                                value = currentPage.toFloat() / (totalPages - 1).coerceAtLeast(1),
                                onValueChange = { frac ->
                                    currentPage = (frac * (totalPages - 1)).roundToInt().coerceIn(0, totalPages - 1)
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = {
                                        showChrome = false
                                        showOverviewSheet = true
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.GridView, "页面缩略图", tint = colors.labelPrimary, modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = {
                                        showChrome = false
                                        showAnnotationsSheet = true
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, "批注与书签", tint = colors.labelPrimary, modifier = Modifier.size(20.dp))
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (currentPage > 0) currentPage-- },
                                    enabled = currentPage > 0,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "上一页", tint = colors.labelPrimary)
                                }
                                Text(
                                    text = "${currentPage + 1} / $totalPages",
                                    color = colors.labelPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                IconButton(
                                    onClick = { if (currentPage < totalPages - 1) currentPage++ },
                                    enabled = currentPage < totalPages - 1,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "下一页", tint = colors.labelPrimary)
                                }
                            }
                        }
                    }
                }
            }
            }
            }
        }
            // In-window Liquid Glass PDF Page Grid Overview Sheet
            LiquidGlassBottomSheet(
                visible = showOverviewSheet,
                backdrop = pdfBackdrop,
                onDismiss = { showOverviewSheet = false },
                expandOrigin = TransformOrigin(0.11f, 0.94f),
            ) {
                val glassTileBg = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f)
                val glassTileBorder = if (colors.isDark) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.06f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(470.dp)
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 18.dp)
                ) {
                    Text("页面总览 ($totalPages 页)", color = colors.labelPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(14.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(totalPages) { pageIdx ->
                            val isCur = pageIdx == currentPage
                            Box(
                                modifier = Modifier
                                    .aspectRatio(0.74f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isCur) colors.accentBlue.copy(alpha = if (colors.isDark) 0.24f else 0.15f)
                                        else glassTileBg
                                    )
                                    .border(
                                        if (isCur) 1.6.dp else 0.7.dp,
                                        if (isCur) colors.accentBlue else glassTileBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        currentPage = pageIdx
                                        showOverviewSheet = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${pageIdx + 1}",
                                        color = if (isCur) colors.accentBlue else colors.labelPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (bookmarks.any { it.pageIndex == pageIdx }) {
                                        Icon(Icons.Rounded.Bookmark, null, tint = Color(0xFFFF453A), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // In-window Liquid Glass PDF TOC / Annotations / Bookmarks Sheet
            val pageEntries = remember(totalPages) {
                (0 until totalPages).map { idx ->
                    EpubChapterInfo(idx, "第 ${idx + 1} 页", "", idx + 1, 1)
                }
            }
            ReaderTocAndAnnotationsSheet(
                visible = showAnnotationsSheet,
                backdrop = pdfBackdrop,
                bookTitle = book.title,
                chapters = pageEntries,
                currentChapterIndex = currentPage,
                annotations = annotations,
                bookmarks = bookmarks,
                customColors = settings.customHighlightColors,
                initialTab = 1,
                expandOrigin = TransformOrigin(0.24f, 0.94f),
                onDismiss = { showAnnotationsSheet = false },
                onSelectChapter = { currentPage = it.coerceIn(0, totalPages - 1) },
                onSelectAnnotation = { currentPage = it.pageIndex.coerceIn(0, totalPages - 1) },
                onEditAnnotation = {
                    showAnnotationsSheet = false
                    editingAnnotation = it
                },
                onDeleteAnnotation = { id -> scope.launch { repo.deleteAnnotation(id) } },
                onExportAnnotations = {
                    scope.launch {
                        val md = repo.formatAnnotationsAsMarkdown(book)
                        sharePlainText(context, "${book.title} - 批注与笔记", md)
                    }
                },
                onSelectBookmark = { currentPage = it.pageIndex.coerceIn(0, totalPages - 1) },
                onDeleteBookmark = { id -> scope.launch { repo.deleteBookmark(id) } },
            )
        }

        CustomHighlightColorEditorSheet(
            visible = showHighlightColorSheet,
            backdrop = pdfBackdrop,
            customColors = settings.customHighlightColors,
            confirmLabel = "保存并使用",
            onSaveColor = { custom ->
                upsertCustomHighlightColor(custom)
                activeHighlightColorKey = custom.id
                showHighlightColorSheet = false
                onShowMessage("已添加并选用「${custom.name}」")
            },
            onDeleteColor = { id ->
                removeCustomHighlightColor(id)
                onShowMessage("已移除自定义高亮色")
            },
            onDismiss = { showHighlightColorSheet = false },
        )

        // Create Area Highlight / Note Dialog
        if (pendingBoxLocator != null) {
            val loc = pendingBoxLocator!!
            NoteEditorDialog(
                selectedText = "第 ${currentPage + 1} 页区域批注",
                initialNote = "",
                initialColorName = activeHighlightStyle.storageKey,
                customColors = settings.customHighlightColors,
                onAddCustomColor = { custom -> upsertCustomHighlightColor(custom) },
                onDismiss = { pendingBoxLocator = null },
                onSave = { noteText, colorKey ->
                    pendingBoxLocator = null
                    scope.launch {
                        repo.saveAnnotation(
                            AnnotationEntity(
                                id = UUID.randomUUID().toString(),
                                bookId = book.id,
                                chapterIndex = 0,
                                chapterTitle = "第 ${currentPage + 1} 页",
                                pageIndex = currentPage,
                                selectedText = noteText.ifBlank { "第 ${currentPage + 1} 页高亮标记" },
                                noteText = noteText,
                                colorName = colorKey,
                                locatorData = PdfEngine.encodeRectLocator(loc),
                            )
                        )
                        onShowMessage("已添加区域批注")
                    }
                }
            )
        }

        if (editingAnnotation != null) {
            val ann = editingAnnotation!!
            NoteEditorDialog(
                selectedText = ann.selectedText,
                initialNote = ann.noteText,
                initialColorName = ann.colorName,
                customColors = settings.customHighlightColors,
                onAddCustomColor = { custom -> upsertCustomHighlightColor(custom) },
                onDismiss = { editingAnnotation = null },
                onSave = { note, colorKey ->
                    editingAnnotation = null
                    scope.launch {
                        repo.saveAnnotation(ann.copy(noteText = note, colorName = colorKey, updatedAt = System.currentTimeMillis()))
                    }
                },
                onDelete = {
                    editingAnnotation = null
                    scope.launch { repo.deleteAnnotation(ann.id) }
                }
            )
        }
    }
}
