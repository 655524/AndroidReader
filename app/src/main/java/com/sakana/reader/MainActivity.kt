package com.sakana.reader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.PixelCopy
import android.view.RoundedCorner
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.model.AppearanceMode
import com.sakana.reader.data.model.BookFormat
import com.sakana.reader.ui.MainViewModel
import com.sakana.reader.ui.components.AnchorBoundsPx
import com.sakana.reader.ui.components.LocalActiveBookActionId
import com.sakana.reader.ui.components.BookActionSheet
import com.sakana.reader.ui.components.BookCoverBoundsRegistry
import com.sakana.reader.ui.components.BookCoverSnapshotBounds
import com.sakana.reader.ui.components.BookCoverTransitionArt
import com.sakana.reader.ui.components.GlassNavItem
import com.sakana.reader.ui.components.LiquidGlassBottomNavBar
import com.sakana.reader.ui.components.LiquidGlassSurface
import com.sakana.reader.ui.components.LocalBookCoverBoundsRegistry
import com.sakana.reader.ui.components.LocalStableStatusBarTop
import com.sakana.reader.ui.components.TopProgressiveBlurEdge
import com.sakana.reader.ui.components.sharePlainText
import com.sakana.reader.ui.home.HomeScreen
import com.sakana.reader.ui.home.HomeSettingsSheet
import com.sakana.reader.ui.library.CollectionsAndFilterSheet
import com.sakana.reader.ui.library.LibraryScreen
import com.sakana.reader.ui.onboarding.OnboardingOverlay
import com.sakana.reader.engine.OnlineBookSearchResult
import com.sakana.reader.ui.reader.CustomHighlightColorEditorSheet
import com.sakana.reader.ui.reader.EpubReaderScreen
import com.sakana.reader.ui.reader.PdfReaderScreen
import com.sakana.reader.ui.reader.TapZoneEditorSheet
import com.sakana.reader.ui.search.SearchScreen
import com.sakana.reader.ui.sources.BookSourceManagerSheet
import com.sakana.reader.ui.sources.OnlineBookDetailSheet
import com.sakana.reader.ui.stats.StatsScreen
import com.sakana.reader.ui.theme.AndroidReaderTheme
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val pendingOpenUri = mutableStateOf<Uri?>(null)
    private var activeVolumeKeyHandler: ((isVolumeUp: Boolean) -> Boolean)? = null
    private var volumeKeyConsumedDown: Boolean = false
    private var lastVolumeTurnElapsedMs: Long = 0L

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val handler = activeVolumeKeyHandler
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (handler != null) {
                    val now = SystemClock.elapsedRealtime()
                    val minInterval = if (event.repeatCount == 0) 90L else 260L
                    if (now - lastVolumeTurnElapsedMs >= minInterval) {
                        val handled = handler(code == KeyEvent.KEYCODE_VOLUME_UP)
                        if (handled) {
                            lastVolumeTurnElapsedMs = now
                            volumeKeyConsumedDown = true
                            return true
                        }
                    } else if (volumeKeyConsumedDown) {
                        // Quietly swallow rapid repeat events so HyperOS/Android volume HUD does not appear
                        return true
                    }
                }
                volumeKeyConsumedDown = false
            } else if (event.action == KeyEvent.ACTION_UP) {
                if (volumeKeyConsumedDown) {
                    volumeKeyConsumedDown = false
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val appThemeMode by viewModel.appThemeMode.collectAsState()
            val reduceTransparency by viewModel.reduceTransparency.collectAsState()
            val highContrast by viewModel.highContrast.collectAsState()
            val systemDark = isSystemInDarkTheme()
            var ambientDark by remember { mutableStateOf(systemDark) }

            DisposableEffect(appThemeMode) {
                if (appThemeMode != AppearanceMode.AMBIENT) {
                    return@DisposableEffect onDispose {}
                }
                val sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
                val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        val lux = event?.values?.firstOrNull() ?: return
                        ambientDark = if (ambientDark) lux < 45f else lux < 18f
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                if (lightSensor != null) {
                    runCatching {
                        sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
                    }
                }
                onDispose {
                    runCatching { sensorManager?.unregisterListener(listener) }
                }
            }

            val darkTheme = when (appThemeMode) {
                AppearanceMode.LIGHT -> false
                AppearanceMode.DARK -> true
                AppearanceMode.SYSTEM -> systemDark
                AppearanceMode.AMBIENT -> ambientDark
            }

            AndroidReaderTheme(
                darkTheme = darkTheme,
                reduceTransparency = reduceTransparency,
                highContrast = highContrast,
            ) {
                ReaderAppRoot(
                    viewModel = viewModel,
                    resolvedDarkTheme = darkTheme,
                    incomingUri = pendingOpenUri.value,
                    onConsumeIncomingUri = { pendingOpenUri.value = null },
                    onRegisterVolumeKeyHandler = { handler ->
                        activeVolumeKeyHandler = handler
                        if (handler == null) {
                            volumeKeyConsumedDown = false
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                pendingOpenUri.value = uri
            }
        }
    }
}

private enum class BookTransitionPhase {
    IDLE_SHELL,
    OPENING,
    IDLE_READER,
    CLOSING,
}

private data class RectClipShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val cornerRadiusPx: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        return Outline.Rounded(
            RoundRect(
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
            )
        )
    }
}

private fun captureActivityWindowBitmap(
    activity: Activity?,
    hostView: View,
    onResult: (Bitmap?) -> Unit,
) {
    val window = activity?.window
    val w = hostView.width
    val h = hostView.height
    if (window == null || w <= 0 || h <= 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        onResult(null)
        return
    }
    val loc = IntArray(2)
    hostView.getLocationInWindow(loc)
    val rect = android.graphics.Rect(loc[0], loc[1], loc[0] + w, loc[1] + h)
    val bmp = runCatching { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }.getOrNull()
    if (bmp == null) {
        onResult(null)
        return
    }
    runCatching {
        PixelCopy.request(
            window,
            rect,
            bmp,
            { result ->
                if (result == PixelCopy.SUCCESS) {
                    onResult(bmp)
                } else {
                    onResult(null)
                }
            },
            Handler(Looper.getMainLooper())
        )
    }.onFailure {
        onResult(null)
    }
}

@Composable
private fun ReaderAppRoot(
    viewModel: MainViewModel,
    resolvedDarkTheme: Boolean,
    incomingUri: Uri?,
    onConsumeIncomingUri: () -> Unit,
    onRegisterVolumeKeyHandler: (((Boolean) -> Boolean)?) -> Unit,
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val density = LocalDensity.current
    val orientation = LocalConfiguration.current.orientation
    val scope = rememberCoroutineScope()
    val colors = ReaderTheme.colors
    val coverRegistry = remember { BookCoverBoundsRegistry() }
    val shellStateHolder = rememberSaveableStateHolder()

    // Stable top status-bar height that ignores temporary immersive hide while Reader unmounts,
    // eliminating the ~statusBarHeight vertical jump & misalignment during book-close transition!
    val liveStatusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val ignoringVisStatusBarTop = remember(hostView, orientation, liveStatusBarTop) {
        val rootInsets = ViewCompat.getRootWindowInsets(hostView)
        val statusTopPx = rootInsets
            ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
            ?.top ?: 0
        val cutoutTopPx = rootInsets
            ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.displayCutout())
            ?.top ?: 0
        val topPx = maxOf(statusTopPx, cutoutTopPx)
        if (topPx > 0) with(density) { topPx.toDp() } else 0.dp
    }
    var cachedStatusBarTop by remember(orientation) { mutableStateOf(0.dp) }
    val candidateStatusBarTop = maxOf(liveStatusBarTop, ignoringVisStatusBarTop)
    if (candidateStatusBarTop > 0.dp && cachedStatusBarTop != candidateStatusBarTop) {
        cachedStatusBarTop = candidateStatusBarTop
    }
    val stableStatusBarTop = if (candidateStatusBarTop > 0.dp) candidateStatusBarTop else cachedStatusBarTop

    // True AGSL RuntimeShader Liquid Glass backdrop capturing the 3-tab shell content
    val bgColor = colors.background
    val shellBackdrop = rememberLayerBackdrop {
        drawRect(bgColor)
        drawContent()
    }

    val allBooks by viewModel.allBooks.collectAsState()
    val filteredBooks by viewModel.filteredSortedBooks.collectAsState()
    val collections by viewModel.collections.collectAsState()
    val crossRefs by viewModel.collectionCrossRefs.collectAsState()
    val stats by viewModel.statsSummary.collectAsState()
    val dailyReadings by viewModel.dailyReadings.collectAsState()
    val dailyBookReadings by viewModel.dailyBookReadings.collectAsState()
    val totalAnnotationsCount by viewModel.totalAnnotationCount.collectAsState()
    val bookSources by viewModel.bookSources.collectAsState()
    val readerSettings by viewModel.readerSettings.collectAsState()
    val viewMode by viewModel.libraryViewMode.collectAsState()
    val sortMode by viewModel.librarySortMode.collectAsState()
    val groupSeries by viewModel.groupSeries.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val selectedCollectionId by viewModel.selectedCollectionId.collectAsState()
    val appThemeMode by viewModel.appThemeMode.collectAsState()
    val reduceTransparency by viewModel.reduceTransparency.collectAsState()
    val highContrast by viewModel.highContrast.collectAsState()
    val customFonts by viewModel.customFonts.collectAsState()
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsState()
    val isImporting by viewModel.isImporting.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    var suppressToastForCapture by remember { mutableStateOf(false) }

    var activeTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabBackStack = remember { mutableStateListOf<Int>() }
    var activeReadingBookId by rememberSaveable { mutableStateOf<String?>(null) }
    var actionSheetBook by remember { mutableStateOf<BookEntity?>(null) }
    var displayedActionBook by remember { mutableStateOf<BookEntity?>(null) }
    var actionSheetAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var showHomeSettingsSheet by remember { mutableStateOf(false) }
    var homeSettingsAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var showTapZoneEditorSheet by remember { mutableStateOf(false) }
    var tapZoneEditorAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var showHighlightColorSheet by remember { mutableStateOf(false) }
    var highlightColorEditorAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var showBookSourceManagerSheet by remember { mutableStateOf(false) }
    var bookSourceManagerAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var selectedOnlineBook by remember { mutableStateOf<OnlineBookSearchResult?>(null) }
    var onlineBookDetailAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var replayOnboarding by remember { mutableStateOf(false) }
    var onboardingAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    var activeTutorialBookId by remember { mutableStateOf<String?>(null) }
    var showLibraryCollectionsSheet by remember { mutableStateOf(false) }
    var collectionsAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }

    // 1:1 iOS 26 Apple Books shared-element cover zoom + background blur state machine!
    var transitionPhase by remember {
        mutableStateOf(
            if (activeReadingBookId != null) BookTransitionPhase.IDLE_READER else BookTransitionPhase.IDLE_SHELL
        )
    }
    val transitionAnim = remember { Animatable(if (activeReadingBookId != null) 1f else 0f) }
    var transitionNonce by remember { mutableIntStateOf(0) }
    var transitionCoverBounds by remember { mutableStateOf<BookCoverSnapshotBounds?>(null) }
    var closingReaderSnapshot by remember { mutableStateOf<Bitmap?>(null) }
    var closingBook by remember { mutableStateOf<BookEntity?>(null) }
    var isCapturingClose by remember { mutableStateOf(false) }
    var cachedOpenBook by remember { mutableStateOf<BookEntity?>(null) }

    fun openBookWithMorph(book: BookEntity) {
        if (transitionPhase == BookTransitionPhase.OPENING || isCapturingClose) return
        actionSheetBook = null
        showHomeSettingsSheet = false
        showTapZoneEditorSheet = false
        showHighlightColorSheet = false
        showBookSourceManagerSheet = false
        selectedOnlineBook = null
        showLibraryCollectionsSheet = false
        closingReaderSnapshot = null
        closingBook = null
        val rw = hostView.width.toFloat().takeIf { it > 1f } ?: Float.MAX_VALUE
        val rh = hostView.height.toFloat().takeIf { it > 1f } ?: Float.MAX_VALUE
        val origin = coverRegistry.consumeOpenOrigin(book.id, rw, rh)
        transitionCoverBounds = origin
        coverRegistry.setHiddenCover(book.id, origin)
        cachedOpenBook = book
        activeReadingBookId = book.id
        transitionPhase = BookTransitionPhase.OPENING
        transitionNonce++
    }

    fun closeBookWithMorph(book: BookEntity) {
        if (isCapturingClose || transitionPhase == BookTransitionPhase.CLOSING || transitionPhase == BookTransitionPhase.IDLE_SHELL) return
        isCapturingClose = true
        if (toastMessage != null) {
            suppressToastForCapture = true
            viewModel.clearToast()
        }
        captureActivityWindowBitmap(context as? Activity, hostView) { snap ->
            // Restore system status bar immediately in sync with the shrinking book animation
            (context as? Activity)?.window?.let { win ->
                WindowCompat.getInsetsController(win, hostView).show(WindowInsetsCompat.Type.statusBars())
            }
            closingReaderSnapshot = snap
            closingBook = book
            // Hide the book's cover slot on the remounting Shell so it never double-ghosts underneath
            coverRegistry.setHiddenCover(book.id, null)
            activeReadingBookId = null
            activeTutorialBookId = null
            transitionPhase = BookTransitionPhase.CLOSING
            transitionNonce++
            isCapturingClose = false
        }
    }

    LaunchedEffect(transitionPhase, transitionNonce) {
        when (transitionPhase) {
            BookTransitionPhase.OPENING -> {
                transitionAnim.snapTo(0f)
                withFrameNanos { }
                transitionAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = 340f,
                        visibilityThreshold = 0.003f,
                    )
                )
                if (transitionPhase == BookTransitionPhase.OPENING) {
                    coverRegistry.setHiddenCover(null, null)
                    transitionPhase = BookTransitionPhase.IDLE_READER
                }
            }
            BookTransitionPhase.CLOSING -> {
                transitionAnim.snapTo(1f)
                // Let the live Shell mount with stable status bar & restored scroll, then read exact unscaled cover rect!
                val targetId = closingBook?.id
                val rw = hostView.width.toFloat().takeIf { it > 1f } ?: Float.MAX_VALUE
                val rh = hostView.height.toFloat().takeIf { it > 1f } ?: Float.MAX_VALUE
                var freshBounds: BookCoverSnapshotBounds? = null
                repeat(3) {
                    withFrameNanos { }
                    if (targetId != null) {
                        coverRegistry.getLive(targetId, rw, rh)?.let { live ->
                            freshBounds = live
                        }
                    }
                }
                transitionCoverBounds = freshBounds
                coverRegistry.setHiddenCover(targetId, freshBounds)
                // Commit fresh target cover bounds before Frame 1 of the shrink motion begins
                withFrameNanos { }
                transitionAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = 380f,
                        visibilityThreshold = 0.003f,
                    )
                )
                if (transitionPhase == BookTransitionPhase.CLOSING) {
                    coverRegistry.setHiddenCover(null, null)
                    transitionPhase = BookTransitionPhase.IDLE_SHELL
                    closingReaderSnapshot = null
                    closingBook = null
                }
            }
            else -> Unit
        }
    }

    LaunchedEffect(actionSheetBook) {
        if (actionSheetBook != null) {
            displayedActionBook = actionSheetBook
        }
    }

    fun switchTab(targetIndex: Int) {
        if (targetIndex == activeTabIndex) return
        tabBackStack.removeAll { it == activeTabIndex }
        tabBackStack.add(activeTabIndex)
        activeTabIndex = targetIndex
    }

    // Back-gesture handling for main shell: dismiss any open Liquid Glass sheet, else pop tab history back to Home
    val anyShellSheetOpen = actionSheetBook != null || showHomeSettingsSheet || showTapZoneEditorSheet ||
        showHighlightColorSheet || showBookSourceManagerSheet || selectedOnlineBook != null || showLibraryCollectionsSheet
    BackHandler(enabled = activeReadingBookId == null && transitionPhase == BookTransitionPhase.IDLE_SHELL && (anyShellSheetOpen || tabBackStack.isNotEmpty() || activeTabIndex != 0)) {
        when {
            selectedOnlineBook != null -> selectedOnlineBook = null
            showBookSourceManagerSheet -> showBookSourceManagerSheet = false
            showHighlightColorSheet -> showHighlightColorSheet = false
            showTapZoneEditorSheet -> showTapZoneEditorSheet = false
            actionSheetBook != null -> actionSheetBook = null
            showHomeSettingsSheet -> showHomeSettingsSheet = false
            showLibraryCollectionsSheet -> showLibraryCollectionsSheet = false
            tabBackStack.isNotEmpty() -> {
                activeTabIndex = tabBackStack.removeAt(tabBackStack.lastIndex)
            }
            activeTabIndex != 0 -> activeTabIndex = 0
        }
    }

    // Auto-dismiss glass toast
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            suppressToastForCapture = false
            delay(2600L)
            viewModel.clearToast()
        }
    }

    // Handle external "Open with Books" intent
    LaunchedEffect(incomingUri) {
        if (incomingUri != null) {
            onConsumeIncomingUri()
            viewModel.importBooks(listOf(incomingUri)) { importedBook ->
                openBookWithMorph(importedBook)
            }
        }
    }

    val bookImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importBooks(uris)
        }
    }

    val fontImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomFont(uri)
        }
    }

    val bookSourceImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBookSourcesFromUri(uri)
        }
    }

    val openBookImport: () -> Unit = {
        bookImportLauncher.launch(arrayOf("*/*"))
    }
    val openFontImport: () -> Unit = {
        fontImportLauncher.launch(arrayOf("font/*", "application/octet-stream", "*/*"))
    }
    val openBookSourceFileImport: () -> Unit = {
        bookSourceImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    val activeBook = remember(allBooks, activeReadingBookId) {
        activeReadingBookId?.let { id -> allBooks.firstOrNull { it.id == id } }
    }
    LaunchedEffect(activeBook) {
        if (activeBook != null) {
            cachedOpenBook = activeBook
        }
    }
    val animatedRootBg by animateColorAsState(
        targetValue = colors.background,
        animationSpec = tween(280),
        label = "root_bg_anim"
    )

    val navItems = remember {
        listOf(
            GlassNavItem("home", "主页", Icons.Outlined.Home, Icons.Rounded.Home),
            GlassNavItem("library", "书库", Icons.AutoMirrored.Outlined.LibraryBooks, Icons.AutoMirrored.Rounded.LibraryBooks),
            GlassNavItem("stats", "统计", Icons.Outlined.BarChart, Icons.Rounded.BarChart),
            GlassNavItem("search", "搜索", Icons.Outlined.Search, Icons.Rounded.Search),
        )
    }
    var navBarTopYInRoot by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var navBarBottomYInRoot by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var homeDarkButtonOverlap by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(activeTabIndex, resolvedDarkTheme) {
        if (activeTabIndex != 0 || resolvedDarkTheme) {
            homeDarkButtonOverlap = 0f
        }
    }

    val showShell = transitionPhase != BookTransitionPhase.IDLE_READER
    val isOpeningBook = transitionPhase == BookTransitionPhase.OPENING
    val isClosingBook = transitionPhase == BookTransitionPhase.CLOSING
    val isAnimatingBook = isOpeningBook || isClosingBook
    val maxShellBlurPx = with(density) { 22.dp.toPx() }
    val readerFallbackBg = remember(readerSettings.presetTheme, resolvedDarkTheme) {
        readerSettings.presetTheme.bgColor(resolvedDarkTheme)
    }

    CompositionLocalProvider(
        LocalBookCoverBoundsRegistry provides coverRegistry,
        LocalStableStatusBarTop provides stableStatusBarTop,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(animatedRootBg)
        ) {
            val rootWPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val rootHPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val deviceCornerPx = remember(hostView, rootWPx, rootHPx) {
                val fallback = with(density) { 38.dp.toPx() }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val tl = hostView.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat() ?: 0f
                    val tr = hostView.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius?.toFloat() ?: 0f
                    val r = maxOf(tl, tr)
                    if (r > 0f) r else fallback
                } else {
                    fallback
                }
            }

            // Validate cover rect (fallback gracefully to centered book silhouette if book is off-screen)
            val resolvedCoverBounds = remember(transitionCoverBounds, rootWPx, rootHPx) {
                val raw = transitionCoverBounds
                if (raw != null &&
                    raw.width >= 16f && raw.height >= 16f &&
                    raw.left + raw.width > 0f && raw.left < rootWPx &&
                    raw.top + raw.height > 0f && raw.top < rootHPx
                ) {
                    raw
                } else {
                    val fw = with(density) { 104.dp.toPx() }
                    val fh = fw / 0.68f
                    BookCoverSnapshotBounds(
                        left = (rootWPx - fw) * 0.5f,
                        top = (rootHPx - fh) * 0.42f,
                        width = fw,
                        height = fh,
                        cornerRadiusDp = 7f,
                    )
                }
            }
            val coverCornerPx = with(density) { resolvedCoverBounds.cornerRadiusDp.dp.toPx() }
            val coverAspect = (resolvedCoverBounds.width / resolvedCoverBounds.height.coerceAtLeast(1f)).coerceIn(0.55f, 0.85f)
            val baseCoverWPx = minOf(rootWPx, rootHPx * coverAspect).coerceAtLeast(1f)
            val baseCoverHPx = (baseCoverWPx / coverAspect).coerceAtLeast(1f)
            val baseCoverWDp = with(density) { baseCoverWPx.toDp() }
            val baseCoverHDp = with(density) { baseCoverHPx.toDp() }

            // LAYER 0: 3-Tab Shell (smoothly GPU-blurs 0->22dp & scales down during book open/close!)
            if (showShell) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (isAnimatingBook) {
                                val p = transitionAnim.value.coerceIn(0f, 1f)
                                val bgScale = lerp(1.0f, 0.962f, p)
                                scaleX = bgScale
                                scaleY = bgScale
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    val blurPx = maxShellBlurPx * p
                                    renderEffect = if (blurPx > 0.6f) {
                                        AndroidRenderEffect.createBlurEffect(
                                            blurPx,
                                            blurPx,
                                            Shader.TileMode.CLAMP
                                        ).asComposeRenderEffect()
                                    } else {
                                        null
                                    }
                                }
                            } else {
                                scaleX = 1f
                                scaleY = 1f
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    renderEffect = null
                                }
                            }
                        }
                ) {
                    // Unscaled inner root coordinates anchor (immune to outer 0.962x background scale!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coverRegistry.shellRootCoordinates = it }
                    ) {
                        // Main 3-Tab Shell recorded by Kyant0 Backdrop for true AGSL lens refraction on bottom pill
                        CompositionLocalProvider(
                            LocalActiveBookActionId provides actionSheetBook?.id
                        ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .layerBackdrop(shellBackdrop)
                        ) {
                            shellStateHolder.SaveableStateProvider("main_shell") {
                                // Directional fluid slide + crossfade between 主页 / 书库 / 搜索
                                AnimatedContent(
                            targetState = activeTabIndex,
                            transitionSpec = {
                                val forward = targetState > initialState
                                val inOffset: (Int) -> Int = { w -> if (forward) w / 11 else -w / 11 }
                                val outOffset: (Int) -> Int = { w -> if (forward) -w / 14 else w / 14 }
                                (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing), inOffset)) togetherWith
                                    (fadeOut(tween(150)) +
                                        slideOutHorizontally(tween(220, easing = FastOutSlowInEasing), outOffset))
                            },
                            label = "shell_tab_transition"
                        ) { tabIdx ->
                            when (tabIdx) {
                                0 -> HomeScreen(
                                    books = allBooks,
                                    stats = stats,
                                    onOpenBook = { openBookWithMorph(it) },
                                    onBookMoreClick = { book, anchor ->
                                        actionSheetAnchor = anchor
                                        actionSheetBook = book
                                    },
                                    onOpenSettingsClick = { anchor ->
                                        homeSettingsAnchor = anchor
                                        showHomeSettingsSheet = true
                                    },
                                    onImportBooksClick = openBookImport,
                                    onImportGuideClick = { viewModel.importGuideSampleBook() },
                                    onUpdateDailyGoal = { viewModel.setDailyGoalMinutes(it) },
                                    onResetTodayReadingTime = { viewModel.resetTodayReadingTime() },
                                    onUpdateYearlyGoal = { viewModel.setYearlyBookGoal(it) },
                                    onGoToLibrary = { switchTab(1) },
                                    onDarkButtonBoundsChanged = { topY, bottomY ->
                                        if (bottomY <= topY || navBarBottomYInRoot <= navBarTopYInRoot) {
                                            homeDarkButtonOverlap = 0f
                                        } else {
                                            val navH = (navBarBottomYInRoot - navBarTopYInRoot).coerceAtLeast(1f)
                                            val inter = (minOf(bottomY, navBarBottomYInRoot) - maxOf(topY, navBarTopYInRoot))
                                                .coerceAtLeast(0f)
                                            homeDarkButtonOverlap = (inter / navH).coerceIn(0f, 1f)
                                        }
                                    },
                                    isSettingsExpanded = showHomeSettingsSheet,
                                )
                                1 -> LibraryScreen(
                                    books = filteredBooks,
                                    allBooksCount = allBooks.size,
                                    collections = collections,
                                    selectedCollectionId = selectedCollectionId,
                                    selectedFilter = selectedFilter,
                                    viewMode = viewMode,
                                    sortMode = sortMode,
                                    groupSeries = groupSeries,
                                    onOpenBook = { openBookWithMorph(it) },
                                    onBookMoreClick = { book, anchor ->
                                        actionSheetAnchor = anchor
                                        actionSheetBook = book
                                    },
                                    onOpenCollectionsClick = { anchor ->
                                        collectionsAnchor = anchor
                                        showLibraryCollectionsSheet = true
                                    },
                                    onSelectCollection = { viewModel.selectCollection(it) },
                                    onSelectFilter = { viewModel.setLibraryFilter(it) },
                                    onChangeViewMode = { viewModel.setViewMode(it) },
                                    onChangeSortMode = { viewModel.setSortMode(it) },
                                    onToggleGroupSeries = { viewModel.setGroupSeries(it) },
                                    onImportBooks = openBookImport,
                                    onDeleteBooks = { viewModel.deleteBooks(it) },
                                    onReorderManualBooks = { from, to -> viewModel.reorderManualBooks(from, to) },
                                    onCommitManualOrder = { ids -> viewModel.commitManualBookOrder(ids) },
                                    isCollectionsExpanded = showLibraryCollectionsSheet,
                                )
                                2 -> StatsScreen(
                                    books = allBooks,
                                    dailyReadings = dailyReadings,
                                    dailyBookReadings = dailyBookReadings,
                                    totalAnnotationsCount = totalAnnotationsCount,
                                    onOpenBook = { openBookWithMorph(it) },
                                    onOpenSettingsClick = { anchor ->
                                        homeSettingsAnchor = anchor
                                        showHomeSettingsSheet = true
                                    },
                                    isSettingsExpanded = showHomeSettingsSheet,
                                )
                                else -> SearchScreen(
                                    books = allBooks,
                                    bookSources = bookSources,
                                    onOpenBook = { openBookWithMorph(it) },
                                    onBookMoreClick = { book, anchor ->
                                        actionSheetAnchor = anchor
                                        actionSheetBook = book
                                    },
                                    onOpenBookSourceManager = { anchor ->
                                        bookSourceManagerAnchor = anchor
                                        showBookSourceManagerSheet = true
                                    },
                                    isBookSourceManagerExpanded = showBookSourceManagerSheet,
                                    onSelectOnlineBook = { hit, anchor ->
                                        onlineBookDetailAnchor = anchor
                                        selectedOnlineBook = hit
                                    },
                                )
                            }
                        }
                            }
                        }
                        }

                        // Seamless iOS 26 Progressive Variable Blur at the top edge behind status bar
                    TopProgressiveBlurEdge(
                        backdrop = shellBackdrop,
                        tintColor = if (activeTabIndex == 0 && !colors.isDark) Color.White else colors.background,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    // Floating Liquid Glass Pill Bottom Navigation Bar (true AGSL lens refraction + dispersion!)
                    LiquidGlassBottomNavBar(
                        backdrop = shellBackdrop,
                        items = navItems,
                        selectedIndex = activeTabIndex,
                        onSelect = { switchTab(it) },
                        darkUnderlayOverlap = if (activeTabIndex == 0 && !colors.isDark) homeDarkButtonOverlap else 0f,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                val vPadPx = with(density) { 12.dp.toPx() }
                                navBarTopYInRoot = pos.y + vPadPx
                                navBarBottomYInRoot = pos.y + coords.size.height.toFloat() - vPadPx
                            }
                    )

                    // In-window AGSL Liquid Glass Shell Popovers anchored directly to their trigger buttons!
                    HomeSettingsSheet(
                        visible = showHomeSettingsSheet,
                        anchorBounds = homeSettingsAnchor,
                        backdrop = shellBackdrop,
                        appThemeMode = appThemeMode,
                        reduceTransparency = reduceTransparency,
                        highContrast = highContrast,
                        readerSettings = readerSettings,
                        customFonts = customFonts,
                        bookSourceCount = bookSources.size,
                        onDismiss = { showHomeSettingsSheet = false },
                        onChangeAppTheme = { viewModel.setAppThemeMode(it) },
                        onChangeReduceTransparency = { viewModel.setReduceTransparency(it) },
                        onChangeHighContrast = { viewModel.setHighContrast(it) },
                        onUpdateReaderSettings = { transform ->
                            scope.launch { viewModel.prefs.updateReaderSettings(transform) }
                        },
                        onOpenTapZoneEditor = { anchor ->
                            tapZoneEditorAnchor = anchor ?: homeSettingsAnchor
                            showTapZoneEditorSheet = true
                        },
                        onOpenHighlightColorEditor = { anchor ->
                            highlightColorEditorAnchor = anchor ?: homeSettingsAnchor
                            showHighlightColorSheet = true
                        },
                        onOpenBookSourceManager = { anchor ->
                            bookSourceManagerAnchor = anchor ?: homeSettingsAnchor
                            showBookSourceManagerSheet = true
                        },
                        onOpenOnboarding = { anchor ->
                            onboardingAnchor = anchor ?: homeSettingsAnchor
                            replayOnboarding = true
                        },
                        onImportBooks = {
                            showHomeSettingsSheet = false
                            openBookImport()
                        },
                        onImportGuide = {
                            showHomeSettingsSheet = false
                            viewModel.importGuideSampleBook()
                        },
                        onImportFont = openFontImport,
                        onDeleteFont = { viewModel.deleteCustomFont(it) },
                    )

                    TapZoneEditorSheet(
                        visible = showTapZoneEditorSheet,
                        backdrop = shellBackdrop,
                        zones = readerSettings.tapZones,
                        anchorBounds = tapZoneEditorAnchor,
                        onUpdateZones = { nextZones ->
                            scope.launch { viewModel.prefs.updateReaderSettings { it.copy(tapZones = nextZones) } }
                        },
                        onDismiss = { showTapZoneEditorSheet = false },
                        onShowMessage = { viewModel.showToast(it) },
                    )

                    CustomHighlightColorEditorSheet(
                        visible = showHighlightColorSheet,
                        backdrop = shellBackdrop,
                        customColors = readerSettings.customHighlightColors,
                        anchorBounds = highlightColorEditorAnchor,
                        confirmLabel = "保存颜色",
                        onSaveColor = { custom ->
                            scope.launch {
                                viewModel.prefs.updateReaderSettings { cur ->
                                    val next = cur.customHighlightColors.filterNot { it.id.equals(custom.id, ignoreCase = true) } + custom
                                    cur.copy(customHighlightColors = next.takeLast(16))
                                }
                            }
                            viewModel.showToast("已保存自定义高亮色「${custom.name}」")
                            showHighlightColorSheet = false
                        },
                        onDeleteColor = { id ->
                            scope.launch {
                                viewModel.prefs.updateReaderSettings { cur ->
                                    cur.copy(customHighlightColors = cur.customHighlightColors.filterNot { it.id.equals(id, ignoreCase = true) })
                                }
                            }
                            viewModel.showToast("已移除自定义高亮色")
                        },
                        onDismiss = { showHighlightColorSheet = false },
                    )

                    BookSourceManagerSheet(
                        visible = showBookSourceManagerSheet,
                        anchorBounds = bookSourceManagerAnchor,
                        scrimAlphaBoost = showHomeSettingsSheet,
                        backdrop = shellBackdrop,
                        sources = bookSources,
                        onImportFromUrl = { url, onDone -> viewModel.importBookSourcesFromUrl(url, onDone) },
                        onImportFromFile = openBookSourceFileImport,
                        onImportFromRawJson = { raw, onDone -> viewModel.importBookSourcesFromRawJson(raw, onDone) },
                        onToggleSource = { url, enabled -> viewModel.toggleBookSourceEnabled(url, enabled) },
                        onSetAllEnabled = { enabled -> viewModel.setAllBookSourcesEnabled(enabled) },
                        onDisableJsSources = { viewModel.disableJsBookSources() },
                        onDeleteSource = { url -> viewModel.deleteBookSource(url) },
                        onDeleteAllSources = { viewModel.deleteAllBookSources() },
                        onDismiss = { showBookSourceManagerSheet = false },
                    )

                    OnlineBookDetailSheet(
                        visible = selectedOnlineBook != null,
                        hit = selectedOnlineBook,
                        anchorBounds = onlineBookDetailAnchor,
                        backdrop = shellBackdrop,
                        repo = viewModel.repo,
                        onBookPackaged = { book ->
                            viewModel.showToast("已将《${book.title}》打包为 EPUB 加入书库")
                        },
                        onOpenBook = { book ->
                            selectedOnlineBook = null
                            openBookWithMorph(book)
                        },
                        onDismiss = { selectedOnlineBook = null },
                    )

                    // First-launch & replayable Liquid Glass interactive onboarding walkthrough
                    val showOnboarding = (onboardingCompleted == false || replayOnboarding) &&
                        activeReadingBookId == null &&
                        transitionPhase == BookTransitionPhase.IDLE_SHELL
                    OnboardingOverlay(
                        visible = showOnboarding,
                        backdrop = shellBackdrop,
                        anchorBounds = onboardingAnchor,
                        onFinish = {
                            replayOnboarding = false
                            viewModel.completeOnboarding()
                        },
                        onStartInteractiveTutorial = {
                            replayOnboarding = false
                            showHomeSettingsSheet = false
                            viewModel.completeOnboarding()
                            viewModel.openTutorialBook(resetToStart = true) { tutorialBook ->
                                activeTutorialBookId = tutorialBook.id
                                openBookWithMorph(tutorialBook)
                            }
                        },
                    )

                    CollectionsAndFilterSheet(
                        visible = showLibraryCollectionsSheet,
                        anchorBounds = collectionsAnchor,
                        backdrop = shellBackdrop,
                        collections = collections,
                        books = allBooks,
                        allBooksCount = allBooks.size,
                        crossRefs = crossRefs,
                        selectedCollectionId = selectedCollectionId,
                        selectedFilter = selectedFilter,
                        onDismiss = { showLibraryCollectionsSheet = false },
                        onSelectCollection = {
                            viewModel.selectCollection(it)
                            showLibraryCollectionsSheet = false
                        },
                        onSelectFilter = {
                            viewModel.setLibraryFilter(it)
                            showLibraryCollectionsSheet = false
                        },
                        onCreateCollection = { viewModel.createCollection(it) },
                        onDeleteCollection = { viewModel.deleteCollection(it) },
                        onImportBooks = {
                            showLibraryCollectionsSheet = false
                            openBookImport()
                        }
                    )

                    val freshActionBook = displayedActionBook?.let { target ->
                        allBooks.firstOrNull { it.id == target.id } ?: target
                    }
                    BookActionSheet(
                        visible = actionSheetBook != null,
                        backdrop = shellBackdrop,
                        book = freshActionBook,
                        collections = collections,
                        crossRefs = crossRefs,
                        anchorBounds = actionSheetAnchor,
                        onDismiss = { actionSheetBook = null },
                        onOpenBook = { freshActionBook?.let { openBookWithMorph(it) } },
                        onEditMetadata = { newTitle, newAuthor ->
                            freshActionBook?.let { viewModel.updateBookMetadata(it.id, newTitle, newAuthor) }
                        },
                        onToggleWantToRead = { freshActionBook?.let { viewModel.toggleWantToRead(it) } },
                        onToggleFinished = { freshActionBook?.let { viewModel.toggleFinished(it) } },
                        onToggleCollection = { colId, add ->
                            freshActionBook?.let { viewModel.toggleBookInCollection(it.id, colId, add) }
                        },
                        onCreateCollection = { viewModel.createCollection(it) },
                        onExportNotes = {
                            freshActionBook?.let { target ->
                                scope.launch {
                                    val md = viewModel.repo.formatAnnotationsAsMarkdown(target)
                                    sharePlainText(context, "${target.title} - 批注与笔记", md)
                                }
                            }
                        },
                        onDeleteBook = { freshActionBook?.let { viewModel.deleteBook(it) } },
                    )
                    }
                }

                // Soft atmospheric veil deepening behind the flying book card
                if (isAnimatingBook) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val p = transitionAnim.value.coerceIn(0f, 1f)
                                val a = (if (colors.isDark) 0.28f else 0.18f) * p
                                if (a > 0.002f) {
                                    drawRect(Color.Black.copy(alpha = a))
                                }
                            }
                    )
                }
            }

            // LAYER 1: Live Full-Screen Reader (mounted seamlessly across OPENING -> IDLE_READER with ZERO WebView resize!)
            val bookForReader = activeBook ?: (if (activeReadingBookId != null) cachedOpenBook else null)
            if (bookForReader != null && !isClosingBook) {
                val cL = resolvedCoverBounds.left
                val cT = resolvedCoverBounds.top
                val cW = resolvedCoverBounds.width
                val cH = resolvedCoverBounds.height

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (isOpeningBook) {
                                val p = transitionAnim.value.coerceIn(0f, 1f)
                                val l = lerp(cL, 0f, p)
                                val t = lerp(cT, 0f, p)
                                val w = lerp(cW, rootWPx, p).coerceAtLeast(1f)
                                val h = lerp(cH, rootHPx, p).coerceAtLeast(1f)
                                val r = lerp(coverCornerPx, deviceCornerPx, p)
                                clip = true
                                shape = RectClipShape(l, t, l + w, t + h, r)
                            } else {
                                clip = false
                            }
                        }
                ) {
                    if (isOpeningBook) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (bookForReader.format == BookFormat.PDF.name) {
                                        if (resolvedDarkTheme) Color(0xFF101012) else Color(0xFFF2F2F7)
                                    } else {
                                        readerFallbackBg
                                    }
                                )
                        )
                    }

                    // Fixed full-screen Reader uniformly scaled inside the expanding rounded frame!
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (isOpeningBook) {
                                    val p = transitionAnim.value.coerceIn(0f, 1f)
                                    val l = lerp(cL, 0f, p)
                                    val t = lerp(cT, 0f, p)
                                    val w = lerp(cW, rootWPx, p).coerceAtLeast(1f)
                                    val uScale = (w / rootWPx).coerceAtLeast(0.06f)
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    translationX = l
                                    translationY = t
                                    scaleX = uScale
                                    scaleY = uScale
                                    alpha = ((p - 0.08f) / 0.34f).coerceIn(0f, 1f)
                                } else {
                                    translationX = 0f
                                    translationY = 0f
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = 1f
                                }
                            }
                    ) {
                        if (bookForReader.format == BookFormat.PDF.name) {
                            PdfReaderScreen(
                                book = bookForReader,
                                repo = viewModel.repo,
                                isDarkTheme = resolvedDarkTheme,
                                settings = readerSettings,
                                onUpdateSettings = { transform ->
                                    scope.launch { viewModel.prefs.updateReaderSettings(transform) }
                                },
                                onToggleDarkTheme = { nextDark ->
                                    viewModel.setAppThemeMode(if (nextDark) AppearanceMode.DARK else AppearanceMode.LIGHT)
                                },
                                onBack = { closeBookWithMorph(bookForReader) },
                                onShowMessage = {
                                    suppressToastForCapture = false
                                    viewModel.showToast(it)
                                },
                                suppressSystemBarHide = isOpeningBook,
                                onRegisterVolumeKeyHandler = onRegisterVolumeKeyHandler,
                            )
                        } else {
                            EpubReaderScreen(
                                book = bookForReader,
                                repo = viewModel.repo,
                                settings = readerSettings,
                                resolvedDark = resolvedDarkTheme,
                                customFonts = customFonts,
                                onBack = { closeBookWithMorph(bookForReader) },
                                onUpdateSettings = { transform ->
                                    scope.launch { viewModel.prefs.updateReaderSettings(transform) }
                                },
                                onApplyPreset = { theme ->
                                    scope.launch { viewModel.prefs.applyPresetTheme(theme) }
                                },
                                onImportFont = openFontImport,
                                onShowMessage = {
                                    suppressToastForCapture = false
                                    viewModel.showToast(it)
                                },
                                isToastVisible = toastMessage != null && !suppressToastForCapture,
                                onDismissToastImmediate = {
                                    suppressToastForCapture = true
                                    viewModel.clearToast()
                                },
                                suppressSystemBarHide = isOpeningBook,
                                onRegisterVolumeKeyHandler = onRegisterVolumeKeyHandler,
                                interactiveTutorialActive = activeTutorialBookId == bookForReader.id && !isOpeningBook,
                                onFinishInteractiveTutorial = { activeTutorialBookId = null },
                            )
                        }
                    }

                    // Expanding Book Cover smoothly aspect-fills the card & cross-dissolves into live Reader!
                    if (isOpeningBook) {
                        Box(
                            modifier = Modifier
                                .size(baseCoverWDp, baseCoverHDp)
                                .graphicsLayer {
                                    val p = transitionAnim.value.coerceIn(0f, 1f)
                                    val l = lerp(cL, 0f, p)
                                    val t = lerp(cT, 0f, p)
                                    val w = lerp(cW, rootWPx, p).coerceAtLeast(1f)
                                    val h = lerp(cH, rootHPx, p).coerceAtLeast(1f)
                                    val sW = w / baseCoverWPx
                                    val sH = h / baseCoverHPx
                                    val coverScale = maxOf(sW, sH).coerceAtLeast(0.06f)
                                    val drawnW = baseCoverWPx * coverScale
                                    val drawnH = baseCoverHPx * coverScale
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    translationX = l + (w - drawnW) * 0.5f
                                    translationY = t + (h - drawnH) * 0.5f
                                    scaleX = coverScale
                                    scaleY = coverScale
                                    alpha = (1f - ((p - 0.10f) / 0.46f)).coerceIn(0f, 1f)
                                }
                        ) {
                            BookCoverTransitionArt(
                                book = bookForReader,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Delicate floating card rim while opening
                if (isOpeningBook) {
                    val rimColor = if (resolvedDarkTheme) Color.White else Color.Black
                    val rimMaxAlpha = if (resolvedDarkTheme) 0.14f else 0.08f
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val p = transitionAnim.value.coerceIn(0f, 1f)
                        val l = lerp(cL, 0f, p)
                        val t = lerp(cT, 0f, p)
                        val w = lerp(cW, size.width, p).coerceAtLeast(1f)
                        val h = lerp(cH, size.height, p).coerceAtLeast(1f)
                        val r = lerp(coverCornerPx, deviceCornerPx, p)
                        val vis = (1f - ((p - 0.85f) / 0.15f).coerceIn(0f, 1f))
                        if (vis > 0.01f) {
                            drawRoundRect(
                                color = rimColor.copy(alpha = rimMaxAlpha * vis),
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(r, r),
                                style = Stroke(width = 0.75.dp.toPx())
                            )
                        }
                    }
                }
            }

            // LAYER 2: Pure-Compose 120 FPS Closing Book Morph (1:1 match to Apple Books video!)
            // Frozen Reader snapshot smoothly shrinks with device corners & cross-dissolves into exact cover!
            if (isClosingBook && closingBook != null) {
                val closingTargetBook = closingBook!!
                val snapBmp = closingReaderSnapshot
                val cL = resolvedCoverBounds.left
                val cT = resolvedCoverBounds.top
                val cW = resolvedCoverBounds.width
                val cH = resolvedCoverBounds.height

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = transitionAnim.value.coerceIn(0f, 1f)
                            val l = lerp(cL, 0f, p)
                            val t = lerp(cT, 0f, p)
                            val w = lerp(cW, rootWPx, p).coerceAtLeast(1f)
                            val h = lerp(cH, rootHPx, p).coerceAtLeast(1f)
                            val r = lerp(coverCornerPx, deviceCornerPx, p)
                            clip = true
                            shape = RectClipShape(l, t, l + w, t + h, r)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (closingTargetBook.format == BookFormat.PDF.name) {
                                    if (resolvedDarkTheme) Color(0xFF101012) else Color(0xFFF2F2F7)
                                } else {
                                    readerFallbackBg
                                }
                            )
                    )

                    if (snapBmp != null && !snapBmp.isRecycled) {
                        val snapImage = remember(snapBmp) { snapBmp.asImageBitmap() }
                        Image(
                            bitmap = snapImage,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = transitionAnim.value.coerceIn(0f, 1f)
                                    val l = lerp(cL, 0f, p)
                                    val t = lerp(cT, 0f, p)
                                    val w = lerp(cW, rootWPx, p).coerceAtLeast(1f)
                                    val uScale = (w / rootWPx).coerceAtLeast(0.06f)
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    translationX = l
                                    translationY = t
                                    scaleX = uScale
                                    scaleY = uScale
                                    alpha = 1f
                                }
                        )
                    }

                    // Book cover aspect-fills the shrinking card seamlessly (zero black bar!) & lands pixel-exact on shelf cover!
                    Box(
                        modifier = Modifier
                            .size(baseCoverWDp, baseCoverHDp)
                            .graphicsLayer {
                                val p = transitionAnim.value.coerceIn(0f, 1f)
                                val l = lerp(cL, 0f, p)
                                val t = lerp(cT, 0f, p)
                                val w = lerp(cW, rootWPx, p).coerceAtLeast(1f)
                                val h = lerp(cH, rootHPx, p).coerceAtLeast(1f)
                                val sW = w / baseCoverWPx
                                val sH = h / baseCoverHPx
                                val coverScale = maxOf(sW, sH).coerceAtLeast(0.06f)
                                val drawnW = baseCoverWPx * coverScale
                                val drawnH = baseCoverHPx * coverScale
                                transformOrigin = TransformOrigin(0f, 0f)
                                translationX = l + (w - drawnW) * 0.5f
                                translationY = t + (h - drawnH) * 0.5f
                                scaleX = coverScale
                                scaleY = coverScale
                                alpha = (1f - ((p - 0.18f) / 0.48f)).coerceIn(0f, 1f)
                            }
                    ) {
                        BookCoverTransitionArt(
                            book = closingTargetBook,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Subtle floating card edge rim over blurred Shell
                val rimColor = if (resolvedDarkTheme) Color.White else Color.Black
                val rimMaxAlpha = if (resolvedDarkTheme) 0.15f else 0.08f
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = transitionAnim.value.coerceIn(0f, 1f)
                    val l = lerp(cL, 0f, p)
                    val t = lerp(cT, 0f, p)
                    val w = lerp(cW, size.width, p).coerceAtLeast(1f)
                    val h = lerp(cH, size.height, p).coerceAtLeast(1f)
                    val r = lerp(coverCornerPx, deviceCornerPx, p)
                    val vis = (p / 0.18f).coerceIn(0f, 1f) * (1f - ((p - 0.88f) / 0.12f).coerceIn(0f, 1f))
                    if (vis > 0.01f) {
                        drawRoundRect(
                            color = rimColor.copy(alpha = rimMaxAlpha * vis),
                            topLeft = Offset(l, t),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(r, r),
                            style = Stroke(width = 0.75.dp.toPx())
                        )
                    }
                }
            }

            // Importing Progress Glass Pill
            val spacing = ReaderTheme.spacing
            val typography = ReaderTheme.typography
            AnimatedVisibility(
                visible = isImporting,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = stableStatusBarTop + spacing.space200)
            ) {
                LiquidGlassSurface(
                    backdrop = if (activeBook == null) shellBackdrop else null,
                    shape = CircleShape,
                    strongTint = true,
                    enableOuterShadow = false,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.space200, vertical = spacing.space150),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = colors.accentBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(spacing.iconSm)
                        )
                        Spacer(modifier = Modifier.width(spacing.space100))
                        Text(
                            text = "正在解析并导入图书…",
                            color = colors.labelPrimary,
                            style = typography.footnoteEmphasized,
                        )
                    }
                }
            }

            // Restrained Floating Liquid Glass Toast (uses stableStatusBarTop so immersive reader never places it under the camera cutout;
            // instantaneously unmounted when suppressToastForCapture is true so PixelCopy page turns never duplicate or leave a stuck toast)
            if (!suppressToastForCapture) {
                AnimatedVisibility(
                    visible = toastMessage != null && !isImporting,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = stableStatusBarTop + spacing.space200)
                ) {
                toastMessage?.let { msg ->
                    LiquidGlassSurface(
                        backdrop = if (activeBook == null) shellBackdrop else null,
                        shape = CircleShape,
                        strongTint = true,
                        enableOuterShadow = false,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        Text(
                            text = msg,
                            color = colors.labelPrimary,
                            style = typography.footnoteEmphasized,
                            modifier = Modifier.padding(horizontal = spacing.space200, vertical = spacing.space150)
                        )
                    }
                }
                }
            }
        }
    }
}
