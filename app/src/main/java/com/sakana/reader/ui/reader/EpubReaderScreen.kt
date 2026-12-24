package com.sakana.reader.ui.reader

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.RoundedCorner
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.sakana.reader.data.local.AnnotationEntity
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.BookmarkEntity
import com.sakana.reader.data.model.BookSearchMatch
import com.sakana.reader.data.model.CustomFontItem
import com.sakana.reader.data.model.CustomHighlightColor
import com.sakana.reader.data.model.EpubBookMetadata
import com.sakana.reader.data.model.EpubLayoutMode
import com.sakana.reader.data.model.HighlightColor
import com.sakana.reader.data.model.PageTurnMode
import com.sakana.reader.data.model.ReaderPresetTheme
import com.sakana.reader.data.model.ReaderSettings
import com.sakana.reader.data.model.ReadingJumpPoint
import com.sakana.reader.data.model.TapZoneAction
import com.sakana.reader.data.model.resolveHighlightStyle
import com.sakana.reader.data.repository.BookRepository
import com.sakana.reader.engine.EpubEngine
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.AppleSlimSlider
import com.sakana.reader.ui.components.LiquidGlassCircleButton
import com.sakana.reader.ui.components.LiquidGlassSurface
import com.sakana.reader.ui.components.sharePlainText
import com.sakana.reader.ui.onboarding.ReaderInteractiveTutorialOverlay
import com.sakana.reader.ui.theme.AndroidReaderTheme
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

private val AppleEaseOut = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun EpubReaderScreen(
    book: BookEntity,
    repo: BookRepository,
    settings: ReaderSettings,
    resolvedDark: Boolean,
    customFonts: List<CustomFontItem>,
    onBack: () -> Unit,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onApplyPreset: (ReaderPresetTheme) -> Unit,
    onImportFont: () -> Unit,
    onShowMessage: (String) -> Unit,
    isToastVisible: Boolean = false,
    onDismissToastImmediate: () -> Unit = {},
    suppressSystemBarHide: Boolean = false,
    onRegisterVolumeKeyHandler: (((Boolean) -> Boolean)?) -> Unit = {},
    interactiveTutorialActive: Boolean = false,
    onFinishInteractiveTutorial: () -> Unit = {},
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Perceptual gamma brightness mapping (matches human log eye sensitivity on high-nit OLED panels!)
    // - Hardware screenBrightness uses gamma 3.0 curve: 0.001 .. 0.85 (no blinding cap, ultra-dim floor!)
    // - Below 15% slider, an additional soft Extra-Dim overlay smoothly dims up to 42% for pitch-dark reading
    val extraDimAlpha = remember(settings.brightnessOverride) {
        if (settings.brightnessOverride < 0f || settings.brightnessOverride >= 0.15f) {
            0f
        } else {
            val t = (0.15f - settings.brightnessOverride) / 0.15f
            (t * 0.42f).coerceIn(0f, 0.45f)
        }
    }

    DisposableEffect(settings.brightnessOverride) {
        val window = (context as? Activity)?.window
        val original = window?.attributes?.screenBrightness ?: -1f
        if (window != null) {
            runCatching {
                val lp = window.attributes
                lp.screenBrightness = if (settings.brightnessOverride < 0f) {
                    -1f
                } else {
                    val v = settings.brightnessOverride.coerceIn(0f, 1f)
                    // Perceptual cubic curve: 0% -> 0.001, 20% -> 0.008, 50% -> 0.107, 100% -> 0.85
                    (0.001f + 0.849f * v * v * v).coerceIn(0.001f, 0.85f)
                }
                window.attributes = lp
            }
        }
        onDispose {
            if (window != null) {
                runCatching {
                    val lp = window.attributes
                    lp.screenBrightness = original
                    window.attributes = lp
                }
            }
        }
    }

    // Accurate foreground-only active reading timer (pauses on screen lock/background/idle!)
    var showGoalAchievedBanner by remember { mutableStateOf(false) }
    var lastInteractionElapsedMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    fun markReaderActive() {
        lastInteractionElapsedMs = SystemClock.elapsedRealtime()
    }
    ActiveReadingTracker(
        bookId = book.id,
        bookTitle = book.title,
        coverColorArgb = book.dominantColorArgb,
        lastInteractionElapsedMs = lastInteractionElapsedMs,
        repo = repo,
        onGoalCrossed = {
            scope.launch {
                showGoalAchievedBanner = true
                delay(4_500L)
                showGoalAchievedBanner = false
            }
        }
    )

    // Load EPUB metadata
    var metadata by remember(book.id) { mutableStateOf<EpubBookMetadata?>(null) }
    LaunchedEffect(book.id) {
        val dir = File(book.extractDirPath)
        if (dir.exists()) {
            metadata = runCatching { EpubEngine.loadMetadata(dir, book.title) }.getOrNull()
        }
    }

    val annotations by repo.observeAnnotations(book.id).collectAsState(initial = emptyList())
    val bookmarks by repo.observeBookmarks(book.id).collectAsState(initial = emptyList())

    var currentChapterIndex by remember(book.id) { mutableIntStateOf(book.currentChapterIndex) }
    var currentPageInChapter by remember(book.id) { mutableIntStateOf(book.currentPage) }
    var totalPagesInChapter by remember(book.id) { mutableIntStateOf(1) }
    var scrollFraction by remember(book.id) { mutableFloatStateOf(book.scrollFraction) }
    var currentChapterWordCount by remember(book.id) { mutableIntStateOf(0) }
    val countedPagesInSession = remember(book.id) { HashSet<Pair<Int, Int>>() }
    var trackedWordChapter by remember(book.id) { mutableIntStateOf(book.currentChapterIndex) }
    var trackedWordPage by remember(book.id) { mutableIntStateOf(book.currentPage) }
    var pageDwellStartElapsedMs by remember(book.id) { mutableStateOf(SystemClock.elapsedRealtime()) }

    var pendingInitialPage by remember(book.id) { mutableIntStateOf(book.currentPage) }
    var pendingInitialFraction by remember(book.id) { mutableFloatStateOf(book.scrollFraction) }
    var pendingAnchorId by remember(book.id) { mutableStateOf<String?>(null) }
    var pendingHighlightId by remember(book.id) { mutableStateOf<String?>(null) }
    var pendingSearchTerm by remember(book.id) { mutableStateOf<String?>(null) }
    var pendingSearchOccurrence by remember(book.id) { mutableIntStateOf(0) }
    var footnotePopupText by remember(book.id) { mutableStateOf<String?>(null) }

    var returnJumpPoint by remember(book.id) { mutableStateOf<ReadingJumpPoint?>(null) }
    val jumpPillRevealAlpha = remember { Animatable(1f) }

    // Chrome & panels visibility (1:1 iOS 26 Apple Books morphing control flow!)
    var showChrome by remember { mutableStateOf(false) }
    var menuStage by remember { mutableStateOf(ReaderMenuStage.BUTTON) }
    var showTocSheet by remember { mutableStateOf(false) }
    var tocSheetAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var tocInitialTab by remember { mutableIntStateOf(0) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var searchSheetAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var showTapZoneSheet by remember { mutableStateOf(false) }
    var tapZoneAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var showHighlightColorSheet by remember { mutableStateOf(false) }
    var highlightColorAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var pendingCustomHighlightSelection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bookmarkToastText by remember { mutableStateOf<String?>(null) }
    var bookmarkToastNonce by remember { mutableIntStateOf(0) }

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
    }

    LaunchedEffect(bookmarkToastNonce) {
        if (bookmarkToastNonce > 0 && bookmarkToastText != null) {
            delay(1_700L)
            bookmarkToastText = null
        }
    }

    // Immersive full-screen status bar hiding while reading cleanly (restores on chrome/sheet or exit!)
    val showSystemTopBar = suppressSystemBarHide || showChrome || menuStage != ReaderMenuStage.BUTTON || showTocSheet || showSearchSheet || showTapZoneSheet || showHighlightColorSheet
    DisposableEffect(showSystemTopBar, resolvedDark) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, hostView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = !resolvedDark
            controller.isAppearanceLightNavigationBars = !resolvedDark
            if (showSystemTopBar) {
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
                val controller = WindowCompat.getInsetsController(window, hostView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // In-book full-text search state
    var searchQuery by remember(book.id) { mutableStateOf("") }
    var isSearching by remember(book.id) { mutableStateOf(false) }
    var searchResults by remember(book.id) { mutableStateOf<List<BookSearchMatch>>(emptyList()) }
    var recentSearchQueries by remember(book.id) { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(searchQuery, metadata) {
        val m = metadata ?: return@LaunchedEffect
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(260)
        searchResults = EpubEngine.searchFullText(m, searchQuery)
        isSearching = false
    }

    // Selection & note dialogs
    var selectedText by remember { mutableStateOf<String?>(null) }
    var selectedLocator by remember { mutableStateOf("") }
    var editingAnnotation by remember { mutableStateOf<AnnotationEntity?>(null) }
    var creatingNoteForText by remember { mutableStateOf<String?>(null) }
    var creatingNoteLocator by remember { mutableStateOf("") }

    // Page turn transition state powered by GPU PixelCopy (crisp real text, zero flicker!)
    var turnSnapshot by remember { mutableStateOf<Bitmap?>(null) }
    var turnForward by remember { mutableStateOf(true) }
    var turnTouchYRatio by remember { mutableFloatStateOf(0.55f) }
    val turnProgressAnim = remember { Animatable(0f) }
    val turnLiftAnim = remember { Animatable(0f) }
    var turnLiftJob by remember { mutableStateOf<Job?>(null) }
    var isLiveDraggingTurn by remember { mutableStateOf(false) }
    var liveDragProgress by remember { mutableFloatStateOf(0f) }
    var turnUnderlayCoverAlpha by remember { mutableFloatStateOf(0f) }
    var isTurning by remember { mutableStateOf(false) }
    var isAnimatingTurn by remember { mutableStateOf(false) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hasLoadedFirstPage by remember(book.id) { mutableStateOf(false) }

    // Chromium frame-commit & chapter-load synchronization so page turns and cancel-rebounds NEVER flash!
    val frameCommitSeq = remember { AtomicInteger(0) }
    val frameCommitWaiters = remember { ConcurrentHashMap<Int, CompletableDeferred<Unit>>() }
    val chapterLoadSeq = remember { AtomicInteger(0) }
    var activeChapterLoadToken by remember { mutableIntStateOf(0) }
    var pendingChapterLoadDeferred by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }

    suspend fun awaitWebViewVisualCommit(wv: WebView, timeoutMs: Long = 380L) {
        val token = frameCommitSeq.incrementAndGet()
        val rafDeferred = CompletableDeferred<Unit>()
        frameCommitWaiters[token] = rafDeferred
        try {
            wv.evaluateJavascript(
                "(function(){requestAnimationFrame(function(){requestAnimationFrame(function(){if(window.SakanaBridge&&SakanaBridge.onFrameCommitted){SakanaBridge.onFrameCommitted($token);}});});})();",
                null
            )
            withTimeoutOrNull(timeoutMs) { rafDeferred.await() }
        } finally {
            frameCommitWaiters.remove(token)
        }
        withTimeoutOrNull(180L) {
            suspendCancellableCoroutine<Unit> { cont ->
                wv.postVisualStateCallback(token.toLong(), object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                })
            }
        }
        withFrameNanos { }
    }

    // Hierarchical Android back-gesture navigation inside EPUB Reader
    BackHandler(enabled = true) {
        when {
            footnotePopupText != null -> footnotePopupText = null
            creatingNoteForText != null -> creatingNoteForText = null
            editingAnnotation != null -> editingAnnotation = null
            showSearchSheet -> showSearchSheet = false
            showTapZoneSheet -> showTapZoneSheet = false
            showHighlightColorSheet -> {
                showHighlightColorSheet = false
                pendingCustomHighlightSelection = null
            }
            showTocSheet -> showTocSheet = false
            menuStage == ReaderMenuStage.CUSTOMIZE -> menuStage = ReaderMenuStage.THEME_SETTINGS
            menuStage != ReaderMenuStage.BUTTON -> menuStage = ReaderMenuStage.BUTTON
            showChrome -> showChrome = false
            !selectedText.isNullOrBlank() -> {
                selectedText = null
                selectedLocator = ""
                webViewRef?.evaluateJavascript("window.getSelection().removeAllRanges();", null)
            }
            else -> onBack()
        }
    }

    val latestSettings by rememberUpdatedState(settings)
    val latestIsToastVisible by rememberUpdatedState(isToastVisible)
    val latestMetadata by rememberUpdatedState(metadata)
    val latestAnnotations by rememberUpdatedState(annotations)
    val latestResolvedDark by rememberUpdatedState(resolvedDark)
    val latestIsLandscape by rememberUpdatedState(isLandscape)
    val latestCustomFonts by rememberUpdatedState(customFonts)
    val customFontsRef = remember { AtomicReference<List<CustomFontItem>>(customFonts) }
    customFontsRef.set(customFonts)
    val isReaderUiOpen = showChrome || menuStage != ReaderMenuStage.BUTTON || showTocSheet || showSearchSheet || showTapZoneSheet || showHighlightColorSheet ||
        editingAnnotation != null || creatingNoteForText != null || footnotePopupText != null
    val latestReaderUiOpen by rememberUpdatedState(isReaderUiOpen)

    val currentChapter = metadata?.chapters?.getOrNull(currentChapterIndex)
    val isBookmarkedHere = remember(bookmarks, currentChapterIndex, currentPageInChapter) {
        bookmarks.any { it.chapterIndex == currentChapterIndex && it.pageIndex == currentPageInChapter }
    }

    val overallProgressPercent = remember(metadata, currentChapterIndex, currentPageInChapter, totalPagesInChapter, scrollFraction) {
        val m = metadata ?: return@remember book.progressPercent
        val totalChapters = m.chapters.size.coerceAtLeast(1)
        val ch = m.chapters.getOrNull(currentChapterIndex)
        if (ch != null && m.totalEstimatedPages > 0) {
            val chFrac = if (totalPagesInChapter <= 1) scrollFraction else currentPageInChapter.toFloat() / totalPagesInChapter.toFloat()
            val estPage = ch.estimatedStartPage - 1 + chFrac * ch.estimatedPageCount
            ((estPage / m.totalEstimatedPages.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            (((currentChapterIndex + scrollFraction) / totalChapters.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        }
    }

    fun computeEstimatedGlobalPage(
        m: EpubBookMetadata? = latestMetadata,
        chIdx: Int = currentChapterIndex,
        pageIdx: Int = currentPageInChapter,
        totalPages: Int = totalPagesInChapter,
    ): Int {
        val ch = m?.chapters?.getOrNull(chIdx)
        return if (ch != null) {
            val frac = if (totalPages <= 1) 0f else pageIdx.toFloat() / totalPages.toFloat()
            (ch.estimatedStartPage + (frac * ch.estimatedPageCount).roundToInt()).coerceAtLeast(1)
        } else {
            (pageIdx + 1).coerceAtLeast(1)
        }
    }

    val estimatedGlobalPage = remember(metadata, currentChapterIndex, currentPageInChapter, totalPagesInChapter) {
        computeEstimatedGlobalPage(metadata, currentChapterIndex, currentPageInChapter, totalPagesInChapter)
    }

    // Persist reading progress smoothly + guaranteed immediate flush on reader exit!
    val appScope = remember(context) {
        (context.applicationContext as? com.sakana.reader.ReaderApplication)?.applicationScope
    }
    val latestChapterIdx by rememberUpdatedState(currentChapterIndex)
    val latestPageIdx by rememberUpdatedState(currentPageInChapter)
    val latestScrollFrac by rememberUpdatedState(scrollFraction)
    val latestOverallPct by rememberUpdatedState(overallProgressPercent)
    val latestChapterWords by rememberUpdatedState(currentChapterWordCount)
    val latestTotalPagesInCh by rememberUpdatedState(totalPagesInChapter)

    // Accurate forward-reading word-count tracker for the Statistics tab ("累计字数"):
    // Credits words of the page just finished whenever the reader advances forward after >= 1.2s dwell,
    // deduplicated per (chapter, page) in this session so flipping back/forth or scrubbing never inflates counts.
    LaunchedEffect(currentChapterIndex, currentPageInChapter) {
        val now = SystemClock.elapsedRealtime()
        val prevCh = trackedWordChapter
        val prevPg = trackedWordPage
        val curCh = currentChapterIndex
        val curPg = currentPageInChapter
        if (curCh != prevCh || curPg != prevPg) {
            val dwellMs = now - pageDwellStartElapsedMs
            val movedForward = (curCh == prevCh && curPg > prevPg) || (curCh == prevCh + 1 && curPg <= 1)
            val chWords = currentChapterWordCount
            val chPages = totalPagesInChapter.coerceAtLeast(1)
            if (movedForward && dwellMs >= 1_200L && chWords > 0) {
                val pagesRead = if (curCh == prevCh) (curPg - prevPg).coerceAtMost(2) else 1
                var creditWords = 0
                val wordsPerPage = (chWords / chPages).coerceIn(15, 2500)
                for (step in 0 until pagesRead) {
                    val key = prevCh to (prevPg + step)
                    if (countedPagesInSession.add(key)) {
                        creditWords += wordsPerPage
                    }
                }
                if (creditWords > 0) {
                    appScope?.launch {
                        runCatching {
                            repo.recordReadingWords(
                                deltaWords = creditWords,
                                bookId = book.id,
                                bookTitle = book.title,
                                coverColorArgb = book.dominantColorArgb,
                            )
                        }
                    }
                }
            }
            trackedWordChapter = curCh
            trackedWordPage = curPg
            pageDwellStartElapsedMs = now
        }
    }

    LaunchedEffect(currentChapterIndex, currentPageInChapter, overallProgressPercent) {
        delay(500)
        runCatching {
            repo.updateReadingProgress(
                bookId = book.id,
                chapterIndex = currentChapterIndex,
                pageIndex = currentPageInChapter,
                scrollFraction = scrollFraction,
                progressPercent = overallProgressPercent,
            )
        }
    }
    DisposableEffect(book.id) {
        onDispose {
            val ch = latestChapterIdx
            val pg = latestPageIdx
            val frac = latestScrollFrac
            val pct = latestOverallPct
            val dwellMs = SystemClock.elapsedRealtime() - pageDwellStartElapsedMs
            val chWords = latestChapterWords
            val chPages = latestTotalPagesInCh.coerceAtLeast(1)
            val finalWordsCredit = if (dwellMs >= 8_000L && chWords > 0 && countedPagesInSession.add(ch to pg)) {
                (chWords / chPages).coerceIn(15, 2500)
            } else 0
            appScope?.launch {
                runCatching {
                    repo.updateReadingProgress(
                        bookId = book.id,
                        chapterIndex = ch,
                        pageIndex = pg,
                        scrollFraction = frac,
                        progressPercent = pct,
                    )
                    if (finalWordsCredit > 0) {
                        repo.recordReadingWords(
                            deltaWords = finalWordsCredit,
                            bookId = book.id,
                            bookTitle = book.title,
                            coverColorArgb = book.dominantColorArgb,
                        )
                    }
                }
            }
        }
    }

    // GPU PixelCopy full-screen snapshot feeding a pure-Compose LayerBackdrop underneath the WebView,
    // so top & bottom floating chrome AND reader sheets get TRUE Kyant0 AGSL lens-refraction liquid glass!
    var chromeSnapshotBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var chromeSnapshotThemeKey by remember { mutableStateOf<Pair<ReaderPresetTheme, Boolean>?>(null) }
    var suppressOverlaysForCleanCapture by remember { mutableStateOf(false) }

    // Always read live Compose state delegates (never a stale composition-captured local val!)
    fun isAnyGlassOverlayVisible(): Boolean =
        showChrome || menuStage != ReaderMenuStage.BUTTON || showTocSheet || showSearchSheet ||
            !selectedText.isNullOrBlank() || returnJumpPoint != null || showGoalAchievedBanner ||
            bookmarkToastText != null || !footnotePopupText.isNullOrBlank()

    fun captureFullScreenBackdrop(onDone: () -> Unit = {}) {
        val activity = context as? Activity
        val window = activity?.window
        val decor = window?.decorView
        if (window == null || decor == null || decor.width <= 1 || decor.height <= 1) {
            onDone()
            return
        }
        fun runPixelCopy() {
            runCatching {
                val w = decor.width
                val h = decor.height
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                PixelCopy.request(
                    window,
                    Rect(0, 0, w, h),
                    bmp,
                    { res ->
                        if (res == PixelCopy.SUCCESS) {
                            chromeSnapshotBitmap = bmp
                            chromeSnapshotThemeKey = latestSettings.presetTheme to latestResolvedDark
                        }
                        suppressOverlaysForCleanCapture = false
                        onDone()
                    },
                    Handler(Looper.getMainLooper())
                )
            }.onFailure {
                suppressOverlaysForCleanCapture = false
                onDone()
            }
        }
        // Temporarily unmount any active floating Liquid Glass overlays (such as the bottom
        // "返回第X页" pill) for 2 frames before PixelCopy so they NEVER get baked into the
        // backdrop bitmap and cause recursive brightness/contrast amplification!
        val hadOverlay = isAnyGlassOverlayVisible()
        val hadToast = latestIsToastVisible
        if (hadToast) {
            onDismissToastImmediate()
        }
        if (hadOverlay || hadToast) {
            if (hadOverlay) suppressOverlaysForCleanCapture = true
            scope.launch {
                withFrameNanos { }
                withFrameNanos { }
                runPixelCopy()
            }
        } else {
            runPixelCopy()
        }
    }

    val anyGlassOverlayVisible = isAnyGlassOverlayVisible()
    LaunchedEffect(anyGlassOverlayVisible) {
        if (!anyGlassOverlayVisible && chromeSnapshotBitmap != null) {
            delay(320L)
            chromeSnapshotBitmap = null
            chromeSnapshotThemeKey = null
        }
    }
    LaunchedEffect(scrollFraction, settings.pageTurnMode) {
        if (settings.pageTurnMode == PageTurnMode.VERTICAL_SCROLL && !showChrome && menuStage == ReaderMenuStage.BUTTON) {
            chromeSnapshotBitmap = null
            chromeSnapshotThemeKey = null
        }
    }

    fun hasCleanGlassBackdrop(): Boolean {
        val bmp = chromeSnapshotBitmap
        return bmp != null && !bmp.isRecycled &&
            chromeSnapshotThemeKey == (latestSettings.presetTheme to latestResolvedDark)
    }

    fun toggleChromeWithLiquidGlass() {
        markReaderActive()
        if (footnotePopupText != null) {
            footnotePopupText = null
            return
        }
        if (menuStage != ReaderMenuStage.BUTTON) {
            menuStage = ReaderMenuStage.BUTTON
        } else if (showChrome) {
            showChrome = false
        } else if (hasCleanGlassBackdrop() && latestSettings.pageTurnMode != PageTurnMode.VERTICAL_SCROLL) {
            // Reuse existing clean page snapshot instead of recapturing active glass overlays!
            menuStage = ReaderMenuStage.BUTTON
            showChrome = true
        } else {
            captureFullScreenBackdrop {
                menuStage = ReaderMenuStage.BUTTON
                showChrome = true
            }
        }
    }

    /**
     * Captures the ENTIRE full-screen hardware-accelerated window via Android PixelCopy (API 26+),
     * so top running header, main text canvas, and bottom page footer turn together as one seamless
     * edge-to-edge sheet matching the phone's physical display corners!
     */
    fun captureFullScreenPageTurn(onCaptured: (Bitmap?) -> Unit) {
        val activity = context as? Activity
        val window = activity?.window
        val decor = window?.decorView
        if (window == null || decor == null || decor.width <= 1 || decor.height <= 1) {
            onCaptured(null)
            return
        }
        fun runCopy() {
            val rect = Rect(0, 0, decor.width, decor.height)
            runCatching {
                val bmp = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
                PixelCopy.request(
                    window,
                    rect,
                    bmp,
                    { copyResult ->
                        if (copyResult == PixelCopy.SUCCESS) {
                            onCaptured(bmp)
                        } else {
                            onCaptured(null)
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            }.onFailure {
                onCaptured(null)
            }
        }
        if (latestIsToastVisible) {
            onDismissToastImmediate()
            scope.launch {
                withFrameNanos { }
                withFrameNanos { }
                runCopy()
            }
        } else {
            runCopy()
        }
    }

    fun saveJumpOrigin() {
        returnJumpPoint = ReadingJumpPoint(
            chapterIndex = currentChapterIndex,
            chapterTitle = latestMetadata?.chapters?.getOrNull(currentChapterIndex)?.title ?: "第 ${currentChapterIndex + 1} 章",
            pageIndex = currentPageInChapter,
            scrollFraction = scrollFraction,
            globalPage = computeEstimatedGlobalPage(),
        )
    }

    fun consumeActiveSelection(onResolved: (text: String, locator: String) -> Unit) {
        val fbText = selectedText?.trim().orEmpty()
        val fbLoc = selectedLocator
        selectedText = null
        selectedLocator = ""
        val wv = webViewRef
        if (wv == null) {
            if (fbText.isNotEmpty()) onResolved(fbText, fbLoc)
            return
        }
        wv.evaluateJavascript(
            "(function(){ return window.__sakanaConsumeSelection ? window.__sakanaConsumeSelection() : null; })();"
        ) { raw ->
            var finalText = fbText
            var finalLoc = fbLoc
            if (!raw.isNullOrBlank() && raw != "null") {
                runCatching {
                    val obj = JSONObject(raw)
                    val t = obj.optString("text", "").trim()
                    val l = obj.optString("locator", "")
                    if (t.isNotEmpty()) {
                        finalText = t
                        finalLoc = l
                    }
                }
            }
            if (finalText.isNotEmpty()) {
                onResolved(finalText, finalLoc)
            }
        }
    }

    fun loadChapterInWebView(
        chapterIdx: Int,
        initialPage: Int = 0,
        initialFraction: Float = 0f,
        anchorId: String? = null,
        highlightId: String? = null,
        searchTerm: String? = null,
        searchOcc: Int = 0,
    ) {
        val m = latestMetadata ?: return
        val clamped = chapterIdx.coerceIn(0, (m.chapters.size - 1).coerceAtLeast(0))
        val file = EpubEngine.getChapterFile(m, clamped) ?: return
        activeChapterLoadToken = chapterLoadSeq.incrementAndGet()
        currentChapterIndex = clamped
        pendingInitialPage = initialPage
        pendingInitialFraction = initialFraction
        pendingAnchorId = anchorId
        pendingHighlightId = highlightId
        pendingSearchTerm = searchTerm
        pendingSearchOccurrence = searchOcc
        selectedText = null
        selectedLocator = ""
        footnotePopupText = null
        chromeSnapshotBitmap = null
        chromeSnapshotThemeKey = null
        webViewRef?.loadUrl("file://${file.absolutePath}")
    }

    /**
     * Flicker-free page turn sequence:
     * 1) Capture true GPU bitmap via PixelCopy while current page is intact
     * 2) Place exact card overlay at progress = 0f (visually identical -> 0 flicker)
     * 3) Advance underlying WebView page invisibly behind the card & wait 1-2 frames
     * 4) Smoothly slide / curl / fade top card away to reveal crisp next page
     */
    fun performPageAdvance(forward: Boolean, touchY: Float = 0.55f) {
        if (latestReaderUiOpen) return
        val m = latestMetadata ?: return
        val wv = webViewRef ?: return
        val mode = latestSettings.pageTurnMode
        if (mode == PageTurnMode.VERTICAL_SCROLL || isAnimatingTurn) return

        val canStayInChapter = if (forward) {
            currentPageInChapter < totalPagesInChapter - 1
        } else {
            currentPageInChapter > 0
        }
        val canChangeChapter = if (forward) {
            currentChapterIndex < m.chapters.lastIndex
        } else {
            currentChapterIndex > 0
        }
        if (!canStayInChapter && !canChangeChapter) {
            onShowMessage(if (forward) "已经是最后一页" else "已经是第一页")
            return
        }

        isAnimatingTurn = true
        captureFullScreenPageTurn { snap ->
            scope.launch {
                try {
                    turnLiftJob?.cancel()
                    turnLiftAnim.snapTo(0f)
                    isLiveDraggingTurn = false
                    liveDragProgress = 0f
                    turnUnderlayCoverAlpha = 0f
                    if (snap != null) {
                        turnSnapshot = snap
                        turnForward = forward
                        turnTouchYRatio = touchY.coerceIn(0.15f, 0.85f)
                        turnProgressAnim.snapTo(0f)
                        isTurning = true
                        // Wait two Compose frames so the covering card at progress = 0f is composited before mutating WebView
                        withFrameNanos { }
                        withFrameNanos { }
                    }

                    if (canStayInChapter) {
                        val nextPage = if (forward) currentPageInChapter + 1 else currentPageInChapter - 1
                        wv.evaluateJavascript("window.__sakanaGoToPage($nextPage);", null)
                        awaitWebViewVisualCommit(wv, timeoutMs = 320L)
                    } else {
                        val nextCh = if (forward) currentChapterIndex + 1 else currentChapterIndex - 1
                        val loadDone = CompletableDeferred<Unit>()
                        pendingChapterLoadDeferred = loadDone
                        loadChapterInWebView(
                            chapterIdx = nextCh,
                            initialPage = 0,
                            initialFraction = if (forward) 0f else 0.99f,
                        )
                        withTimeoutOrNull(900L) { loadDone.await() }
                        awaitWebViewVisualCommit(wv, timeoutMs = 360L)
                    }

                    if (snap != null) {
                        val dur = when (mode) {
                            PageTurnMode.SLIDE -> 310
                            PageTurnMode.CURL -> 380
                            PageTurnMode.FAST_FADE -> 170
                            PageTurnMode.VERTICAL_SCROLL -> 100
                        }
                        turnProgressAnim.animateTo(1f, animationSpec = tween(dur, easing = AppleEaseOut))
                    }
                    // Invalidate stale glass backdrop so next glass bar samples the new page cleanly
                    chromeSnapshotBitmap = null
                    chromeSnapshotThemeKey = null
                    if (returnJumpPoint != null) {
                        jumpPillRevealAlpha.snapTo(0f)
                    }
                } finally {
                    turnLiftJob?.cancel()
                    turnLiftAnim.snapTo(0f)
                    isTurning = false
                    turnSnapshot = null
                    isAnimatingTurn = false
                    if (returnJumpPoint != null && jumpPillRevealAlpha.value < 0.99f) {
                        scope.launch { jumpPillRevealAlpha.animateTo(1f, tween(160)) }
                    }
                }
            }
        }
    }

    fun injectStylesAndHighlights(
        wv: WebView?,
        targetSettings: ReaderSettings = latestSettings,
        targetDark: Boolean = latestResolvedDark,
        targetLandscape: Boolean = latestIsLandscape,
        targetFonts: List<CustomFontItem> = latestCustomFonts,
    ) {
        val m = latestMetadata ?: return
        if (wv == null) return
        wv.setBackgroundColor(targetSettings.presetTheme.bgColor(targetDark).toArgb())
        val chapterAnns = latestAnnotations.filter { it.chapterIndex == currentChapterIndex }
        val css = EpubWebBridge.buildTypographyCss(
            settings = targetSettings,
            isDark = targetDark,
            isLandscape = targetLandscape,
            layoutMode = m.layoutMode,
            customFonts = targetFonts,
        )
        val script = EpubWebBridge.buildBootstrapScript(
            css = css,
            isVertical = targetSettings.pageTurnMode == PageTurnMode.VERTICAL_SCROLL,
            isFixedLayout = m.layoutMode == EpubLayoutMode.FIXED,
            twoColumnLandscape = targetSettings.twoColumnLandscape,
            isLandscape = targetLandscape,
            marginHorizontalPx = targetSettings.marginHorizontalDp.roundToInt().coerceIn(8, 72),
            marginVerticalPx = targetSettings.marginVerticalDp.roundToInt().coerceIn(0, 64),
            hasPrevChapter = currentChapterIndex > 0,
            hasNextChapter = currentChapterIndex < m.chapters.lastIndex,
            annotations = chapterAnns,
            customHighlightColors = targetSettings.customHighlightColors,
            initialPage = pendingInitialPage,
            initialScrollFraction = pendingInitialFraction,
            initialAnchorId = pendingAnchorId,
            initialHighlightId = pendingHighlightId,
            searchHighlightTerm = pendingSearchTerm,
            searchOccurrence = pendingSearchOccurrence,
            chapterLoadToken = activeChapterLoadToken,
            cjkAutoSpacing = targetSettings.cjkLatinAutoSpacing,
            cjkPunctuationCompression = targetSettings.cjkPunctuationCompression,
            chineseScriptMode = targetSettings.chineseScriptMode,
        )
        pendingInitialPage = 0
        pendingInitialFraction = 0f
        pendingAnchorId = null
        pendingHighlightId = null
        pendingSearchTerm = null
        wv.evaluateJavascript(script, null)
    }

    // Only re-inject CSS & re-paginate WebView when actual layout/theme fields change!
    // Adjusting brightness or Line Guide overlay NEVER triggers redundant WebView JS reflow!
    val webTypographyKey = remember(
        settings.presetTheme,
        settings.pageTurnMode,
        settings.fontSizeSp,
        settings.fontFamilyId,
        settings.boldText,
        settings.lineHeight,
        settings.paragraphSpacingEm,
        settings.letterSpacingEm,
        settings.wordSpacingEm,
        settings.marginHorizontalDp,
        settings.marginVerticalDp,
        settings.fontWeightValue,
        settings.justifyText,
        settings.cjkLatinAutoSpacing,
        settings.cjkPunctuationCompression,
        settings.firstLineIndent,
        settings.chineseScriptMode,
        settings.twoColumnLandscape,
    ) {
        listOf(
            settings.presetTheme,
            settings.pageTurnMode,
            settings.fontSizeSp,
            settings.fontFamilyId,
            settings.boldText,
            settings.lineHeight,
            settings.paragraphSpacingEm,
            settings.letterSpacingEm,
            settings.wordSpacingEm,
            settings.marginHorizontalDp,
            settings.marginVerticalDp,
            settings.fontWeightValue,
            settings.justifyText,
            settings.cjkLatinAutoSpacing,
            settings.cjkPunctuationCompression,
            settings.firstLineIndent,
            settings.chineseScriptMode,
            settings.twoColumnLandscape,
        )
    }
    LaunchedEffect(webTypographyKey, resolvedDark, isLandscape, customFonts, hasLoadedFirstPage) {
        if (!hasLoadedFirstPage) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        // Preserve live Liquid Glass backdrop snapshot while Aa / TOC sheet stays open in same color theme
        if (!latestReaderUiOpen) {
            chromeSnapshotBitmap = null
            chromeSnapshotThemeKey = null
        }
        pendingInitialFraction = scrollFraction
        pendingInitialPage = currentPageInChapter
        injectStylesAndHighlights(
            wv = wv,
            targetSettings = settings,
            targetDark = resolvedDark,
            targetLandscape = isLandscape,
            targetFonts = customFonts,
        )
    }

    LaunchedEffect(annotations, currentChapterIndex, hasLoadedFirstPage, settings.customHighlightColors) {
        if (!hasLoadedFirstPage) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        val chapterAnns = annotations.filter { it.chapterIndex == currentChapterIndex }
        val arr = JSONArray().apply {
            chapterAnns.forEach { a ->
                val hc = resolveHighlightStyle(a.colorName, settings.customHighlightColors)
                put(JSONObject().apply {
                    put("id", a.id)
                    put("text", a.selectedText)
                    put("rgba", hc.cssRgba)
                    put("underline", hc.isUnderline)
                    put("note", a.noteText)
                    put("locator", a.locatorData)
                })
            }
        }
        wv.evaluateJavascript("if(window.__sakanaApplyHighlights) window.__sakanaApplyHighlights($arr);", null)
    }

    // Register hardware volume-key page turning while reading (automatically yields when menus/sheets/selection are open!)
    val volumeKeyCanTurn = settings.volumeKeyPaging && !isReaderUiOpen && selectedText == null
    DisposableEffect(volumeKeyCanTurn, settings.volumeKeyInvert) {
        if (volumeKeyCanTurn) {
            onRegisterVolumeKeyHandler { isVolumeUp ->
                markReaderActive()
                val forward = if (latestSettings.volumeKeyInvert) isVolumeUp else !isVolumeUp
                val mode = latestSettings.pageTurnMode
                val isFixed = latestMetadata?.layoutMode == EpubLayoutMode.FIXED
                if (mode == PageTurnMode.VERTICAL_SCROLL) {
                    val sign = if (forward) "" else "-"
                    webViewRef?.evaluateJavascript(
                        "window.scrollBy({top: ${sign}(window.innerHeight * 0.82), behavior: 'smooth'});",
                        null
                    )
                } else if (!isFixed) {
                    performPageAdvance(forward = forward, touchY = 0.55f)
                } else {
                    val m = latestMetadata
                    if (m != null) {
                        val nextIdx = if (forward) currentChapterIndex + 1 else currentChapterIndex - 1
                        if (nextIdx in m.chapters.indices) {
                            loadChapterInWebView(nextIdx, 0, 0f)
                        }
                    }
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

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.removeJavascriptInterface("SakanaBridge")
                webViewRef?.destroy()
            }
            webViewRef = null
            turnSnapshot = null
        }
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    val rawReaderBg = settings.presetTheme.bgColor(resolvedDark)
    val readerBg by animateColorAsState(
        targetValue = rawReaderBg,
        animationSpec = tween(260),
        label = "epub_reader_bg"
    )
    val readerFg = settings.presetTheme.textColor(resolvedDark)

    // Pure-Compose backdrop layer sampling ONLY the static PixelCopy snapshot (never touches WebView!)
    val chromeBackdrop = rememberLayerBackdrop {
        drawRect(readerBg)
        drawContent()
    }
    val snapshotMatchesTheme = chromeSnapshotThemeKey == (settings.presetTheme to resolvedDark)
    val activeChromeBackdrop = chromeBackdrop

    AndroidReaderTheme(darkTheme = resolvedDark) {
        val colors = ReaderTheme.colors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(readerBg)
        ) {
            // Layer 0: Hidden beneath WebView; provides crisp live page pixels to Kyant0 AGSL Liquid Glass!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(chromeBackdrop)
                    .background(readerBg)
            ) {
                if (snapshotMatchesTheme) {
                    chromeSnapshotBitmap?.let { snap ->
                        if (!snap.isRecycled) {
                            Image(
                                bitmap = snap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

        val turnDensity = LocalDensity.current
        val screenCorners = remember(hostView, config, isTurning) {
            val fallbackPx = with(turnDensity) { 38.dp.toPx() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val insets = hostView.rootWindowInsets
                val tl = insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat() ?: 0f
                val tr = insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius?.toFloat() ?: 0f
                val bl = insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius?.toFloat() ?: 0f
                val br = insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius?.toFloat() ?: 0f
                val maxR = maxOf(tl, tr, bl, br)
                if (maxR > 0f) {
                    ScreenCornerRadiiPx(
                        topLeft = if (tl > 0f) tl else maxR,
                        topRight = if (tr > 0f) tr else maxR,
                        bottomLeft = if (bl > 0f) bl else maxR,
                        bottomRight = if (br > 0f) br else maxR,
                    )
                } else {
                    ScreenCornerRadiiPx(fallbackPx, fallbackPx, fallbackPx, fallbackPx)
                }
            } else {
                ScreenCornerRadiiPx(fallbackPx, fallbackPx, fallbackPx, fallbackPx)
            }
        }
        val screenCornerShape = remember(screenCorners) {
            RoundedCornerShape(
                topStart = screenCorners.topLeft,
                topEnd = screenCorners.topRight,
                bottomEnd = screenCorners.bottomRight,
                bottomStart = screenCorners.bottomLeft,
            )
        }
        val isBackwardSlideTurn = isTurning && settings.pageTurnMode == PageTurnMode.SLIDE && !turnForward

        // Layer 0.5: Stationary dimmed current page + right-edge cast shadow during BACKWARD SLIDE turns
        // (Apple Books physical book-stack Z-order: incoming previous page slides IN on top from the left!)
        if (isBackwardSlideTurn) {
            PageTurnBackwardUnderlay(
                snapshot = turnSnapshot,
                progressProvider = { if (isLiveDraggingTurn) liveDragProgress else turnProgressAnim.value },
                isDark = resolvedDark,
                screenCorners = screenCorners,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 1: Immersive Reading Column (opaque readerBg prevents Layer-0 snapshot running header/footer bleed-through!)
        // During BACKWARD SLIDE turns, slides in from the left (`-w -> 0`) on top of Layer 0.5 with physical display corners!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (isBackwardSlideTurn) {
                        val p = (if (isLiveDraggingTurn) liveDragProgress else turnProgressAnim.value).coerceIn(0f, 1f)
                        translationX = -size.width * (1f - p)
                        shape = screenCornerShape
                        clip = true
                    } else {
                        translationX = 0f
                        clip = false
                    }
                }
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(readerBg)
                .displayCutoutPadding()
                .navigationBarsPadding()
        ) {
            // Subtle book running header (matches Screenshot 3 "论自由")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                if (!showChrome && menuStage == ReaderMenuStage.BUTTON && metadata != null) {
                    Text(
                        text = book.title,
                        color = readerFg.copy(alpha = 0.36f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Main Reading Canvas + Layered Card / Curl / Fade Overlay aligned strictly to WebView bounds
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (metadata != null) {
                    val fixedLayout = metadata!!.layoutMode == EpubLayoutMode.FIXED
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            object : WebView(ctx) {
                                private fun wrapSilentActionMode(cb: ActionMode.Callback?): ActionMode.Callback? {
                                    if (cb == null) return null
                                    return object : ActionMode.Callback2() {
                                        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                                            menu?.clear()
                                            return true
                                        }
                                        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                                            menu?.clear()
                                            return false
                                        }
                                        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean = false
                                        override fun onDestroyActionMode(mode: ActionMode?) {
                                            cb.onDestroyActionMode(mode)
                                        }
                                    }
                                }

                                override fun startActionMode(callback: ActionMode.Callback?): ActionMode? {
                                    return super.startActionMode(wrapSilentActionMode(callback))
                                }

                                override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? {
                                    return super.startActionMode(wrapSilentActionMode(callback), type)
                                }
                            }.apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setBackgroundColor(readerBg.toArgb())
                                isVerticalScrollBarEnabled = false
                                isHorizontalScrollBarEnabled = false
                                overScrollMode = WebView.OVER_SCROLL_NEVER

                                with(this.settings) {
                                    javaScriptEnabled = true
                                    allowFileAccess = true
                                    allowContentAccess = true
                                    domStorageEnabled = true
                                    useWideViewPort = fixedLayout
                                    loadWithOverviewMode = fixedLayout
                                    textZoom = 100
                                    builtInZoomControls = fixedLayout
                                    displayZoomControls = false
                                    cacheMode = WebSettings.LOAD_NO_CACHE
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        isAlgorithmicDarkeningAllowed = false
                                    }
                                }

                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun onMetrics(totalPages: Int, pageIdx: Int, frac: Float) {
                                            post {
                                                totalPagesInChapter = totalPages.coerceAtLeast(1)
                                                currentPageInChapter = pageIdx.coerceIn(0, totalPagesInChapter - 1)
                                                scrollFraction = frac.coerceIn(0f, 1f)
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onChapterWordCount(wordCount: Int) {
                                            post {
                                                currentChapterWordCount = wordCount.coerceAtLeast(0)
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onFrameCommitted(token: Int) {
                                            post {
                                                frameCommitWaiters.remove(token)?.complete(Unit)
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onChapterReady(token: Int) {
                                            post {
                                                if (token == activeChapterLoadToken) {
                                                    pendingChapterLoadDeferred?.complete(Unit)
                                                    pendingChapterLoadDeferred = null
                                                }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onContentTapped(ratioX: Float, ratioY: Float) {
                                            post {
                                                markReaderActive()
                                                if (selectedText != null) return@post
                                                // When reader chrome / settings overlay is open, tapping anywhere
                                                // only dismisses the toolbar cleanly and never turns pages!
                                                if (showChrome) {
                                                    showChrome = false
                                                    return@post
                                                }
                                                if (latestReaderUiOpen) return@post

                                                val mode = latestSettings.pageTurnMode
                                                val isFixed = latestMetadata?.layoutMode == EpubLayoutMode.FIXED
                                                val action = latestSettings.resolveTapAction(ratioX, ratioY)
                                                if (mode == PageTurnMode.VERTICAL_SCROLL) {
                                                    when (action) {
                                                        TapZoneAction.TOGGLE_MENU -> toggleChromeWithLiquidGlass()
                                                        TapZoneAction.PREV_PAGE -> {
                                                            evaluateJavascript(
                                                                "window.scrollBy({top: -(window.innerHeight * 0.82), behavior: 'smooth'});",
                                                                null
                                                            )
                                                        }
                                                        TapZoneAction.NEXT_PAGE -> {
                                                            evaluateJavascript(
                                                                "window.scrollBy({top: (window.innerHeight * 0.82), behavior: 'smooth'});",
                                                                null
                                                            )
                                                        }
                                                        TapZoneAction.NONE -> Unit
                                                    }
                                                } else if (isFixed) {
                                                    when (action) {
                                                        TapZoneAction.TOGGLE_MENU -> toggleChromeWithLiquidGlass()
                                                        TapZoneAction.PREV_PAGE -> {
                                                            val m = latestMetadata
                                                            if (m != null && currentChapterIndex > 0) {
                                                                loadChapterInWebView(currentChapterIndex - 1, 0, 0f)
                                                            }
                                                        }
                                                        TapZoneAction.NEXT_PAGE -> {
                                                            val m = latestMetadata
                                                            if (m != null && currentChapterIndex < m.chapters.lastIndex) {
                                                                loadChapterInWebView(currentChapterIndex + 1, 0, 0f)
                                                            }
                                                        }
                                                        TapZoneAction.NONE -> Unit
                                                    }
                                                } else {
                                                    when (action) {
                                                        TapZoneAction.PREV_PAGE -> {
                                                            performPageAdvance(forward = false, touchY = ratioY)
                                                        }
                                                        TapZoneAction.NEXT_PAGE -> {
                                                            performPageAdvance(forward = true, touchY = ratioY)
                                                        }
                                                        TapZoneAction.TOGGLE_MENU -> {
                                                            toggleChromeWithLiquidGlass()
                                                        }
                                                        TapZoneAction.NONE -> Unit
                                                    }
                                                }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onTextSelected(text: String, locator: String) {
                                            post {
                                                markReaderActive()
                                                if (text.isNotBlank()) {
                                                    val barAlreadyVisible = !selectedText.isNullOrBlank()
                                                    if (barAlreadyVisible || hasCleanGlassBackdrop()) {
                                                        // Never recapture PixelCopy while the glass bar is already onscreen!
                                                        // Recapturing would cause recursive self-sampling (compounding brightness/contrast).
                                                        selectedText = text
                                                        selectedLocator = locator
                                                        showChrome = false
                                                    } else {
                                                        captureFullScreenBackdrop {
                                                            selectedText = text
                                                            selectedLocator = locator
                                                            showChrome = false
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onTextSelectionCleared() {
                                            post {
                                                selectedText = null
                                                selectedLocator = ""
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onHighlightTapped(annotationId: String) {
                                            post {
                                                editingAnnotation = latestAnnotations.firstOrNull { it.id == annotationId }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onInternalJumpBefore() {
                                            post { saveJumpOrigin() }
                                        }

                                        @JavascriptInterface
                                        fun onFootnotePopup(text: String) {
                                            post {
                                                val cleaned = text.trim()
                                                if (cleaned.isEmpty()) return@post
                                                markReaderActive()
                                                if (hasCleanGlassBackdrop()) {
                                                    footnotePopupText = cleaned
                                                    showChrome = false
                                                } else {
                                                    captureFullScreenBackdrop {
                                                        footnotePopupText = cleaned
                                                        showChrome = false
                                                    }
                                                }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onChapterLinkClicked(href: String) {
                                            post {
                                                markReaderActive()
                                                val m = latestMetadata ?: return@post
                                                val resolved = EpubEngine.resolveEpubLink(m, currentChapterIndex, href)
                                                if (resolved == null) {
                                                    onShowMessage("未能定位该注释目标")
                                                    return@post
                                                }
                                                val targetChIdx = resolved.chapterIndex
                                                val anchor = resolved.anchorId
                                                when {
                                                    // Same chapter link with explicit filename (e.g. ch01.xhtml#fn1)
                                                    targetChIdx == currentChapterIndex && !anchor.isNullOrBlank() -> {
                                                        val quoted = JSONObject.quote(anchor)
                                                        webViewRef?.evaluateJavascript(
                                                            "window.__sakanaJumpToAnchor && window.__sakanaJumpToAnchor($quoted, true);",
                                                            null
                                                        )
                                                    }
                                                    // Cross-chapter link (with or without #anchor) -> save jump origin & load!
                                                    targetChIdx != null -> {
                                                        saveJumpOrigin()
                                                        loadChapterInWebView(
                                                            chapterIdx = targetChIdx,
                                                            initialPage = 0,
                                                            initialFraction = 0f,
                                                            anchorId = anchor,
                                                        )
                                                    }
                                                    // Non-spine auxiliary footnote file -> extract footnote & display in glass popup!
                                                    resolved.targetFile != null -> {
                                                        scope.launch {
                                                            val txt = withContext(Dispatchers.IO) {
                                                                EpubEngine.extractFootnoteText(resolved.targetFile, anchor)
                                                            }
                                                            if (!txt.isNullOrBlank()) {
                                                                if (hasCleanGlassBackdrop()) {
                                                                    footnotePopupText = txt
                                                                } else {
                                                                    captureFullScreenBackdrop {
                                                                        footnotePopupText = txt
                                                                    }
                                                                }
                                                            } else {
                                                                onShowMessage("未找到对应注释内容")
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onVerticalChapterNav(delta: Int) {
                                            post {
                                                markReaderActive()
                                                val m = latestMetadata ?: return@post
                                                val targetIdx = (currentChapterIndex + delta).coerceIn(0, m.chapters.lastIndex)
                                                if (targetIdx != currentChapterIndex) {
                                                    loadChapterInWebView(
                                                        chapterIdx = targetIdx,
                                                        initialPage = 0,
                                                        initialFraction = if (delta < 0) 0.99f else 0f,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    "SakanaBridge"
                                )

                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): WebResourceResponse? {
                                        val uri = request?.url
                                        if (uri != null && uri.host == "sakana-fonts.local") {
                                            val segs = uri.pathSegments
                                            val corsHeaders = mapOf(
                                                "Access-Control-Allow-Origin" to "*",
                                                "Cache-Control" to "public, max-age=31536000",
                                            )
                                            if (segs.size >= 2 && segs[0] == "bundled") {
                                                val fileName = segs[1]
                                                if (!fileName.contains("..") && !fileName.contains("/")) {
                                                    val stream = runCatching { ctx.assets.open("fonts/$fileName") }.getOrNull()
                                                    if (stream != null) {
                                                        val mime = when {
                                                            fileName.endsWith(".woff2", true) -> "font/woff2"
                                                            fileName.endsWith(".otf", true) -> "font/otf"
                                                            else -> "font/ttf"
                                                        }
                                                        return WebResourceResponse(mime, null, 200, "OK", corsHeaders, stream)
                                                    }
                                                }
                                            } else if (segs.size >= 2 && segs[0] == "custom") {
                                                val fontId = segs[1]
                                                val cf = customFontsRef.get().firstOrNull { it.id == fontId }
                                                val file = cf?.let { File(it.filePath) }
                                                if (file != null && file.exists() && file.isFile) {
                                                    val stream = runCatching { FileInputStream(file) }.getOrNull()
                                                    if (stream != null) {
                                                        val mime = when {
                                                            file.name.endsWith(".woff2", true) -> "font/woff2"
                                                            file.name.endsWith(".otf", true) -> "font/otf"
                                                            else -> "font/ttf"
                                                        }
                                                        return WebResourceResponse(mime, null, 200, "OK", corsHeaders, stream)
                                                    }
                                                }
                                            }
                                        }
                                        return super.shouldInterceptRequest(view, request)
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val url = request?.url?.toString().orEmpty()
                                        if (url.startsWith("file://")) return false
                                        return true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        hasLoadedFirstPage = true
                                        if (view != null && latestMetadata != null) {
                                            injectStylesAndHighlights(view)
                                        } else {
                                            pendingChapterLoadDeferred?.complete(Unit)
                                            pendingChapterLoadDeferred = null
                                        }
                                    }
                                }

                                // Interactive horizontal drag using PixelCopy true-frame snapshot + direct 120Hz finger tracking.
                                // Supports zero-stutter mid-drag direction reversal across center!
                                var downX = 0f
                                var downY = 0f
                                var dragAnchorX = 0f
                                var draggingHorizontal = false
                                var dragCaptureReady = false
                                var dragUnderlyingSwitched = false
                                var dragForward = true
                                var dragCanMove = false
                                var dragCancelled = false
                                var forwardingSyntheticCancel = false
                                var dragSessionId = 0
                                var dragOriginChapter = 0
                                var dragOriginPage = 0
                                var dragOriginFraction = 0f
                                var dragOriginTotalPages = 1
                                var dragLoadedChapter = 0
                                var dragPreparedWebViewPage = -1
                                var dragTargetChapter = 0
                                var dragTargetPage = 0
                                var dragTargetFraction = 0f
                                var latestDragProgress = 0f
                                var dragOriginSnapshot: Bitmap? = null
                                var dragSwitchJob: Job? = null

                                fun prepareDragDirection(nextForward: Boolean, touchYRatio: Float) {
                                    val m = latestMetadata
                                    val origCh = dragOriginChapter
                                    val origPg = dragOriginPage
                                    val origFrac = dragOriginFraction
                                    val origTotal = dragOriginTotalPages.coerceAtLeast(1)

                                    val canMove = if (nextForward) {
                                        origPg < origTotal - 1 || (m != null && origCh < m.chapters.lastIndex)
                                    } else {
                                        origPg > 0 || origCh > 0
                                    }

                                    dragForward = nextForward
                                    dragCanMove = canMove
                                    latestDragProgress = 0f
                                    dragSessionId++
                                    val mySession = dragSessionId
                                    dragSwitchJob?.cancel()

                                    if (!canMove) {
                                        // Reversed onto a boundary (first/last page): keep origin snapshot covering screen
                                        // and silently restore underlying WebView if it had already switched the other way!
                                        dragCaptureReady = false
                                        turnForward = nextForward
                                        turnUnderlayCoverAlpha = 0f
                                        liveDragProgress = 0f
                                        if (dragUnderlyingSwitched) {
                                            dragSwitchJob = scope.launch {
                                                if (dragLoadedChapter == origCh) {
                                                    if (dragPreparedWebViewPage != origPg) {
                                                        evaluateJavascript("window.__sakanaGoToPage($origPg, true);", null)
                                                        dragPreparedWebViewPage = origPg
                                                    }
                                                } else {
                                                    val restoreDone = CompletableDeferred<Unit>()
                                                    pendingChapterLoadDeferred = restoreDone
                                                    loadChapterInWebView(origCh, origPg, origFrac)
                                                    dragLoadedChapter = origCh
                                                    dragPreparedWebViewPage = origPg
                                                    withTimeoutOrNull(600L) { restoreDone.await() }
                                                    awaitWebViewVisualCommit(this@apply, timeoutMs = 180L)
                                                }
                                                if (mySession == dragSessionId) {
                                                    dragUnderlyingSwitched = false
                                                }
                                            }
                                        }
                                        return
                                    }

                                    if (nextForward) {
                                        if (origPg < origTotal - 1) {
                                            dragTargetChapter = origCh
                                            dragTargetPage = origPg + 1
                                            dragTargetFraction = 0f
                                        } else {
                                            dragTargetChapter = origCh + 1
                                            dragTargetPage = 0
                                            dragTargetFraction = 0f
                                        }
                                    } else {
                                        if (origPg > 0) {
                                            dragTargetChapter = origCh
                                            dragTargetPage = origPg - 1
                                            dragTargetFraction = 0f
                                        } else {
                                            dragTargetChapter = origCh - 1
                                            dragTargetPage = 0
                                            dragTargetFraction = 0.99f
                                        }
                                    }
                                    val tgtCh = dragTargetChapter
                                    val tgtPg = dragTargetPage
                                    val tgtFrac = dragTargetFraction

                                    val existingSnap = dragOriginSnapshot
                                    if (existingSnap != null && !existingSnap.isRecycled && tgtCh == dragLoadedChapter) {
                                        // Mid-drag same-chapter direction reversal: origin snapshot is ALREADY covering the
                                        // screen and silent translate3d switches purely in GPU with ZERO IPC/recomposition!
                                        turnSnapshot = existingSnap
                                        turnForward = nextForward
                                        turnTouchYRatio = touchYRatio
                                        turnUnderlayCoverAlpha = 0f
                                        isTurning = true
                                        isLiveDraggingTurn = true
                                        dragUnderlyingSwitched = true
                                        dragCaptureReady = true
                                        if (dragPreparedWebViewPage != tgtPg) {
                                            evaluateJavascript("window.__sakanaGoToPage($tgtPg, true);", null)
                                            dragPreparedWebViewPage = tgtPg
                                        }
                                        return
                                    }

                                    if (existingSnap != null && !existingSnap.isRecycled) {
                                        // Cross-chapter mid-drag reversal (e.g. page 0 or last page of a chapter):
                                        // Keep the top sheet tracking the finger 1:1 with ZERO center freeze/snap!
                                        // Veil stale underlying WebView with clean paper color until neighbor chapter paints.
                                        turnSnapshot = existingSnap
                                        turnForward = nextForward
                                        turnTouchYRatio = touchYRatio
                                        turnUnderlayCoverAlpha = 1f
                                        isTurning = true
                                        isLiveDraggingTurn = true
                                        dragUnderlyingSwitched = true
                                        dragCaptureReady = true
                                        dragSwitchJob = scope.launch {
                                            val loadDone = CompletableDeferred<Unit>()
                                            pendingChapterLoadDeferred = loadDone
                                            loadChapterInWebView(tgtCh, tgtPg, tgtFrac)
                                            dragLoadedChapter = tgtCh
                                            dragPreparedWebViewPage = -1
                                            withTimeoutOrNull(520L) { loadDone.await() }
                                            awaitWebViewVisualCommit(this@apply, timeoutMs = 160L)
                                            if (!dragCancelled && mySession == dragSessionId) {
                                                turnUnderlayCoverAlpha = 0f
                                            }
                                        }
                                        return
                                    }

                                    dragCaptureReady = false

                                    fun runUnderlyingSwitchWithSnapshot(snap: Bitmap) {
                                        turnSnapshot = snap
                                        turnForward = nextForward
                                        turnTouchYRatio = touchYRatio
                                        turnUnderlayCoverAlpha = 0f
                                        liveDragProgress = 0f
                                        isLiveDraggingTurn = true
                                        isTurning = true
                                        dragSwitchJob = scope.launch {
                                            // Ensure snapshot covers 100% of screen before mutating underlying WebView
                                            withFrameNanos { }
                                            if (dragCancelled || mySession != dragSessionId) return@launch
                                            dragUnderlyingSwitched = true
                                            if (tgtCh == dragLoadedChapter) {
                                                evaluateJavascript("window.__sakanaGoToPage($tgtPg, true);", null)
                                                dragPreparedWebViewPage = tgtPg
                                                // CSS translate3d commits in 1 GPU frame -> snappy ready!
                                                withFrameNanos { }
                                            } else {
                                                turnUnderlayCoverAlpha = 1f
                                                dragCaptureReady = true
                                                liveDragProgress = latestDragProgress
                                                val loadDone = CompletableDeferred<Unit>()
                                                pendingChapterLoadDeferred = loadDone
                                                loadChapterInWebView(tgtCh, tgtPg, tgtFrac)
                                                dragLoadedChapter = tgtCh
                                                dragPreparedWebViewPage = -1
                                                withTimeoutOrNull(520L) { loadDone.await() }
                                                awaitWebViewVisualCommit(this@apply, timeoutMs = 160L)
                                                if (!dragCancelled && mySession == dragSessionId) {
                                                    turnUnderlayCoverAlpha = 0f
                                                }
                                                return@launch
                                            }
                                            if (dragCancelled || mySession != dragSessionId) return@launch
                                            dragCaptureReady = true
                                            liveDragProgress = latestDragProgress
                                        }
                                    }

                                    captureFullScreenPageTurn { snap ->
                                        if (dragCancelled || mySession != dragSessionId || snap == null) {
                                            return@captureFullScreenPageTurn
                                        }
                                        dragOriginSnapshot = snap
                                        runUnderlyingSwitchWithSnapshot(snap)
                                    }
                                }

                                setOnTouchListener { v, ev ->
                                    if (forwardingSyntheticCancel) return@setOnTouchListener false

                                    val mode = latestSettings.pageTurnMode
                                    val isFixed = latestMetadata?.layoutMode == EpubLayoutMode.FIXED
                                    // Disable drag page-turning completely while reader chrome/settings overlay is visible
                                    if (latestReaderUiOpen || mode == PageTurnMode.VERTICAL_SCROLL || isFixed || isAnimatingTurn) {
                                        return@setOnTouchListener false
                                    }

                                    when (ev.actionMasked) {
                                        MotionEvent.ACTION_DOWN -> {
                                            markReaderActive()
                                            downX = ev.rawX
                                            downY = ev.y
                                            dragAnchorX = ev.rawX
                                            draggingHorizontal = false
                                            dragCaptureReady = false
                                            dragUnderlyingSwitched = false
                                            dragCanMove = false
                                            dragCancelled = false
                                            latestDragProgress = 0f
                                            dragOriginSnapshot = null
                                            false
                                        }
                                        MotionEvent.ACTION_MOVE -> {
                                            val rawDx = ev.rawX - downX
                                            val dy = ev.y - downY
                                            val touchYRatio = (ev.y / v.height.coerceAtLeast(1)).coerceIn(0.12f, 0.88f)
                                            if (!draggingHorizontal && abs(rawDx) > 18f && abs(rawDx) > abs(dy) * 1.35f && selectedText == null) {
                                                draggingHorizontal = true
                                                dragAnchorX = downX + (if (rawDx < 0f) -14f else 14f)
                                                val cancelEv = MotionEvent.obtain(ev).apply {
                                                    action = MotionEvent.ACTION_CANCEL
                                                }
                                                forwardingSyntheticCancel = true
                                                this.onTouchEvent(cancelEv)
                                                forwardingSyntheticCancel = false
                                                cancelEv.recycle()

                                                showChrome = false
                                                turnLiftJob?.cancel()
                                                turnLiftJob = scope.launch {
                                                    turnLiftAnim.animateTo(1f, tween(130, easing = AppleEaseOut))
                                                }
                                                dragOriginChapter = currentChapterIndex
                                                dragOriginPage = currentPageInChapter
                                                dragOriginFraction = scrollFraction
                                                dragOriginTotalPages = totalPagesInChapter.coerceAtLeast(1)
                                                dragLoadedChapter = currentChapterIndex
                                                dragPreparedWebViewPage = currentPageInChapter
                                                prepareDragDirection(nextForward = rawDx < 0f, touchYRatio = touchYRatio)
                                            }
                                            if (draggingHorizontal) {
                                                val effectiveDx = ev.rawX - dragAnchorX
                                                // Sub-pixel threshold (0.5px) eliminates center deadzone & magnetic snap completely!
                                                val flipThresholdPx = 0.5f
                                                if (dragForward && effectiveDx > flipThresholdPx) {
                                                    prepareDragDirection(nextForward = false, touchYRatio = touchYRatio)
                                                } else if (!dragForward && effectiveDx < -flipThresholdPx) {
                                                    prepareDragDirection(nextForward = true, touchYRatio = touchYRatio)
                                                }

                                                val signed = if (dragForward) -effectiveDx else effectiveDx
                                                val rawProgress = if (dragCanMove) {
                                                    (signed / (v.width * 0.92f)).coerceIn(0f, 0.98f)
                                                } else {
                                                    0f
                                                }
                                                latestDragProgress = rawProgress
                                                turnTouchYRatio = touchYRatio
                                                if (dragCaptureReady && dragCanMove) {
                                                    // Direct main-thread state write (zero coroutine dispatch lag, 1:1 120Hz finger lock!)
                                                    liveDragProgress = rawProgress
                                                }
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                            if (draggingHorizontal) {
                                                val wasReady = dragCaptureReady
                                                val wasSwitched = dragUnderlyingSwitched
                                                val wasCanMove = dragCanMove
                                                val activeJob = dragSwitchJob
                                                val origCh = dragOriginChapter
                                                val origPg = dragOriginPage
                                                val origFrac = dragOriginFraction
                                                val tgtCh = dragTargetChapter
                                                val tgtPg = dragTargetPage
                                                val tgtFrac = dragTargetFraction
                                                val finalDx = ev.rawX - dragAnchorX
                                                val fwd = dragForward
                                                val releaseP = if (wasReady && wasCanMove) liveDragProgress else latestDragProgress
                                                draggingHorizontal = false
                                                dragCaptureReady = false

                                                if (wasReady || isTurning || wasSwitched) {
                                                    val shouldCommit = wasCanMove && if (wasReady) {
                                                        releaseP >= 0.16f
                                                    } else {
                                                        abs(finalDx) > 45f && ((fwd && finalDx < 0f) || (!fwd && finalDx > 0f))
                                                    }
                                                    isAnimatingTurn = true
                                                    scope.launch {
                                                        try {
                                                            // Seamless handoff from direct live finger float -> Animatable settle curve
                                                            turnProgressAnim.snapTo(releaseP)
                                                            isLiveDraggingTurn = false
                                                            if (shouldCommit) {
                                                                if (!dragUnderlyingSwitched || dragLoadedChapter != tgtCh ||
                                                                    (tgtCh == origCh && dragPreparedWebViewPage != tgtPg)
                                                                ) {
                                                                    dragCancelled = true
                                                                    dragSessionId++
                                                                    activeJob?.cancel()
                                                                    dragUnderlyingSwitched = true
                                                                    if (tgtCh == dragLoadedChapter) {
                                                                        evaluateJavascript("window.__sakanaGoToPage($tgtPg);", null)
                                                                        dragPreparedWebViewPage = tgtPg
                                                                        awaitWebViewVisualCommit(this@apply, timeoutMs = 300L)
                                                                    } else {
                                                                        val loadDone = CompletableDeferred<Unit>()
                                                                        pendingChapterLoadDeferred = loadDone
                                                                        loadChapterInWebView(tgtCh, tgtPg, tgtFrac)
                                                                        dragLoadedChapter = tgtCh
                                                                        dragPreparedWebViewPage = -1
                                                                        withTimeoutOrNull(900L) { loadDone.await() }
                                                                        awaitWebViewVisualCommit(this@apply, timeoutMs = 340L)
                                                                    }
                                                                } else {
                                                                    activeJob?.join()
                                                                    if (tgtCh == origCh && currentPageInChapter != tgtPg) {
                                                                        // Sync Compose metrics once on commit (skipped during silent 120Hz live drag)
                                                                        val safeTotal = totalPagesInChapter.coerceAtLeast(1)
                                                                        currentPageInChapter = tgtPg.coerceIn(0, safeTotal - 1)
                                                                        scrollFraction = if (safeTotal <= 1) 0f else currentPageInChapter.toFloat() / (safeTotal - 1).toFloat()
                                                                    }
                                                                }
                                                                turnUnderlayCoverAlpha = 0f
                                                                val finishDur = if (mode == PageTurnMode.FAST_FADE) 150 else 250
                                                                turnProgressAnim.animateTo(1f, tween(finishDur, easing = AppleEaseOut))
                                                                chromeSnapshotBitmap = null
                                                                chromeSnapshotThemeKey = null
                                                                if (returnJumpPoint != null) {
                                                                    jumpPillRevealAlpha.snapTo(0f)
                                                                }
                                                            } else {
                                                                // Cancel turn ("假装翻页再回来"): abort pending switch, glide back to 0f,
                                                                // melt dark-mode lifted gray smoothly back to black on finger release,
                                                                // restore exact origin page & await Chromium GPU visual commit BEFORE uncovering!
                                                                val hadSwitched = wasSwitched || dragUnderlyingSwitched ||
                                                                    dragLoadedChapter != origCh || dragPreparedWebViewPage != origPg || currentPageInChapter != origPg
                                                                dragCancelled = true
                                                                dragSessionId++
                                                                activeJob?.cancel()
                                                                turnLiftJob?.cancel()

                                                                val liftOutJob = scope.launch {
                                                                    if (turnLiftAnim.value > 0.002f) {
                                                                        turnLiftAnim.animateTo(0f, tween(170, easing = AppleEaseOut))
                                                                    } else {
                                                                        turnLiftAnim.snapTo(0f)
                                                                    }
                                                                }

                                                                if (turnProgressAnim.value > 0.002f) {
                                                                    turnProgressAnim.animateTo(0f, tween(200, easing = AppleEaseOut))
                                                                } else {
                                                                    turnProgressAnim.snapTo(0f)
                                                                }
                                                                withFrameNanos { }

                                                                if (hadSwitched) {
                                                                    val curLoaded = dragLoadedChapter
                                                                    currentChapterIndex = origCh
                                                                    currentPageInChapter = origPg
                                                                    scrollFraction = origFrac
                                                                    if (curLoaded == origCh) {
                                                                        evaluateJavascript("window.__sakanaGoToPage($origPg);", null)
                                                                        awaitWebViewVisualCommit(this@apply, timeoutMs = 420L)
                                                                    } else {
                                                                        val restoreDone = CompletableDeferred<Unit>()
                                                                        pendingChapterLoadDeferred = restoreDone
                                                                        loadChapterInWebView(origCh, origPg, origFrac)
                                                                        dragLoadedChapter = origCh
                                                                        withTimeoutOrNull(900L) { restoreDone.await() }
                                                                        awaitWebViewVisualCommit(this@apply, timeoutMs = 420L)
                                                                    }
                                                                    withFrameNanos { }
                                                                }
                                                                liftOutJob.join()
                                                            }
                                                        } finally {
                                                            turnLiftJob?.cancel()
                                                            turnLiftAnim.snapTo(0f)
                                                            isLiveDraggingTurn = false
                                                            liveDragProgress = 0f
                                                            turnUnderlayCoverAlpha = 0f
                                                            isTurning = false
                                                            turnSnapshot = null
                                                            dragOriginSnapshot = null
                                                            dragUnderlyingSwitched = false
                                                            dragCanMove = false
                                                            isAnimatingTurn = false
                                                            if (returnJumpPoint != null && jumpPillRevealAlpha.value < 0.99f) {
                                                                scope.launch { jumpPillRevealAlpha.animateTo(1f, tween(160)) }
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    dragCancelled = true
                                                    dragSessionId++
                                                    dragOriginSnapshot = null
                                                    isLiveDraggingTurn = false
                                                    liveDragProgress = 0f
                                                    turnUnderlayCoverAlpha = 0f
                                                    turnLiftJob?.cancel()
                                                    scope.launch { turnLiftAnim.snapTo(0f) }
                                                    // Quick flick completed before PixelCopy callback: trigger standard smooth advance
                                                    if (abs(finalDx) > 45f) {
                                                        performPageAdvance(forward = finalDx < 0f, touchY = ev.y / v.height.coerceAtLeast(1))
                                                    }
                                                }
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        else -> false
                                    }
                                }

                                webViewRef = this
                                val initialFile = EpubEngine.getChapterFile(metadata!!, currentChapterIndex)
                                if (initialFile != null) {
                                    loadUrl("file://${initialFile.absolutePath}")
                                }
                            }
                        },
                        update = { wv ->
                            webViewRef = wv
                            wv.setBackgroundColor(readerBg.toArgb())
                        }
                    )

                    // Line Guide Focus Overlay
                    LineGuideOverlay(
                        enabled = settings.lineGuideEnabled && metadata?.layoutMode == EpubLayoutMode.REFLOWABLE,
                        visibleLines = settings.lineGuideLines,
                        fontSizeSp = settings.fontSizeSp,
                        lineHeightMultiplier = settings.lineHeight,
                        dimAlpha = settings.lineGuideDimAlpha,
                        isDark = resolvedDark,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Clean centered page footer (matches Screenshot 3 "127" minimalist footer)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                if (!showChrome && menuStage == ReaderMenuStage.BUTTON && metadata != null) {
                    Text(
                        text = "$estimatedGlobalPage",
                        color = readerFg.copy(alpha = 0.40f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
            if (isBackwardSlideTurn && turnUnderlayCoverAlpha > 0.004f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(readerBg.copy(alpha = turnUnderlayCoverAlpha))
                )
            }
            if (isBackwardSlideTurn && extraDimAlpha > 0.004f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = extraDimAlpha))
                )
            }
        }

        // Layer 1.5: During an active full-screen forward/curl/fade turn, keep Extra-Dim beneath the turning snapshot
        // (since the PixelCopy snapshot already includes Extra-Dim -> zero double-dimming flash!)
        if (isTurning && !isBackwardSlideTurn && extraDimAlpha > 0.004f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = extraDimAlpha))
            )
        }

        // Full-Screen Edge-to-Edge Page Turn Overlay matching the device's physical rounded display corners!
        if (isTurning) {
            PageTurnTransitionOverlay(
                snapshot = turnSnapshot,
                mode = settings.pageTurnMode,
                progressProvider = { if (isLiveDraggingTurn) liveDragProgress else turnProgressAnim.value },
                isForwardProvider = { turnForward },
                touchYRatioProvider = { turnTouchYRatio },
                paperBackColor = readerBg,
                isDark = resolvedDark,
                screenCorners = screenCorners,
                liftProgressProvider = { turnLiftAnim.value },
                underlayCoverAlphaProvider = { turnUnderlayCoverAlpha },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Daily Goal Achieved Subtle Celebration Banner
        AnimatedVisibility(
            visible = showGoalAchievedBanner,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 14.dp)
        ) {
            if (!suppressOverlaysForCleanCapture) {
                LiquidGlassSurface(
                    backdrop = activeChromeBackdrop,
                    shape = CircleShape,
                    strongTint = true,
                    enableOuterShadow = false,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "今日阅读目标已达成 · 连续记录 +1",
                        color = colors.accentBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Selection Annotation Floating Liquid Glass Bar (liquid spring morph entrance!)
        AnimatedVisibility(
            visible = !selectedText.isNullOrBlank(),
            enter = fadeIn(tween(160)) + scaleIn(
                animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f),
                initialScale = 0.42f,
                transformOrigin = TransformOrigin(0.5f, 0.9f)
            ),
            exit = fadeOut(tween(140)) + scaleOut(
                animationSpec = tween(160),
                targetScale = 0.48f,
                transformOrigin = TransformOrigin(0.5f, 0.9f)
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            if (!suppressOverlaysForCleanCapture) {
                SelectionAnnotationGlassBar(
                    backdrop = activeChromeBackdrop,
                    customColors = settings.customHighlightColors,
                    onHighlight = { style ->
                        consumeActiveSelection { exactText, exactLocator ->
                            scope.launch {
                                repo.saveAnnotation(
                                    AnnotationEntity(
                                        id = UUID.randomUUID().toString(),
                                        bookId = book.id,
                                        chapterIndex = currentChapterIndex,
                                        chapterTitle = currentChapter?.title ?: "第 ${currentChapterIndex + 1} 章",
                                        pageIndex = currentPageInChapter,
                                        selectedText = exactText,
                                        noteText = "",
                                        colorName = style.storageKey,
                                        locatorData = exactLocator,
                                    )
                                )
                            }
                        }
                    },
                    onAddCustomColor = { anchor ->
                        highlightColorAnchor = anchor
                        consumeActiveSelection { exactText, exactLocator ->
                            pendingCustomHighlightSelection = exactText to exactLocator
                            showHighlightColorSheet = true
                        }
                    },
                    onSearchInBook = { anchor ->
                        searchSheetAnchor = anchor
                        consumeActiveSelection { exactText, _ ->
                            val kw = exactText.trim().replace(Regex("\\s+"), " ").take(48)
                            if (kw.isNotEmpty()) {
                                searchQuery = kw
                                recentSearchQueries = (listOf(kw) + recentSearchQueries.filterNot { it.equals(kw, ignoreCase = true) }).take(8)
                                showChrome = false
                                showSearchSheet = true
                            }
                        }
                    },
                    onAddNote = {
                        consumeActiveSelection { exactText, exactLocator ->
                            creatingNoteForText = exactText
                            creatingNoteLocator = exactLocator
                        }
                    },
                    onCopy = {
                        consumeActiveSelection { exactText, _ ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("reader_quote", exactText))
                            onShowMessage("已复制到剪贴板")
                        }
                    },
                    onShare = {
                        consumeActiveSelection { exactText, _ ->
                            sharePlainText(context, book.title, "“$exactText”\n——《${book.title}》")
                        }
                    },
                    onDismiss = {
                        selectedText = null
                        selectedLocator = ""
                        webViewRef?.evaluateJavascript("window.getSelection().removeAllRanges();", null)
                    }
                )
            }
        }

        // One-tap Return to Previous Reading Location Pill (swipe left OR right to dismiss cleanly!)
        val density = LocalDensity.current
        val haptic = LocalHapticFeedback.current
        val jumpPillDragX = remember { Animatable(0f) }
        val jumpDismissThresholdPx = with(density) { 82.dp.toPx() }
        val jumpFlyOffPx = with(density) { 360.dp.toPx() }
        LaunchedEffect(returnJumpPoint) {
            if (returnJumpPoint != null) {
                jumpPillDragX.snapTo(0f)
                jumpPillRevealAlpha.snapTo(1f)
            }
        }

        AnimatedVisibility(
            visible = returnJumpPoint != null && !showChrome && selectedText == null,
            enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            val jp = returnJumpPoint
            // Instantaneous unmount during page drag (isTurning) & clean PixelCopy capture:
            // - Prevents a stationary duplicate pill from lingering behind the moving page snapshot
            // - Prevents PixelCopy from self-capturing the glass pill and amplifying brightness/contrast!
            if (jp != null && !isTurning && !suppressOverlaysForCleanCapture) {
                val dragAlpha = (1f - (abs(jumpPillDragX.value) / (jumpDismissThresholdPx * 2.4f))).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 36.dp)
                        .graphicsLayer {
                            translationX = jumpPillDragX.value
                            alpha = dragAlpha * jumpPillRevealAlpha.value
                        }
                        .pointerInput(jp) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        jumpPillDragX.snapTo(jumpPillDragX.value + dragAmount)
                                    }
                                },
                                onDragEnd = {
                                    val curX = jumpPillDragX.value
                                    if (abs(curX) >= jumpDismissThresholdPx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch {
                                            val targetX = if (curX >= 0f) jumpFlyOffPx else -jumpFlyOffPx
                                            jumpPillDragX.animateTo(targetX, tween(150))
                                            returnJumpPoint = null
                                        }
                                    } else {
                                        scope.launch {
                                            jumpPillDragX.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        jumpPillDragX.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    LiquidGlassSurface(
                        backdrop = activeChromeBackdrop,
                        shape = CircleShape,
                        blurRadius = 4.2.dp,
                        refractionHeight = 16.dp,
                        refractionAmount = 30.dp,
                        chromaticAberration = true,
                        crystalClear = true,
                        enableOuterShadow = false,
                        onClick = {
                            returnJumpPoint = null
                            if (jp.chapterIndex == currentChapterIndex) {
                                if (latestSettings.pageTurnMode == PageTurnMode.VERTICAL_SCROLL) {
                                    webViewRef?.evaluateJavascript("window.__sakanaGoToFraction(${jp.scrollFraction});", null)
                                } else {
                                    webViewRef?.evaluateJavascript("window.__sakanaGoToPage(${jp.pageIndex});", null)
                                }
                            } else {
                                loadChapterInWebView(jp.chapterIndex, jp.pageIndex, jp.scrollFraction)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "返回原位置",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "返回第${jp.globalPage}页",
                                color = colors.labelPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Footnote Liquid Glass Popup Card (for hidden EPUB3 <aside epub:type="footnote"> & auxiliary note files)
        AnimatedVisibility(
            visible = !footnotePopupText.isNullOrBlank(),
            enter = fadeIn(tween(180)) + scaleIn(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(0.5f, 0.85f)
            ),
            exit = fadeOut(tween(140)) + scaleOut(
                animationSpec = tween(150),
                targetScale = 0.92f,
                transformOrigin = TransformOrigin(0.5f, 0.85f)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            if (!suppressOverlaysForCleanCapture) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { footnotePopupText = null },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    LiquidGlassSurface(
                        backdrop = activeChromeBackdrop,
                        shape = RoundedCornerShape(26.dp),
                        blurRadius = 11.dp,
                        refractionHeight = 18.dp,
                        refractionAmount = 32.dp,
                        strongTint = true,
                        enableOuterShadow = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 28.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "注释",
                                    color = colors.accentBlue,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f))
                                        .clickable { footnotePopupText = null },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "关闭注释",
                                        tint = colors.labelSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Text(
                                text = footnotePopupText.orEmpty(),
                                color = colors.labelPrimary,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                    }
                }
            }
        }

        // Tap outside expanded Quick Menu / Theme & Settings card -> smoothly morph back to corner orb!
        if (menuStage != ReaderMenuStage.BUTTON) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        menuStage = ReaderMenuStage.BUTTON
                    }
            )
        }

        // Minimalist Apple Books Top Bar: circular Liquid Glass × & Bookmark orbs + remaining pages / glass toast
        AnimatedVisibility(
            visible = showChrome || menuStage != ReaderMenuStage.BUTTON,
            enter = fadeIn(tween(180)) +
                scaleIn(
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(0.5f, 0f)
                ),
            exit = fadeOut(tween(140)) +
                scaleOut(
                    animationSpec = tween(150),
                    targetScale = 0.90f,
                    transformOrigin = TransformOrigin(0.5f, 0f)
                ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        ) {
            val remainingInChapter = (totalPagesInChapter - 1 - currentPageInChapter).coerceAtLeast(0)
            val remainingLabel = if (remainingInChapter > 0) "本章还剩${remainingInChapter}页" else "本章最后一页"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(min = 48.dp)
            ) {
                // Top-left circular Liquid Glass Close (×) orb matching bottom-right menu orb
                LiquidGlassCircleButton(
                    backdrop = activeChromeBackdrop,
                    icon = Icons.Rounded.Close,
                    contentDescription = "返回书库",
                    size = 44.dp,
                    iconSize = 22.dp,
                    crystalClear = true,
                    iconTint = readerFg.copy(alpha = 0.92f),
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                // Top-center: quiet remaining page text OR Video 00:16-00:18 Liquid Glass Bookmark Toast Pill!
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = bookmarkToastText,
                        transitionSpec = {
                            if (targetState != null) {
                                (fadeIn(tween(170)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = 420f), initialScale = 0.70f)) togetherWith
                                    fadeOut(tween(120))
                            } else {
                                fadeIn(tween(200)) togetherWith
                                    (fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.84f))
                            }
                        },
                        label = "top_center_bookmark_toast"
                    ) { toast ->
                        if (toast != null) {
                            LiquidGlassSurface(
                                backdrop = activeChromeBackdrop,
                                shape = CircleShape,
                                blurRadius = 8.dp,
                                refractionHeight = 14.dp,
                                refractionAmount = 24.dp,
                                strongTint = true,
                                enableOuterShadow = false,
                            ) {
                                Text(
                                    text = toast,
                                    color = colors.labelPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                )
                            }
                        } else {
                            Text(
                                text = remainingLabel,
                                color = readerFg.copy(alpha = 0.56f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Top-right circular Liquid Glass Bookmark orb (toggles red filled bookmark + glass toast pill!)
                val bmTint by animateColorAsState(
                    targetValue = if (isBookmarkedHere) Color(0xFFFF3B30) else readerFg.copy(alpha = 0.92f),
                    animationSpec = tween(180),
                    label = "reader_bm_tint"
                )
                LiquidGlassCircleButton(
                    backdrop = activeChromeBackdrop,
                    icon = if (isBookmarkedHere) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "书签",
                    size = 44.dp,
                    iconSize = 21.dp,
                    crystalClear = true,
                    iconTint = bmTint,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            if (isBookmarkedHere) {
                                repo.deleteBookmarkAt(book.id, currentChapterIndex, currentPageInChapter)
                                bookmarkToastText = "书签：已移除"
                                bookmarkToastNonce++
                            } else {
                                webViewRef?.evaluateJavascript("window.__sakanaGetCurrentSnippet()") { raw ->
                                    val cleaned = raw?.trim('"')?.replace("\\n", " ")?.take(72).orEmpty()
                                    scope.launch {
                                        repo.insertBookmark(
                                            BookmarkEntity(
                                                id = UUID.randomUUID().toString(),
                                                bookId = book.id,
                                                chapterIndex = currentChapterIndex,
                                                chapterTitle = currentChapter?.title ?: "第 ${currentChapterIndex + 1} 章",
                                                pageIndex = currentPageInChapter,
                                                scrollFraction = scrollFraction,
                                                previewText = cleaned,
                                            )
                                        )
                                        bookmarkToastText = "书签：已添加"
                                        bookmarkToastNonce++
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        // Bottom Center Minimalist Progress Scrubber & Page Counter (Video 00:03 / 00:07 / 00:10)
        val showCompactFooterBar = showChrome && menuStage != ReaderMenuStage.THEME_SETTINGS && menuStage != ReaderMenuStage.CUSTOMIZE
        AnimatedVisibility(
            visible = showCompactFooterBar,
            enter = fadeIn(tween(190)) +
                slideInVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)) { it / 2 },
            exit = fadeOut(tween(140)) +
                slideOutVertically(tween(160)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isScrubbing && metadata != null) {
                    val m = metadata!!
                    val previewIdx = (scrubValue * (m.chapters.size - 1).coerceAtLeast(0)).roundToInt()
                    val previewCh = m.chapters.getOrNull(previewIdx)
                    LiquidGlassSurface(
                        backdrop = activeChromeBackdrop,
                        shape = RoundedCornerShape(16.dp),
                        strongTint = true,
                        enableOuterShadow = false
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = previewCh?.title ?: "第 ${previewIdx + 1} 章",
                                color = colors.labelPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "预计第 ${previewCh?.estimatedStartPage ?: 1} 页 · ${(scrubValue * 100).roundToInt()}%",
                                color = colors.labelSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                val maxChapters = (metadata?.chapters?.size ?: 1).coerceAtLeast(1)
                val sliderPos = if (isScrubbing) {
                    scrubValue
                } else if (maxChapters <= 1) {
                    scrollFraction
                } else {
                    ((currentChapterIndex + scrollFraction) / maxChapters.toFloat()).coerceIn(0f, 1f)
                }

                AppleSlimSlider(
                    value = sliderPos,
                    onValueChange = { v ->
                        isScrubbing = true
                        scrubValue = v
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                        val m = metadata ?: return@AppleSlimSlider
                        saveJumpOrigin()
                        if (m.chapters.size <= 1) {
                            webViewRef?.evaluateJavascript("window.__sakanaGoToFraction($scrubValue);", null)
                        } else {
                            val targetIdx = (scrubValue * m.chapters.lastIndex).roundToInt().coerceIn(0, m.chapters.lastIndex)
                            loadChapterInWebView(targetIdx, 0, 0f)
                        }
                    },
                    activeTrackColor = readerFg.copy(alpha = 0.88f),
                    trackHeightRest = 3.5.dp,
                    trackHeightActive = 5.5.dp,
                    thumbWidth = 14.dp,
                    thumbHeight = 14.dp,
                    contentDescription = "阅读进度",
                    valueDescription = { frac -> "${(frac * 100f).roundToInt()}%" },
                    modifier = Modifier.width(168.dp)
                )

                val totalPagesDisplay = (metadata?.totalEstimatedPages ?: totalPagesInChapter).coerceAtLeast(estimatedGlobalPage)
                Text(
                    text = "$estimatedGlobalPage/${totalPagesDisplay}页",
                    color = readerFg.copy(alpha = 0.56f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Interactive hands-on tutorial capsule (non-blocking, auto-detects real user actions!)
        ReaderInteractiveTutorialOverlay(
            active = interactiveTutorialActive,
            backdrop = activeChromeBackdrop,
            topBarVisible = showChrome,
            currentChapterIndex = currentChapterIndex,
            currentPageInChapter = currentPageInChapter,
            scrollFraction = scrollFraction,
            showChrome = showChrome || menuStage != ReaderMenuStage.BUTTON,
            isThemeOrCustomizeOpen = menuStage == ReaderMenuStage.THEME_SETTINGS || menuStage == ReaderMenuStage.CUSTOMIZE,
            settingsSignature = settings.hashCode(),
            annotationCount = annotations.size,
            bookmarkCount = bookmarks.size,
            isTocOrSearchOpen = showTocSheet || showSearchSheet,
            onFinishTutorial = onFinishInteractiveTutorial,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Bottom-Right 4-Stage Single-Container Liquid Glass Morphing Control (Video 00:01 - 00:11!)
        // Morphs smoothly: 50dp Orb <-> Quick Menu Popover <-> "主题与设置" Card <-> "自定义" Panel
        AnimatedVisibility(
            visible = showChrome || menuStage != ReaderMenuStage.BUTTON,
            enter = fadeIn(tween(160)) + scaleIn(
                animationSpec = spring(dampingRatio = 0.74f, stiffness = 380f),
                initialScale = 0.45f,
                transformOrigin = TransformOrigin(0.92f, 0.92f)
            ),
            exit = fadeOut(tween(140)) + scaleOut(
                animationSpec = tween(160),
                targetScale = 0.50f,
                transformOrigin = TransformOrigin(0.92f, 0.92f)
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
        ) {
            ReaderMorphGlassControl(
                stage = menuStage,
                backdrop = activeChromeBackdrop,
                settings = settings,
                resolvedDark = resolvedDark,
                customFonts = customFonts,
                onChangeStage = { nextStage ->
                    markReaderActive()
                    menuStage = nextStage
                },
                onToggleLineGuide = {
                    val nextEnabled = !settings.lineGuideEnabled
                    onUpdateSettings { it.copy(lineGuideEnabled = nextEnabled) }
                    onShowMessage(if (nextEnabled) "已开启导读线" else "已关闭导读线")
                },
                onShareBook = {
                    val chapterLabel = currentChapter?.title?.let { " · $it" }.orEmpty()
                    sharePlainText(
                        context,
                        book.title,
                        "正在阅读《${book.title}》$chapterLabel（进度 $overallProgressPercent%）"
                    )
                },
                onOpenToc = { anchor ->
                    tocSheetAnchor = anchor
                    tocInitialTab = 0
                    showTocSheet = true
                },
                onOpenSearch = { anchor ->
                    searchSheetAnchor = anchor
                    showSearchSheet = true
                },
                onApplyPreset = onApplyPreset,
                onUpdateSettings = onUpdateSettings,
                onImportFont = onImportFont,
                onOpenTapZoneEditor = { anchor ->
                    tapZoneAnchor = anchor
                    showTapZoneSheet = true
                },
                onOpenHighlightColorEditor = { anchor ->
                    highlightColorAnchor = anchor
                    pendingCustomHighlightSelection = null
                    showHighlightColorSheet = true
                },
                onShowMessage = onShowMessage,
            )
        }

            ReaderTocAndAnnotationsSheet(
                visible = showTocSheet && metadata != null,
                backdrop = activeChromeBackdrop,
                bookTitle = book.title,
                chapters = metadata?.chapters.orEmpty(),
                tocEntries = metadata?.tocEntries.orEmpty(),
                currentChapterIndex = currentChapterIndex,
                annotations = annotations,
                bookmarks = bookmarks,
                customColors = settings.customHighlightColors,
                initialTab = tocInitialTab,
                anchorBounds = tocSheetAnchor,
                onDismiss = { showTocSheet = false },
                onSelectChapter = { idx ->
                    menuStage = ReaderMenuStage.BUTTON
                    showChrome = false
                    saveJumpOrigin()
                    loadChapterInWebView(idx, 0, 0f)
                },
                onSelectTocEntry = { entry ->
                    menuStage = ReaderMenuStage.BUTTON
                    showChrome = false
                    if (entry.chapterIndex == currentChapterIndex && !entry.anchorId.isNullOrBlank()) {
                        val quoted = JSONObject.quote(entry.anchorId)
                        webViewRef?.evaluateJavascript(
                            "window.__sakanaJumpToAnchor && window.__sakanaJumpToAnchor($quoted, true);",
                            null
                        )
                    } else {
                        saveJumpOrigin()
                        loadChapterInWebView(
                            chapterIdx = entry.chapterIndex,
                            initialPage = 0,
                            initialFraction = 0f,
                            anchorId = entry.anchorId,
                        )
                    }
                },
                onSelectAnnotation = { ann ->
                    menuStage = ReaderMenuStage.BUTTON
                    showChrome = false
                    saveJumpOrigin()
                    if (ann.chapterIndex == currentChapterIndex) {
                        val quoted = JSONObject.quote(ann.id)
                        webViewRef?.evaluateJavascript(
                            "if(!(window.__sakanaJumpToAnnotation && window.__sakanaJumpToAnnotation($quoted))){window.__sakanaGoToPage(${ann.pageIndex});}",
                            null
                        )
                    } else {
                        loadChapterInWebView(
                            chapterIdx = ann.chapterIndex,
                            initialPage = ann.pageIndex,
                            initialFraction = 0f,
                            highlightId = ann.id,
                            searchTerm = ann.selectedText.take(24),
                            searchOcc = 0,
                        )
                    }
                },
                onEditAnnotation = { ann ->
                    showTocSheet = false
                    editingAnnotation = ann
                },
                onDeleteAnnotation = { id ->
                    scope.launch { repo.deleteAnnotation(id) }
                },
                onExportAnnotations = {
                    scope.launch {
                        val md = repo.formatAnnotationsAsMarkdown(book)
                        sharePlainText(context, "${book.title} - 批注与笔记", md)
                    }
                },
                onSelectBookmark = { bm ->
                    menuStage = ReaderMenuStage.BUTTON
                    showChrome = false
                    saveJumpOrigin()
                    loadChapterInWebView(bm.chapterIndex, bm.pageIndex, bm.scrollFraction)
                },
                onDeleteBookmark = { id ->
                    scope.launch { repo.deleteBookmark(id) }
                },
            )

            ReaderSearchSheet(
                visible = showSearchSheet,
                backdrop = activeChromeBackdrop,
                bookTitle = book.title,
                chapters = metadata?.chapters.orEmpty(),
                totalEstimatedPages = metadata?.totalEstimatedPages ?: 0,
                currentChapterIndex = currentChapterIndex,
                query = searchQuery,
                isSearching = isSearching,
                results = searchResults,
                recentQueries = recentSearchQueries,
                anchorBounds = searchSheetAnchor,
                onQueryChange = { searchQuery = it },
                onCommitQuery = { term ->
                    val cleaned = term.trim()
                    if (cleaned.isNotEmpty()) {
                        recentSearchQueries = (listOf(cleaned) + recentSearchQueries.filterNot { it.equals(cleaned, ignoreCase = true) }).take(8)
                    }
                },
                onClearRecentQueries = { recentSearchQueries = emptyList() },
                onSelectMatch = { match ->
                    menuStage = ReaderMenuStage.BUTTON
                    showChrome = false
                    saveJumpOrigin()
                    loadChapterInWebView(
                        chapterIdx = match.chapterIndex,
                        initialPage = 0,
                        initialFraction = 0f,
                        searchTerm = searchQuery.trim(),
                        searchOcc = match.occurrenceInChapter,
                    )
                },
                onDismiss = { showSearchSheet = false }
            )

            TapZoneEditorSheet(
                visible = showTapZoneSheet,
                backdrop = activeChromeBackdrop,
                zones = settings.tapZones,
                anchorBounds = tapZoneAnchor,
                onUpdateZones = { nextZones ->
                    onUpdateSettings { it.copy(tapZones = nextZones) }
                },
                onDismiss = { showTapZoneSheet = false },
                onShowMessage = onShowMessage,
            )

            CustomHighlightColorEditorSheet(
                visible = showHighlightColorSheet,
                backdrop = activeChromeBackdrop,
                customColors = settings.customHighlightColors,
                anchorBounds = highlightColorAnchor,
                confirmLabel = if (pendingCustomHighlightSelection != null) "保存并高亮" else "保存颜色",
                previewBgColor = settings.presetTheme.bgColor(resolvedDark),
                previewTextColor = settings.presetTheme.textColor(resolvedDark),
                onSaveColor = { custom ->
                    upsertCustomHighlightColor(custom)
                    val pending = pendingCustomHighlightSelection
                    pendingCustomHighlightSelection = null
                    showHighlightColorSheet = false
                    if (pending != null) {
                        scope.launch {
                            repo.saveAnnotation(
                                AnnotationEntity(
                                    id = UUID.randomUUID().toString(),
                                    bookId = book.id,
                                    chapterIndex = currentChapterIndex,
                                    chapterTitle = currentChapter?.title ?: "第 ${currentChapterIndex + 1} 章",
                                    pageIndex = currentPageInChapter,
                                    selectedText = pending.first,
                                    noteText = "",
                                    colorName = custom.id,
                                    locatorData = pending.second,
                                )
                            )
                        }
                        onShowMessage("已添加并应用高亮「${custom.name}」")
                    } else {
                        onShowMessage("已保存自定义高亮色「${custom.name}」")
                    }
                },
                onDeleteColor = { id ->
                    removeCustomHighlightColor(id)
                    onShowMessage("已移除自定义高亮色")
                },
                onDismiss = {
                    showHighlightColorSheet = false
                    pendingCustomHighlightSelection = null
                },
            )

            // Soft Extra-Dim night reading veil (non-blocking; activates smoothly under 15% brightness)
            // When isTurning is true, Layer 1.5 applies it below the turning snapshot to prevent double-dimming.
            if (!isTurning && extraDimAlpha > 0.004f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = extraDimAlpha))
                )
            }
        }

        if (creatingNoteForText != null) {
            NoteEditorDialog(
                selectedText = creatingNoteForText!!,
                initialNote = "",
                initialColorName = HighlightColor.YELLOW.name,
                customColors = settings.customHighlightColors,
                onAddCustomColor = { custom -> upsertCustomHighlightColor(custom) },
                onDismiss = {
                    creatingNoteForText = null
                    creatingNoteLocator = ""
                },
                onSave = { noteText, colorKey ->
                    val txt = creatingNoteForText!!
                    val loc = creatingNoteLocator
                    creatingNoteForText = null
                    creatingNoteLocator = ""
                    scope.launch {
                        repo.saveAnnotation(
                            AnnotationEntity(
                                id = UUID.randomUUID().toString(),
                                bookId = book.id,
                                chapterIndex = currentChapterIndex,
                                chapterTitle = currentChapter?.title ?: "第 ${currentChapterIndex + 1} 章",
                                pageIndex = currentPageInChapter,
                                selectedText = txt,
                                noteText = noteText,
                                colorName = colorKey,
                                locatorData = loc,
                            )
                        )
                        onShowMessage("已保存笔记")
                    }
                }
            )
        }

        if (editingAnnotation != null) {
            val target = editingAnnotation!!
            NoteEditorDialog(
                selectedText = target.selectedText,
                initialNote = target.noteText,
                initialColorName = target.colorName,
                customColors = settings.customHighlightColors,
                onAddCustomColor = { custom -> upsertCustomHighlightColor(custom) },
                onDismiss = { editingAnnotation = null },
                onSave = { note, colorKey ->
                    editingAnnotation = null
                    scope.launch {
                        repo.saveAnnotation(
                            target.copy(
                                noteText = note,
                                colorName = colorKey,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        onShowMessage("已更新批注")
                    }
                },
                onDelete = {
                    editingAnnotation = null
                    scope.launch {
                        repo.deleteAnnotation(target.id)
                        onShowMessage("已删除批注")
                    }
                }
            )
        }
    }
}
