package com.sakana.reader.ui.reader

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.sakana.reader.data.model.EpubTocEntry
import com.sakana.reader.data.model.HighlightColor
import com.sakana.reader.data.model.ReaderSettings
import com.sakana.reader.data.model.TapZoneAction
import com.sakana.reader.data.model.allHighlightStyles
import com.sakana.reader.data.model.resolveHighlightStyle
import com.sakana.reader.data.repository.BookRepository
import com.sakana.reader.engine.ChineseScriptConverter
import com.sakana.reader.engine.NormalizedPoint
import com.sakana.reader.engine.PdfEngine
import com.sakana.reader.engine.PdfOutlineEntry
import com.sakana.reader.engine.PdfRectLocator
import com.sakana.reader.engine.PdfReflowPage
import com.sakana.reader.engine.PdfRenderedPage
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.AppleSlimSlider
import com.sakana.reader.ui.components.LiquidGlassAnchoredMorphPopover
import com.sakana.reader.ui.components.LiquidGlassCircleButton
import com.sakana.reader.ui.components.LiquidGlassSegmentedControl
import com.sakana.reader.ui.components.LiquidGlassSurface
import com.sakana.reader.ui.components.sharePlainText
import com.sakana.reader.ui.components.morphTriggerVisibility
import com.sakana.reader.ui.components.MorphIconMotion
import com.sakana.reader.ui.components.toAnchorBoundsPx
import com.sakana.reader.ui.theme.AndroidReaderTheme
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class PdfToolMode(val label: String) {
    VIEW("浏览"),
    PEN("钢笔"),
    HIGHLIGHTER("荧光笔"),
    AREA_NOTE("区域批注"),
}

private enum class PdfViewMode(val label: String) {
    AUTO_CROP("切白边"),
    FIT_SCREEN("整页"),
    CONTINUOUS("连续滚动"),
    REFLOW("重排"),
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
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    val pdfFile = remember(book.filePath) { File(book.filePath) }
    val totalPages = book.totalPages.coerceAtLeast(1)
    var currentPage by remember { mutableIntStateOf(book.currentPage.coerceIn(0, totalPages - 1)) }
    val invertDark = isDarkTheme

    var viewMode by remember { mutableStateOf(PdfViewMode.AUTO_CROP) }
    var isLandscapeLocked by remember { mutableStateOf(false) }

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
    var overviewSheetAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var showAnnotationsSheet by remember { mutableStateOf(false) }
    var annotationsSheetAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var showHighlightColorSheet by remember { mutableStateOf(false) }
    var showReflowStyleSheet by remember { mutableStateOf(false) }
    var reflowStyleAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var highlightColorAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }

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

    // Restore screen orientation cleanly when exiting PDF Reader
    DisposableEffect(Unit) {
        onDispose {
            val activity = context as? Activity
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // True immersive full-screen: hides BOTH status bar AND navigation bar when reading cleanly!
    val showPdfSystemBars = suppressSystemBarHide || showChrome || markupMode || showOverviewSheet || showAnnotationsSheet || showHighlightColorSheet || showReflowStyleSheet
    DisposableEffect(showPdfSystemBars, invertDark) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, hostView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = !invertDark
            controller.isAppearanceLightNavigationBars = !invertDark
            if (showPdfSystemBars) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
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

    // Zoom & pan in single-page / continuous mode
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var settledZoomForRender by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(zoomScale) {
        delay(200L)
        settledZoomForRender = zoomScale
    }

    // Active ink drawing points
    val liveStrokePoints = remember { mutableStateListOf<NormalizedPoint>() }
    var liveBoxStart by remember { mutableStateOf<NormalizedPoint?>(null) }
    var liveBoxEnd by remember { mutableStateOf<NormalizedPoint?>(null) }
    var pendingBoxLocator by remember { mutableStateOf<PdfRectLocator?>(null) }
    var editingAnnotation by remember { mutableStateOf<AnnotationEntity?>(null) }

    // Continuous vertical scroll list state
    val continuousListState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)
    val reflowListState = rememberLazyListState()
    var continuousJumpNonce by remember { mutableIntStateOf(0) }
    var reflowJumpNonce by remember { mutableIntStateOf(0) }

    fun jumpToPage(target: Int) {
        val clamped = target.coerceIn(0, totalPages - 1)
        currentPage = clamped
        if (viewMode == PdfViewMode.CONTINUOUS) {
            continuousJumpNonce++
        } else if (viewMode == PdfViewMode.REFLOW) {
            reflowJumpNonce++
        }
    }

    LaunchedEffect(viewMode, continuousJumpNonce) {
        if (viewMode == PdfViewMode.CONTINUOUS) {
            continuousListState.scrollToItem(currentPage.coerceIn(0, totalPages - 1))
        }
    }
    val visibleContinuousPage by remember {
        derivedStateOf { continuousListState.firstVisibleItemIndex.coerceIn(0, totalPages - 1) }
    }
    LaunchedEffect(visibleContinuousPage, viewMode) {
        if (viewMode == PdfViewMode.CONTINUOUS && visibleContinuousPage != currentPage) {
            currentPage = visibleContinuousPage
        }
    }

    // Hierarchical Android back-gesture navigation inside PDF Reader
    BackHandler(enabled = true) {
        when {
            pendingBoxLocator != null -> pendingBoxLocator = null
            editingAnnotation != null -> editingAnnotation = null
            showReflowStyleSheet -> showReflowStyleSheet = false
            showHighlightColorSheet -> showHighlightColorSheet = false
            showOverviewSheet -> showOverviewSheet = false
            showAnnotationsSheet -> showAnnotationsSheet = false
            markupMode -> {
                markupMode = false
                toolMode = PdfToolMode.VIEW
            }
            showChrome -> showChrome = false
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

    // Extract native embedded PDF Outline / Bookmarks asynchronously
    var pdfOutline by remember(book.filePath) { mutableStateOf<List<PdfOutlineEntry>>(emptyList()) }
    LaunchedEffect(book.filePath, totalPages) {
        pdfOutline = PdfEngine.extractOutline(pdfFile, totalPages)
    }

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
        !showChrome && !markupMode && !showOverviewSheet && !showAnnotationsSheet && !showHighlightColorSheet && !showReflowStyleSheet &&
        pendingBoxLocator == null && editingAnnotation == null
    DisposableEffect(pdfVolumeKeyCanTurn, settings.volumeKeyInvert) {
        if (pdfVolumeKeyCanTurn) {
            onRegisterVolumeKeyHandler { isVolumeUp ->
                markPdfActive()
                val forward = if (latestSettings.volumeKeyInvert) isVolumeUp else !isVolumeUp
                val cur = latestCurrentPage
                if (forward && cur < totalPages - 1) {
                    jumpToPage(cur + 1)
                } else if (!forward && cur > 0) {
                    jumpToPage(cur - 1)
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

    // Seamless full-bleed background matching exact PDF paper color (zero ugly grey borders!)
    val pdfSurfaceBg by animateColorAsState(
        targetValue = if (invertDark) Color(0xFF0E0E0E) else Color.White,
        animationSpec = tween(240),
        label = "pdf_surface_bg"
    )
    val pdfBackdrop = rememberLayerBackdrop {
        drawRect(pdfSurfaceBg)
        drawContent()
    }

    // Persist reading progress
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

    // Reusable PdfRenderSession with high-DPI cache + thumbnail cache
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

    // Adaptive supersampled render width (sharper base + automatic zoom-adaptive crisp re-render!)
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }.coerceAtLeast(720f)
    val baseRenderWidthPx = remember(screenWidthPx) {
        (screenWidthPx * 1.75f).roundToInt().coerceIn(1400, 2400)
    }
    val effectiveRenderWidthPx = remember(baseRenderWidthPx, settledZoomForRender, screenWidthPx) {
        if (settledZoomForRender > 1.35f) {
            (screenWidthPx * settledZoomForRender.coerceAtMost(2.8f)).roundToInt().coerceIn(baseRenderWidthPx, 3600)
        } else {
            baseRenderWidthPx
        }
    }

    val autoCropActive = viewMode == PdfViewMode.AUTO_CROP
    var renderedPage by remember { mutableStateOf<PdfRenderedPage?>(null) }
    var prevRenderedPage by remember { mutableStateOf<PdfRenderedPage?>(null) }
    var nextRenderedPage by remember { mutableStateOf<PdfRenderedPage?>(null) }
    var isRendering by remember { mutableStateOf(true) }
    var renderError by remember { mutableStateOf<String?>(null) }
    var reflowPages by remember(pdfFile) { mutableStateOf<List<PdfReflowPage>?>(null) }
    var isReflowLoading by remember(pdfFile) { mutableStateOf(false) }

    LaunchedEffect(viewMode, pdfFile) {
        if (viewMode == PdfViewMode.REFLOW && reflowPages == null && !isReflowLoading) {
            isReflowLoading = true
            reflowPages = PdfEngine.extractReflowPages(pdfFile, totalPages)
            isReflowLoading = false
        }
    }
    LaunchedEffect(viewMode, reflowJumpNonce, reflowPages) {
        val pages = reflowPages
        if (viewMode == PdfViewMode.REFLOW && !pages.isNullOrEmpty()) {
            val targetIdx = pages.indexOfFirst { it.pageIndex >= currentPage }
                .takeIf { it >= 0 } ?: pages.lastIndex
            reflowListState.scrollToItem(targetIdx)
        }
    }
    val visibleReflowPageIndex by remember {
        derivedStateOf {
            val pages = reflowPages ?: return@derivedStateOf currentPage
            val idx = reflowListState.firstVisibleItemIndex
            pages.getOrNull(idx)?.pageIndex ?: currentPage
        }
    }
    LaunchedEffect(visibleReflowPageIndex, viewMode, reflowPages) {
        if (viewMode == PdfViewMode.REFLOW && !reflowPages.isNullOrEmpty() && visibleReflowPageIndex != currentPage) {
            currentPage = visibleReflowPageIndex.coerceIn(0, totalPages - 1)
        }
    }

    // Reset zoom/pan when changing page in single-page mode
    LaunchedEffect(currentPage, viewMode) {
        if (viewMode != PdfViewMode.CONTINUOUS) {
            zoomScale = 1f
            panOffset = Offset.Zero
            settledZoomForRender = 1f
        }
    }

    // Render current page in single-page modes + prefetch next & previous page silently
    LaunchedEffect(currentPage, invertDark, autoCropActive, renderSession, effectiveRenderWidthPx, viewMode) {
        if (viewMode == PdfViewMode.CONTINUOUS || viewMode == PdfViewMode.REFLOW) return@LaunchedEffect
        renderError = null
        val cached = renderSession.getCachedPage(currentPage, effectiveRenderWidthPx, invertDark, autoCropActive)
        if (cached != null) {
            renderedPage = cached
            isRendering = false
        } else {
            // Keep lower-res cached page visible while upgrading to high-DPI zoomed render (zero flicker!)
            val fallbackCached = renderSession.getCachedPage(currentPage, baseRenderWidthPx, invertDark, autoCropActive)
            if (fallbackCached != null) {
                renderedPage = fallbackCached
                isRendering = false
            } else {
                isRendering = true
            }
            val fresh = renderSession.renderPage(
                pageIndex = currentPage,
                targetWidthPx = effectiveRenderWidthPx,
                invertForDarkMode = invertDark,
                autoCropMargins = autoCropActive,
            )
            if (fresh != null) {
                renderedPage = fresh
                renderError = null
            } else {
                renderError = renderSession.lastError ?: "无法渲染第 ${currentPage + 1} 页"
            }
            isRendering = false
        }
        // Silently prefetch next AND previous pages at base crisp resolution so drag-underlay & commit are 0-flicker
        nextRenderedPage = if (currentPage + 1 < totalPages) {
            renderSession.getCachedPage(currentPage + 1, baseRenderWidthPx, invertDark, autoCropActive)
                ?: renderSession.renderPage(currentPage + 1, baseRenderWidthPx, invertDark, autoCropActive)
        } else {
            null
        }
        prevRenderedPage = if (currentPage - 1 >= 0) {
            renderSession.getCachedPage(currentPage - 1, baseRenderWidthPx, invertDark, autoCropActive)
                ?: renderSession.renderPage(currentPage - 1, baseRenderWidthPx, invertDark, autoCropActive)
        } else {
            null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            renderedPage = null
            prevRenderedPage = null
            nextRenderedPage = null
        }
    }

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

    val swipeThresholdPx = with(density) { 64.dp.toPx() }

    AndroidReaderTheme(darkTheme = invertDark) {
        val colors = ReaderTheme.colors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pdfSurfaceBg)
        ) {
            // Full-bleed edge-to-edge PDF canvas recorded by Kyant0 Backdrop for live AGSL Liquid Glass!
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(pdfBackdrop)
                    .background(pdfSurfaceBg),
                contentAlignment = Alignment.Center
            ) {
                val vpWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val vpHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                if (viewMode == PdfViewMode.REFLOW && !markupMode) {
                    val reflowBg = settings.presetTheme.bgColor(invertDark)
                    val reflowFg = settings.presetTheme.textColor(invertDark)
                    val padH = settings.marginHorizontalDp.roundToInt().coerceIn(12, 72).dp
                    val paraGap = (settings.fontSizeSp * settings.paragraphSpacingEm).coerceIn(0f, 36f).dp
                    val weight = FontWeight(settings.fontWeightValue.coerceIn(300, 700))
                    val pages = reflowPages
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(reflowBg)
                            .clickable(
                                indication = null,
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            ) { showChrome = !showChrome }
                    ) {
                        when {
                            isReflowLoading || pages == null -> {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(color = colors.accentBlue, strokeWidth = 2.5.dp)
                                    Text("正在提取文字并智能重排…", color = reflowFg.copy(alpha = 0.72f), fontSize = 14.sp)
                                }
                            }
                            pages.isEmpty() -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Text(
                                        "当前 PDF 未检测到可提取文字层",
                                        color = reflowFg,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        "扫描图片版 PDF 建议切换回「切白边」模式，配合双指缩放阅读。",
                                        color = reflowFg.copy(alpha = 0.68f),
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.accentBlue)
                                            .clickable { viewMode = PdfViewMode.AUTO_CROP }
                                            .padding(horizontal = 20.dp, vertical = 10.dp)
                                    ) {
                                        Text("切换回切白边", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            else -> {
                                LazyColumn(
                                    state = reflowListState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                        start = padH,
                                        end = padH,
                                        top = 64.dp,
                                        bottom = 112.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    items(pages.size, key = { it }) { pageListIdx ->
                                        val reflowPage = pages[pageListIdx]
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(paraGap),
                                        ) {
                                            if (pages.size > 1) {
                                                Text(
                                                    text = "第 ${reflowPage.pageIndex + 1} 页",
                                                    color = reflowFg.copy(alpha = 0.42f),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                            reflowPage.paragraphs.forEach { rawPara ->
                                                val converted = remember(rawPara, settings.chineseScriptMode, settings.firstLineIndent) {
                                                    val scriptText = ChineseScriptConverter.convert(rawPara, settings.chineseScriptMode)
                                                    if (settings.firstLineIndent) "　　$scriptText" else scriptText
                                                }
                                                Text(
                                                    text = converted,
                                                    color = reflowFg,
                                                    fontSize = settings.fontSizeSp.sp,
                                                    fontWeight = weight,
                                                    lineHeight = (settings.fontSizeSp * settings.lineHeight).sp,
                                                    letterSpacing = (settings.fontSizeSp * settings.letterSpacingEm).sp,
                                                    textAlign = if (settings.justifyText) TextAlign.Justify else TextAlign.Start,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (viewMode == PdfViewMode.CONTINUOUS && !markupMode) {
                    // CONTINUOUS FULL-SCREEN VERTICAL SCROLL MODE (zero top/bottom black bars!)
                    var contSwipeZoom by remember { mutableFloatStateOf(1f) }
                    var contPanX by remember { mutableFloatStateOf(0f) }
                    val annotationsByPage = remember(annotations) { annotations.groupBy { it.pageIndex } }
                    val strokesByPage = remember(allStrokes) { allStrokes.groupBy { it.pageIndex } }

                    LazyColumn(
                        state = continuousListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(totalPages) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    if (zoom != 1f || contSwipeZoom > 1.02f) {
                                        val nextZ = (contSwipeZoom * zoom).coerceIn(1f, 3.5f)
                                        contSwipeZoom = nextZ
                                        val maxPanX = vpWidthPx * (nextZ - 1f) * 0.5f
                                        contPanX = if (nextZ > 1.02f) (contPanX + pan.x).coerceIn(-maxPanX, maxPanX) else 0f
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (contSwipeZoom > 1.2f) {
                                            contSwipeZoom = 1f
                                            contPanX = 0f
                                        } else {
                                            contSwipeZoom = 2.0f
                                        }
                                    },
                                    onTap = {
                                        markPdfActive()
                                        showChrome = !showChrome
                                    }
                                )
                            }
                            .graphicsLayer {
                                scaleX = contSwipeZoom
                                scaleY = contSwipeZoom
                                translationX = contPanX
                            },
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(count = totalPages, key = { it }) { pageIdx ->
                            PdfContinuousPageRow(
                                pageIndex = pageIdx,
                                renderSession = renderSession,
                                renderWidthPx = baseRenderWidthPx,
                                invertDark = invertDark,
                                autoCropMargins = true,
                                pageAnnotations = annotationsByPage[pageIdx].orEmpty(),
                                pageStrokes = strokesByPage[pageIdx].orEmpty(),
                                customColors = settings.customHighlightColors,
                                paperBg = pdfSurfaceBg,
                            )
                        }
                    }
                } else {
                    // SINGLE-PAGE FULL-SCREEN / AUTO-CROP MODE (pinch-zoom, double-tap, & finger-following drag that commits on release)
                    var isDraggingPage by remember { mutableStateOf(false) }
                    var livePageDragX by remember { mutableFloatStateOf(0f) }
                    var isSettlingPageTurn by remember { mutableStateOf(false) }
                    val pageDragAnim = remember { Animatable(0f) }

                    fun commitNeighborPage(targetIdx: Int, targetPage: PdfRenderedPage?) {
                        val oldCurrent = renderedPage
                        if (targetPage != null) {
                            val movingForward = targetIdx > currentPage
                            renderedPage = targetPage
                            if (movingForward) {
                                prevRenderedPage = oldCurrent
                                nextRenderedPage = if (targetIdx + 1 < totalPages) {
                                    renderSession.getCachedPage(targetIdx + 1, baseRenderWidthPx, invertDark, autoCropActive)
                                } else null
                            } else {
                                nextRenderedPage = oldCurrent
                                prevRenderedPage = if (targetIdx - 1 >= 0) {
                                    renderSession.getCachedPage(targetIdx - 1, baseRenderWidthPx, invertDark, autoCropActive)
                                } else null
                            }
                        }
                        currentPage = targetIdx
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (!markupMode || toolMode == PdfToolMode.VIEW) {
                                    Modifier
                                        .pointerInput(currentPage, totalPages, vpWidthPx, vpHeightPx, showChrome) {
                                            val touchSlop = viewConfiguration.touchSlop
                                            awaitEachGesture {
                                                awaitFirstDown(requireUnconsumed = false)
                                                var gestureRawX = 0f
                                                var gestureRawY = 0f
                                                var lockedHorizontalDrag = false
                                                var isMultiTouchOrZoom = zoomScale > 1.03f

                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val pressedCount = event.changes.count { it.pressed }
                                                    if (pressedCount == 0) break

                                                    val zoomChange = event.calculateZoom()
                                                    val panChange = event.calculatePan()
                                                    val centroid = event.calculateCentroid(useCurrent = true)

                                                    if (pressedCount >= 2 || abs(zoomChange - 1f) > 0.01f || zoomScale > 1.03f) {
                                                        isMultiTouchOrZoom = true
                                                        if (lockedHorizontalDrag) {
                                                            lockedHorizontalDrag = false
                                                            isDraggingPage = false
                                                            livePageDragX = 0f
                                                        }
                                                        markPdfActive()
                                                        val prevScale = zoomScale
                                                        val nextScale = (prevScale * zoomChange).coerceIn(1f, 4.5f)
                                                        if (nextScale > 1.03f) {
                                                            zoomScale = nextScale
                                                            val maxX = vpWidthPx * (nextScale - 1f) * 0.52f
                                                            val maxY = vpHeightPx * (nextScale - 1f) * 0.52f
                                                            val zoomRatio = nextScale / prevScale
                                                            val focusDx = (centroid.x - vpWidthPx * 0.5f) * (1f - zoomRatio)
                                                            val focusDy = (centroid.y - vpHeightPx * 0.5f) * (1f - zoomRatio)
                                                            panOffset = Offset(
                                                                (panOffset.x * zoomRatio + focusDx + panChange.x).coerceIn(-maxX, maxX),
                                                                (panOffset.y * zoomRatio + focusDy + panChange.y).coerceIn(-maxY, maxY),
                                                            )
                                                        } else {
                                                            zoomScale = 1f
                                                            panOffset = Offset.Zero
                                                        }
                                                        event.changes.forEach { it.consume() }
                                                    } else if (!isMultiTouchOrZoom && !showChrome && !isSettlingPageTurn) {
                                                        gestureRawX += panChange.x
                                                        gestureRawY += panChange.y
                                                        if (!lockedHorizontalDrag &&
                                                            abs(gestureRawX) > touchSlop &&
                                                            abs(gestureRawX) > abs(gestureRawY) * 1.2f
                                                        ) {
                                                            lockedHorizontalDrag = true
                                                            isDraggingPage = true
                                                            markPdfActive()
                                                        }
                                                        if (lockedHorizontalDrag) {
                                                            val atStartBoundary = gestureRawX > 0f && currentPage <= 0
                                                            val atEndBoundary = gestureRawX < 0f && currentPage >= totalPages - 1
                                                            livePageDragX = if (atStartBoundary || atEndBoundary) {
                                                                gestureRawX * 0.25f
                                                            } else {
                                                                gestureRawX.coerceIn(-vpWidthPx, vpWidthPx)
                                                            }
                                                            event.changes.forEach { it.consume() }
                                                        }
                                                    }
                                                }

                                                if (lockedHorizontalDrag) {
                                                    val finalVisualX = livePageDragX
                                                    val finalRawX = gestureRawX
                                                    val commitThreshold = maxOf(swipeThresholdPx, vpWidthPx * 0.16f)
                                                    val canGoNext = currentPage < totalPages - 1
                                                    val canGoPrev = currentPage > 0
                                                    isSettlingPageTurn = true
                                                    scope.launch {
                                                        try {
                                                            pageDragAnim.snapTo(finalVisualX)
                                                            isDraggingPage = false
                                                            livePageDragX = 0f
                                                            when {
                                                                finalRawX < -commitThreshold && canGoNext -> {
                                                                    pageDragAnim.animateTo(
                                                                        -vpWidthPx,
                                                                        tween(180, easing = FastOutSlowInEasing)
                                                                    )
                                                                    val targetIdx = currentPage + 1
                                                                    val targetPage = nextRenderedPage
                                                                        ?: renderSession.getCachedPage(targetIdx, baseRenderWidthPx, invertDark, autoCropActive)
                                                                        ?: renderSession.renderPage(targetIdx, baseRenderWidthPx, invertDark, autoCropActive)
                                                                    commitNeighborPage(targetIdx, targetPage)
                                                                    pageDragAnim.snapTo(0f)
                                                                }
                                                                finalRawX > commitThreshold && canGoPrev -> {
                                                                    pageDragAnim.animateTo(
                                                                        vpWidthPx,
                                                                        tween(180, easing = FastOutSlowInEasing)
                                                                    )
                                                                    val targetIdx = currentPage - 1
                                                                    val targetPage = prevRenderedPage
                                                                        ?: renderSession.getCachedPage(targetIdx, baseRenderWidthPx, invertDark, autoCropActive)
                                                                        ?: renderSession.renderPage(targetIdx, baseRenderWidthPx, invertDark, autoCropActive)
                                                                    commitNeighborPage(targetIdx, targetPage)
                                                                    pageDragAnim.snapTo(0f)
                                                                }
                                                                else -> {
                                                                    pageDragAnim.animateTo(
                                                                        0f,
                                                                        tween(180, easing = FastOutSlowInEasing)
                                                                    )
                                                                    if (finalRawX < -swipeThresholdPx && !canGoNext) {
                                                                        onShowMessage("已经是最后一页")
                                                                    } else if (finalRawX > swipeThresholdPx && !canGoPrev) {
                                                                        onShowMessage("已经是第一页")
                                                                    }
                                                                }
                                                            }
                                                        } finally {
                                                            isSettlingPageTurn = false
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .pointerInput(currentPage, totalPages, zoomScale, vpWidthPx, vpHeightPx) {
                                            detectTapGestures(
                                                onDoubleTap = { tapPos ->
                                                    markPdfActive()
                                                    if (zoomScale > 1.25f) {
                                                        zoomScale = 1f
                                                        panOffset = Offset.Zero
                                                    } else {
                                                        val targetZ = 2.25f
                                                        zoomScale = targetZ
                                                        val maxX = vpWidthPx * (targetZ - 1f) * 0.52f
                                                        val maxY = vpHeightPx * (targetZ - 1f) * 0.52f
                                                        panOffset = Offset(
                                                            ((vpWidthPx * 0.5f - tapPos.x) * (targetZ - 1f)).coerceIn(-maxX, maxX),
                                                            ((vpHeightPx * 0.5f - tapPos.y) * (targetZ - 1f)).coerceIn(-maxY, maxY),
                                                        )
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
                                                            TapZoneAction.PREV_PAGE -> if (currentPage > 0) {
                                                                commitNeighborPage(currentPage - 1, prevRenderedPage)
                                                            }
                                                            TapZoneAction.NEXT_PAGE -> if (currentPage < totalPages - 1) {
                                                                commitNeighborPage(currentPage + 1, nextRenderedPage)
                                                            }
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
                        val pageObj = renderedPage
                        val bmp = pageObj?.bitmap
                        val crop = pageObj?.cropBounds ?: PdfRectLocator.FULL

                        when {
                            renderError != null && bmp == null -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 32.dp)
                                ) {
                                    Text(
                                        text = renderError ?: "PDF 渲染失败",
                                        color = colors.labelPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = "轻点屏幕呼出菜单返回或切换其他页面",
                                        color = colors.labelSecondary,
                                        fontSize = 13.sp,
                                    )
                                }
                            }

                            isRendering && bmp == null -> {
                                CircularProgressIndicator(color = colors.accentBlue)
                            }

                            bmp != null && !bmp.isRecycled -> {
                                val activeDragShiftX = if (isDraggingPage) livePageDragX else pageDragAnim.value
                                val screenAspect = vpWidthPx / vpHeightPx
                                fun computeFitModifier(target: Bitmap): Modifier {
                                    val aspect = (target.width.toFloat() / target.height.coerceAtLeast(1)).coerceIn(0.25f, 3.5f)
                                    return if (aspect >= screenAspect) {
                                        Modifier.fillMaxWidth().aspectRatio(aspect)
                                    } else {
                                        val hDp = with(density) { vpHeightPx.toDp() }
                                        val wDp = hDp * aspect
                                        Modifier.width(wDp).height(hDp)
                                    }
                                }

                                // Underlay neighbor page revealed smoothly underneath while dragging (zero black gap, zero post-release flicker!)
                                val underlayBmp = when {
                                    activeDragShiftX < -0.5f -> nextRenderedPage?.bitmap
                                    activeDragShiftX > 0.5f -> prevRenderedPage?.bitmap
                                    else -> null
                                }
                                val cachedUnderlayImg = remember(underlayBmp) {
                                    underlayBmp?.takeIf { !it.isRecycled }?.asImageBitmap()
                                }
                                if (underlayBmp != null && cachedUnderlayImg != null) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(pdfSurfaceBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            bitmap = cachedUnderlayImg,
                                            contentDescription = null,
                                            contentScale = ContentScale.FillBounds,
                                            filterQuality = FilterQuality.High,
                                            modifier = computeFitModifier(underlayBmp)
                                        )
                                    }
                                }

                                // Opaque full-screen sliding sheet so the underlay never bleeds through side margins while dragging
                                val cachedPageImg = remember(bmp) { bmp.asImageBitmap() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationX = activeDragShiftX
                                        }
                                        .background(pdfSurfaceBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                Box(
                                    modifier = computeFitModifier(bmp)
                                        .graphicsLayer {
                                            scaleX = zoomScale
                                            scaleY = zoomScale
                                            translationX = panOffset.x
                                            translationY = panOffset.y
                                        }
                                ) {
                                    Image(
                                        bitmap = cachedPageImg,
                                        contentDescription = "PDF 第 ${currentPage + 1} 页",
                                        contentScale = ContentScale.FillBounds,
                                        filterQuality = FilterQuality.High,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    // Coordinate mapper between cropped display viewport [0..1] and canonical full-page [0..1]
                                    val cropW = (crop.right - crop.left).coerceAtLeast(0.05f)
                                    val cropH = (crop.bottom - crop.top).coerceAtLeast(0.05f)
                                    fun viewToFullX(vx: Float) = (crop.left + vx * cropW).coerceIn(0f, 1f)
                                    fun viewToFullY(vy: Float) = (crop.top + vy * cropH).coerceIn(0f, 1f)
                                    fun fullToViewX(fx: Float) = (fx - crop.left) / cropW
                                    fun fullToViewY(fy: Float) = (fy - crop.top) / cropH

                                    // Annotations + Ink Overlay Canvas (100% aligned regardless of auto-crop!)
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(
                                                if (markupMode && toolMode != PdfToolMode.VIEW) {
                                                    Modifier.pointerInput(toolMode, activePenColor, activeHighlightStyle, currentPage, crop) {
                                                        detectDragGestures(
                                                            onDragStart = { start ->
                                                                val nx = viewToFullX((start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                                                val ny = viewToFullY((start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f))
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
                                                                val nx = viewToFullX((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                                                val ny = viewToFullY((change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f))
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
                                                                        if (rect.right - rect.left > 0.025f && rect.bottom - rect.top > 0.012f) {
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

                                        decodedPageAnnotations.forEach { (_, rect, hc) ->
                                            val left = fullToViewX(rect.left) * w
                                            val top = fullToViewY(rect.top) * h
                                            val rw = (fullToViewX(rect.right) - fullToViewX(rect.left)) * w
                                            val rh = (fullToViewY(rect.bottom) - fullToViewY(rect.top)) * h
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

                                        decodedPageStrokes.forEach { (stroke, pts) ->
                                            if (pts.size >= 2) {
                                                val path = Path().apply {
                                                    moveTo(fullToViewX(pts[0].x) * w, fullToViewY(pts[0].y) * h)
                                                    for (k in 1 until pts.size) {
                                                        lineTo(fullToViewX(pts[k].x) * w, fullToViewY(pts[k].y) * h)
                                                    }
                                                }
                                                drawPath(
                                                    path = path,
                                                    color = Color(stroke.colorArgb).copy(alpha = if (stroke.isHighlighter) 0.36f else 0.92f),
                                                    style = Stroke(
                                                        width = (stroke.strokeWidthRatio * (w / cropW)).coerceAtLeast(2f),
                                                        cap = StrokeCap.Round,
                                                        join = StrokeJoin.Round
                                                    )
                                                )
                                            }
                                        }

                                        if (liveStrokePoints.size >= 2) {
                                            val path = Path().apply {
                                                moveTo(fullToViewX(liveStrokePoints[0].x) * w, fullToViewY(liveStrokePoints[0].y) * h)
                                                for (k in 1 until liveStrokePoints.size) {
                                                    lineTo(fullToViewX(liveStrokePoints[k].x) * w, fullToViewY(liveStrokePoints[k].y) * h)
                                                }
                                            }
                                            val isHl = toolMode == PdfToolMode.HIGHLIGHTER
                                            val c = if (isHl) activeHighlightStyle.composeColor else activePenColor
                                            drawPath(
                                                path = path,
                                                color = c.copy(alpha = if (isHl) 0.38f else 0.92f),
                                                style = Stroke(
                                                    width = ((if (isHl) 0.028f else 0.006f) * (w / cropW)).coerceAtLeast(2f),
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        }

                                        val s = liveBoxStart
                                        val e = liveBoxEnd
                                        if (s != null && e != null) {
                                            val l = fullToViewX(min(s.x, e.x)) * w
                                            val t = fullToViewY(min(s.y, e.y)) * h
                                            val rw = (fullToViewX(max(s.x, e.x)) - fullToViewX(min(s.x, e.x))) * w
                                            val rh = (fullToViewY(max(s.y, e.y)) - fullToViewY(min(s.y, e.y))) * h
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
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LiquidGlassCircleButton(
                            backdrop = pdfBackdrop,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            crystalClear = true,
                            minTouchTarget = if (ReaderTheme.layout.sizeClass == com.sakana.reader.ui.theme.ReaderWindowSizeClass.Compact) 40.dp else 48.dp,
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
                                .padding(horizontal = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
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

                        val compactBtnTarget = if (ReaderTheme.layout.sizeClass == com.sakana.reader.ui.theme.ReaderWindowSizeClass.Compact) 40.dp else 48.dp
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            // One-Tap Landscape / Portrait Rotation for full-screen wide PDF reading
                            LiquidGlassCircleButton(
                                backdrop = pdfBackdrop,
                                icon = Icons.Rounded.ScreenRotation,
                                contentDescription = "横竖屏切换",
                                size = 38.dp,
                                iconSize = 18.dp,
                                minTouchTarget = compactBtnTarget,
                                crystalClear = true,
                                iconTint = if (isLandscapeLocked) colors.accentBlue else colors.labelPrimary,
                                onClick = {
                                    val act = context as? Activity ?: return@LiquidGlassCircleButton
                                    val nextLandscape = !isLandscapeLocked
                                    isLandscapeLocked = nextLandscape
                                    act.requestedOrientation = if (nextLandscape) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    }
                                }
                            )
                            LiquidGlassCircleButton(
                                backdrop = pdfBackdrop,
                                icon = Icons.Rounded.Draw,
                                contentDescription = "标记批注模式",
                                size = 38.dp,
                                iconSize = 18.dp,
                                minTouchTarget = compactBtnTarget,
                                crystalClear = true,
                                iconTint = if (markupMode) colors.accentBlue else colors.labelPrimary,
                                onClick = {
                                    markupMode = !markupMode
                                    toolMode = if (markupMode) PdfToolMode.PEN else PdfToolMode.VIEW
                                    if (markupMode) {
                                        if (viewMode == PdfViewMode.CONTINUOUS || viewMode == PdfViewMode.REFLOW) {
                                            viewMode = PdfViewMode.AUTO_CROP
                                        }
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                    }
                                }
                            )
                            LiquidGlassCircleButton(
                                backdrop = pdfBackdrop,
                                icon = Icons.Rounded.DarkMode,
                                contentDescription = "深色护眼模式",
                                size = 38.dp,
                                iconSize = 18.dp,
                                minTouchTarget = compactBtnTarget,
                                crystalClear = true,
                                iconTint = if (invertDark) colors.accentBlue else colors.labelPrimary,
                                onClick = { onToggleDarkTheme(!invertDark) }
                            )
                            LiquidGlassCircleButton(
                                backdrop = pdfBackdrop,
                                icon = if (isBookmarkedHere) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "书签",
                                size = 38.dp,
                                iconSize = 18.dp,
                                minTouchTarget = compactBtnTarget,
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
                                size = 38.dp,
                                iconSize = 18.dp,
                                minTouchTarget = compactBtnTarget,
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

            // Bottom Liquid Glass Markup Palette OR Full-Screen Mode + Page Scrubber Dock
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
                                                var pdfAddColorCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                                Box(
                                                    modifier = Modifier
                                                        .size(25.dp)
                                                        .onGloballyPositioned { pdfAddColorCoords = it }
                                                        .clip(CircleShape)
                                                        .background(colors.elevatedSurface)
                                                        .border(1.5.dp, rainbowRing, CircleShape)
                                                        .clickable {
                                                            highlightColorAnchor = pdfAddColorCoords.toAnchorBoundsPx()
                                                            showHighlightColorSheet = true
                                                        },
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
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Draggable Display Mode Switcher: 切白边 / 整页 / 连续滚动
                                    LiquidGlassSegmentedControl(
                                        items = PdfViewMode.entries.map { it.label },
                                        selectedIndex = PdfViewMode.entries.indexOf(viewMode).coerceAtLeast(0),
                                        onSelect = { idx -> viewMode = PdfViewMode.entries[idx] },
                                        cornerRadius = 12.dp,
                                        fontSizeSp = 12f,
                                        itemHeight = 30.dp,
                                        accentPill = true,
                                    )

                                    if (totalPages > 1) {
                                        AppleSlimSlider(
                                            value = currentPage.toFloat() / (totalPages - 1).coerceAtLeast(1),
                                            onValueChange = { frac ->
                                                jumpToPage((frac * (totalPages - 1)).roundToInt())
                                            },
                                            contentDescription = "PDF 页面进度",
                                            valueDescription = { frac -> "第 ${(frac * (totalPages - 1)).roundToInt() + 1} / $totalPages 页" },
                                        )
                                    }

                                    var overviewBtnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                    var annotationsBtnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                    var reflowStyleBtnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                    var pageBadgeCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            IconButton(
                                                onClick = {
                                                    overviewSheetAnchor = overviewBtnCoords.toAnchorBoundsPx()
                                                    showOverviewSheet = true
                                                },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .morphTriggerVisibility(showOverviewSheet, MorphIconMotion.PillPress)
                                                    .onGloballyPositioned { overviewBtnCoords = it }
                                            ) {
                                                Icon(Icons.Rounded.GridView, "页面缩略图", tint = colors.labelPrimary, modifier = Modifier.size(20.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    annotationsSheetAnchor = annotationsBtnCoords.toAnchorBoundsPx()
                                                    showAnnotationsSheet = true
                                                },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .morphTriggerVisibility(showAnnotationsSheet, MorphIconMotion.PillPress)
                                                    .onGloballyPositioned { annotationsBtnCoords = it }
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, "目录与批注", tint = colors.labelPrimary, modifier = Modifier.size(20.dp))
                                            }
                                            if (viewMode == PdfViewMode.REFLOW) {
                                                Box(
                                                    modifier = Modifier
                                                        .height(36.dp)
                                                        .morphTriggerVisibility(showReflowStyleSheet, MorphIconMotion.PillPress)
                                                        .onGloballyPositioned { reflowStyleBtnCoords = it }
                                                        .clip(CircleShape)
                                                        .background(colors.accentBlue.copy(alpha = 0.14f))
                                                        .clickable {
                                                            reflowStyleAnchor = reflowStyleBtnCoords.toAnchorBoundsPx()
                                                            showReflowStyleSheet = true
                                                        }
                                                        .padding(horizontal = 12.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "Aa 排版",
                                                        color = colors.accentBlue,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { if (currentPage > 0) jumpToPage(currentPage - 1) },
                                                enabled = currentPage > 0,
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "上一页", tint = colors.labelPrimary)
                                            }
                                            Text(
                                                text = "${currentPage + 1} / $totalPages",
                                                color = colors.labelPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier
                                                    .onGloballyPositioned { pageBadgeCoords = it }
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        overviewSheetAnchor = pageBadgeCoords.toAnchorBoundsPx()
                                                        showOverviewSheet = true
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                            IconButton(
                                                onClick = { if (currentPage < totalPages - 1) jumpToPage(currentPage + 1) },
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

            // Upgraded Liquid Glass PDF Page Overview Sheet with REAL lazy thumbnails + auto-scroll + page jump!
            LiquidGlassAnchoredMorphPopover(
                visible = showOverviewSheet,
                anchorBounds = overviewSheetAnchor,
                backdrop = pdfBackdrop,
                expandedWidth = 364.dp,
                expandedHeight = 560.dp,
                expandedCornerRadius = 30.dp,
                preferHorizontalCenter = true,
                scrimAlphaBoost = true,
                onDismiss = { showOverviewSheet = false },
            ) {
                val glassTileBg = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.56f)
                val glassTileBorder = if (colors.isDark) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.06f)
                val gridState = rememberLazyGridState()
                var jumpPageInput by remember { mutableStateOf("") }

                LaunchedEffect(showOverviewSheet, currentPage) {
                    if (showOverviewSheet) {
                        gridState.scrollToItem((currentPage - 3).coerceAtLeast(0))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "页面总览 ($totalPages 页)",
                            color = colors.labelPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        // Quick Jump to Page Number + Close
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(glassTileBg)
                                    .border(0.7.dp, glassTileBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (jumpPageInput.isEmpty()) {
                                    Text("页码", color = colors.labelTertiary, fontSize = 12.sp)
                                }
                                BasicTextField(
                                    value = jumpPageInput,
                                    onValueChange = { jumpPageInput = it.filter(Char::isDigit).take(5) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            val p = jumpPageInput.toIntOrNull()
                                            if (p != null && p in 1..totalPages) {
                                                jumpToPage(p - 1)
                                                jumpPageInput = ""
                                                showOverviewSheet = false
                                                showChrome = false
                                            }
                                        }
                                    ),
                                    textStyle = TextStyle(color = colors.labelPrimary, fontSize = 13.sp, textAlign = TextAlign.Center),
                                    cursorBrush = SolidColor(colors.accentBlue),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (jumpPageInput.isNotEmpty()) colors.accentBlue else colors.accentBlue.copy(alpha = 0.35f))
                                    .clickable(enabled = jumpPageInput.isNotEmpty()) {
                                        val p = jumpPageInput.toIntOrNull()
                                        if (p != null && p in 1..totalPages) {
                                            jumpToPage(p - 1)
                                            jumpPageInput = ""
                                            showOverviewSheet = false
                                            showChrome = false
                                        } else {
                                            onShowMessage("请输入 1 ~ $totalPages 之间的页码")
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("跳转", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            IconButton(
                                onClick = { showOverviewSheet = false },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Close, "关闭", tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(count = totalPages, key = { it }) { pageIdx ->
                            PdfThumbnailGridTile(
                                pageIndex = pageIdx,
                                isCurrent = pageIdx == currentPage,
                                isBookmarked = bookmarks.any { it.pageIndex == pageIdx },
                                renderSession = renderSession,
                                invertDark = invertDark,
                                tileBg = glassTileBg,
                                tileBorder = glassTileBorder,
                                onClick = {
                                    jumpToPage(pageIdx)
                                    showOverviewSheet = false
                                    showChrome = false
                                }
                            )
                        }
                    }
                }
            }

            // In-window Liquid Glass PDF Outline (TOC) / Annotations / Bookmarks Sheet
            val pageEntries = remember(totalPages) {
                (0 until totalPages).map { idx ->
                    EpubChapterInfo(idx, "第 ${idx + 1} 页", "", idx + 1, 1)
                }
            }
            val tocEntries = remember(pdfOutline) {
                pdfOutline.map { o ->
                    EpubTocEntry(
                        title = o.title,
                        chapterIndex = o.pageIndex,
                        anchorId = null,
                        depth = o.depth,
                        estimatedStartPage = o.pageIndex + 1,
                    )
                }
            }
            ReaderTocAndAnnotationsSheet(
                visible = showAnnotationsSheet,
                backdrop = pdfBackdrop,
                bookTitle = book.title,
                chapters = pageEntries,
                tocEntries = tocEntries,
                currentChapterIndex = currentPage,
                annotations = annotations,
                bookmarks = bookmarks,
                customColors = settings.customHighlightColors,
                initialTab = if (tocEntries.isNotEmpty()) 0 else 1,
                anchorBounds = annotationsSheetAnchor,
                onDismiss = { showAnnotationsSheet = false },
                onSelectChapter = {
                    showChrome = false
                    jumpToPage(it)
                },
                onSelectTocEntry = {
                    showChrome = false
                    jumpToPage(it.chapterIndex)
                },
                onSelectAnnotation = {
                    showChrome = false
                    jumpToPage(it.pageIndex)
                },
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
                onSelectBookmark = {
                    showChrome = false
                    jumpToPage(it.pageIndex)
                },
                onDeleteBookmark = { id -> scope.launch { repo.deleteBookmark(id) } },
            )

            CustomHighlightColorEditorSheet(
                visible = showHighlightColorSheet,
                backdrop = pdfBackdrop,
                customColors = settings.customHighlightColors,
                anchorBounds = highlightColorAnchor,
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

            LiquidGlassAnchoredMorphPopover(
                visible = showReflowStyleSheet,
                anchorBounds = reflowStyleAnchor,
                backdrop = pdfBackdrop,
                expandedWidth = 348.dp,
                expandedHeight = 470.dp,
                expandedCornerRadius = 26.dp,
                preferHorizontalCenter = true,
                scrimAlphaBoost = true,
                onDismiss = { showReflowStyleSheet = false },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "PDF 重排排版精调",
                            color = colors.labelPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = { showReflowStyleSheet = false },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.Close, "关闭", tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    LiquidGlassSegmentedControl(
                        items = listOf("原文", "简体", "繁体"),
                        selectedIndex = settings.chineseScriptMode.coerceIn(0, 2),
                        onSelect = { idx -> onUpdateSettings { it.copy(chineseScriptMode = idx) } },
                        cornerRadius = 12.dp,
                        fontSizeSp = 12f,
                        itemHeight = 32.dp,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("字号", color = colors.labelSecondary, fontSize = 13.sp)
                        Text("${settings.fontSizeSp.roundToInt()} sp", color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    AppleSlimSlider(
                        value = ((settings.fontSizeSp - 12f) / 22f).coerceIn(0f, 1f),
                        onValueChange = { f -> onUpdateSettings { it.copy(fontSizeSp = 12f + f * 22f) } },
                        contentDescription = "字号",
                        valueDescription = { f -> "${(12f + f * 22f).roundToInt()} sp" },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("字重 (Weight)", color = colors.labelSecondary, fontSize = 13.sp)
                        Text("${(settings.fontWeightValue / 100) * 100}", color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    AppleSlimSlider(
                        value = ((settings.fontWeightValue - 300f) / 400f).coerceIn(0f, 1f),
                        onValueChange = { f ->
                            val snapped = (((300f + f * 400f) / 100f).roundToInt() * 100).coerceIn(300, 700)
                            onUpdateSettings { it.copy(fontWeightValue = snapped, boldText = snapped >= 600) }
                        },
                        contentDescription = "字重",
                        valueDescription = { f -> "${(((300f + f * 400f) / 100f).roundToInt() * 100).coerceIn(300, 700)}" },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("行距", color = colors.labelSecondary, fontSize = 13.sp)
                        Text(String.format(Locale.US, "%.2fx", settings.lineHeight), color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    AppleSlimSlider(
                        value = ((settings.lineHeight - 1.2f) / 1.2f).coerceIn(0f, 1f),
                        onValueChange = { f -> onUpdateSettings { it.copy(lineHeight = 1.2f + f * 1.2f) } },
                        contentDescription = "行距",
                        valueDescription = { f -> String.format(Locale.US, "%.2fx", 1.2f + f * 1.2f) },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("段距", color = colors.labelSecondary, fontSize = 13.sp)
                        Text(String.format(Locale.US, "%.2fem", settings.paragraphSpacingEm), color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    AppleSlimSlider(
                        value = (settings.paragraphSpacingEm / 2.0f).coerceIn(0f, 1f),
                        onValueChange = { f -> onUpdateSettings { it.copy(paragraphSpacingEm = f * 2.0f) } },
                        contentDescription = "段距",
                        valueDescription = { f -> String.format(Locale.US, "%.2fem", f * 2.0f) },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("左右边距", color = colors.labelSecondary, fontSize = 13.sp)
                        Text("${settings.marginHorizontalDp.roundToInt()} dp", color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    AppleSlimSlider(
                        value = ((settings.marginHorizontalDp - 12f) / 60f).coerceIn(0f, 1f),
                        onValueChange = { f -> onUpdateSettings { it.copy(marginHorizontalDp = 12f + f * 60f) } },
                        contentDescription = "左右边距",
                        valueDescription = { f -> "${(12f + f * 60f).roundToInt()} dp" },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("首行缩进（2em）", color = colors.labelSecondary, fontSize = 13.sp)
                        androidx.compose.material3.Switch(
                            checked = settings.firstLineIndent,
                            onCheckedChange = { c -> onUpdateSettings { it.copy(firstLineIndent = c) } },
                        )
                    }
                }
            }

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
}

@Composable
private fun PdfContinuousPageRow(
    pageIndex: Int,
    renderSession: PdfEngine.PdfRenderSession,
    renderWidthPx: Int,
    invertDark: Boolean,
    autoCropMargins: Boolean,
    pageAnnotations: List<AnnotationEntity>,
    pageStrokes: List<PdfInkStrokeEntity>,
    customColors: List<CustomHighlightColor>,
    paperBg: Color,
) {
    val colors = ReaderTheme.colors
    var rendered by remember(pageIndex, invertDark, autoCropMargins) {
        mutableStateOf(renderSession.getCachedPage(pageIndex, renderWidthPx, invertDark, autoCropMargins))
    }
    LaunchedEffect(pageIndex, invertDark, autoCropMargins, renderWidthPx) {
        if (rendered == null || rendered?.bitmap?.isRecycled == true) {
            rendered = renderSession.renderPage(
                pageIndex = pageIndex,
                targetWidthPx = renderWidthPx,
                invertForDarkMode = invertDark,
                autoCropMargins = autoCropMargins,
            )
        }
    }

    val decodedStrokes = remember(pageStrokes) {
        pageStrokes.map { it to PdfEngine.decodePoints(it.pointsJson) }
    }
    val decodedAnns = remember(pageAnnotations, customColors) {
        pageAnnotations.mapNotNull { ann ->
            val rect = PdfEngine.parseRectLocator(ann.locatorData) ?: return@mapNotNull null
            Triple(ann, rect, resolveHighlightStyle(ann.colorName, customColors))
        }
    }

    val bmp = rendered?.bitmap
    val crop = rendered?.cropBounds ?: PdfRectLocator.FULL
    val aspect = if (bmp != null && !bmp.isRecycled) {
        (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.35f, 2.8f)
    } else {
        0.72f
    }

    Column(modifier = Modifier.fillMaxWidth().background(paperBg)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "第 ${pageIndex + 1} 页",
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.fillMaxSize()
                )
                if (decodedAnns.isNotEmpty() || decodedStrokes.isNotEmpty()) {
                    val cropW = (crop.right - crop.left).coerceAtLeast(0.05f)
                    val cropH = (crop.bottom - crop.top).coerceAtLeast(0.05f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        decodedAnns.forEach { (_, rect, hc) ->
                            val l = ((rect.left - crop.left) / cropW) * w
                            val t = ((rect.top - crop.top) / cropH) * h
                            val rw = ((rect.right - rect.left) / cropW) * w
                            val rh = ((rect.bottom - rect.top) / cropH) * h
                            if (hc.isUnderline) {
                                drawLine(hc.composeColor, Offset(l, t + rh), Offset(l + rw, t + rh), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                            } else {
                                drawRoundRect(hc.composeColor.copy(alpha = 0.36f), Offset(l, t), Size(rw, rh), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                            }
                        }
                        decodedStrokes.forEach { (stroke, pts) ->
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(((pts[0].x - crop.left) / cropW) * w, ((pts[0].y - crop.top) / cropH) * h)
                                    for (k in 1 until pts.size) {
                                        lineTo(((pts[k].x - crop.left) / cropW) * w, ((pts[k].y - crop.top) / cropH) * h)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(stroke.colorArgb).copy(alpha = if (stroke.isHighlighter) 0.36f else 0.92f),
                                    style = Stroke(width = (stroke.strokeWidthRatio * (w / cropW)).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
            } else {
                CircularProgressIndicator(
                    color = colors.accentBlue.copy(alpha = 0.65f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        HorizontalDivider(
            color = if (invertDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
            thickness = 0.6.dp
        )
    }
}

@Composable
private fun PdfThumbnailGridTile(
    pageIndex: Int,
    isCurrent: Boolean,
    isBookmarked: Boolean,
    renderSession: PdfEngine.PdfRenderSession,
    invertDark: Boolean,
    tileBg: Color,
    tileBorder: Color,
    onClick: () -> Unit,
) {
    val colors = ReaderTheme.colors
    var thumb by remember(pageIndex, invertDark) {
        mutableStateOf(renderSession.getCachedThumbnail(pageIndex, invertDark))
    }
    LaunchedEffect(pageIndex, invertDark) {
        if (thumb == null || thumb?.isRecycled == true) {
            thumb = renderSession.renderThumbnail(pageIndex, invertDark)
        }
    }

    Box(
        modifier = Modifier
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (invertDark) Color(0xFF141416) else tileBg)
            .border(
                width = if (isCurrent) 2.dp else 0.7.dp,
                color = if (isCurrent) colors.accentBlue else tileBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val bmp = thumb
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "第 ${pageIndex + 1} 页缩略图",
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "${pageIndex + 1}",
                color = colors.labelTertiary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (isBookmarked) {
            Icon(
                imageVector = Icons.Rounded.Bookmark,
                contentDescription = "书签",
                tint = Color(0xFFFF453A),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 5.dp)
                .clip(CircleShape)
                .background(if (isCurrent) colors.accentBlue else Color.Black.copy(alpha = 0.58f))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = "${pageIndex + 1}",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
