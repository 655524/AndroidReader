package com.sakana.reader.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.sakana.reader.data.local.AnnotationEntity
import com.sakana.reader.data.local.PdfInkStrokeEntity
import com.sakana.reader.data.model.resolveHighlightStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.util.zip.Inflater
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class NormalizedPoint(val x: Float, val y: Float)

private val PDF_OBJ_REGEX = Regex("""(?:^|[\r\n])\s*(\d+)\s+\d+\s+obj\b([\s\S]{1,12000}?)\bendobj\b""")
private val PDF_OBJ_STM_REGEX = Regex("""(\d+)\s+\d+\s+obj\s*<<([^>]*?/Type\s*/ObjStm[^>]*)>>\s*stream\r?\n""")
private val PDF_N_COUNT_REGEX = Regex("""/N\s+(\d+)""")
private val PDF_FIRST_OFF_REGEX = Regex("""/First\s+(\d+)""")
private val PDF_WHITESPACE_REGEX = Regex("\\s+")
private val PDF_DEST_REF_REGEX = Regex("""/Dest\s*\[\s*(\d+)\s+\d+\s+R""")
private val PDF_ACTION_D_REGEX = Regex("""/D\s*\[\s*(\d+)\s+\d+\s+R""")
private val PDF_NUM_DEST_REGEX = Regex("""/(?:Dest|D)\s*\[\s*(\d+)\s+/""")
private val PDF_LINE_BREAK_REGEX = Regex("[\\r\\n\\t]+")
private val PDF_OBJ_HEADER_REGEX = Regex("""(?:^|[\r\n])\s*(\d+)\s+\d+\s+obj\b""")
private val PDF_BF_CHAR_BLOCK_REGEX = Regex("""beginbfchar([\s\S]{1,65536}?)endbfchar""")
private val PDF_BF_CHAR_ENTRY_REGEX = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""")
private val PDF_BF_RANGE_BLOCK_REGEX = Regex("""beginbfrange([\s\S]{1,65536}?)endbfrange""")
private val PDF_BF_RANGE_ENTRY_REGEX = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""")
private val PDF_BT_BLOCK_REGEX = Regex("""BT([\s\S]{1,12000}?)ET""")
private val PDF_TJ_TOKEN_REGEX = Regex("""\(((?:\\.|[^\\)])*)\)\s*(?:Tj|')|<([0-9A-Fa-f\s]+)>\s*(?:Tj|')|\[([\s\S]{1,2400}?)\]\s*TJ""")
private val PDF_INNER_TOKEN_REGEX = Regex("""\(((?:\\.|[^\\)])*)\)|<([0-9A-Fa-f\s]+)>""")

data class PdfRectLocator(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    companion object {
        val FULL = PdfRectLocator(0f, 0f, 1f, 1f)
    }
}

data class PdfOutlineEntry(
    val title: String,
    val pageIndex: Int,
    val depth: Int,
)

data class PdfRenderedPage(
    val bitmap: Bitmap,
    val cropBounds: PdfRectLocator,
)

data class PdfReflowPage(
    val pageIndex: Int,
    val paragraphs: List<String>,
)

object PdfEngine {
    private val REFLOW_CTRL_CHARS_REGEX = Regex("[\u0000-\u001F\u007F]+")
    private val REFLOW_MULTI_SPACE_REGEX = Regex("\\s{2,}")
    private val PDF_KIDS_ARRAY_REGEX = Regex("""/Kids\s*\[([^\]]*)\]""")
    private val PDF_CONTENTS_ARRAY_REGEX = Regex("""/Contents\s*\[([^\]]*)\]""")
    private val PDF_INDIRECT_REF_REGEX = Regex("""(\d+)\s+\d+\s+R""")

    private const val MAX_RENDER_PIXELS = 13_500_000L // ~13.5 MP safe high-DPI budget (~54 MB max per bitmap)

    data class ImportedPdfResult(
        val pageCount: Int,
        val coverPath: String?,
        val dominantColorArgb: Int,
    )

    suspend fun inspectAndExtractCover(
        pdfFile: File,
        coverOutputFile: File,
    ): ImportedPdfResult = withContext(Dispatchers.IO) {
        var pageCount = 1
        var finalCoverPath: String? = null
        var dominantColor = 0xFF3A3A3C.toInt()

        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                pageCount = renderer.pageCount.coerceAtLeast(1)
                if (renderer.pageCount > 0) {
                    renderer.openPage(0).use { page ->
                        val targetWidth = 720
                        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        coverOutputFile.parentFile?.mkdirs()
                        FileOutputStream(coverOutputFile).use { out ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                        }
                        finalCoverPath = coverOutputFile.absolutePath
                        dominantColor = EpubEngine.extractSoftDominantColor(bmp)
                        bmp.recycle()
                    }
                }
            }
        }

        ImportedPdfResult(
            pageCount = pageCount,
            coverPath = finalCoverPath,
            dominantColorArgb = dominantColor,
        )
    }

    /**
     * Thread-safe reusable PDF rendering session:
     * - Single persistent PdfRenderer instance protected by Mutex
     * - Aspect-preserving supersampled high-DPI rendering (up to 3600px wide when zoomed!)
     * - Native PDFium Matrix auto-crop white margin mode (vector-crisp, zero digital-zoom blur!)
     * - 5-page main LRU cache + 32-page lightweight thumbnail LRU cache
     */
    class PdfRenderSession(private val pdfFile: File) : Closeable {
        private val mutex = Mutex()
        private var pfd: ParcelFileDescriptor? = null
        private var renderer: PdfRenderer? = null
        private var closed = false
        var lastError: String? = null
            private set

        private val pageCache = object : LruCache<String, PdfRenderedPage>(5) {}
        private val thumbCache = object : LruCache<String, Bitmap>(32) {}
        private val cropBoundsCache = HashMap<Int, PdfRectLocator>()

        private fun pageKey(pageIndex: Int, widthBucket: Int, invertDark: Boolean, autoCrop: Boolean): String =
            "${pageIndex}_${widthBucket}_${invertDark}_${autoCrop}"

        private fun thumbKey(pageIndex: Int, invertDark: Boolean): String =
            "t_${pageIndex}_${invertDark}"

        private fun bucketWidth(rawWidthPx: Int): Int {
            // Quantize render widths into clean 200px buckets so small jitter doesn't miss cache
            val clamped = rawWidthPx.coerceIn(320, 3600)
            return ((clamped + 100) / 200) * 200
        }

        private fun ensureRenderer(): PdfRenderer? {
            if (closed || !pdfFile.exists()) {
                lastError = if (!pdfFile.exists()) "PDF 文件不存在" else null
                return null
            }
            renderer?.let { return it }
            return try {
                val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val r = PdfRenderer(fd)
                pfd = fd
                renderer = r
                lastError = null
                r
            } catch (se: SecurityException) {
                lastError = "该 PDF 已加密受密码保护，暂不支持打开"
                null
            } catch (t: Throwable) {
                lastError = "PDF 解析失败：${t.message ?: "文件可能已损坏"}"
                null
            }
        }

        fun getCachedPage(
            pageIndex: Int,
            targetWidthPx: Int,
            invertForDarkMode: Boolean,
            autoCropMargins: Boolean,
        ): PdfRenderedPage? {
            val key = pageKey(pageIndex, bucketWidth(targetWidthPx), invertForDarkMode, autoCropMargins)
            return synchronized(pageCache) { pageCache.get(key) }?.takeUnless { it.bitmap.isRecycled }
        }

        fun getCachedThumbnail(pageIndex: Int, invertForDarkMode: Boolean): Bitmap? {
            val key = thumbKey(pageIndex, invertForDarkMode)
            return synchronized(thumbCache) { thumbCache.get(key) }?.takeUnless { it.isRecycled }
        }

        suspend fun renderPage(
            pageIndex: Int,
            targetWidthPx: Int,
            invertForDarkMode: Boolean = false,
            autoCropMargins: Boolean = false,
        ): PdfRenderedPage? {
            val bucket = bucketWidth(targetWidthPx)
            getCachedPage(pageIndex, bucket, invertForDarkMode, autoCropMargins)?.let { return it }

            return withContext(Dispatchers.IO) {
                mutex.withLock {
                    if (closed) return@withLock null
                    getCachedPage(pageIndex, bucket, invertForDarkMode, autoCropMargins)?.let { return@withLock it }

                    runCatching {
                        val r = ensureRenderer() ?: return@runCatching null
                        if (pageIndex !in 0 until r.pageCount) return@runCatching null
                        r.openPage(pageIndex).use { page ->
                            val pw = page.width.coerceAtLeast(1).toFloat()
                            val ph = page.height.coerceAtLeast(1).toFloat()

                            val bounds = if (autoCropMargins) {
                                cropBoundsCache[pageIndex] ?: detectPageInkBounds(page).also {
                                    cropBoundsCache[pageIndex] = it
                                }
                            } else {
                                PdfRectLocator.FULL
                            }

                            val cropW = (pw * (bounds.right - bounds.left)).coerceAtLeast(1f)
                            val cropH = (ph * (bounds.bottom - bounds.top)).coerceAtLeast(1f)

                            // Compute aspect-preserving dimensions strictly inside MAX_RENDER_PIXELS
                            var scale = bucket.toFloat() / cropW
                            var outW = (cropW * scale).roundToInt().coerceAtLeast(120)
                            var outH = (cropH * scale).roundToInt().coerceAtLeast(120)
                            val totalPx = outW.toLong() * outH.toLong()
                            if (totalPx > MAX_RENDER_PIXELS) {
                                val factor = sqrt(MAX_RENDER_PIXELS.toDouble() / totalPx.toDouble()).toFloat()
                                scale *= factor
                                outW = (cropW * scale).roundToInt().coerceAtLeast(120)
                                outH = (cropH * scale).roundToInt().coerceAtLeast(120)
                            }

                            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)

                            if (bounds == PdfRectLocator.FULL) {
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            } else {
                                val matrix = Matrix().apply {
                                    postTranslate(-pw * bounds.left, -ph * bounds.top)
                                    postScale(outW.toFloat() / cropW, outH.toFloat() / cropH)
                                }
                                page.render(bmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }

                            val finalBmp = if (invertForDarkMode) invertBitmapHighContrastDark(bmp) else bmp
                            val result = PdfRenderedPage(bitmap = finalBmp, cropBounds = bounds)
                            val key = pageKey(pageIndex, bucket, invertForDarkMode, autoCropMargins)
                            synchronized(pageCache) { pageCache.put(key, result) }
                            result
                        }
                    }.getOrNull()
                }
            }
        }

        suspend fun renderThumbnail(
            pageIndex: Int,
            invertForDarkMode: Boolean = false,
            thumbWidthPx: Int = 240,
        ): Bitmap? {
            getCachedThumbnail(pageIndex, invertForDarkMode)?.let { return it }
            return withContext(Dispatchers.IO) {
                mutex.withLock {
                    if (closed) return@withLock null
                    getCachedThumbnail(pageIndex, invertForDarkMode)?.let { return@withLock it }
                    runCatching {
                        val r = ensureRenderer() ?: return@runCatching null
                        if (pageIndex !in 0 until r.pageCount) return@runCatching null
                        r.openPage(pageIndex).use { page ->
                            val w = thumbWidthPx.coerceIn(120, 320)
                            val scale = w.toFloat() / page.width.coerceAtLeast(1)
                            val h = (page.height * scale).roundToInt().coerceIn(120, 480)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val finalBmp = if (invertForDarkMode) invertBitmapHighContrastDark(bmp) else bmp
                            synchronized(thumbCache) { thumbCache.put(thumbKey(pageIndex, invertForDarkMode), finalBmp) }
                            finalBmp
                        }
                    }.getOrNull()
                }
            }
        }

        /**
         * Fast probe render (~220px wide, < 4ms) detecting the page's real ink bounding box
         * so outer white margins can be trimmed cleanly inside PDFium at full vector sharpness.
         */
        private fun detectPageInkBounds(page: PdfRenderer.Page): PdfRectLocator {
            val probeW = 220
            val scale = probeW.toFloat() / page.width.coerceAtLeast(1)
            val probeH = (page.height * scale).roundToInt().coerceIn(80, 460)
            val probe = Bitmap.createBitmap(probeW, probeH, Bitmap.Config.ARGB_8888)
            probe.eraseColor(Color.WHITE)
            return try {
                page.render(probe, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val pixels = IntArray(probeW * probeH)
                probe.getPixels(pixels, 0, probeW, 0, 0, probeW, probeH)

                fun isInk(px: Int): Boolean {
                    val r = (px shr 16) and 0xFF
                    val g = (px shr 8) and 0xFF
                    val b = px and 0xFF
                    // Luminance below 238 counts as actual ink (ignores faint scan paper off-white)
                    return (r * 3 + g * 6 + b) < 2380
                }

                var top = probeH
                var bottom = -1
                var left = probeW
                var right = -1

                // Scan rows for top & bottom (require >= 2 ink pixels per row to ignore single-pixel scanner specks)
                for (y in 0 until probeH) {
                    var rowHits = 0
                    val rowOff = y * probeW
                    for (x in 0 until probeW) {
                        if (isInk(pixels[rowOff + x])) {
                            rowHits++
                            if (rowHits >= 2) break
                        }
                    }
                    if (rowHits >= 2) {
                        if (y < top) top = y
                        if (y > bottom) bottom = y
                    }
                }
                // Scan cols within [top..bottom] for left & right
                if (bottom > top) {
                    for (x in 0 until probeW) {
                        var colHits = 0
                        for (y in top..bottom) {
                            if (isInk(pixels[y * probeW + x])) {
                                colHits++
                                if (colHits >= 2) break
                            }
                        }
                        if (colHits >= 2) {
                            if (x < left) left = x
                            if (x > right) right = x
                        }
                    }
                }

                if (right <= left || bottom <= top) {
                    return PdfRectLocator.FULL
                }

                val padX = 0.024f
                val padY = 0.022f
                val l = (left.toFloat() / probeW - padX).coerceIn(0f, 0.35f)
                val r = (right.toFloat() / probeW + padX).coerceIn(0.65f, 1f)
                val t = (top.toFloat() / probeH - padY).coerceIn(0f, 0.35f)
                val b = (bottom.toFloat() / probeH + padY).coerceIn(0.65f, 1f)

                val wFrac = r - l
                val hFrac = b - t
                // Only crop when meaningful whitespace exists (>= 6% horizontal or >= 8% vertical) and box is sane
                if (wFrac < 0.32f || hFrac < 0.22f || (wFrac > 0.94f && hFrac > 0.92f)) {
                    PdfRectLocator.FULL
                } else {
                    PdfRectLocator(l, t, r, b)
                }
            } catch (_: Throwable) {
                PdfRectLocator.FULL
            } finally {
                probe.recycle()
            }
        }

        override fun close() {
            closed = true
            synchronized(pageCache) { pageCache.evictAll() }
            synchronized(thumbCache) { thumbCache.evictAll() }
            cropBoundsCache.clear()
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            renderer = null
            pfd = null
        }
    }

    fun openSession(pdfFile: File): PdfRenderSession = PdfRenderSession(pdfFile)

    /**
     * High-contrast textbook-tuned soft-dark inversion:
     * - Pure white (255) & faint grey scanner haze (240+) map cleanly to deep OLED dark (#0E0E0E)
     * - Thin mathematical formulas, fractions & dark text lift crisply to bright off-white (#F4F4F8)
     */
    private fun invertBitmapHighContrastDark(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = android.graphics.ColorMatrix(
            floatArrayOf(
                -1.02f, 0f, 0f, 0f, 274f,
                0f, -1.02f, 0f, 0f, 274f,
                0f, 0f, -1.02f, 0f, 274f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        src.recycle()
        return out
    }

    // =========================================================================
    // Native Lightweight PDF Outline (TOC / Bookmarks) Extractor (Zero External Deps)
    // =========================================================================

    suspend fun extractOutline(pdfFile: File, maxPageCount: Int): List<PdfOutlineEntry> = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() > 140L * 1024L * 1024L) return@withContext emptyList()
        runCatching {
            val rawBytes = pdfFile.readBytes()
            val latin = String(rawBytes, Charsets.ISO_8859_1)

            // 1. Index indirect objects: objNum -> object dictionary text (also inflates /ObjStm for PDF 1.5+)
            val objMap = HashMap<Int, String>(256)
            val objRegex = PDF_OBJ_REGEX
            for (m in objRegex.findAll(latin)) {
                val id = m.groupValues[1].toIntOrNull() ?: continue
                val body = m.groupValues[2]
                if (body.contains("/Outlines") || body.contains("/Title") ||
                    body.contains("/Pages") || body.contains("/Kids") ||
                    body.contains("/GoTo") || body.contains("/Dests") ||
                    body.contains("/Catalog")
                ) {
                    objMap[id] = body
                }
            }

            // Inflate compressed PDF 1.5+ /ObjStm object streams if present
            val objStmRegex = PDF_OBJ_STM_REGEX
            for (m in objStmRegex.findAll(latin)) {
                val dict = m.groupValues[2]
                val nCount = PDF_N_COUNT_REGEX.find(dict)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: continue
                val firstOff = PDF_FIRST_OFF_REGEX.find(dict)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: continue
                val streamStart = m.range.last + 1
                val streamEnd = latin.indexOf("endstream", streamStart)
                if (streamEnd <= streamStart || streamEnd - streamStart > 4 * 1024 * 1024) continue

                val slice = rawBytes.copyOfRange(streamStart, streamEnd)
                val inflated = if (dict.contains("/FlateDecode")) inflateZlib(slice) else slice
                if (inflated == null || inflated.size <= firstOff) continue
                val headerStr = String(inflated, 0, firstOff, Charsets.ISO_8859_1).trim()
                val nums = headerStr.split(PDF_WHITESPACE_REGEX).mapNotNull { it.toIntOrNull() }
                if (nums.size < nCount * 2) continue
                val contentStr = String(inflated, firstOff, inflated.size - firstOff, Charsets.ISO_8859_1)

                for (i in 0 until nCount) {
                    val objId = nums[i * 2]
                    val startPos = nums[i * 2 + 1].coerceIn(0, contentStr.length)
                    val endPos = if (i + 1 < nCount) nums[(i + 1) * 2 + 1].coerceIn(startPos, contentStr.length) else contentStr.length
                    val snippet = contentStr.substring(startPos, endPos)
                    if (snippet.contains("/Outlines") || snippet.contains("/Title") ||
                        snippet.contains("/Pages") || snippet.contains("/Kids") ||
                        snippet.contains("/GoTo") || snippet.contains("/Catalog")
                    ) {
                        objMap[objId] = snippet
                    }
                }
            }

            // 2. Locate /Catalog -> /Outlines root & /Pages root
            val catalogObj = objMap.values.firstOrNull { it.contains("/Type") && it.contains("/Catalog") }
                ?: objMap.values.firstOrNull { it.contains("/Outlines") && it.contains("/Pages") }
                ?: return@runCatching emptyList()

            val outlinesRef = extractIndirectRef(catalogObj, "/Outlines") ?: return@runCatching emptyList()
            val pagesRef = extractIndirectRef(catalogObj, "/Pages")

            // 3. Build ordered pageObjId -> 0-based pageIndex map from /Pages tree
            val pageIdToIndex = HashMap<Int, Int>(maxPageCount.coerceAtLeast(16))
            if (pagesRef != null) {
                val visitedPages = HashSet<Int>()
                var pageCounter = 0
                fun walkPages(nodeId: Int) {
                    if (!visitedPages.add(nodeId) || pageCounter > maxPageCount + 50) return
                    val body = objMap[nodeId]
                    if (body != null && body.contains("/Kids")) {
                        val kidsMatch = PDF_KIDS_ARRAY_REGEX.find(body)
                        if (kidsMatch != null) {
                            val kidRefs = PDF_INDIRECT_REF_REGEX.findAll(kidsMatch.groupValues[1])
                            for (kr in kidRefs) {
                                val kidId = kr.groupValues[1].toIntOrNull() ?: continue
                                walkPages(kidId)
                            }
                            return
                        }
                    }
                    pageIdToIndex[nodeId] = pageCounter++
                }
                walkPages(pagesRef)
            }

            // 4. Traverse /Outlines tree DFS via /First -> /Next
            val outlinesRoot = objMap[outlinesRef] ?: return@runCatching emptyList()
            val firstChild = extractIndirectRef(outlinesRoot, "/First") ?: return@runCatching emptyList()
            val results = mutableListOf<PdfOutlineEntry>()
            val visitedOutline = HashSet<Int>()

            fun resolveDestPageIndex(itemDict: String): Int? {
                // Direct /Dest [pageObj 0 R ...]
                val destMatch = PDF_DEST_REF_REGEX.find(itemDict)
                if (destMatch != null) {
                    val pObj = destMatch.groupValues[1].toIntOrNull()
                    if (pObj != null) pageIdToIndex[pObj]?.let { return it }
                }
                // Direct /A << ... /D [pageObj 0 R ...] >>
                val inlineActionD = PDF_ACTION_D_REGEX.find(itemDict)
                if (inlineActionD != null) {
                    val pObj = inlineActionD.groupValues[1].toIntOrNull()
                    if (pObj != null) pageIdToIndex[pObj]?.let { return it }
                }
                // Indirect /A actionObj 0 R
                val actionRef = extractIndirectRef(itemDict, "/A")
                if (actionRef != null) {
                    val actionDict = objMap[actionRef].orEmpty()
                    val actD = PDF_ACTION_D_REGEX.find(actionDict)
                    if (actD != null) {
                        val pObj = actD.groupValues[1].toIntOrNull()
                        if (pObj != null) pageIdToIndex[pObj]?.let { return it }
                    }
                }
                // Direct numeric page index /Dest [5 /XYZ ...]
                val numDest = PDF_NUM_DEST_REGEX.find(itemDict)
                if (numDest != null) {
                    val idx = numDest.groupValues[1].toIntOrNull()
                    if (idx != null && idx in 0 until maxPageCount) return idx
                }
                return null
            }

            fun walkOutline(nodeId: Int, depth: Int) {
                var cur: Int? = nodeId
                while (cur != null && results.size < 600 && visitedOutline.add(cur)) {
                    val dict = objMap[cur] ?: break
                    val title = extractPdfTitle(dict).trim()
                    val pageIdx = resolveDestPageIndex(dict)
                    if (title.isNotEmpty() && pageIdx != null && pageIdx in 0 until maxPageCount) {
                        results.add(PdfOutlineEntry(title = title, pageIndex = pageIdx, depth = depth.coerceIn(0, 3)))
                    }
                    if (depth < 3) {
                        extractIndirectRef(dict, "/First")?.let { childId ->
                            walkOutline(childId, depth + 1)
                        }
                    }
                    cur = extractIndirectRef(dict, "/Next")
                }
            }

            walkOutline(firstChild, 0)
            results
        }.getOrDefault(emptyList())
    }

    private fun extractIndirectRef(dict: String, key: String): Int? {
        val m = Regex("""${Regex.escape(key)}\s+(\d+)\s+\d+\s+R""").find(dict)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun extractPdfTitle(dict: String): String {
        val idx = dict.indexOf("/Title")
        if (idx < 0) return ""
        var i = idx + 6
        while (i < dict.length && dict[i].isWhitespace()) i++
        if (i >= dict.length) return ""

        return when (dict[i]) {
            '<' -> {
                val end = dict.indexOf('>', i + 1)
                if (end <= i) "" else decodePdfHexString(dict.substring(i + 1, end))
            }
            '(' -> {
                val sb = ByteArrayOutputStream()
                var depth = 1
                var pos = i + 1
                while (pos < dict.length && depth > 0) {
                    val c = dict[pos]
                    if (c == '\\' && pos + 1 < dict.length) {
                        val next = dict[pos + 1]
                        when (next) {
                            'n' -> { sb.write('\n'.code); pos += 2 }
                            'r' -> { sb.write('\r'.code); pos += 2 }
                            't' -> { sb.write('\t'.code); pos += 2 }
                            '(', ')', '\\' -> { sb.write(next.code); pos += 2 }
                            in '0'..'7' -> {
                                var oct = ""
                                var k = pos + 1
                                while (k < dict.length && k < pos + 4 && dict[k] in '0'..'7') {
                                    oct += dict[k]
                                    k++
                                }
                                sb.write(oct.toInt(8) and 0xFF)
                                pos = k
                            }
                            else -> { sb.write(next.code); pos += 2 }
                        }
                    } else if (c == '(') {
                        depth++
                        sb.write(c.code)
                        pos++
                    } else if (c == ')') {
                        depth--
                        if (depth > 0) sb.write(c.code)
                        pos++
                    } else {
                        sb.write(c.code and 0xFF)
                        pos++
                    }
                }
                decodePdfBytesString(sb.toByteArray())
            }
            else -> ""
        }
    }

    private fun decodePdfHexString(hexRaw: String): String {
        val clean = hexRaw.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        val padded = if (clean.length % 2 == 1) "${clean}0" else clean
        val bytes = ByteArray(padded.length / 2) { idx ->
            padded.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        return decodePdfBytesString(bytes)
    }

    private fun decodePdfBytesString(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        return when {
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            else -> {
                val utf8 = String(bytes, Charsets.UTF_8)
                if (!utf8.contains('\uFFFD')) utf8
                else runCatching { String(bytes, java.nio.charset.Charset.forName("GB18030")) }.getOrDefault(utf8)
            }
        }.replace(PDF_LINE_BREAK_REGEX, " ").trim()
    }

    private fun inflateZlib(data: ByteArray): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            try {
                inflater.setInput(data)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var guard = 0
                while (!inflater.finished() && guard < 2000) {
                    val count = inflater.inflate(buf)
                    if (count <= 0) {
                        if (inflater.needsInput() || inflater.needsDictionary()) break
                    } else {
                        out.write(buf, 0, count)
                    }
                    guard++
                }
                out.toByteArray()
            } finally {
                inflater.end()
            }
        }.getOrNull()
    }

    /**
     * Exports a new PDF with all user ink strokes (pen & highlighter) and highlight/note annotations burned in.
     */
    suspend fun exportAnnotatedPdf(
        sourcePdf: File,
        outputPdf: File,
        strokes: List<PdfInkStrokeEntity>,
        annotations: List<AnnotationEntity>,
    ): File = withContext(Dispatchers.IO) {
        val strokesByPage = strokes.groupBy { it.pageIndex }
        val annotationsByPage = annotations.groupBy { it.pageIndex }

        val document = PdfDocument()
        try {
            ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { srcPage ->
                            val w = srcPage.width.coerceAtLeast(1)
                            val h = srcPage.height.coerceAtLeast(1)
                            val renderScale = 2f
                            val bmpW = (w * renderScale).roundToInt().coerceAtMost(2200)
                            val bmpH = (h * renderScale).roundToInt().coerceAtMost(3200)
                            val pageBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            pageBmp.eraseColor(Color.WHITE)
                            srcPage.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val pageInfo = PdfDocument.PageInfo.Builder(w, h, i + 1).create()
                            val outPage = document.startPage(pageInfo)
                            val canvas = outPage.canvas

                            canvas.drawBitmap(pageBmp, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), null)
                            pageBmp.recycle()

                            // Draw rectangle highlights / notes
                            annotationsByPage[i].orEmpty().forEach { ann ->
                                val rect = parseRectLocator(ann.locatorData)
                                val hlColor = resolveHighlightStyle(ann.colorName)
                                if (rect != null) {
                                    val r = RectF(
                                        rect.left * w,
                                        rect.top * h,
                                        rect.right * w,
                                        rect.bottom * h
                                    )
                                    val p = Paint(Paint.ANTI_ALIAS_FLAG)
                                    val c = hlColor.composeColor
                                    if (hlColor.isUnderline) {
                                        p.color = Color.argb(
                                            230,
                                            (c.red * 255).roundToInt(),
                                            (c.green * 255).roundToInt(),
                                            (c.blue * 255).roundToInt()
                                        )
                                        p.strokeWidth = 2.5f
                                        canvas.drawLine(r.left, r.bottom, r.right, r.bottom, p)
                                    } else {
                                        p.color = Color.argb(
                                            95,
                                            (c.red * 255).roundToInt(),
                                            (c.green * 255).roundToInt(),
                                            (c.blue * 255).roundToInt()
                                        )
                                        canvas.drawRoundRect(r, 4f, 4f, p)
                                    }
                                    if (ann.noteText.isNotBlank()) {
                                        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                            color = Color.rgb(30, 30, 34)
                                            textSize = (w * 0.02f).coerceIn(8f, 13f)
                                        }
                                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                            color = Color.argb(215, 255, 249, 219)
                                        }
                                        val label = "笔记: ${ann.noteText.take(60)}"
                                        val textW = textPaint.measureText(label)
                                        val noteRect = RectF(
                                            r.left,
                                            (r.bottom + 3f).coerceAtMost(h - 22f),
                                            (r.left + textW + 12f).coerceAtMost(w - 8f),
                                            (r.bottom + 20f).coerceAtMost(h - 4f)
                                        )
                                        canvas.drawRoundRect(noteRect, 4f, 4f, bgPaint)
                                        canvas.drawText(label, noteRect.left + 6f, noteRect.bottom - 5f, textPaint)
                                    }
                                }
                            }

                            // Draw ink strokes
                            strokesByPage[i].orEmpty().forEach { stroke ->
                                val pts = decodePoints(stroke.pointsJson)
                                if (pts.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(pts[0].x * w, pts[0].y * h)
                                        for (k in 1 until pts.size) {
                                            lineTo(pts[k].x * w, pts[k].y * h)
                                        }
                                    }
                                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        style = Paint.Style.STROKE
                                        strokeCap = Paint.Cap.ROUND
                                        strokeJoin = Paint.Join.ROUND
                                        color = stroke.colorArgb
                                        alpha = if (stroke.isHighlighter) 92 else 235
                                        strokeWidth = (stroke.strokeWidthRatio * w).coerceAtLeast(1.5f)
                                    }
                                    canvas.drawPath(path, p)
                                }
                            }

                            document.finishPage(outPage)
                        }
                    }
                }
            }

            outputPdf.parentFile?.mkdirs()
            FileOutputStream(outputPdf).use { out ->
                document.writeTo(out)
            }
            outputPdf
        } finally {
            document.close()
        }
    }

    fun encodePoints(points: List<NormalizedPoint>): String {
        val arr = JSONArray()
        points.forEach { p ->
            arr.put(JSONArray().put(p.x).put(p.y))
        }
        return arr.toString()
    }

    fun decodePoints(json: String): List<NormalizedPoint> {
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val pair = arr.getJSONArray(i)
                    add(NormalizedPoint(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeRectLocator(rect: PdfRectLocator): String {
        return JSONObject().apply {
            put("l", rect.left)
            put("t", rect.top)
            put("r", rect.right)
            put("b", rect.bottom)
        }.toString()
    }

    fun parseRectLocator(json: String): PdfRectLocator? {
        return runCatching {
            val o = JSONObject(json)
            PdfRectLocator(
                left = o.getDouble("l").toFloat(),
                top = o.getDouble("t").toFloat(),
                right = o.getDouble("r").toFloat(),
                bottom = o.getDouble("b").toFloat(),
            )
        }.getOrNull()
    }

    /**
     * Native PDF text extractor for Reflow reading mode (zero external dependencies):
     * 1. Parses /ToUnicode CMap tables (beginbfchar / beginbfrange) across the PDF so CJK / CIDFont hex strings decode accurately.
     * 2. Walks /Catalog -> /Pages tree in true reading page order and resolves each page's /Contents stream(s).
     * 3. Falls back to sequential content-stream scan if /Pages tree is compressed or non-standard.
     */
    suspend fun extractReflowPages(pdfFile: File, maxPageCount: Int): List<PdfReflowPage> =
        withContext(Dispatchers.IO) {
            if (!pdfFile.exists() || pdfFile.length() > 140L * 1024L * 1024L) return@withContext emptyList()
            runCatching {
                val rawBytes = pdfFile.readBytes()
                val latin = String(rawBytes, Charsets.ISO_8859_1)

                // Index indirect objects (header dict + optional stream range)
                data class RawPdfObj(
                    val dict: String,
                    val streamStart: Int,
                    val streamEnd: Int,
                )

                val objMap = HashMap<Int, RawPdfObj>(256)
                val objHeaderRegex = PDF_OBJ_HEADER_REGEX
                for (m in objHeaderRegex.findAll(latin)) {
                    val id = m.groupValues[1].toIntOrNull() ?: continue
                    val bodyStart = m.range.last + 1
                    val endObjIdx = latin.indexOf("endobj", bodyStart)
                    if (endObjIdx <= bodyStart) continue
                    val streamKeywordIdx = latin.indexOf("stream", bodyStart)
                    if (streamKeywordIdx in bodyStart until endObjIdx) {
                        val dict = latin.substring(bodyStart, streamKeywordIdx)
                        var sStart = streamKeywordIdx + 6
                        if (sStart < endObjIdx && latin[sStart] == '\r') sStart++
                        if (sStart < endObjIdx && latin[sStart] == '\n') sStart++
                        val sEnd = latin.lastIndexOf("endstream", endObjIdx)
                        if (sEnd > sStart) {
                            objMap[id] = RawPdfObj(dict, sStart, sEnd)
                        } else {
                            objMap[id] = RawPdfObj(dict, -1, -1)
                        }
                    } else {
                        val dict = latin.substring(bodyStart, min(endObjIdx, bodyStart + 16000))
                        objMap[id] = RawPdfObj(dict, -1, -1)
                    }
                }

                fun decodeStreamBytes(obj: RawPdfObj): ByteArray? {
                    if (obj.streamStart < 0 || obj.streamEnd <= obj.streamStart) return null
                    if (obj.streamEnd - obj.streamStart > 3 * 1024 * 1024) return null
                    val slice = rawBytes.copyOfRange(obj.streamStart, obj.streamEnd)
                    return if (obj.dict.contains("/FlateDecode")) inflateZlib(slice) else slice
                }

                // 1. Collect /ToUnicode CMap tables for CJK / CIDFont hex decoding
                val toUnicodeMap = HashMap<Int, String>(512)
                val bfCharBlockRe = PDF_BF_CHAR_BLOCK_REGEX
                val bfCharEntryRe = PDF_BF_CHAR_ENTRY_REGEX
                val bfRangeBlockRe = PDF_BF_RANGE_BLOCK_REGEX
                val bfRangeEntryRe = PDF_BF_RANGE_ENTRY_REGEX

                for (obj in objMap.values) {
                    if (obj.streamStart < 0) continue
                    val d = obj.dict
                    if (d.contains("/Subtype /Image") || d.contains("/Subtype/Image") || d.contains("/FontFile")) continue
                    val decoded = decodeStreamBytes(obj) ?: continue
                    val txt = String(decoded, Charsets.ISO_8859_1)
                    if (!txt.contains("beginbfchar") && !txt.contains("beginbfrange")) continue

                    for (blk in bfCharBlockRe.findAll(txt)) {
                        for (e in bfCharEntryRe.findAll(blk.groupValues[1])) {
                            val srcCode = e.groupValues[1].toIntOrNull(16) ?: continue
                            val dstStr = decodeUtf16BeHex(e.groupValues[2])
                            if (dstStr.isNotEmpty()) toUnicodeMap[srcCode] = dstStr
                        }
                    }
                    for (blk in bfRangeBlockRe.findAll(txt)) {
                        for (e in bfRangeEntryRe.findAll(blk.groupValues[1])) {
                            val startCode = e.groupValues[1].toIntOrNull(16) ?: continue
                            val endCode = e.groupValues[2].toIntOrNull(16) ?: continue
                            val dstBase = e.groupValues[3].toIntOrNull(16) ?: continue
                            val span = (endCode - startCode).coerceIn(0, 512)
                            for (off in 0..span) {
                                val cp = dstBase + off
                                if (cp in 0x20..0xFFFF) {
                                    toUnicodeMap[startCode + off] = cp.toChar().toString()
                                }
                            }
                        }
                    }
                }

                fun decodeHexWithCMap(hexRaw: String): String {
                    val clean = hexRaw.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
                    if (clean.isEmpty()) return ""
                    if (toUnicodeMap.isNotEmpty() && clean.length >= 4 && clean.length % 4 == 0) {
                        val sb = StringBuilder()
                        var hits = 0
                        val count = clean.length / 4
                        for (i in 0 until count) {
                            val code = clean.substring(i * 4, i * 4 + 4).toIntOrNull(16) ?: continue
                            val mapped = toUnicodeMap[code]
                            if (mapped != null) {
                                sb.append(mapped)
                                hits++
                            } else if (code in 0x20..0x7E) {
                                sb.append(code.toChar())
                            }
                        }
                        if (hits > 0) return sb.toString()
                    }
                    return decodePdfHexString(clean)
                }

                val btRegex = PDF_BT_BLOCK_REGEX
                val tjRegex = PDF_TJ_TOKEN_REGEX
                val innerTokenRegex = PDF_INNER_TOKEN_REGEX

                fun extractFromStreamText(content: String): List<String> {
                    if (!content.contains("BT") || !content.contains("ET")) return emptyList()
                    val paras = mutableListOf<String>()
                    for (bt in btRegex.findAll(content)) {
                        val block = bt.groupValues[1]
                        val sb = StringBuilder()
                        for (t in tjRegex.findAll(block)) {
                            when {
                                t.groupValues[1].isNotEmpty() -> sb.append(unescapePdfLiteral(t.groupValues[1]))
                                t.groupValues[2].isNotEmpty() -> sb.append(decodeHexWithCMap(t.groupValues[2]))
                                t.groupValues[3].isNotEmpty() -> {
                                    for (tok in innerTokenRegex.findAll(t.groupValues[3])) {
                                        if (tok.groupValues[1].isNotEmpty()) {
                                            sb.append(unescapePdfLiteral(tok.groupValues[1]))
                                        } else if (tok.groupValues[2].isNotEmpty()) {
                                            sb.append(decodeHexWithCMap(tok.groupValues[2]))
                                        }
                                    }
                                }
                            }
                            sb.append(' ')
                        }
                        val cleaned = sb.toString()
                            .replace(REFLOW_CTRL_CHARS_REGEX, " ")
                            .replace(REFLOW_MULTI_SPACE_REGEX, " ")
                            .trim()
                        if (cleaned.length >= 2 && cleaned.any { it.isLetterOrDigit() || it.code in 0x4E00..0x9FFF }) {
                            paras.add(cleaned)
                        }
                    }
                    return paras
                }

                // 2. Walk /Catalog -> /Pages in true page order
                val catalogObj = objMap.values.firstOrNull { it.dict.contains("/Type") && it.dict.contains("/Catalog") }
                    ?: objMap.values.firstOrNull { it.dict.contains("/Pages") }
                val pagesRef = catalogObj?.let { extractIndirectRef(it.dict, "/Pages") }

                val orderedPageIds = mutableListOf<Int>()
                if (pagesRef != null) {
                    val visited = HashSet<Int>()
                    fun walkPages(nodeId: Int) {
                        if (!visited.add(nodeId) || orderedPageIds.size > maxPageCount + 32) return
                        val obj = objMap[nodeId] ?: return
                        if (obj.dict.contains("/Kids")) {
                            val kidsMatch = PDF_KIDS_ARRAY_REGEX.find(obj.dict)
                            if (kidsMatch != null) {
                                for (kr in PDF_INDIRECT_REF_REGEX.findAll(kidsMatch.groupValues[1])) {
                                    kr.groupValues[1].toIntOrNull()?.let { walkPages(it) }
                                }
                                return
                            }
                        }
                        orderedPageIds.add(nodeId)
                    }
                    walkPages(pagesRef)
                }

                val pagesResult = mutableListOf<PdfReflowPage>()
                if (orderedPageIds.isNotEmpty()) {
                    orderedPageIds.forEachIndexed { pageIdx, pageObjId ->
                        val pageObj = objMap[pageObjId] ?: return@forEachIndexed
                        val contentRefs = mutableListOf<Int>()
                        val arrMatch = PDF_CONTENTS_ARRAY_REGEX.find(pageObj.dict)
                        if (arrMatch != null) {
                            for (r in PDF_INDIRECT_REF_REGEX.findAll(arrMatch.groupValues[1])) {
                                r.groupValues[1].toIntOrNull()?.let { contentRefs.add(it) }
                            }
                        } else {
                            extractIndirectRef(pageObj.dict, "/Contents")?.let { contentRefs.add(it) }
                        }
                        val pageParas = mutableListOf<String>()
                        for (cRef in contentRefs) {
                            val cObj = objMap[cRef] ?: continue
                            val decoded = decodeStreamBytes(cObj) ?: continue
                            pageParas.addAll(extractFromStreamText(String(decoded, Charsets.ISO_8859_1)))
                        }
                        if (pageParas.isNotEmpty()) {
                            pagesResult.add(PdfReflowPage(pageIndex = pageIdx, paragraphs = pageParas))
                        }
                    }
                }

                // 3. Fallback: sequential stream scan if /Pages tree yielded nothing (e.g., PDF 1.5 compressed /ObjStm)
                if (pagesResult.isEmpty()) {
                    var fallbackIdx = 0
                    for (obj in objMap.values) {
                        if (fallbackIdx >= maxPageCount.coerceAtLeast(1) * 2) break
                        if (obj.streamStart < 0) continue
                        val d = obj.dict
                        if (d.contains("/Subtype /Image") || d.contains("/Subtype/Image") ||
                            d.contains("/FontFile") || d.contains("/Type /Metadata") ||
                            d.contains("/Type/Metadata")
                        ) continue
                        val decoded = decodeStreamBytes(obj) ?: continue
                        val paras = extractFromStreamText(String(decoded, Charsets.ISO_8859_1))
                        if (paras.isNotEmpty()) {
                            pagesResult.add(PdfReflowPage(pageIndex = fallbackIdx.coerceAtMost((maxPageCount - 1).coerceAtLeast(0)), paragraphs = paras))
                            fallbackIdx++
                        }
                    }
                }

                pagesResult
            }.getOrDefault(emptyList())
        }

    private fun decodeUtf16BeHex(hexRaw: String): String {
        val clean = hexRaw.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        if (clean.length < 2) return ""
        val padded = if (clean.length % 2 == 1) "${clean}0" else clean
        val bytes = ByteArray(padded.length / 2) { idx ->
            padded.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        return if (bytes.size >= 2 && bytes.size % 2 == 0) {
            String(bytes, Charsets.UTF_16BE)
        } else {
            String(bytes, Charsets.ISO_8859_1)
        }
    }

    private fun unescapePdfLiteral(raw: String): String {
        val out = ByteArrayOutputStream(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                val n = raw[i + 1]
                when (n) {
                    'n' -> { out.write('\n'.code); i += 2 }
                    'r' -> { out.write('\r'.code); i += 2 }
                    't' -> { out.write('\t'.code); i += 2 }
                    '(', ')', '\\' -> { out.write(n.code); i += 2 }
                    in '0'..'7' -> {
                        var oct = ""
                        var k = i + 1
                        while (k < raw.length && k < i + 4 && raw[k] in '0'..'7') {
                            oct += raw[k]
                            k++
                        }
                        out.write(oct.toInt(8) and 0xFF)
                        i = k
                    }
                    else -> { out.write(n.code); i += 2 }
                }
            } else {
                out.write(c.code and 0xFF)
                i++
            }
        }
        return decodePdfBytesString(out.toByteArray())
    }
}
