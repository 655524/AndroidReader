package com.sakana.reader.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.kyant.backdrop.Backdrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import androidx.core.graphics.ColorUtils
import coil.compose.AsyncImage
import com.sakana.reader.data.local.BookCollectionCrossRef
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.CollectionEntity
import com.sakana.reader.engine.EpubEngine
import com.sakana.reader.ui.theme.ReaderTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Root-window pixel bounds of a book's cover thumbnail on Home/Library/Search so book-open and
 * book-close animations zoom cleanly out of and straight back into the exact cover!
 */
data class BookCoverSnapshotBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val cornerRadiusDp: Float = 6f,
)

private data class MountedCoverEntry(
    val bookId: String,
    val coords: LayoutCoordinates,
    val bounds: BookCoverSnapshotBounds,
    val priority: Int,
    val updatedAtNanos: Long,
)

/**
 * Lock-free, zero-recomposition registry tracking live on-screen cover rectangles per bookId.
 * Measures cover coordinates inside the unscaled shell root (immune to the 0.962x background blur scale!)
 * and exposes draw-phase cover hiding so the stationary shelf cover never double-ghosts under the flying card.
 */
class BookCoverBoundsRegistry {
    @Volatile
    var shellRootCoordinates: LayoutCoordinates? = null

    private val liveInstances = ConcurrentHashMap<Any, MountedCoverEntry>()
    private val clickedOrigins = ConcurrentHashMap<String, BookCoverSnapshotBounds>()

    var hiddenBookId by mutableStateOf<String?>(null)
    var hiddenTargetBounds by mutableStateOf<BookCoverSnapshotBounds?>(null)

    fun setHiddenCover(bookId: String?, targetBounds: BookCoverSnapshotBounds?) {
        hiddenBookId = bookId
        hiddenTargetBounds = targetBounds
    }

    fun measureUnscaledBounds(
        coords: LayoutCoordinates,
        cornerRadiusDp: Float,
        fallback: BookCoverSnapshotBounds? = null,
    ): BookCoverSnapshotBounds? {
        if (!coords.isAttached) return fallback
        val w = coords.size.width.toFloat()
        val h = coords.size.height.toFloat()
        if (w < 12f || h < 12f) return fallback
        val shellCoords = shellRootCoordinates
        if (shellCoords != null && shellCoords.isAttached) {
            val rect = runCatching {
                shellCoords.localBoundingBoxOf(coords, clipBounds = false)
            }.getOrNull()
            if (rect != null && rect.width >= 12f && rect.height >= 12f) {
                val isUnscaled = abs(rect.width - w) <= 1.5f && abs(rect.height - h) <= 1.5f
                return if (isUnscaled) {
                    BookCoverSnapshotBounds(rect.left, rect.top, w, h, cornerRadiusDp)
                } else if (fallback != null) {
                    fallback
                } else {
                    val cx = (rect.left + rect.right) * 0.5f
                    val cy = (rect.top + rect.bottom) * 0.5f
                    BookCoverSnapshotBounds(cx - w * 0.5f, cy - h * 0.5f, w, h, cornerRadiusDp)
                }
            }
        }
        val pos = coords.positionInRoot()
        return BookCoverSnapshotBounds(pos.x, pos.y, w, h, cornerRadiusDp)
    }

    fun shouldHideCover(bookId: String, instanceKey: Any, fallbackBounds: BookCoverSnapshotBounds?): Boolean {
        val targetId = hiddenBookId ?: return false
        if (targetId != bookId) return false
        val targetRect = hiddenTargetBounds ?: return true
        val entry = liveInstances[instanceKey]
        val liveBounds = if (entry != null) {
            measureUnscaledBounds(entry.coords, entry.bounds.cornerRadiusDp, entry.bounds)
        } else {
            fallbackBounds
        } ?: return true
        return abs(liveBounds.left - targetRect.left) < 48f && abs(liveBounds.top - targetRect.top) < 48f
    }

    fun updateLive(
        instanceKey: Any,
        bookId: String,
        coords: LayoutCoordinates,
        bounds: BookCoverSnapshotBounds,
        priority: Int = 1,
    ) {
        if (bounds.width < 12f || bounds.height < 12f) return
        liveInstances[instanceKey] = MountedCoverEntry(bookId, coords, bounds, priority, System.nanoTime())
    }

    fun removeLive(instanceKey: Any) {
        liveInstances.remove(instanceKey)
    }

    fun pinClickOrigin(bookId: String, bounds: BookCoverSnapshotBounds?) {
        if (bounds != null && bounds.width >= 12f && bounds.height >= 12f) {
            clickedOrigins[bookId] = bounds
        }
    }

    fun getLive(bookId: String, rootWidthPx: Float = Float.MAX_VALUE, rootHeightPx: Float = Float.MAX_VALUE): BookCoverSnapshotBounds? {
        var bestEntry: MountedCoverEntry? = null
        var bestBounds: BookCoverSnapshotBounds? = null
        for (entry in liveInstances.values) {
            if (entry.bookId != bookId) continue
            if (!entry.coords.isAttached) continue
            val b = measureUnscaledBounds(entry.coords, entry.bounds.cornerRadiusDp, entry.bounds) ?: continue
            val cx = b.left + b.width * 0.5f
            val cy = b.top + b.height * 0.5f
            if (cx < 0f || cx > rootWidthPx || cy < 0f || cy > rootHeightPx) continue
            val prev = bestEntry
            if (prev == null || entry.priority > prev.priority ||
                (entry.priority == prev.priority && entry.updatedAtNanos > prev.updatedAtNanos)
            ) {
                bestEntry = entry
                bestBounds = b
            }
        }
        return bestBounds
    }

    fun consumeOpenOrigin(bookId: String, rootWidthPx: Float = Float.MAX_VALUE, rootHeightPx: Float = Float.MAX_VALUE): BookCoverSnapshotBounds? {
        val clicked = clickedOrigins.remove(bookId)
        return clicked ?: getLive(bookId, rootWidthPx, rootHeightPx)
    }

    fun getLiveOrLast(bookId: String, rootWidthPx: Float = Float.MAX_VALUE, rootHeightPx: Float = Float.MAX_VALUE): BookCoverSnapshotBounds? {
        return getLive(bookId, rootWidthPx, rootHeightPx) ?: clickedOrigins[bookId]
    }
}

val LocalBookCoverBoundsRegistry = staticCompositionLocalOf<BookCoverBoundsRegistry?> { null }

/**
 * Stable top status-bar height (ignoring temporary immersive hide while Reader unmounts) so Home/Library/Search
 * never jump vertically when returning from full-screen reading!
 */
val LocalStableStatusBarTop = compositionLocalOf { 0.dp }

/**
 * Lightweight in-memory decoded cover cache so the book-open / book-close zoom overlay renders
 * the cover synchronously on Frame 0 with zero async Coil decode flash.
 */
object BookCoverBitmapCache {
    private val cache = object : LruCache<String, ImageBitmap>(20) {}

    fun get(path: String?): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        synchronized(cache) { return cache.get(path) }
    }

    fun warmSync(path: String?): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        get(path)?.let { return it }
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            var sample = 1
            while (boundsOpts.outWidth / (sample * 2) >= 480) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
            val img = bmp.asImageBitmap()
            synchronized(cache) { cache.put(path, img) }
            img
        }.getOrNull()
    }
}

/**
 * Synchronous Frame-0 cover artwork used inside the shared-element book-open / book-close zoom card.
 * Matches iOS 26 Apple Books: cover fills the card width cleanly from the top edge down!
 */
@Composable
fun BookCoverTransitionArt(
    book: BookEntity,
    modifier: Modifier = Modifier,
) {
    val cached = remember(book.coverPath) {
        BookCoverBitmapCache.get(book.coverPath) ?: BookCoverBitmapCache.warmSync(book.coverPath)
    }
    Box(
        modifier = modifier.background(Color(book.dominantColorArgb))
    ) {
        if (cached != null) {
            Image(
                bitmap = cached,
                contentDescription = book.title,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(book.dominantColorArgb).copy(alpha = 0.96f),
                                Color(0xFF1C1C22)
                            )
                        )
                    )
                    .padding(28.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = book.format,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = book.title,
                        color = Color.White,
                        fontSize = 32.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = book.author,
                        color = Color.White.copy(alpha = 0.74f),
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // Subtle left spine sheen matching BookCoverView
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.White.copy(alpha = 0.12f),
                        0.035f to Color.Black.copy(alpha = 0.16f),
                        0.08f to Color.Transparent,
                        1.0f to Color.Transparent,
                    )
                )
        )
    }
}

/**
 * Realistic restrained book cover with subtle spine crease & drop shadow.
 */
@Composable
fun BookCoverView(
    book: BookEntity,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 6.dp,
    showFinishedBadge: Boolean = false,
    trackForTransition: Boolean = true,
    transitionPriority: Int = 1,
    onBoundsMeasured: ((BookCoverSnapshotBounds) -> Unit)? = null,
) {
    val colors = ReaderTheme.colors
    val registry = LocalBookCoverBoundsRegistry.current
    val shape = RoundedCornerShape(cornerRadius)
    val instanceKey = remember { Any() }
    var lastMeasuredBounds by remember(book.id) { mutableStateOf<BookCoverSnapshotBounds?>(null) }
    val coverExists = remember(book.coverPath) {
        !book.coverPath.isNullOrBlank() && File(book.coverPath).exists()
    }

    LaunchedEffect(book.coverPath) {
        if (coverExists && BookCoverBitmapCache.get(book.coverPath) == null) {
            withContext(Dispatchers.IO) {
                BookCoverBitmapCache.warmSync(book.coverPath)
            }
        }
    }

    if (trackForTransition) {
        DisposableEffect(registry, instanceKey, book.id) {
            onDispose {
                registry?.removeLive(instanceKey)
            }
        }
    }

    val trackingModifier = if (trackForTransition || onBoundsMeasured != null) {
        Modifier.onGloballyPositioned { coords ->
            if (!coords.isAttached) return@onGloballyPositioned
            val measured = if (registry != null) {
                registry.measureUnscaledBounds(coords, cornerRadius.value, lastMeasuredBounds)
            } else {
                val w = coords.size.width.toFloat()
                val h = coords.size.height.toFloat()
                if (w >= 12f && h >= 12f) {
                    val pos = coords.positionInRoot()
                    BookCoverSnapshotBounds(pos.x, pos.y, w, h, cornerRadius.value)
                } else {
                    null
                }
            }
            if (measured != null) {
                if (lastMeasuredBounds != measured) {
                    lastMeasuredBounds = measured
                }
                onBoundsMeasured?.invoke(measured)
                if (trackForTransition) {
                    registry?.updateLive(instanceKey, book.id, coords, measured, transitionPriority)
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(trackingModifier)
            .graphicsLayer {
                alpha = if (trackForTransition && registry != null && registry.shouldHideCover(book.id, instanceKey, lastMeasuredBounds)) {
                    0f
                } else {
                    1f
                }
            }
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.40f),
            )
            .clip(shape)
            .background(Color(book.dominantColorArgb))
    ) {
        if (coverExists) {
            AsyncImage(
                model = File(book.coverPath!!),
                contentDescription = book.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Minimalist typographic cover fallback
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(book.dominantColorArgb).copy(alpha = 0.95f),
                                Color(0xFF1C1C22)
                            )
                        )
                    )
                    .padding(10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = book.format,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = book.title,
                        color = Color.White,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = book.author,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Subtle left book-spine light crease for tactile realism
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.White.copy(alpha = 0.14f),
                        0.04f to Color.Black.copy(alpha = 0.20f),
                        0.09f to Color.Transparent,
                        1.0f to Color.Transparent,
                    )
                )
                .border(0.5.dp, Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.22f), shape)
        )

        if (showFinishedBadge && book.isFinished) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.accentBlue)
                    .border(1.5.dp, if (colors.isDark) Color.Black else Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "已读完",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

private val coverBaseColorCache = ConcurrentHashMap<String, Int>()

/**
 * Generates an Apple Books-style rich adaptive two-stop gradient from a book cover's dominant color
 * (matches Screenshot 3: refined warm medium gray for monochrome/white covers, deep rich cover hue
 * for colorful covers — always calibrated for crisp white typography in both light and dark modes).
 */
fun blendCoverCardPalette(dominantArgb: Int, isDark: Boolean): Pair<Color, Color> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(dominantArgb, hsl)
    val hue = hsl[0]
    val sat = hsl[1]
    val light = hsl[2]

    // Measure true RGB chroma (0..1) so off-white / warm-paper covers (e.g. #F4F3EB) aren't misread as olive/yellow!
    val r = android.graphics.Color.red(dominantArgb) / 255f
    val g = android.graphics.Color.green(dominantArgb) / 255f
    val b = android.graphics.Color.blue(dominantArgb) / 255f
    val chroma = maxOf(r, g, b) - minOf(r, g, b)

    if (chroma < 0.095f || sat < 0.09f) {
        // Monochrome / white / ivory-paper cover (e.g. 《论自由》) -> Apple Books clean neutral medium gray
        val targetSat = (chroma * 0.18f).coerceAtMost(0.02f)
        val topL = if (isDark) 0.25f else 0.525f
        val botL = if (isDark) 0.195f else 0.475f
        return Color(ColorUtils.HSLToColor(floatArrayOf(hue, targetSat, topL))) to
            Color(ColorUtils.HSLToColor(floatArrayOf(hue, targetSat, botL)))
    }

    // Yellow/chartreuse hues have higher perceptual brightness -> cap lightness lower for white text contrast
    val isHighLumaHue = hue in 40f..98f
    val targetSat = sat.coerceIn(0.18f, if (isDark) 0.44f else 0.52f)
    val topL = if (isDark) {
        (light * 0.55f + 0.09f).coerceIn(0.16f, if (isHighLumaHue) 0.25f else 0.30f)
    } else {
        light.coerceIn(0.17f, if (isHighLumaHue) 0.33f else 0.41f)
    }
    val botL = (topL - 0.045f).coerceAtLeast(0.11f)

    return Color(ColorUtils.HSLToColor(floatArrayOf(hue, targetSat, topL))) to
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, (targetSat + 0.03f).coerceAtMost(0.58f), botL)))
}

/**
 * Resolves the freshest cover-adaptive card gradient for a book (upgrading already-imported books
 * automatically by sampling their local cover thumbnail once off the UI thread and caching in RAM).
 */
@Composable
fun rememberAdaptiveCoverCardColors(
    book: BookEntity,
    isDark: Boolean,
): Pair<Color, Color> {
    val resolvedArgb by produceState(
        initialValue = book.coverPath?.let { coverBaseColorCache[it] } ?: book.dominantColorArgb,
        key1 = book.coverPath,
        key2 = book.dominantColorArgb,
    ) {
        val path = book.coverPath
        if (path.isNullOrBlank()) {
            value = book.dominantColorArgb
            return@produceState
        }
        coverBaseColorCache[path]?.let { cached ->
            value = cached
            return@produceState
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (!file.exists()) return@runCatching book.dominantColorArgb
                val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching book.dominantColorArgb
                try {
                    EpubEngine.extractSoftDominantColor(bmp)
                } finally {
                    bmp.recycle()
                }
            }.getOrDefault(book.dominantColorArgb)
        }
        coverBaseColorCache[path] = extracted
        value = extracted
    }

    val (targetStart, targetEnd) = remember(resolvedArgb, isDark) {
        blendCoverCardPalette(resolvedArgb, isDark)
    }
    val animatedStart by animateColorAsState(
        targetValue = targetStart,
        animationSpec = tween(260),
        label = "cover_card_start"
    )
    val animatedEnd by animateColorAsState(
        targetValue = targetEnd,
        animationSpec = tween(260),
        label = "cover_card_end"
    )
    return animatedStart to animatedEnd
}

private enum class BookActionSubSheet {
    EDIT_METADATA,
    COLLECTIONS,
    DELETE_CONFIRM,
}

@Composable
fun BookActionSheet(
    visible: Boolean,
    backdrop: Backdrop?,
    book: BookEntity?,
    collections: List<CollectionEntity>,
    crossRefs: List<BookCollectionCrossRef>,
    anchorBounds: AnchorBoundsPx? = null,
    onDismiss: () -> Unit,
    onOpenBook: () -> Unit,
    onEditMetadata: (title: String, author: String) -> Unit,
    onToggleWantToRead: () -> Unit,
    onToggleFinished: () -> Unit,
    onToggleCollection: (String, Boolean) -> Unit,
    onCreateCollection: (String) -> Unit,
    onExportNotes: () -> Unit,
    onDeleteBook: () -> Unit,
) {
    val colors = ReaderTheme.colors
    var activeSubSheet by remember { mutableStateOf<BookActionSubSheet?>(null) }
    var displayedSubSheet by remember { mutableStateOf<BookActionSubSheet?>(null) }
    var subSheetAnchor by remember { mutableStateOf<AnchorBoundsPx?>(null) }
    if (activeSubSheet != null) {
        displayedSubSheet = activeSubSheet
    }
    val glassDivider = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val glassChipBg = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f)
    val glassChipBorder = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)

    LaunchedEffect(visible) {
        if (!visible) {
            activeSubSheet = null
            displayedSubSheet = null
        }
    }

    BackHandler(enabled = visible && activeSubSheet != null) {
        activeSubSheet = null
    }

    val parentRecedeScaleState = animateFloatAsState(
        targetValue = if (activeSubSheet != null) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f),
        label = "book_parent_recede"
    )
    val subChevronRotationState = animateFloatAsState(
        targetValue = if (activeSubSheet != null) 90f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "book_sub_chevron"
    )
    val customColCount = remember(collections) { collections.count { !it.isSystem } }

    // Layer 1: Primary BookActionSheet popover (remains visible underneath when a submenu stacks on top)
    LiquidGlassAnchoredMorphPopover(
        visible = visible && book != null,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        expandedWidth = 256.dp,
        expandedHeight = 336.dp,
        expandedCornerRadius = 28.dp,
        triggerStyle = MorphTriggerStyle.BareIcon,
        onDismiss = onDismiss,
    ) {
        if (book != null) {
            var collectionsRowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var renameRowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var deleteRowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = parentRecedeScaleState.value
                        scaleX = s
                        scaleY = s
                    }
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BookPopoverQuickTile(
                        icon = Icons.Rounded.IosShare,
                        label = "分享",
                        active = false,
                        onClick = {
                            onDismiss()
                            onExportNotes()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    BookPopoverQuickTile(
                        icon = if (book.isWantToRead) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                        label = if (book.isWantToRead) "移出想读" else "想读清单",
                        active = book.isWantToRead,
                        onClick = {
                            onToggleWantToRead()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(
                    color = glassDivider,
                    thickness = 0.55.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    SheetActionItem(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        label = "打开阅读",
                        onClick = {
                            onDismiss()
                            onOpenBook()
                        }
                    )
                    SheetActionItem(
                        icon = Icons.Rounded.FolderOpen,
                        label = "添加到合集…",
                        trailingArrow = true,
                        onArrowPositioned = { collectionsRowCoords = it },
                        onClick = {
                            subSheetAnchor = collectionsRowCoords.toAnchorBoundsPx() ?: anchorBounds
                            activeSubSheet = BookActionSubSheet.COLLECTIONS
                        }
                    )
                    SheetActionItem(
                        icon = if (book.isFinished) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                        label = if (book.isFinished) "取消已读完标记" else "标记为已读完",
                        tint = if (book.isFinished) colors.accentBlue else colors.labelPrimary,
                        onClick = {
                            onToggleFinished()
                            onDismiss()
                        }
                    )
                    SheetActionItem(
                        icon = Icons.Rounded.Edit,
                        label = "重新命名…",
                        trailingArrow = true,
                        onArrowPositioned = { renameRowCoords = it },
                        onClick = {
                            subSheetAnchor = renameRowCoords.toAnchorBoundsPx() ?: anchorBounds
                            activeSubSheet = BookActionSubSheet.EDIT_METADATA
                        }
                    )
                }

                HorizontalDivider(
                    color = glassDivider,
                    thickness = 0.55.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                SheetActionItem(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "移除…",
                    tint = colors.destructiveRed,
                    trailingArrow = true,
                    onArrowPositioned = { deleteRowCoords = it },
                    onClick = {
                        subSheetAnchor = deleteRowCoords.toAnchorBoundsPx() ?: anchorBounds
                        activeSubSheet = BookActionSubSheet.DELETE_CONFIRM
                    }
                )
            }
        }
    }

    // Layer 2: Stacked Submenu Liquid Glass Popover blooming directly from the tapped row ON TOP of Layer 1
    val currentSub = displayedSubSheet
    val subWidth = when (currentSub) {
        BookActionSubSheet.DELETE_CONFIRM -> 272.dp
        BookActionSubSheet.EDIT_METADATA -> 296.dp
        BookActionSubSheet.COLLECTIONS -> 296.dp
        null -> 272.dp
    }
    val subHeight = when (currentSub) {
        BookActionSubSheet.DELETE_CONFIRM -> 214.dp
        BookActionSubSheet.EDIT_METADATA -> 288.dp
        BookActionSubSheet.COLLECTIONS -> if (customColCount == 0) 236.dp else (232 + customColCount.coerceAtMost(4) * 44).dp
        null -> 220.dp
    }

    LiquidGlassAnchoredMorphPopover(
        visible = visible && book != null && activeSubSheet != null,
        anchorBounds = subSheetAnchor ?: anchorBounds,
        backdrop = backdrop,
        expandedWidth = subWidth,
        expandedHeight = subHeight,
        expandedCornerRadius = 26.dp,
        triggerStyle = MorphTriggerStyle.RowCard,
        scrimAlphaBoost = true,
        onDismiss = { activeSubSheet = null },
    ) {
        if (book != null && currentSub != null) {
            val headerIcon = when (currentSub) {
                BookActionSubSheet.COLLECTIONS -> Icons.Rounded.FolderOpen
                BookActionSubSheet.EDIT_METADATA -> Icons.Rounded.Edit
                BookActionSubSheet.DELETE_CONFIRM -> Icons.Rounded.DeleteOutline
            }
            val headerLabel = when (currentSub) {
                BookActionSubSheet.COLLECTIONS -> "添加到合集"
                BookActionSubSheet.EDIT_METADATA -> "重新命名"
                BookActionSubSheet.DELETE_CONFIRM -> "移除图书"
            }
            val headerTint = if (currentSub == BookActionSubSheet.DELETE_CONFIRM) {
                colors.destructiveRed
            } else {
                colors.labelPrimary
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp)
            ) {
                // Clickable accordion header row with rotating `>` <-> `v` chevron
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { activeSubSheet = null }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = headerTint,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = headerLabel,
                        color = headerTint,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "返回上级菜单",
                        tint = colors.labelSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer {
                                rotationZ = subChevronRotationState.value
                            }
                    )
                }

                HorizontalDivider(
                    color = glassDivider,
                    thickness = 0.55.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    when (currentSub) {
                        BookActionSubSheet.EDIT_METADATA -> {
                            var titleInput by remember(book.id, book.title) { mutableStateOf(book.title) }
                            var authorInput by remember(book.id, book.author) { mutableStateOf(book.author) }
                            val canSave = titleInput.trim().isNotEmpty()
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = titleInput,
                                        onValueChange = { titleInput = it },
                                        label = { Text("书名") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = authorInput,
                                        onValueChange = { authorInput = it },
                                        label = { Text("作者") },
                                        placeholder = { Text("未知作者") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(glassChipBg)
                                            .border(0.7.dp, glassChipBorder, CircleShape)
                                            .clickable { activeSubSheet = null }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("取消", color = colors.labelPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(if (canSave) colors.accentBlue else colors.accentBlue.copy(alpha = 0.35f))
                                            .clickable(enabled = canSave) {
                                                onEditMetadata(titleInput.trim(), authorInput.trim())
                                                activeSubSheet = null
                                                onDismiss()
                                            }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("保存", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        BookActionSubSheet.COLLECTIONS -> {
                            val customCols = collections.filter { !it.isSystem }
                            val currentColIds = crossRefs.filter { it.bookId == book.id }.map { it.collectionId }.toSet()
                            var newColName by remember { mutableStateOf("") }
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (customCols.isEmpty()) {
                                        Text(
                                            "还没有自定义合集，在下方创建一个吧。",
                                            color = colors.labelSecondary,
                                            fontSize = 13.5.sp,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    } else {
                                        customCols.forEach { col ->
                                            val included = col.id in currentColIds
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(11.dp))
                                                    .background(
                                                        if (included) colors.accentBlue.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
                                                        else glassChipBg
                                                    )
                                                    .border(0.7.dp, glassChipBorder, RoundedCornerShape(11.dp))
                                                    .clickable { onToggleCollection(col.id, !included) }
                                                    .padding(vertical = 9.dp, horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(col.name, color = colors.labelPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                                if (included) {
                                                    Icon(Icons.Rounded.Check, null, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = newColName,
                                            onValueChange = { newColName = it },
                                            placeholder = { Text("新建合集名称", fontSize = 13.sp) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        TextButton(
                                            onClick = {
                                                if (newColName.isNotBlank()) {
                                                    onCreateCollection(newColName.trim())
                                                    newColName = ""
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Rounded.CreateNewFolder, null, tint = colors.accentBlue)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(CircleShape)
                                            .background(colors.accentBlue)
                                            .clickable { activeSubSheet = null }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("完成", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        BookActionSubSheet.DELETE_CONFIRM -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "确定要从离线书库中删除《${book.title}》吗？本书的本地副本与批注也会一并删除。",
                                    color = colors.labelSecondary,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(glassChipBg)
                                            .border(0.7.dp, glassChipBorder, CircleShape)
                                            .clickable { activeSubSheet = null }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("取消", color = colors.labelPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(colors.destructiveRed)
                                            .clickable {
                                                activeSubSheet = null
                                                onDismiss()
                                                onDeleteBook()
                                            }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("确认删除", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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

@Composable
private fun BookPopoverQuickTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberApplePressScale(interaction, pressedScale = 0.92f)
    val tint = if (active) colors.accentBlue else colors.labelPrimary
    val activeBg = colors.accentBlue.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) activeBg else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            color = if (active) colors.accentBlue else colors.labelPrimary.copy(alpha = 0.90f),
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    tint: Color = ReaderTheme.colors.labelPrimary,
    trailingArrow: Boolean = false,
    onArrowPositioned: ((LayoutCoordinates) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = ReaderTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberApplePressScale(interaction, pressedScale = 0.97f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .then(if (onArrowPositioned != null) Modifier.onGloballyPositioned(onArrowPositioned) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailingArrow) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (tint == colors.destructiveRed) colors.destructiveRed.copy(alpha = 0.7f) else colors.labelTertiary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

fun sharePlainText(context: Context, title: String, content: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, content)
    }
    context.startActivity(Intent.createChooser(intent, title))
}
