package com.sakana.reader.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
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
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

data class NormalizedPoint(val x: Float, val y: Float)

data class PdfRectLocator(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

object PdfEngine {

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
                        val targetWidth = 640
                        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        coverOutputFile.parentFile?.mkdirs()
                        FileOutputStream(coverOutputFile).use { out ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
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
     * Reusable thread-safe PDF rendering session keeping a single PdfRenderer & 3-page LRU cache
     * so flipping pages avoids re-opening the file descriptor on every page turn and supports
     * silent next-page prefetching. Bitmaps are intentionally not manually recycled so Compose
     * can safely crossfade/draw them until GC collects evicted entries.
     */
    class PdfRenderSession(private val pdfFile: File) : Closeable {
        private val mutex = Mutex()
        private var pfd: ParcelFileDescriptor? = null
        private var renderer: PdfRenderer? = null
        private var closed = false
        private val pageCache = object : LruCache<String, Bitmap>(3) {}

        private fun cacheKey(pageIndex: Int, targetWidthPx: Int, invertForDarkMode: Boolean): String =
            "${pageIndex}_${targetWidthPx}_${invertForDarkMode}"

        private fun ensureRenderer(): PdfRenderer? {
            if (closed || !pdfFile.exists()) return null
            renderer?.let { return it }
            return runCatching {
                val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val r = PdfRenderer(fd)
                pfd = fd
                renderer = r
                r
            }.getOrNull()
        }

        fun getCached(pageIndex: Int, targetWidthPx: Int, invertForDarkMode: Boolean): Bitmap? {
            val key = cacheKey(pageIndex, targetWidthPx, invertForDarkMode)
            return synchronized(pageCache) { pageCache.get(key) }?.takeUnless { it.isRecycled }
        }

        suspend fun renderPage(
            pageIndex: Int,
            targetWidthPx: Int,
            invertForDarkMode: Boolean = false,
        ): Bitmap? {
            getCached(pageIndex, targetWidthPx, invertForDarkMode)?.let { return it }
            return withContext(Dispatchers.IO) {
                mutex.withLock {
                    if (closed) return@withLock null
                    getCached(pageIndex, targetWidthPx, invertForDarkMode)?.let { return@withLock it }
                    runCatching {
                        val r = ensureRenderer() ?: return@runCatching null
                        if (pageIndex !in 0 until r.pageCount) return@runCatching null
                        r.openPage(pageIndex).use { page ->
                            val safeWidth = targetWidthPx.coerceIn(240, 2400)
                            val scale = safeWidth.toFloat() / page.width.coerceAtLeast(1)
                            val targetHeight = (page.height * scale).roundToInt().coerceIn(240, 3600)
                            val bmp = Bitmap.createBitmap(safeWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val finalBmp = if (invertForDarkMode) invertBitmapSoftDark(bmp) else bmp
                            val key = cacheKey(pageIndex, targetWidthPx, invertForDarkMode)
                            synchronized(pageCache) { pageCache.put(key, finalBmp) }
                            finalBmp
                        }
                    }.getOrNull()
                }
            }
        }

        override fun close() {
            closed = true
            synchronized(pageCache) { pageCache.evictAll() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            renderer = null
            pfd = null
        }
    }

    fun openSession(pdfFile: File): PdfRenderSession = PdfRenderSession(pdfFile)

    suspend fun renderPage(
        pdfFile: File,
        pageIndex: Int,
        targetWidthPx: Int,
        invertForDarkMode: Boolean = false,
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val safeWidth = targetWidthPx.coerceIn(240, 2400)
                        val scale = safeWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * scale).roundToInt().coerceIn(240, 3600)
                        val bmp = Bitmap.createBitmap(safeWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        if (invertForDarkMode) {
                            invertBitmapSoftDark(bmp)
                        } else {
                            bmp
                        }
                    }
                }
            }
        }.getOrNull()
    }

    private fun invertBitmapSoftDark(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = android.graphics.ColorMatrix(
            floatArrayOf(
                -0.88f, 0f, 0f, 0f, 232f,
                0f, -0.88f, 0f, 0f, 232f,
                0f, 0f, -0.88f, 0f, 232f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        val paint = Paint().apply {
            colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        src.recycle()
        return out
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
                                    val path = Path()
                                    path.moveTo(pts[0].x * w, pts[0].y * h)
                                    for (k in 1 until pts.size) {
                                        path.lineTo(pts[k].x * w, pts[k].y * h)
                                    }
                                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        style = Paint.Style.STROKE
                                        strokeCap = Paint.Cap.ROUND
                                        strokeJoin = Paint.Join.ROUND
                                        color = stroke.colorArgb
                                        alpha = if (stroke.isHighlighter) 92 else 235
                                        strokeWidth = (stroke.strokeWidthRatio * w).coerceAtLeast(1.5f)
                                    }
                                    canvas.drawPath(path, paint)
                                }
                            }

                            document.finishPage(outPage)
                        }
                    }
                }
            }
            outputPdf.parentFile?.mkdirs()
            FileOutputStream(outputPdf).use { document.writeTo(it) }
        } finally {
            document.close()
        }
        outputPdf
    }

    fun encodePoints(points: List<NormalizedPoint>): String {
        val arr = JSONArray()
        points.forEach { p ->
            arr.put(JSONArray().apply {
                put(p.x.toDouble())
                put(p.y.toDouble())
            })
        }
        return arr.toString()
    }

    fun decodePoints(json: String): List<NormalizedPoint> {
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val pair = arr.getJSONArray(i)
                    add(NormalizedPoint(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeRectLocator(rect: PdfRectLocator): String {
        return JSONObject().apply {
            put("l", rect.left.toDouble())
            put("t", rect.top.toDouble())
            put("r", rect.right.toDouble())
            put("b", rect.bottom.toDouble())
        }.toString()
    }

    fun parseRectLocator(json: String): PdfRectLocator? {
        if (json.isBlank()) return null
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
}
