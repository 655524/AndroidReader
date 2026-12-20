package com.sakana.reader.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.sakana.reader.data.local.AnnotationEntity
import com.sakana.reader.data.local.BookCollectionCrossRef
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.BookSourceEntity
import com.sakana.reader.data.local.BookmarkEntity
import com.sakana.reader.data.local.CollectionEntity
import com.sakana.reader.data.local.DailyBookReadingEntity
import com.sakana.reader.data.local.DailyReadingEntity
import com.sakana.reader.data.local.PdfInkStrokeEntity
import com.sakana.reader.data.local.PreferencesRepository
import com.sakana.reader.data.local.ReaderDatabase
import com.sakana.reader.data.model.BookFormat
import com.sakana.reader.data.model.CustomFontItem
import com.sakana.reader.data.model.DayStreakStatus
import com.sakana.reader.data.model.resolveHighlightStyle
import com.sakana.reader.data.model.ReadingGoalSettings
import com.sakana.reader.data.model.ReadingStatsSummary
import com.sakana.reader.engine.BookSourceEngine
import com.sakana.reader.engine.EbookFormatConverter
import com.sakana.reader.engine.EpubChapterPayload
import com.sakana.reader.engine.EpubEngine
import com.sakana.reader.engine.OnlineBookDetail
import com.sakana.reader.engine.PdfEngine
import com.sakana.reader.engine.SampleBookGenerator
import com.sakana.reader.engine.SourceImportSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.UUID

class BookRepository(
    private val context: Context,
    private val db: ReaderDatabase,
    val prefs: PreferencesRepository,
) {
    private val bookDao = db.bookDao()
    private val collectionDao = db.collectionDao()
    private val annotationDao = db.annotationDao()
    private val pdfInkDao = db.pdfInkDao()
    private val statsDao = db.readingStatsDao()
    private val bookSourceDao = db.bookSourceDao()

    private val booksDir = File(context.filesDir, "books").apply { mkdirs() }
    private val epubCacheDir = File(context.filesDir, "epub_cache").apply { mkdirs() }
    private val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
    private val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }

    val allBooks: Flow<List<BookEntity>> = bookDao.observeAllBooks()
    val collections: Flow<List<CollectionEntity>> = collectionDao.observeCollections()
    val collectionCrossRefs: Flow<List<BookCollectionCrossRef>> = collectionDao.observeCrossRefs()
    val dailyReadings: Flow<List<DailyReadingEntity>> = statsDao.observeAllDailyReading()
    val dailyBookReadings: Flow<List<DailyBookReadingEntity>> = statsDao.observeAllDailyBookReading()
    val totalAnnotationCount: Flow<Int> = annotationDao.observeTotalAnnotationCount()
    val bookSources: Flow<List<BookSourceEntity>> = bookSourceDao.observeAllSources()

    val readingStatsSummary: Flow<ReadingStatsSummary> = combine(
        dailyReadings,
        prefs.goalSettings,
        allBooks,
    ) { days, goal, books ->
        computeStatsSummary(days, goal, books)
    }

    suspend fun ensureSystemCollections() = withContext(Dispatchers.IO) {
        val systemDefs = listOf(
            CollectionEntity(id = "sys_want_to_read", name = "想读", isSystem = true, systemKey = "WANT_TO_READ", createdAt = 1L),
            CollectionEntity(id = "sys_finished", name = "已读完", isSystem = true, systemKey = "FINISHED", createdAt = 2L),
            CollectionEntity(id = "sys_epub", name = "电子书", isSystem = true, systemKey = "EPUB", createdAt = 3L),
            CollectionEntity(id = "sys_pdf", name = "PDF", isSystem = true, systemKey = "PDF", createdAt = 4L),
        )
        systemDefs.forEach { collectionDao.insertCollection(it) }
    }

    fun observeBook(bookId: String): Flow<BookEntity?> = bookDao.observeBook(bookId)
    suspend fun getBook(bookId: String): BookEntity? = bookDao.getBookById(bookId)

    suspend fun importBookFromUri(uri: Uri): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = queryFileName(uri) ?: "未命名书籍"
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            val detectedExt = EbookFormatConverter.detectFormatExtension(displayName, mimeType)
                ?: throw IllegalArgumentException("仅支持导入 EPUB / TXT / MOBI / AZW3 / FB2 / PDF 格式文件")

            val bookId = UUID.randomUUID().toString()
            val isPdf = detectedExt == "pdf"
            val needsConvert = EbookFormatConverter.isConvertibleExtension(detectedExt)
            val destFile = File(booksDir, "$bookId.${if (isPdf) "pdf" else "epub"}")
            val tempSourceFile = if (needsConvert) File(booksDir, "$bookId.src.$detectedExt") else null

            try {
                val readTarget = tempSourceFile ?: destFile
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(readTarget).use { output ->
                        input.copyTo(output)
                    }
                } ?: error("无法读取所选文件")

                val resolvedDisplayName = if (needsConvert && tempSourceFile != null) {
                    val baseTitle = displayName.substringBeforeLast(".").trim().ifBlank { "未命名书籍" }
                    val converted = EbookFormatConverter.convertFileToEpubPayloads(tempSourceFile, detectedExt, baseTitle)
                    EpubEngine.buildEpubFromChapters(
                        outputFile = destFile,
                        title = converted.title,
                        author = converted.author,
                        description = converted.description,
                        coverBytes = converted.coverBytes,
                        chapters = converted.chapters,
                    )
                    runCatching { tempSourceFile.delete() }
                    "${converted.title}.epub"
                } else {
                    displayName
                }

                importLocalBookFile(
                    localFile = destFile,
                    bookId = bookId,
                    originalDisplayName = resolvedDisplayName,
                    format = if (isPdf) BookFormat.PDF else BookFormat.EPUB,
                )
            } catch (t: Throwable) {
                // Clean up partial files on failed import so no orphan garbage remains on storage
                runCatching { tempSourceFile?.delete() }
                runCatching { destFile.delete() }
                runCatching { File(epubCacheDir, bookId).deleteRecursively() }
                runCatching { File(coversDir, "$bookId.jpg").delete() }
                throw t
            }
        }
    }

    suspend fun importBuiltInGuideBook(): Result<BookEntity> =
        ensureBuiltInTutorialBook(resetToStart = false)

    suspend fun ensureAllFormatSampleBooks(forceRecreate: Boolean = false): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            // 1. EPUB sample (existing tutorial guide)
            if (ensureBuiltInTutorialBook(resetToStart = false).isSuccess) count++

            data class SampleSpec(
                val id: String,
                val ext: String,
                val fallbackTitle: String,
                val generator: (File) -> Unit,
            )

            val specs = listOf(
                SampleSpec("sample_fmt_txt", "txt", "TXT 示例：中英文混排测试") { SampleBookGenerator.writeSampleTxt(it) },
                SampleSpec("sample_fmt_fb2", "fb2", "FB2 示例：中英文混排测试") { SampleBookGenerator.writeSampleFb2(it) },
                SampleSpec("sample_fmt_mobi", "mobi", "MOBI 示例：PalmDB 精排测试") { SampleBookGenerator.writeSampleMobi(it) },
                SampleSpec("sample_fmt_azw3", "azw3", "AZW3 示例：KF8 精排测试") { SampleBookGenerator.writeSampleAzw3(it) },
                SampleSpec("sample_fmt_pdf", "pdf", "PDF 示例：切白边与重排测试") { SampleBookGenerator.writeSamplePdf(it) },
            )

            for (spec in specs) {
                val existing = bookDao.getBookById(spec.id)
                if (!forceRecreate && existing != null && File(existing.filePath).exists()) {
                    count++
                    continue
                }
                if (spec.ext == "pdf") {
                    val destPdf = File(booksDir, "${spec.id}.pdf")
                    spec.generator(destPdf)
                    importLocalBookFile(
                        localFile = destPdf,
                        bookId = spec.id,
                        originalDisplayName = "${spec.fallbackTitle}.pdf",
                        format = BookFormat.PDF,
                    )
                    count++
                } else {
                    val srcFile = File(booksDir, "${spec.id}.src.${spec.ext}")
                    val destEpub = File(booksDir, "${spec.id}.epub")
                    try {
                        runCatching { File(epubCacheDir, spec.id).deleteRecursively() }
                        spec.generator(srcFile)
                        val converted = EbookFormatConverter.convertFileToEpubPayloads(srcFile, spec.ext, spec.fallbackTitle)
                        EpubEngine.buildEpubFromChapters(
                            outputFile = destEpub,
                            title = converted.title,
                            author = converted.author,
                            description = converted.description,
                            coverBytes = converted.coverBytes,
                            chapters = converted.chapters,
                        )
                        runCatching { srcFile.delete() }
                        importLocalBookFile(
                            localFile = destEpub,
                            bookId = spec.id,
                            originalDisplayName = "${converted.title}.epub",
                            format = BookFormat.EPUB,
                        )
                        count++
                    } catch (_: Throwable) {
                        runCatching { srcFile.delete() }
                        runCatching { destEpub.delete() }
                    }
                }
            }
            count
        }
    }

    suspend fun ensureBuiltInTutorialBook(resetToStart: Boolean = false): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = bookDao.getBookById(BUILTIN_TUTORIAL_BOOK_ID)
            if (existing != null && File(existing.filePath).exists() && File(existing.extractDirPath).exists()) {
                if (resetToStart) {
                    val resetBook = existing.copy(
                        currentChapterIndex = 0,
                        currentPage = 0,
                        scrollFraction = 0f,
                        progressPercent = 0,
                        lastOpenedAt = System.currentTimeMillis(),
                    )
                    bookDao.updateBook(resetBook)
                    return@runCatching resetBook
                }
                return@runCatching existing
            }
            val bookId = BUILTIN_TUTORIAL_BOOK_ID
            val destFile = File(booksDir, "$bookId.epub")
            runCatching { File(epubCacheDir, bookId).deleteRecursively() }
            EpubEngine.createBuiltInGuideEpub(destFile)
            importLocalBookFile(
                localFile = destFile,
                bookId = bookId,
                originalDisplayName = "静读之道：图书交互上手指南.epub",
                format = BookFormat.EPUB,
            )
        }
    }

    private suspend fun importLocalBookFile(
        localFile: File,
        bookId: String,
        originalDisplayName: String,
        format: BookFormat,
    ): BookEntity {
        val cleanName = originalDisplayName
            .removeSuffix(".epub").removeSuffix(".EPUB")
            .removeSuffix(".pdf").removeSuffix(".PDF")
            .trim()
            .ifBlank { "未命名书籍" }

        val coverFile = File(coversDir, "$bookId.jpg")
        val maxOrder = bookDao.getMaxManualOrder()

        val entity = when (format) {
            BookFormat.EPUB -> {
                val extractDir = File(epubCacheDir, bookId)
                val parsed = EpubEngine.extractAndParse(localFile, extractDir, coverFile)
                BookEntity(
                    id = bookId,
                    title = parsed.metadata.title.ifBlank { cleanName },
                    author = parsed.metadata.author,
                    format = BookFormat.EPUB.name,
                    epubLayoutMode = parsed.metadata.layoutMode.name,
                    filePath = localFile.absolutePath,
                    extractDirPath = extractDir.absolutePath,
                    coverPath = parsed.coverPath,
                    dominantColorArgb = parsed.dominantColorArgb,
                    seriesName = parsed.metadata.seriesName,
                    seriesIndex = parsed.metadata.seriesIndex,
                    totalPages = parsed.metadata.totalEstimatedPages,
                    manualSortOrder = maxOrder + 1,
                    fileSizeBytes = localFile.length(),
                )
            }
            BookFormat.PDF -> {
                val pdfInfo = PdfEngine.inspectAndExtractCover(localFile, coverFile)
                BookEntity(
                    id = bookId,
                    title = cleanName,
                    author = "PDF 文档",
                    format = BookFormat.PDF.name,
                    filePath = localFile.absolutePath,
                    coverPath = pdfInfo.coverPath,
                    dominantColorArgb = pdfInfo.dominantColorArgb,
                    totalPages = pdfInfo.pageCount,
                    manualSortOrder = maxOrder + 1,
                    fileSizeBytes = localFile.length(),
                )
            }
        }

        bookDao.insertBook(entity)
        return entity
    }

    suspend fun importCustomFont(uri: Uri): Result<CustomFontItem> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = queryFileName(uri) ?: "custom_font_${System.currentTimeMillis()}.ttf"
            val lower = fileName.lowercase()
            require(lower.endsWith(".ttf") || lower.endsWith(".otf") || lower.endsWith(".woff2")) {
                "请选择 TTF / OTF / WOFF2 字体文件"
            }
            val id = "custom_${UUID.randomUUID().toString().take(8)}"
            val ext = fileName.substringAfterLast(".", "ttf")
            val dest = File(fontsDir, "$id.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: error("无法读取字体文件")

            val item = CustomFontItem(
                id = id,
                name = fileName.substringBeforeLast("."),
                filePath = dest.absolutePath,
            )
            prefs.addCustomFont(item)
            item
        }
    }

    suspend fun deleteCustomFont(font: CustomFontItem) = withContext(Dispatchers.IO) {
        runCatching { File(font.filePath).delete() }
        prefs.removeCustomFont(font.id)
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        bookDao.deleteBook(book)
        if (book.extractDirPath.isNotBlank()) {
            EpubEngine.evictBookCaches(book.extractDirPath)
        }
        runCatching { File(book.filePath).delete() }
        if (book.extractDirPath.isNotBlank()) {
            runCatching { File(book.extractDirPath).deleteRecursively() }
        }
        book.coverPath?.let { runCatching { File(it).delete() } }
    }

    suspend fun deleteBooks(books: List<BookEntity>) = withContext(Dispatchers.IO) {
        books.forEach { deleteBook(it) }
    }

    suspend fun updateReadingProgress(
        bookId: String,
        chapterIndex: Int,
        pageIndex: Int,
        scrollFraction: Float,
        progressPercent: Int,
    ) = withContext(Dispatchers.IO) {
        val clamped = progressPercent.coerceIn(0, 100)
        bookDao.updateReadingProgress(
            bookId = bookId,
            chapterIndex = chapterIndex,
            pageIndex = pageIndex,
            scrollFraction = scrollFraction,
            progressPercent = clamped,
            timestamp = System.currentTimeMillis(),
        )
        if (clamped >= 99) {
            val current = bookDao.getBookById(bookId)
            if (current != null && !current.isFinished) {
                bookDao.updateFinishedState(
                    bookId = bookId,
                    isFinished = true,
                    finishedYear = LocalDate.now().year,
                    finishedAt = System.currentTimeMillis(),
                )
            }
        }
    }

    suspend fun setBookFinished(bookId: String, finished: Boolean) = withContext(Dispatchers.IO) {
        bookDao.updateFinishedState(
            bookId = bookId,
            isFinished = finished,
            finishedYear = if (finished) LocalDate.now().year else null,
            finishedAt = if (finished) System.currentTimeMillis() else null,
        )
    }

    suspend fun setBookWantToRead(bookId: String, wantToRead: Boolean) = withContext(Dispatchers.IO) {
        bookDao.updateWantToRead(bookId, wantToRead)
    }

    suspend fun updateBookMetadata(bookId: String, title: String, author: String) = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return@withContext
        val cleanAuthor = author.trim().ifBlank { "未知作者" }
        bookDao.updateBookMetadata(bookId, cleanTitle, cleanAuthor)
    }

    suspend fun updateManualOrder(orderedBooks: List<BookEntity>) = withContext(Dispatchers.IO) {
        val updated = orderedBooks.mapIndexed { idx, book -> book.copy(manualSortOrder = idx) }
        bookDao.updateBooks(updated)
    }

    suspend fun createCollection(name: String) = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return@withContext
        collectionDao.insertCollection(
            CollectionEntity(
                id = "col_${UUID.randomUUID()}",
                name = trimmed,
                isSystem = false,
            )
        )
    }

    suspend fun renameCollection(collection: CollectionEntity, newName: String) = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (collection.isSystem || trimmed.isBlank()) return@withContext
        collectionDao.updateCollection(collection.copy(name = trimmed))
    }

    suspend fun deleteCollection(collectionId: String) = withContext(Dispatchers.IO) {
        collectionDao.deleteCustomCollection(collectionId)
    }

    suspend fun toggleBookInCollection(bookId: String, collectionId: String, add: Boolean) = withContext(Dispatchers.IO) {
        val ref = BookCollectionCrossRef(bookId, collectionId)
        if (add) collectionDao.addBookToCollection(ref) else collectionDao.removeBookFromCollection(ref)
    }

    // Annotations & Bookmarks
    fun observeAnnotations(bookId: String): Flow<List<AnnotationEntity>> =
        annotationDao.observeAnnotationsForBook(bookId)

    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>> =
        annotationDao.observeBookmarksForBook(bookId)

    suspend fun saveAnnotation(annotation: AnnotationEntity) = withContext(Dispatchers.IO) {
        annotationDao.upsertAnnotation(annotation)
    }

    suspend fun deleteAnnotation(id: String) = withContext(Dispatchers.IO) {
        annotationDao.deleteAnnotation(id)
    }

    suspend fun insertBookmark(bookmark: BookmarkEntity) = withContext(Dispatchers.IO) {
        annotationDao.insertBookmark(bookmark)
    }

    suspend fun deleteBookmark(id: String) = withContext(Dispatchers.IO) {
        annotationDao.deleteBookmark(id)
    }

    suspend fun deleteBookmarkAt(bookId: String, chapterIndex: Int, pageIndex: Int) = withContext(Dispatchers.IO) {
        annotationDao.deleteBookmarkAtLocation(bookId, chapterIndex, pageIndex)
    }

    // PDF Ink
    fun observePdfStrokes(bookId: String): Flow<List<PdfInkStrokeEntity>> =
        pdfInkDao.observeStrokesForBook(bookId)

    suspend fun getPdfStrokesOnce(bookId: String): List<PdfInkStrokeEntity> =
        withContext(Dispatchers.IO) { pdfInkDao.getStrokesForBookOnce(bookId) }

    suspend fun getAnnotationsOnce(bookId: String): List<AnnotationEntity> =
        withContext(Dispatchers.IO) { annotationDao.getAnnotationsForBookOnce(bookId) }

    suspend fun addPdfStroke(stroke: PdfInkStrokeEntity) = withContext(Dispatchers.IO) {
        pdfInkDao.insertStroke(stroke)
    }

    suspend fun deletePdfStroke(id: String) = withContext(Dispatchers.IO) {
        pdfInkDao.deleteStroke(id)
    }

    suspend fun clearPdfStrokesOnPage(bookId: String, pageIndex: Int) = withContext(Dispatchers.IO) {
        pdfInkDao.clearStrokesOnPage(bookId, pageIndex)
    }

    suspend fun formatAnnotationsAsMarkdown(book: BookEntity): String = withContext(Dispatchers.IO) {
        val anns = annotationDao.getAnnotationsForBookOnce(book.id)
        val customColors = prefs.readerSettings.first().customHighlightColors
        buildString {
            appendLine("# ${book.title}")
            appendLine("作者：${book.author}")
            appendLine()
            if (anns.isEmpty()) {
                appendLine("暂无批注与高亮。")
            } else {
                anns.groupBy { it.chapterTitle.ifBlank { "第 ${it.pageIndex + 1} 页" } }.forEach { (section, list) ->
                    appendLine("## $section")
                    appendLine()
                    list.forEach { a ->
                        val colorLabel = resolveHighlightStyle(a.colorName, customColors).displayName
                        appendLine("> ${a.selectedText}")
                        appendLine("- 标记：$colorLabel")
                        if (a.noteText.isNotBlank()) {
                            appendLine("- 笔记：${a.noteText}")
                        }
                        appendLine()
                    }
                }
            }
        }
    }

    /**
     * Records active reading seconds (globally and per-book) and returns true if the user JUST crossed today's daily goal.
     */
    suspend fun recordReadingSeconds(
        deltaSeconds: Int,
        bookId: String? = null,
        bookTitle: String? = null,
        coverColorArgb: Int = 0xFF3A4A5E.toInt(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (deltaSeconds <= 0) return@withContext false
        val todayKey = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val goalMinutes = prefs.goalSettings.first().dailyGoalMinutes
        val goalSeconds = goalMinutes * 60

        val existing = statsDao.getDay(todayKey)
        val prevSeconds = existing?.secondsRead ?: 0
        val prevWords = existing?.wordsRead ?: 0
        val wasMet = existing?.goalMet == true
        val nextSeconds = prevSeconds + deltaSeconds
        val nowMet = nextSeconds >= goalSeconds

        statsDao.upsertDay(
            DailyReadingEntity(
                dateKey = todayKey,
                secondsRead = nextSeconds,
                wordsRead = prevWords,
                goalMinutesAtDay = goalMinutes,
                goalMet = nowMet,
            )
        )

        if (!bookId.isNullOrBlank()) {
            val existingBook = statsDao.getDailyBook(todayKey, bookId)
            val resolvedTitle = bookTitle?.takeIf { it.isNotBlank() } ?: existingBook?.bookTitle ?: "图书"
            statsDao.upsertDailyBook(
                DailyBookReadingEntity(
                    dateKey = todayKey,
                    bookId = bookId,
                    bookTitle = resolvedTitle,
                    coverColorArgb = if (coverColorArgb != 0) coverColorArgb else (existingBook?.coverColorArgb ?: 0xFF3A4A5E.toInt()),
                    secondsRead = (existingBook?.secondsRead ?: 0) + deltaSeconds,
                    wordsRead = existingBook?.wordsRead ?: 0,
                    lastUpdatedAt = System.currentTimeMillis(),
                )
            )
        }
        !wasMet && nowMet
    }

    /**
     * Records newly read character/word counts for today (both daily aggregate & per-book log).
     */
    suspend fun recordReadingWords(
        deltaWords: Int,
        bookId: String,
        bookTitle: String,
        coverColorArgb: Int = 0xFF3A4A5E.toInt(),
    ) = withContext(Dispatchers.IO) {
        val clamped = deltaWords.coerceIn(0, 20_000)
        if (clamped <= 0) return@withContext
        val todayKey = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val goalMinutes = prefs.goalSettings.first().dailyGoalMinutes
        val existing = statsDao.getDay(todayKey)
        statsDao.upsertDay(
            DailyReadingEntity(
                dateKey = todayKey,
                secondsRead = existing?.secondsRead ?: 0,
                wordsRead = (existing?.wordsRead ?: 0) + clamped,
                goalMinutesAtDay = existing?.goalMinutesAtDay ?: goalMinutes,
                goalMet = existing?.goalMet ?: false,
            )
        )
        val existingBook = statsDao.getDailyBook(todayKey, bookId)
        statsDao.upsertDailyBook(
            DailyBookReadingEntity(
                dateKey = todayKey,
                bookId = bookId,
                bookTitle = bookTitle.ifBlank { existingBook?.bookTitle ?: "图书" },
                coverColorArgb = if (coverColorArgb != 0) coverColorArgb else (existingBook?.coverColorArgb ?: 0xFF3A4A5E.toInt()),
                secondsRead = existingBook?.secondsRead ?: 0,
                wordsRead = (existingBook?.wordsRead ?: 0) + clamped,
                lastUpdatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun resetTodayReadingTime() = withContext(Dispatchers.IO) {
        val todayKey = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val goalMinutes = prefs.goalSettings.first().dailyGoalMinutes
        statsDao.upsertDay(
            DailyReadingEntity(
                dateKey = todayKey,
                secondsRead = 0,
                wordsRead = 0,
                goalMinutesAtDay = goalMinutes,
                goalMet = false,
            )
        )
        statsDao.clearDailyBooksForDay(todayKey)
    }

    private fun computeStatsSummary(
        days: List<DailyReadingEntity>,
        goal: ReadingGoalSettings,
        books: List<BookEntity>,
    ): ReadingStatsSummary {
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val today = LocalDate.now()
        val todayKey = today.format(fmt)
        val dayMap = days.associateBy { it.dateKey }
        val goalSeconds = goal.dailyGoalMinutes * 60

        val todaySeconds = dayMap[todayKey]?.secondsRead ?: 0

        // Sunday .. Saturday for current week (matches Screenshot 1: 周日 周一 周二 周三 周四 周五 周六)
        val sunday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val labels = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        val weekDays = (0..6).map { offset ->
            val date = sunday.plusDays(offset.toLong())
            val key = date.format(fmt)
            val entry = dayMap[key]
            val secs = entry?.secondsRead ?: 0
            val met = if (key == todayKey) {
                secs >= goalSeconds
            } else {
                entry?.goalMet == true || secs >= (entry?.goalMinutesAtDay ?: goal.dailyGoalMinutes) * 60
            }
            DayStreakStatus(
                dateKey = key,
                dayLabel = labels[offset],
                isToday = date == today,
                isFuture = date.isAfter(today),
                goalMet = met,
                secondsRead = secs,
            )
        }

        // Compute current & longest streaks
        val metDates = days
            .filter { d ->
                if (d.dateKey == todayKey) d.secondsRead >= goalSeconds
                else d.goalMet || d.secondsRead >= d.goalMinutesAtDay * 60
            }
            .mapNotNull { runCatching { LocalDate.parse(it.dateKey, fmt) }.getOrNull() }
            .toSortedSet()

        var currentStreak = 0
        var cursor = if (metDates.contains(today)) today else today.minusDays(1)
        while (metDates.contains(cursor)) {
            currentStreak++
            cursor = cursor.minusDays(1)
        }

        var longestStreak = 0
        var run = 0
        var prevDate: LocalDate? = null
        for (d in metDates) {
            if (prevDate != null && prevDate.plusDays(1) == d) {
                run++
            } else {
                run = 1
            }
            if (run > longestStreak) longestStreak = run
            prevDate = d
        }

        val currentYear = today.year
        val finishedThisYear = books.count { it.isFinished && (it.finishedYear == currentYear || it.finishedYear == null) }

        return ReadingStatsSummary(
            todaySeconds = todaySeconds,
            dailyGoalMinutes = goal.dailyGoalMinutes,
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            weekDays = weekDays,
            yearlyBookGoal = goal.yearlyBookGoal,
            finishedBooksThisYearCount = finishedThisYear,
        )
    }

    // =========================================================================
    // Book Sources (Legado JSON Import + Chapter Caching -> Standard EPUB3)
    // =========================================================================

    suspend fun getBookSource(url: String): BookSourceEntity? = withContext(Dispatchers.IO) {
        bookSourceDao.getSourceByUrl(url)
    }

    suspend fun getEnabledTextBookSources(): List<BookSourceEntity> = withContext(Dispatchers.IO) {
        bookSourceDao.getEnabledTextSourcesOnce()
    }

    suspend fun importBookSourcesFromUrl(url: String): Result<SourceImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val (sources, summary) = BookSourceEngine.fetchSourcesFromUrl(url)
            bookSourceDao.upsertSources(sources)
            summary
        }
    }

    suspend fun importBookSourcesFromRawJson(rawJson: String): Result<SourceImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val (sources, summary) = BookSourceEngine.parseSourcesJson(rawJson)
            bookSourceDao.upsertSources(sources)
            summary
        }
    }

    suspend fun importBookSourcesFromUri(uri: Uri): Result<SourceImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { ins ->
                ins.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("无法读取所选书源文件")
            val (sources, summary) = BookSourceEngine.parseSourcesJson(raw)
            bookSourceDao.upsertSources(sources)
            summary
        }
    }

    suspend fun setBookSourceEnabled(url: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        bookSourceDao.setEnabled(url, enabled)
    }

    suspend fun setAllBookSourcesEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        bookSourceDao.setAllEnabled(enabled)
    }

    suspend fun disableJsBookSources(): Int = withContext(Dispatchers.IO) {
        val all = bookSourceDao.getEnabledTextSourcesOnce()
        var count = 0
        all.filter { it.hasJsRules }.forEach {
            bookSourceDao.setEnabled(it.bookSourceUrl, false)
            count++
        }
        count
    }

    suspend fun deleteBookSource(url: String) = withContext(Dispatchers.IO) {
        bookSourceDao.deleteSource(url)
    }

    suspend fun deleteJsBookSources() = withContext(Dispatchers.IO) {
        bookSourceDao.deleteJsSources()
    }

    suspend fun deleteAllBookSources() = withContext(Dispatchers.IO) {
        bookSourceDao.deleteAllSources()
    }

    /**
     * Downloads selected chapters concurrently with polite throttling, packages them + cover into a
     * standard EPUB3 archive, and imports it into the local offline library.
     */
    suspend fun cacheAndPackageBookToEpub(
        source: BookSourceEntity,
        detail: OnlineBookDetail,
        startIndex: Int,
        endIndex: Int,
        onProgress: (completed: Int, total: Int, currentTitle: String) -> Unit,
    ): Result<BookEntity> = withContext(Dispatchers.IO) {
        val bookId = UUID.randomUUID().toString()
        val destFile = File(booksDir, "$bookId.epub")
        try {
            val safeStart = startIndex.coerceIn(0, (detail.chapters.size - 1).coerceAtLeast(0))
            val safeEnd = endIndex.coerceIn(safeStart, (detail.chapters.size - 1).coerceAtLeast(safeStart))
            val targetChapters = detail.chapters.subList(safeStart, safeEnd + 1)
            require(targetChapters.isNotEmpty()) { "没有可缓存的章节" }

            val total = targetChapters.size
            val completedCount = AtomicInteger(0)
            val payloads = arrayOfNulls<EpubChapterPayload>(total)
            val sem = Semaphore(4)

            val coverBytes = coroutineScope {
                val coverDeferred = async {
                    BookSourceEngine.downloadCoverBytes(detail.coverUrl, source)
                }
                val chapterJobs = targetChapters.mapIndexed { pos, ch ->
                    async {
                        sem.withPermit {
                            val payload = BookSourceEngine.fetchChapterContent(source, ch)
                            payloads[pos] = payload
                            val done = completedCount.incrementAndGet()
                            onProgress(done, total, ch.title)
                            delay(65L)
                        }
                    }
                }
                chapterJobs.awaitAll()
                coverDeferred.await()
            }

            val orderedChapters = payloads.mapIndexed { idx, p ->
                p ?: EpubChapterPayload(targetChapters[idx].title, listOf("（本章下载失败）"))
            }

            onProgress(total, total, "正在打包 EPUB 电子书…")
            EpubEngine.buildEpubFromChapters(
                outputFile = destFile,
                title = detail.name,
                author = detail.author,
                description = detail.intro,
                coverBytes = coverBytes,
                chapters = orderedChapters,
            )

            val entity = importLocalBookFile(
                localFile = destFile,
                bookId = bookId,
                originalDisplayName = "${detail.name}.epub",
                format = BookFormat.EPUB,
            )
            Result.success(entity)
        } catch (ce: CancellationException) {
            runCatching { destFile.delete() }
            runCatching { File(epubCacheDir, bookId).deleteRecursively() }
            runCatching { File(coversDir, "$bookId.jpg").delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { destFile.delete() }
            runCatching { File(epubCacheDir, bookId).deleteRecursively() }
            runCatching { File(coversDir, "$bookId.jpg").delete() }
            Result.failure(t)
        }
    }

    private fun queryFileName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast("/")
    }

    companion object {
        const val BUILTIN_TUTORIAL_BOOK_ID = "guide_builtin_tutorial"
    }
}
