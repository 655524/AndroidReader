package com.sakana.reader.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.palette.graphics.Palette
import com.sakana.reader.data.model.BookSearchMatch
import com.sakana.reader.data.model.EpubBookMetadata
import com.sakana.reader.data.model.EpubChapterInfo
import com.sakana.reader.data.model.EpubLayoutMode
import com.sakana.reader.data.model.EpubTocEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URLDecoder
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.math.max
import java.util.Locale

private val EPUB_WHITESPACE_REGEX = Regex("\\s+")
private val EPUB_GENERIC_CHAPTER_ID_REGEX = Regex(
    "^(?:index_split_\\d+|part\\d+(?:_split_\\d+)?|section\\d+|text\\d+|ch\\d+|chapter_?\\d+|p\\d+|page_?\\d+|split_?\\d+)(?:\\.x?html?)?$",
    RegexOption.IGNORE_CASE
)
private val EPUB_SERIES_PATTERNS = listOf(
    Regex("^(.+?)[\\s\\-·:：(（]+(?:第([0-9一二三四五六七八九十]+)[卷部册集季]|Vol\\.?\\s*(\\d+)|#(\\d+))[)）]?$", RegexOption.IGNORE_CASE),
    Regex("^(.+?)\\s+(\\d{1,2})$")
)

object EpubEngine {

    private const val METADATA_CACHE_FILE = ".sakana_meta_v2.json"

    // In-memory metadata cache (instant repeat open) & full-text search chapter plain-text cache
    private val metadataMemCache = object : LruCache<String, EpubBookMetadata>(8) {}
    private val chapterPlainTextCache = object : LruCache<String, Map<Int, String>>(3) {}

    fun evictBookCaches(extractDirPath: String) {
        if (extractDirPath.isBlank()) return
        synchronized(metadataMemCache) { metadataMemCache.remove(extractDirPath) }
        synchronized(chapterPlainTextCache) { chapterPlainTextCache.remove(extractDirPath) }
    }

    data class ImportedEpubResult(
        val metadata: EpubBookMetadata,
        val coverPath: String?,
        val dominantColorArgb: Int,
    )

    suspend fun extractAndParse(
        epubFile: File,
        extractDir: File,
        coverOutputFile: File,
    ): ImportedEpubResult = withContext(Dispatchers.IO) {
        if (!extractDir.exists()) extractDir.mkdirs()
        unzipSafe(epubFile, extractDir)
        val parsed = parseExtractedEpub(extractDir, fallbackTitle = epubFile.nameWithoutExtension)
        writeMetadataCache(extractDir, parsed.metadata)
        synchronized(metadataMemCache) { metadataMemCache.put(extractDir.absolutePath, parsed.metadata) }

        // Extract cover image & dominant color
        val coverSource = findCoverFile(extractDir, parsed.opfFile, parsed.manifestMap, parsed.coverItemId)
        var finalCoverPath: String? = null
        var dominantColor = 0xFF2C2C2E.toInt()

        if (coverSource != null && coverSource.exists() && coverSource.length() > 0) {
            runCatching {
                coverOutputFile.parentFile?.mkdirs()
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(coverSource.absolutePath, opts)
                val maxDim = 900
                var sample = 1
                while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeFile(coverSource.absolutePath, decodeOpts)
                if (bmp != null) {
                    FileOutputStream(coverOutputFile).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    finalCoverPath = coverOutputFile.absolutePath
                    dominantColor = extractSoftDominantColor(bmp)
                    bmp.recycle()
                }
            }
        }

        ImportedEpubResult(
            metadata = parsed.metadata,
            coverPath = finalCoverPath,
            dominantColorArgb = dominantColor,
        )
    }

    suspend fun loadMetadata(extractDir: File, fallbackTitle: String): EpubBookMetadata =
        withContext(Dispatchers.IO) {
            val cacheKey = extractDir.absolutePath
            synchronized(metadataMemCache) { metadataMemCache.get(cacheKey) }?.let { return@withContext it }
            readMetadataCache(extractDir)?.let { diskCached ->
                synchronized(metadataMemCache) { metadataMemCache.put(cacheKey, diskCached) }
                return@withContext diskCached
            }
            val parsed = parseExtractedEpub(extractDir, fallbackTitle).metadata
            writeMetadataCache(extractDir, parsed)
            synchronized(metadataMemCache) { metadataMemCache.put(cacheKey, parsed) }
            parsed
        }

    private fun writeMetadataCache(extractDir: File, meta: EpubBookMetadata) {
        runCatching {
            val root = JSONObject().apply {
                put("v", 2)
                put("title", meta.title)
                put("author", meta.author)
                put("layoutMode", meta.layoutMode.name)
                put("seriesName", meta.seriesName ?: JSONObject.NULL)
                put("seriesIndex", meta.seriesIndex?.toDouble() ?: JSONObject.NULL)
                put("totalEstimatedPages", meta.totalEstimatedPages)
                put("opfDirRelativePath", meta.opfDirRelativePath)
                put("chapters", JSONArray().apply {
                    meta.chapters.forEach { ch ->
                        put(JSONObject().apply {
                            put("index", ch.index)
                            put("title", ch.title)
                            put("href", ch.href)
                            put("startPage", ch.estimatedStartPage)
                            put("pageCount", ch.estimatedPageCount)
                        })
                    }
                })
                put("toc", JSONArray().apply {
                    meta.tocEntries.forEach { entry ->
                        put(JSONObject().apply {
                            put("title", entry.title)
                            put("chapterIndex", entry.chapterIndex)
                            put("anchorId", entry.anchorId ?: JSONObject.NULL)
                            put("depth", entry.depth)
                            put("startPage", entry.estimatedStartPage)
                        })
                    }
                })
            }
            File(extractDir, METADATA_CACHE_FILE).writeText(root.toString())
        }
    }

    private fun readMetadataCache(extractDir: File): EpubBookMetadata? {
        val file = File(extractDir, METADATA_CACHE_FILE)
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText())
            if (root.optInt("v", 0) != 2) return@runCatching null
            val chaptersArr = root.getJSONArray("chapters")
            val chapters = buildList(chaptersArr.length()) {
                for (i in 0 until chaptersArr.length()) {
                    val o = chaptersArr.getJSONObject(i)
                    add(
                        EpubChapterInfo(
                            index = o.getInt("index"),
                            title = o.getString("title"),
                            href = o.getString("href"),
                            estimatedStartPage = o.getInt("startPage"),
                            estimatedPageCount = o.getInt("pageCount"),
                        )
                    )
                }
            }
            val tocArr = root.getJSONArray("toc")
            val toc = buildList(tocArr.length()) {
                for (i in 0 until tocArr.length()) {
                    val o = tocArr.getJSONObject(i)
                    val anchorRaw = if (o.isNull("anchorId")) null else o.optString("anchorId").takeIf { it.isNotBlank() }
                    add(
                        EpubTocEntry(
                            title = o.getString("title"),
                            chapterIndex = o.getInt("chapterIndex"),
                            anchorId = anchorRaw,
                            depth = o.optInt("depth", 0),
                            estimatedStartPage = o.optInt("startPage", 1),
                        )
                    )
                }
            }
            if (chapters.isEmpty()) return@runCatching null
            EpubBookMetadata(
                title = root.getString("title"),
                author = root.getString("author"),
                layoutMode = runCatching { EpubLayoutMode.valueOf(root.getString("layoutMode")) }
                    .getOrDefault(EpubLayoutMode.REFLOWABLE),
                seriesName = if (root.isNull("seriesName")) null else root.optString("seriesName").takeIf { it.isNotBlank() },
                seriesIndex = if (root.isNull("seriesIndex")) null else root.optDouble("seriesIndex").toFloat(),
                chapters = chapters,
                tocEntries = toc,
                totalEstimatedPages = root.optInt("totalEstimatedPages", max(1, chapters.size)),
                extractDirPath = extractDir.absolutePath,
                opfDirRelativePath = root.optString("opfDirRelativePath", ""),
            )
        }.getOrNull()
    }

    suspend fun searchFullText(
        metadata: EpubBookMetadata,
        query: String,
        maxResults: Int = 150,
    ): List<BookSearchMatch> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val lowerQuery = trimmed.lowercase()
        val results = mutableListOf<BookSearchMatch>()
        val baseDir = File(metadata.extractDirPath, metadata.opfDirRelativePath)

        // Reuse cached plain-text map per book so typing subsequent queries searches RAM in milliseconds!
        var textMap = synchronized(chapterPlainTextCache) { chapterPlainTextCache.get(metadata.extractDirPath) }
        if (textMap == null) {
            val built = HashMap<Int, String>(metadata.chapters.size)
            for (chapter in metadata.chapters) {
                ensureActive()
                val cleanHref = chapter.href.substringBefore("#")
                val chapterFile = File(baseDir, cleanHref)
                if (!chapterFile.exists()) continue
                val text = runCatching {
                    Jsoup.parse(chapterFile, "UTF-8").body().text()
                }.getOrDefault("")
                if (text.isNotEmpty()) {
                    built[chapter.index] = text
                }
            }
            textMap = built
            synchronized(chapterPlainTextCache) { chapterPlainTextCache.put(metadata.extractDirPath, built) }
        }

        for (chapter in metadata.chapters) {
            ensureActive()
            if (results.size >= maxResults) break
            val plainText = textMap[chapter.index] ?: continue
            if (plainText.isEmpty()) continue

            val lowerText = plainText.lowercase()
            var searchIndex = 0
            var occurrence = 0
            while (searchIndex < lowerText.length && results.size < maxResults) {
                val found = lowerText.indexOf(lowerQuery, searchIndex)
                if (found < 0) break
                val start = max(0, found - 34)
                val end = minOf(plainText.length, found + trimmed.length + 56)
                val prefix = if (start > 0) "…" else ""
                val suffix = if (end < plainText.length) "…" else ""
                val snippet = prefix + plainText.substring(start, end) + suffix
                val fracInChapter = (found.toFloat() / plainText.length.coerceAtLeast(1)).coerceIn(0f, 0.999f)
                val estPage = (chapter.estimatedStartPage + (fracInChapter * chapter.estimatedPageCount).toInt())
                    .coerceAtLeast(1)
                results.add(
                    BookSearchMatch(
                        chapterIndex = chapter.index,
                        chapterTitle = chapter.title,
                        snippet = snippet,
                        matchText = plainText.substring(found, found + trimmed.length),
                        occurrenceInChapter = occurrence,
                        estimatedPage = estPage,
                    )
                )
                occurrence++
                searchIndex = found + trimmed.length
            }
        }
        results
    }

    data class ResolvedEpubLink(
        val chapterIndex: Int?,
        val anchorId: String?,
        val targetFile: File?,
    )

    fun resolveEpubLink(
        metadata: EpubBookMetadata,
        currentChapterIndex: Int,
        rawHref: String,
    ): ResolvedEpubLink? {
        val trimmed = rawHref.trim()
        if (trimmed.isEmpty()) return null
        val anchorRaw = trimmed.substringAfter("#", "")
        val anchorId = decodeHref(anchorRaw).trim().takeIf { it.isNotEmpty() }
        val pathPart = decodeHref(trimmed.substringBefore("#")).trim()

        // Pure same-chapter anchor (#fn1)
        if (pathPart.isEmpty()) {
            val curFile = getChapterFile(metadata, currentChapterIndex)
            return ResolvedEpubLink(
                chapterIndex = currentChapterIndex,
                anchorId = anchorId,
                targetFile = curFile,
            )
        }

        val opfBaseDir = File(metadata.extractDirPath, metadata.opfDirRelativePath)
        val currentFile = getChapterFile(metadata, currentChapterIndex)
        val currentParent = currentFile?.parentFile ?: opfBaseDir

        // Resolve relative to current chapter file first, then OPF dir, then extract root
        val candidates = buildList {
            val relToCur = runCatching { File(currentParent, pathPart).canonicalFile }.getOrNull()
            if (relToCur != null) add(relToCur)
            val relToOpf = runCatching { File(opfBaseDir, pathPart).canonicalFile }.getOrNull()
            if (relToOpf != null && relToOpf != relToCur) add(relToOpf)
            val stripped = pathPart.trimStart('/', '.')
            if (stripped.isNotEmpty()) {
                val relToRoot = runCatching { File(metadata.extractDirPath, stripped).canonicalFile }.getOrNull()
                if (relToRoot != null) add(relToRoot)
            }
        }
        val existingFile = candidates.firstOrNull { it.exists() && it.isFile }

        // Match against spine chapters by canonical path first, then normalized relative path, then filename
        var matchedChapterIdx: Int? = null
        if (existingFile != null) {
            val targetCanon = runCatching { existingFile.canonicalPath }.getOrNull()
            if (targetCanon != null) {
                matchedChapterIdx = metadata.chapters.indexOfFirst { ch ->
                    val f = File(opfBaseDir, ch.href.substringBefore("#"))
                    runCatching { f.canonicalPath == targetCanon }.getOrDefault(false)
                }.takeIf { it >= 0 }
            }
        }
        if (matchedChapterIdx == null) {
            val targetNorm = candidates.firstOrNull()?.let { normalizeRelPath(it, opfBaseDir) }
            val fileName = pathPart.substringAfterLast("/")
            matchedChapterIdx = metadata.chapters.indexOfFirst { ch ->
                val chPath = ch.href.substringBefore("#")
                val chFile = File(opfBaseDir, chPath)
                val chNorm = normalizeRelPath(chFile, opfBaseDir)
                (targetNorm != null && chNorm.equals(targetNorm, ignoreCase = true)) ||
                    chPath.equals(pathPart, ignoreCase = true) ||
                    (fileName.isNotBlank() && chPath.substringAfterLast("/").equals(fileName, ignoreCase = true))
            }.takeIf { it >= 0 }
        }

        val resolvedFile = existingFile ?: matchedChapterIdx?.let { getChapterFile(metadata, it) }
        if (matchedChapterIdx == null && resolvedFile == null) return null
        return ResolvedEpubLink(
            chapterIndex = matchedChapterIdx,
            anchorId = anchorId,
            targetFile = resolvedFile,
        )
    }

    /**
     * Extracts readable footnote text for a given file + anchorId when a footnote target lives in
     * a non-spine auxiliary file or hidden <aside> element.
     */
    fun extractFootnoteText(file: File, anchorId: String?): String? {
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val doc = Jsoup.parse(file, "UTF-8")
            val target = if (!anchorId.isNullOrBlank()) {
                doc.getElementById(anchorId)
                    ?: doc.selectFirst("[id=\"${escapeCssValue(anchorId)}\"], [name=\"${escapeCssValue(anchorId)}\"]")
            } else {
                doc.body()
            } ?: return@runCatching null

            var text = target.text().trim()
            if (text.length < 4) {
                // Empty anchor <a id="fn1"></a> inside a <p>/<li>/<aside>/<div> container
                val container = target.closest("aside, li, p, dd, div")
                if (container != null) {
                    text = container.text().trim()
                }
            }
            text.takeIf { it.isNotBlank() }?.take(1200)
        }.getOrNull()
    }

    private fun escapeCssValue(v: String): String =
        v.replace("\\", "\\\\").replace("\"", "\\\"")

    fun getChapterFile(metadata: EpubBookMetadata, chapterIndex: Int): File? {
        val chapter = metadata.chapters.getOrNull(chapterIndex) ?: return null
        val cleanHref = chapter.href.substringBefore("#")
        val baseDir = File(metadata.extractDirPath, metadata.opfDirRelativePath)
        val file = File(baseDir, cleanHref)
        return if (file.exists()) file else null
    }

    fun extractSoftDominantColor(bitmap: Bitmap): Int {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val swatches = palette.swatches.sortedByDescending { it.population }
        if (swatches.isEmpty()) return 0xFF3A3A3C.toInt()

        fun rgbChroma(argb: Int): Float {
            val r = android.graphics.Color.red(argb) / 255f
            val g = android.graphics.Color.green(argb) / 255f
            val b = android.graphics.Color.blue(argb) / 255f
            return maxOf(r, g, b) - minOf(r, g, b)
        }

        val totalPop = swatches.sumOf { it.population }.coerceAtLeast(1)
        val top = swatches.first()
        val topHsl = top.hsl

        // Check TRUE RGB chroma (not raw HSL saturation, which blows up near white/black paper!).
        if (rgbChroma(top.rgb) >= 0.11f && topHsl[2] in 0.05f..0.88f) {
            return top.rgb
        }

        // For white/ivory/black covers, only adopt a chromatic swatch if it has true colorfulness AND >= 22% area share.
        val prominentChromatic = swatches.firstOrNull { sw ->
            val hsl = sw.hsl
            val share = sw.population.toFloat() / totalPop.toFloat()
            share >= 0.22f && rgbChroma(sw.rgb) >= 0.15f && hsl[2] in 0.10f..0.80f
        }
        return prominentChromatic?.rgb ?: top.rgb
    }

    private data class InternalParsedEpub(
        val metadata: EpubBookMetadata,
        val opfFile: File?,
        val manifestMap: Map<String, ManifestItem>,
        val coverItemId: String?,
    )

    private data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String,
    )

    private fun parseExtractedEpub(extractDir: File, fallbackTitle: String): InternalParsedEpub {
        val containerFile = File(extractDir, "META-INF/container.xml")
        var opfRelPath = ""
        if (containerFile.exists()) {
            val containerDoc = Jsoup.parse(containerFile.readText(), "", Parser.xmlParser())
            opfRelPath = containerDoc.selectFirst("rootfile")?.attr("full-path").orEmpty()
        }
        val opfFile = if (opfRelPath.isNotBlank()) {
            File(extractDir, opfRelPath)
        } else {
            extractDir.walkTopDown().firstOrNull { it.extension.equals("opf", ignoreCase = true) }
        }

        if (opfFile == null || !opfFile.exists()) {
            val htmlFiles = extractDir.walkTopDown()
                .filter { it.isFile && (it.extension.equals("xhtml", true) || it.extension.equals("html", true)) }
                .sortedBy { it.name }
                .toList()
            val chapters = htmlFiles.mapIndexed { idx, f ->
                EpubChapterInfo(
                    index = idx,
                    title = "第 ${idx + 1} 章",
                    href = f.relativeTo(extractDir).path.replace("\\", "/"),
                    estimatedStartPage = idx + 1,
                    estimatedPageCount = 1,
                )
            }
            val tocFallback = chapters.map { ch ->
                EpubTocEntry(
                    title = ch.title,
                    chapterIndex = ch.index,
                    anchorId = null,
                    depth = 0,
                    estimatedStartPage = ch.estimatedStartPage,
                )
            }
            return InternalParsedEpub(
                metadata = EpubBookMetadata(
                    title = fallbackTitle,
                    author = "未知作者",
                    layoutMode = EpubLayoutMode.REFLOWABLE,
                    seriesName = inferSeriesFromTitle(fallbackTitle).first,
                    seriesIndex = inferSeriesFromTitle(fallbackTitle).second,
                    chapters = chapters,
                    tocEntries = tocFallback,
                    totalEstimatedPages = max(1, chapters.size),
                    extractDirPath = extractDir.absolutePath,
                    opfDirRelativePath = "",
                ),
                opfFile = null,
                manifestMap = emptyMap(),
                coverItemId = null,
            )
        }

        val opfDir = opfFile.parentFile ?: extractDir
        val opfDirRel = if (opfDir.absolutePath == extractDir.absolutePath) {
            ""
        } else {
            opfDir.relativeTo(extractDir).path.replace("\\", "/")
        }

        val opfDoc = Jsoup.parse(opfFile.readText(), "", Parser.xmlParser())
        val title = opfDoc.selectFirst("dc|title, title")?.text()?.trim().takeUnless { it.isNullOrBlank() }
            ?: fallbackTitle
        val author = opfDoc.select("dc|creator, creator")
            .mapNotNull { it.text().trim().takeIf { t -> t.isNotBlank() } }
            .joinToString("、")
            .ifBlank { "未知作者" }

        // Detect fixed-layout EPUB
        var isFixedLayout = opfDoc.select("meta[property=rendition:layout]")
            .any { it.text().trim().equals("pre-paginated", ignoreCase = true) }

        // Series / collection detection (EPUB3 + Calibre + title heuristic)
        var seriesName: String? = opfDoc.selectFirst("meta[property=belongs-to-collection]")?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: opfDoc.selectFirst("meta[name=calibre:series]")?.attr("content")?.trim()
                ?.takeIf { it.isNotBlank() }

        var seriesIndex: Float? = opfDoc.selectFirst("meta[property=group-position]")?.text()?.trim()?.toFloatOrNull()
            ?: opfDoc.selectFirst("meta[name=calibre:series_index]")?.attr("content")?.trim()?.toFloatOrNull()

        if (seriesName == null) {
            val inferred = inferSeriesFromTitle(title)
            seriesName = inferred.first
            if (seriesIndex == null) seriesIndex = inferred.second
        }

        // Manifest map
        val manifestMap = LinkedHashMap<String, ManifestItem>()
        var coverItemId: String? = opfDoc.selectFirst("meta[name=cover]")?.attr("content")?.trim()
        var navHref: String? = null
        var ncxHref: String? = null

        opfDoc.select("manifest > item").forEach { item ->
            val id = item.attr("id")
            val href = decodeHref(item.attr("href"))
            val mediaType = item.attr("media-type")
            val properties = item.attr("properties")
            manifestMap[id] = ManifestItem(id, href, mediaType, properties)
            if (properties.contains("cover-image", ignoreCase = true)) {
                coverItemId = id
            }
            if (properties.contains("nav", ignoreCase = true)) {
                navHref = href
            }
            if (mediaType.equals("application/x-dtbncx+xml", ignoreCase = true)) {
                ncxHref = href
            }
        }

        val spineElement = opfDoc.selectFirst("spine")
        if (ncxHref == null) {
            val tocId = spineElement?.attr("toc")
            if (!tocId.isNullOrBlank()) {
                ncxHref = manifestMap[tocId]?.href
            }
        }

        // Parse BOTH EPUB3 nav.xhtml and EPUB2 toc.ncx into structured hierarchical TOC entries!
        val resolvedNavHref = navHref
        val navRawEntries = if (!resolvedNavHref.isNullOrBlank()) {
            val navFile = File(opfDir, resolvedNavHref)
            if (navFile.exists()) parseNavTocEntries(navFile, opfDir) else emptyList()
        } else {
            emptyList()
        }
        val resolvedNcxHref = ncxHref
        val ncxRawEntries = if (!resolvedNcxHref.isNullOrBlank()) {
            val ncxFile = File(opfDir, resolvedNcxHref)
            if (ncxFile.exists()) parseNcxTocEntries(ncxFile, opfDir) else emptyList()
        } else {
            emptyList()
        }
        // Prefer nav.xhtml when rich, otherwise adopt ncx when nav is missing or stubbed (common in Calibre books!)
        val rawTocEntries = when {
            navRawEntries.isEmpty() -> ncxRawEntries
            ncxRawEntries.isEmpty() -> navRawEntries
            navRawEntries.size >= ncxRawEntries.size || navRawEntries.size >= 3 -> navRawEntries
            else -> ncxRawEntries
        }

        // First-seen TOC title per normalized spine file key (plus lower-case & filename fallbacks)
        val tocTitleByNorm = LinkedHashMap<String, String>()
        val tocTitleByLower = LinkedHashMap<String, String>()
        val tocTitleByFileName = LinkedHashMap<String, String>()
        rawTocEntries.forEach { entry ->
            if (!isPlaceholderChapterTitle(entry.title)) {
                tocTitleByNorm.putIfAbsent(entry.normalizedPath, entry.title)
                tocTitleByLower.putIfAbsent(entry.normalizedPath.lowercase(), entry.title)
                val fn = entry.normalizedPath.substringAfterLast("/").lowercase()
                if (fn.isNotBlank()) tocTitleByFileName.putIfAbsent(fn, entry.title)
            }
        }

        // Build ordered chapters from spine (filtering out Calibre's "<title>未知</title>" garbage!)
        val chapters = mutableListOf<EpubChapterInfo>()
        val spineIndexByNorm = LinkedHashMap<String, Int>()
        val spineIndexByLower = LinkedHashMap<String, Int>()
        val spineIndexByFileName = LinkedHashMap<String, Int>()
        var runningPage = 1
        var spineIndex = 0
        var lastMeaningfulTitle: String? = null

        opfDoc.select("spine > itemref").forEach { ref ->
            val idref = ref.attr("idref")
            val props = ref.attr("properties")
            if (props.contains("rendition:layout-pre-paginated", ignoreCase = true)) {
                isFixedLayout = true
            }
            val manifestItem = manifestMap[idref] ?: return@forEach
            val href = manifestItem.href
            val cleanHref = href.substringBefore("#")
            val chapterFile = File(opfDir, cleanHref)
            val normalizedKey = normalizeRelPath(chapterFile, opfDir)
            val lowerKey = normalizedKey.lowercase()
            val fileNameKey = cleanHref.substringAfterLast("/").lowercase()

            spineIndexByNorm.putIfAbsent(normalizedKey, spineIndex)
            spineIndexByLower.putIfAbsent(lowerKey, spineIndex)
            if (fileNameKey.isNotBlank()) {
                spineIndexByFileName.putIfAbsent(fileNameKey, spineIndex)
            }

            val fromToc = tocTitleByNorm[normalizedKey]
                ?: tocTitleByLower[lowerKey]
                ?: tocTitleByNorm[cleanHref]

            // Parse chapter HTML ONCE to simultaneously resolve heading, cover detection, and page count!
            val parsedDoc = if (chapterFile.exists()) {
                runCatching { Jsoup.parse(chapterFile, "UTF-8") }.getOrNull()
            } else {
                null
            }
            val bodyTextLen = parsedDoc?.let { it.body().text().trim().length } ?: 0
            val fromHeading = if (fromToc == null && parsedDoc != null) extractHeadingFromDoc(parsedDoc) else null
            val looksLikeCover = fromToc == null && fromHeading == null &&
                (idref.contains("cover", true) || cleanHref.contains("cover", true) ||
                    (parsedDoc != null && bodyTextLen < 16 && parsedDoc.select("img, svg").isNotEmpty()))

            val inheritedTitle = lastMeaningfulTitle
            val resolvedTitle = when {
                !fromToc.isNullOrBlank() -> {
                    lastMeaningfulTitle = fromToc
                    fromToc
                }
                !fromHeading.isNullOrBlank() -> {
                    lastMeaningfulTitle = fromHeading
                    fromHeading
                }
                looksLikeCover -> "封面"
                !inheritedTitle.isNullOrBlank() -> inheritedTitle
                else -> "第 ${spineIndex + 1} 章"
            }

            val pageEstimate = if (isFixedLayout) {
                1
            } else {
                max(1, (bodyTextLen / 550) + 1)
            }

            chapters.add(
                EpubChapterInfo(
                    index = spineIndex,
                    title = resolvedTitle,
                    href = href,
                    estimatedStartPage = runningPage,
                    estimatedPageCount = pageEstimate,
                )
            )
            runningPage += pageEstimate
            spineIndex++
        }

        // Map structured TOC tree entries onto real spine chapter indices
        val mappedTocEntries = buildList {
            val seen = HashSet<String>()
            for (raw in rawTocEntries) {
                val fn = raw.normalizedPath.substringAfterLast("/").lowercase()
                val chIdx = spineIndexByNorm[raw.normalizedPath]
                    ?: spineIndexByLower[raw.normalizedPath.lowercase()]
                    ?: spineIndexByFileName[fn]
                    ?: continue
                val ch = chapters.getOrNull(chIdx) ?: continue
                val cleanTitle = raw.title.trim().takeUnless { isPlaceholderChapterTitle(it) }
                    ?: ch.title.takeUnless { isPlaceholderChapterTitle(it) }
                    ?: "第 ${chIdx + 1} 章"
                val dedupeKey = "${chIdx}#${raw.anchorId.orEmpty()}#${cleanTitle}"
                if (seen.add(dedupeKey)) {
                    add(
                        EpubTocEntry(
                            title = cleanTitle,
                            chapterIndex = chIdx,
                            anchorId = raw.anchorId,
                            depth = raw.depth.coerceIn(0, 4),
                            estimatedStartPage = ch.estimatedStartPage,
                        )
                    )
                }
            }
        }

        // Fallback TOC when a book has neither NAV nor NCX: deduplicate consecutive split-file continuations
        val finalTocEntries = if (mappedTocEntries.isNotEmpty()) {
            mappedTocEntries
        } else {
            buildList {
                var prevTitle: String? = null
                for (ch in chapters) {
                    if (ch.title == prevTitle && size > 0) continue
                    prevTitle = ch.title
                    add(
                        EpubTocEntry(
                            title = ch.title,
                            chapterIndex = ch.index,
                            anchorId = null,
                            depth = 0,
                            estimatedStartPage = ch.estimatedStartPage,
                        )
                    )
                }
            }
        }

        return InternalParsedEpub(
            metadata = EpubBookMetadata(
                title = title,
                author = author,
                layoutMode = if (isFixedLayout) EpubLayoutMode.FIXED else EpubLayoutMode.REFLOWABLE,
                seriesName = seriesName,
                seriesIndex = seriesIndex,
                chapters = chapters,
                tocEntries = finalTocEntries,
                totalEstimatedPages = max(1, runningPage - 1),
                extractDirPath = extractDir.absolutePath,
                opfDirRelativePath = opfDirRel,
            ),
            opfFile = opfFile,
            manifestMap = manifestMap,
            coverItemId = coverItemId,
        )
    }

    private data class RawTocEntry(
        val title: String,
        val normalizedPath: String,
        val anchorId: String?,
        val depth: Int,
    )

    private fun parseNavTocEntries(navFile: File, opfDir: File): List<RawTocEntry> {
        val out = mutableListOf<RawTocEntry>()
        runCatching {
            val doc = Jsoup.parse(navFile, "UTF-8")
            val navParent = navFile.parentFile ?: opfDir
            val allNavs = doc.select("nav")
            val tocNav = allNavs.firstOrNull { nav ->
                val epubType = nav.attributes().asList()
                    .firstOrNull { it.key.equals("epub:type", true) || it.key.endsWith(":type", true) }
                    ?.value.orEmpty()
                epubType.split(EPUB_WHITESPACE_REGEX).any { it.equals("toc", true) } ||
                    nav.attr("role").equals("doc-toc", true) ||
                    nav.id().equals("toc", true)
            } ?: allNavs.firstOrNull()

            fun walkList(container: Element, depth: Int) {
                for (child in container.children()) {
                    when (child.tagName().lowercase()) {
                        "ol", "ul" -> walkList(child, depth)
                        "li" -> {
                            val directLink = child.children().firstOrNull { it.tagName().equals("a", true) }
                                ?: child.children()
                                    .filterNot { it.tagName().equals("ol", true) || it.tagName().equals("ul", true) }
                                    .firstNotNullOfOrNull { it.selectFirst("a[href]") }
                            if (directLink != null) {
                                val rawHref = decodeHref(directLink.attr("href")).trim()
                                val pathPart = rawHref.substringBefore("#").trim()
                                val anchor = rawHref.substringAfter("#", "").trim().takeIf { it.isNotEmpty() }
                                val label = directLink.text().replace(EPUB_WHITESPACE_REGEX, " ").trim()
                                if (pathPart.isNotBlank() && label.isNotBlank()) {
                                    val resolved = runCatching { File(navParent, pathPart).canonicalFile }
                                        .getOrElse { File(navParent, pathPart) }
                                    val norm = normalizeRelPath(resolved, opfDir)
                                    out.add(RawTocEntry(label, norm, anchor, depth))
                                }
                            }
                            child.children()
                                .filter { it.tagName().equals("ol", true) || it.tagName().equals("ul", true) }
                                .forEach { nested -> walkList(nested, depth + 1) }
                        }
                    }
                }
            }

            if (tocNav != null) {
                val topLists = tocNav.children().filter {
                    it.tagName().equals("ol", true) || it.tagName().equals("ul", true)
                }
                if (topLists.isNotEmpty()) {
                    topLists.forEach { walkList(it, 0) }
                } else {
                    tocNav.select("a[href]").forEach { a ->
                        val rawHref = decodeHref(a.attr("href")).trim()
                        val pathPart = rawHref.substringBefore("#").trim()
                        val anchor = rawHref.substringAfter("#", "").trim().takeIf { it.isNotEmpty() }
                        val label = a.text().replace(EPUB_WHITESPACE_REGEX, " ").trim()
                        if (pathPart.isNotBlank() && label.isNotBlank()) {
                            val resolved = runCatching { File(navParent, pathPart).canonicalFile }
                                .getOrElse { File(navParent, pathPart) }
                            out.add(RawTocEntry(label, normalizeRelPath(resolved, opfDir), anchor, 0))
                        }
                    }
                }
            }
        }
        return out
    }

    private fun parseNcxTocEntries(ncxFile: File, opfDir: File): List<RawTocEntry> {
        val out = mutableListOf<RawTocEntry>()
        runCatching {
            val doc = Jsoup.parse(ncxFile.readText(), "", Parser.xmlParser())
            val ncxParent = ncxFile.parentFile ?: opfDir
            val navMap = doc.selectFirst("navMap") ?: doc

            fun walkNavPoints(parent: Element, depth: Int) {
                parent.children()
                    .filter { it.tagName().equals("navPoint", ignoreCase = true) }
                    .forEach { point ->
                        val label = point.children()
                            .firstOrNull { it.tagName().equals("navLabel", true) }
                            ?.selectFirst("text")
                            ?.text()
                            ?.replace(EPUB_WHITESPACE_REGEX, " ")
                            ?.trim()
                            .orEmpty()
                        val rawSrc = point.children()
                            .firstOrNull { it.tagName().equals("content", true) }
                            ?.attr("src")
                            ?.let { decodeHref(it).trim() }
                            .orEmpty()
                        val pathPart = rawSrc.substringBefore("#").trim()
                        val anchor = rawSrc.substringAfter("#", "").trim().takeIf { it.isNotEmpty() }
                        if (label.isNotBlank() && pathPart.isNotBlank()) {
                            val resolved = runCatching { File(ncxParent, pathPart).canonicalFile }
                                .getOrElse { File(ncxParent, pathPart) }
                            out.add(RawTocEntry(label, normalizeRelPath(resolved, opfDir), anchor, depth))
                        }
                        walkNavPoints(point, depth + 1)
                    }
            }

            walkNavPoints(navMap, 0)
        }
        return out
    }

    private fun isPlaceholderChapterTitle(raw: String): Boolean {
        val t = raw.trim()
        if (t.isEmpty()) return true
        val lower = t.lowercase()
        val exactBad = setOf(
            "未知", "无标题", "未命名", "空白", "正文", "章节", "封面页",
            "unknown", "untitled", "unnamed", "no title", "none", "null",
            "section", "text", "body", "document", "index", "split", "content", "chapter",
        )
        if (lower in exactBad) return true
        // Common Calibre / Sigil / Pandoc auto-generated filenames accidentally stored in <title>
        if (EPUB_GENERIC_CHAPTER_ID_REGEX.matches(t)) {
            return true
        }
        return false
    }

    private fun extractHeadingFromDoc(doc: Document): String? {
        return runCatching {
            // 1. Prefer explicit visible heading elements (h1..h3)
            for (el in doc.select("h1, h2, h3")) {
                val txt = el.text().replace(EPUB_WHITESPACE_REGEX, " ").trim()
                if (txt.isNotBlank() && txt.length <= 80 && !isPlaceholderChapterTitle(txt)) {
                    return@runCatching txt
                }
            }
            // 2. Fallback to common ebook chapter-title paragraph classes
            for (el in doc.select("p[class*=title], p[class*=head], p[class*=chapter], div[class*=title]")) {
                val txt = el.text().replace(EPUB_WHITESPACE_REGEX, " ").trim()
                if (txt.isNotBlank() && txt.length <= 60 && !isPlaceholderChapterTitle(txt)) {
                    return@runCatching txt
                }
            }
            // 3. Only check <head><title> after strictly filtering out "未知" / "Unknown" / split placeholders!
            val titleText = doc.selectFirst("title")?.text()?.replace(EPUB_WHITESPACE_REGEX, " ")?.trim()
            titleText?.takeIf { it.isNotBlank() && it.length <= 70 && !isPlaceholderChapterTitle(it) }
        }.getOrNull()
    }

    private fun findCoverFile(
        extractDir: File,
        opfFile: File?,
        manifestMap: Map<String, ManifestItem>,
        coverItemId: String?,
    ): File? {
        val opfDir = opfFile?.parentFile ?: extractDir
        if (!coverItemId.isNullOrBlank()) {
            val item = manifestMap[coverItemId]
            if (item != null) {
                val f = File(opfDir, item.href)
                if (f.exists() && isImageFile(f)) return f
            }
        }
        // Fallback: look for manifest item whose id or href contains "cover"
        manifestMap.values.firstOrNull {
            it.mediaType.startsWith("image/", ignoreCase = true) &&
                (it.id.contains("cover", true) || it.href.contains("cover", true))
        }?.let {
            val f = File(opfDir, it.href)
            if (f.exists()) return f
        }
        // Last fallback: largest cover-named image or first image in extract dir
        val images = extractDir.walkTopDown().filter { it.isFile && isImageFile(it) }.toList()
        return images.firstOrNull { it.name.contains("cover", true) }
            ?: images.maxByOrNull { it.length() }
    }

    private fun isImageFile(f: File): Boolean {
        val ext = f.extension.lowercase()
        return ext == "jpg" || ext == "jpeg" || ext == "png" || ext == "webp"
    }

    private fun normalizeRelPath(file: File, baseDir: File): String {
        return runCatching {
            file.canonicalFile.relativeTo(baseDir.canonicalFile).path.replace("\\", "/")
        }.getOrElse { file.name }
    }

    private fun decodeHref(href: String): String {
        return runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
    }

    private fun inferSeriesFromTitle(title: String): Pair<String?, Float?> {
        val patterns = EPUB_SERIES_PATTERNS
        for (p in patterns) {
            val m = p.find(title.trim()) ?: continue
            val name = m.groupValues[1].trim()
            if (name.length >= 2) {
                val numStr = m.groupValues.drop(2).firstOrNull { it.isNotBlank() }
                val idx = parseChineseOrArabicNumber(numStr)
                return name to idx
            }
        }
        return null to null
    }

    private fun parseChineseOrArabicNumber(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        raw.toFloatOrNull()?.let { return it }
        val map = mapOf(
            '一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5,
            '六' to 6, '七' to 7, '八' to 8, '九' to 9, '十' to 10
        )
        if (raw.length == 1) return map[raw[0]]?.toFloat()
        return null
    }

    private fun unzipSafe(zipFile: File, targetDir: File) {
        val canonicalTarget = targetDir.canonicalPath
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val outFile = File(targetDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalTarget)) continue
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        BufferedOutputStream(FileOutputStream(outFile)).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
    }

    /**
     * Generates a clean, valid offline EPUB3 sample guide book so users can immediately test
     * themes, 3D curl page turning, typography, footnotes, highlights, and full-text search.
     */
    private fun renderBuiltInGuideCoverJpeg(): ByteArray? = runCatching {
        val w = 720
        val h = 1040
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)

        val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF4A777D.toInt(), 0xFF2D4F54.toInt(), 0xFF1A2F33.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Soft decorative circles
        val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26FF7868
        }
        canvas.drawCircle(w * 0.82f, h * 0.18f, 220f, glowPaint)
        val glow2 = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1AFFFFFF
        }
        canvas.drawCircle(w * 0.18f, h * 0.84f, 260f, glow2)

        // Subtle inner editorial frame
        val framePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 2.5f
            color = 0x45FFFFFF
        }
        canvas.drawRoundRect(54f, 54f, w - 54f, h - 54f, 28f, 28f, framePaint)

        // Coral accent bar
        val accentPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFF7868.toInt()
        }
        canvas.drawRoundRect(108f, 238f, 186f, 248f, 5f, 5f, accentPaint)

        val tagPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 28f
            letterSpacing = 0.14f
        }
        canvas.drawText("BUILT-IN TUTORIAL", 108f, 210f, tagPaint)

        val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 86f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        }
        canvas.drawText("静读之道", 104f, 360f, titlePaint)

        val subPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt()
            textSize = 40f
        }
        canvas.drawText("图书 · 交互上手指南", 108f, 434f, subPaint)

        val descPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB3FFFFFF.toInt()
            textSize = 27f
        }
        canvas.drawText("翻页手感 · 液态玻璃菜单", 108f, 540f, descPaint)
        canvas.drawText("主题排版 · 划词自定义高亮", 108f, 588f, descPaint)
        canvas.drawText("目录跳转 · 书源打包与全屏 PDF", 108f, 636f, descPaint)

        val footerPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            textSize = 26f
        }
        canvas.drawText("图书编辑部 · 内置教程书", 108f, h - 108f, footerPaint)

        val baos = java.io.ByteArrayOutputStream()
        bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, baos)
        bmp.recycle()
        baos.toByteArray()
    }.getOrNull()

    fun createBuiltInGuideEpub(outputFile: File) {
        outputFile.parentFile?.mkdirs()
        val coverJpeg = renderBuiltInGuideCoverJpeg()
        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            // mimetype MUST be stored uncompressed as first entry
            val mimeBytes = "application/epub+zip".toByteArray(Charsets.UTF_8)
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                crc = CRC32().apply { update(mimeBytes) }.value
            }
            zos.putNextEntry(mimeEntry)
            zos.write(mimeBytes)
            zos.closeEntry()

            fun writeEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            fun writeBytes(name: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }

            writeEntry(
                "META-INF/container.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>"""
            )

            val coverMeta = if (coverJpeg != null) """    <meta name="cover" content="cover-image"/>""" else ""
            val coverManifest = if (coverJpeg != null) """    <item id="cover-image" href="cover.jpg" media-type="image/jpeg" properties="cover-image"/>""" else ""
            if (coverJpeg != null) {
                writeBytes("OEBPS/cover.jpg", coverJpeg)
            }

            writeEntry(
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/opf" version="3.0" unique-identifier="uid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="uid">urn:uuid:sakana-reader-guide-002</dc:identifier>
    <dc:title>静读之道：图书交互上手指南</dc:title>
    <dc:creator>图书编辑部</dc:creator>
    <dc:language>zh-CN</dc:language>
    <meta property="dcterms:modified">2026-12-18T00:00:00Z</meta>
$coverMeta
  </metadata>
  <manifest>
    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
$coverManifest
    <item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
    <item id="ch2" href="ch2.xhtml" media-type="application/xhtml+xml"/>
    <item id="ch3" href="ch3.xhtml" media-type="application/xhtml+xml"/>
    <item id="ch4" href="ch4.xhtml" media-type="application/xhtml+xml"/>
  </manifest>
  <spine>
    <itemref idref="ch1"/>
    <itemref idref="ch2"/>
    <itemref idref="ch3"/>
    <itemref idref="ch4"/>
  </spine>
</package>"""
            )

            writeEntry(
                "OEBPS/nav.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/ops">
<head><title>目录</title></head>
<body>
  <nav epub:type="toc" id="toc">
    <h1>目录</h1>
    <ol>
      <li><a href="ch1.xhtml">第一章 翻页手感与悬浮工具栏</a></li>
      <li><a href="ch2.xhtml">第二章 主题配色、精细排版与导读线</a></li>
      <li><a href="ch3.xhtml">第三章 划词高亮、自定义色与书签</a></li>
      <li><a href="ch4.xhtml">第四章 书库管理、网络书源与全屏 PDF</a></li>
    </ol>
  </nav>
</body>
</html>"""
            )

            writeEntry(
                "OEBPS/ch1.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml">
<head><title>第一章 翻页手感与悬浮工具栏</title></head>
<body>
  <h1>第一章 翻页手感与悬浮工具栏</h1>
  <p>欢迎打开「图书」内置的交互上手指南。优秀的离线阅读器应当如一张温润的纸，在翻开书页的一刻悄然退隐，让思想与文字成为屏幕中唯一的主角。</p>
  <p><strong>练习一：亲自翻页。</strong>现在可以轻点屏幕右侧区域，或者用手指从右向左轻滑，感受克制顺滑的翻页过渡。如果你偏好单手握持，还可以在「偏好与外观」里开启音量键翻页，或自由划分 9 宫格点击区域。</p>
  <p><strong>练习二：呼出液态玻璃菜单。</strong>轻点屏幕正中央，顶部返回 / 书签按钮与右下角液态玻璃悬浮球会轻盈浮现。点击悬浮球即可原位绽放快捷菜单，再次轻点正文中央即可收起。</p>
  <p>下面是一句留给你体验划词高亮的示范句子：<em>「微风拂过纸页，把此刻的思绪留在字里行间，让每一次翻阅都成为安静的对话。」</em>长按其中任意词句，就能唤出批注菜单，添加雾海青、锦鲤珊瑚橙等专属高亮，或点击右上角书签记录这一页<a href="#fn1">[1]</a>。</p>
  <p>本阅读器全面支持流式 EPUB、固定版式绘本与漫画 EPUB，以及原生全屏 PDF 阅读。所有排版、高亮、笔记与阅读时长均保存在本地，离线也能随时沉浸阅读。</p>
  <p>继续向后翻页，你将看到主题与排版调节、划词批注导出，以及网络书源打包 EPUB 的完整技巧。祝你在这里拥有一段专注而从容的阅读时光。</p>
  <hr/>
  <p id="fn1"><small>[1] 脚注体验：点击正文中的脚注或目录跳转后，屏幕底部会出现「返回原位置」悬浮胶囊，一键即可回到跳转前的页面，左右滑动胶囊可将其消除。</small></p>
</body>
</html>"""
            )

            writeEntry(
                "OEBPS/ch2.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml">
<head><title>第二章 主题配色、精细排版与导读线</title></head>
<body>
  <h1>第二章 主题配色、精细排版与导读线</h1>
  <p>点击右下角液态玻璃菜单中的「主题与设置」，你可以在六套纸感主题之间一键切换：原始、安静、纸质、加粗、平静与专注。六套预设只改变纸面背景色，不会打乱你亲手调好的字体与行距。</p>
  <p>我们内置了四种翻页模式：默认干脆克制的「淡入淡出」、富有立体层次的「层次覆盖」、3D 物理跟手的「仿真卷页」，以及适合碎片阅读的「垂直滚动」，你可以随时在设置中按手感切换。</p>
  <p>点击「自定义」还能进一步微调字号、12 款内置书刊字体（并支持导入本地 TTF / OTF 字体）、粗体开关、两端对齐、横屏双栏、行距、字距、词距以及上下左右页边距。</p>
  <p>在阅读哲学、社科或长篇专业书籍时，可以在快捷菜单里一键开启「导读线（Line Guide）」。它会聚焦高亮当前 1 至 3 行文字并柔和压暗其余区域，手指上下拖动即可随视线平稳推进。</p>
</body>
</html>"""
            )

            writeEntry(
                "OEBPS/ch3.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml">
<head><title>第三章 划词高亮、自定义色与书签</title></head>
<body>
  <h1>第三章 划词高亮、自定义色与书签</h1>
  <p>在正文中长按并拖动选中任意文字，会弹出液态玻璃划词菜单：内置黄、绿、蓝、粉、紫五种高亮色与红色下划线，并支持通过彩色圆环按钮自定义最多 16 种专属高亮色或彩色下划线（内置雾海青、锦鲤珊瑚橙等配色灵感）。</p>
  <p>除了高亮，你还可以为选段添加文字笔记、在全书内即时查询关键词、复制或分享。点击右上角书签图标即可为当前页打上书签。</p>
  <p>打开右下角菜单中的「目录」，不仅会自动滚至当前阅读章节，还可以切换查看全部高亮、笔记与书签，支持按颜色筛选，并一键导出为整洁的 Markdown 文档。</p>
</body>
</html>"""
            )

            writeEntry(
                "OEBPS/ch4.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml">
<head><title>第四章 书库管理、网络书源与全屏 PDF</title></head>
<body>
  <h1>第四章 书库管理、网络书源与全屏 PDF</h1>
  <p>回到「书库」页，你可以在拟物木纹书架、网格与列表视图间自由切换，支持按阅读时间、书名、作者排序，或长按封面拖拽手动排序与按丛书归档。</p>
  <p>在「搜索」页点击右上角地球图标，即可导入兼容 Legado 格式的网络书源 JSON（支持链接、本地文件或直接粘贴）。搜到喜欢的网文后，可以自由勾选章节范围，一键并发缓存并打包为标准 EPUB3 存入离线书库。</p>
  <p>导入 PDF 书籍后，阅读器支持真全屏沉浸模式、高分缩放自适应渲染、自动切白边、整页与连续滚动、一键横竖屏、3 列真实缩略图跳页，以及钢笔 / 荧光笔 / 区域手绘批注与 PDF 导出。</p>
  <p>最后，你在阅读器中专注阅读的每一分钟都会自动计入「主页」与「统计」中的每日目标与连续打卡记录。现在就导入你喜欢的图书，开始离线静读之旅吧。</p>
</body>
</html>"""
            )
        }
    }

    /**
     * Packages fetched online chapters & optional cover image into a standards-compliant EPUB3 file
     * so it imports seamlessly into the offline library with full typography, highlights, search & cover palette.
     */
    fun buildEpubFromChapters(
        outputFile: File,
        title: String,
        author: String,
        description: String = "",
        coverBytes: ByteArray? = null,
        chapters: List<EpubChapterPayload>,
    ) {
        require(chapters.isNotEmpty()) { "章节列表为空，无法生成 EPUB" }
        outputFile.parentFile?.mkdirs()

        // Normalize cover bytes into clean JPEG if decodable (handles PNG/WebP/remote formats safely)
        val normalizedCoverJpeg: ByteArray? = coverBytes?.takeIf { it.isNotEmpty() }?.let { raw ->
            runCatching {
                val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@let null
                val baos = java.io.ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, baos)
                bmp.recycle()
                baos.toByteArray()
            }.getOrNull()
        }

        val uid = "urn:uuid:${java.util.UUID.randomUUID()}"
        val safeTitle = escapeXml(title.trim().ifBlank { "未命名图书" })
        val safeAuthor = escapeXml(author.trim().ifBlank { "未知作者" })
        val safeDesc = escapeXml(description.trim())
        val modifiedIso = java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).toString()

        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            // 1. Uncompressed mimetype MUST be first entry per EPUB3 spec
            val mimeBytes = "application/epub+zip".toByteArray(Charsets.UTF_8)
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                crc = CRC32().apply { update(mimeBytes) }.value
            }
            zos.putNextEntry(mimeEntry)
            zos.write(mimeBytes)
            zos.closeEntry()

            fun writeTextEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            fun writeBytesEntry(name: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }

            // 2. META-INF/container.xml
            writeTextEntry(
                "META-INF/container.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>"""
            )

            // 3. Optional cover image
            if (normalizedCoverJpeg != null) {
                writeBytesEntry("OEBPS/cover.jpg", normalizedCoverJpeg)
            }

            // 4. OEBPS/content.opf
            val manifestItems = StringBuilder()
            val spineItems = StringBuilder()
            val navItems = StringBuilder()
            val ncxNavPoints = StringBuilder()

            manifestItems.appendLine("""    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""")
            manifestItems.appendLine("""    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>""")
            if (normalizedCoverJpeg != null) {
                manifestItems.appendLine("""    <item id="cover-img" href="cover.jpg" media-type="image/jpeg" properties="cover-image"/>""")
            }

            chapters.forEachIndexed { idx, ch ->
                val num = idx + 1
                val fileName = String.format(Locale.US, "ch_%04d.xhtml", num)
                val itemId = "ch_$num"
                val chTitleEsc = escapeXml(ch.title.trim().ifBlank { "第 $num 章" })

                manifestItems.appendLine("""    <item id="$itemId" href="$fileName" media-type="application/xhtml+xml"/>""")
                spineItems.appendLine("""    <itemref idref="$itemId"/>""")
                navItems.appendLine("""      <li><a href="$fileName">$chTitleEsc</a></li>""")
                ncxNavPoints.appendLine(
                    """    <navPoint id="np_$num" playOrder="$num">
      <navLabel><text>$chTitleEsc</text></navLabel>
      <content src="$fileName"/>
    </navPoint>"""
                )
            }

            val coverMeta = if (normalizedCoverJpeg != null) {
                """    <meta name="cover" content="cover-img"/>"""
            } else {
                ""
            }
            val descMeta = if (safeDesc.isNotBlank()) {
                """    <dc:description>$safeDesc</dc:description>"""
            } else {
                ""
            }

            writeTextEntry(
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="uid">$uid</dc:identifier>
    <dc:title>$safeTitle</dc:title>
    <dc:creator>$safeAuthor</dc:creator>
    <dc:language>zh-CN</dc:language>
$descMeta
$coverMeta
    <meta property="dcterms:modified">$modifiedIso</meta>
  </metadata>
  <manifest>
$manifestItems  </manifest>
  <spine toc="ncx">
$spineItems  </spine>
</package>"""
            )

            // 5. OEBPS/nav.xhtml & OEBPS/toc.ncx
            writeTextEntry(
                "OEBPS/nav.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head><title>目录</title></head>
<body>
  <nav epub:type="toc" id="toc">
    <h1>目录</h1>
    <ol>
$navItems    </ol>
  </nav>
</body>
</html>"""
            )

            writeTextEntry(
                "OEBPS/toc.ncx",
                """<?xml version="1.0" encoding="UTF-8"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
  <head>
    <meta name="dtb:uid" content="$uid"/>
  </head>
  <docTitle><text>$safeTitle</text></docTitle>
  <navMap>
$ncxNavPoints  </navMap>
</ncx>"""
            )

            // 6. Chapter XHTML files
            chapters.forEachIndexed { idx, ch ->
                val num = idx + 1
                val fileName = String.format(Locale.US, "ch_%04d.xhtml", num)
                val chTitleEsc = escapeXml(ch.title.trim().ifBlank { "第 $num 章" })
                val bodyHtml = buildString {
                    appendLine("  <h1>$chTitleEsc</h1>")
                    ch.paragraphs.forEach { p ->
                        val cleaned = escapeXml(p.trim())
                        if (cleaned.isNotEmpty()) {
                            appendLine("  <p>$cleaned</p>")
                        }
                    }
                }
                writeTextEntry(
                    "OEBPS/$fileName",
                    """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xml:lang="zh-CN">
<head>
  <meta charset="UTF-8"/>
  <title>$chTitleEsc</title>
</head>
<body>
$bodyHtml</body>
</html>"""
                )
            }
        }
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length + 16)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> {
                    // Strip invalid XML 1.0 control characters
                    val code = ch.code
                    if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
