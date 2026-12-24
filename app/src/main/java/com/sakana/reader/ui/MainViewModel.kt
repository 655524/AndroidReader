package com.sakana.reader.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sakana.reader.ReaderApplication
import com.sakana.reader.data.local.BookCollectionCrossRef
import com.sakana.reader.data.local.BookEntity
import com.sakana.reader.data.local.BookSourceEntity
import com.sakana.reader.data.local.CollectionEntity
import com.sakana.reader.data.local.DailyBookReadingEntity
import com.sakana.reader.data.local.DailyReadingEntity
import com.sakana.reader.data.model.AppearanceMode
import com.sakana.reader.data.model.BookFormat
import com.sakana.reader.data.model.CustomFontItem
import com.sakana.reader.data.model.LibraryFilter
import com.sakana.reader.data.model.LibrarySortMode
import com.sakana.reader.data.model.LibraryViewMode
import com.sakana.reader.data.model.ReaderSettings
import com.sakana.reader.data.model.ReadingStatsSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ReaderApplication
    val repo = app.bookRepository
    val prefs = app.preferencesRepository

    init {
        viewModelScope.launch {
            runCatching { prefs.migrateDefaultPageTurnIfNeeded() }
            runCatching {
                val done = prefs.onboardingCompleted.first()
                val existingBooks = repo.allBooks.first()
                if (!done && existingBooks.isEmpty()) {
                    repo.ensureBuiltInTutorialBook(resetToStart = false)
                }
            }
        }
    }

    val allBooks: StateFlow<List<BookEntity>> = repo.allBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collections: StateFlow<List<CollectionEntity>> = repo.collections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collectionCrossRefs: StateFlow<List<BookCollectionCrossRef>> = repo.collectionCrossRefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statsSummary: StateFlow<ReadingStatsSummary> = repo.readingStatsSummary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReadingStatsSummary())

    val dailyReadings: StateFlow<List<DailyReadingEntity>> = repo.dailyReadings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyBookReadings: StateFlow<List<DailyBookReadingEntity>> = repo.dailyBookReadings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalAnnotationCount: StateFlow<Int> = repo.totalAnnotationCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val bookSources: StateFlow<List<BookSourceEntity>> = repo.bookSources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val readerSettings: StateFlow<ReaderSettings> = prefs.readerSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderSettings())

    val libraryViewMode: StateFlow<LibraryViewMode> = prefs.libraryViewMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryViewMode.LIST)

    val librarySortMode: StateFlow<LibrarySortMode> = prefs.librarySortMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibrarySortMode.MANUAL)

    val groupSeries: StateFlow<Boolean> = prefs.groupSeriesInLibrary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val appThemeMode: StateFlow<AppearanceMode> = prefs.appThemeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppearanceMode.SYSTEM)

    val reduceTransparency: StateFlow<Boolean> = prefs.reduceTransparency
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val highContrast: StateFlow<Boolean> = prefs.highContrast
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val customFonts: StateFlow<List<CustomFontItem>> = prefs.customFonts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val onboardingCompleted: StateFlow<Boolean?> = prefs.onboardingCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun completeOnboarding() {
        viewModelScope.launch { prefs.setOnboardingCompleted(true) }
    }

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    val selectedFilter: StateFlow<LibraryFilter> = _selectedFilter.asStateFlow()

    private val _selectedCollectionId = MutableStateFlow<String?>(null)
    val selectedCollectionId: StateFlow<String?> = _selectedCollectionId.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val filteredSortedBooks: StateFlow<List<BookEntity>> = combine(
        allBooks,
        collectionCrossRefs,
        selectedFilter,
        selectedCollectionId,
        librarySortMode,
    ) { books, refs, filter, colId, sortMode ->
        val colFiltered = if (colId == null) {
            books
        } else {
            when (colId) {
                "sys_want_to_read" -> books.filter { it.isWantToRead }
                "sys_finished" -> books.filter { it.isFinished }
                "sys_epub" -> books.filter { it.format == BookFormat.EPUB.name }
                "sys_pdf" -> books.filter { it.format == BookFormat.PDF.name }
                else -> {
                    val bookIds = refs.filter { it.collectionId == colId }.map { it.bookId }.toSet()
                    books.filter { it.id in bookIds }
                }
            }
        }

        val typeFiltered = when (filter) {
            LibraryFilter.ALL -> colFiltered
            LibraryFilter.EPUB -> colFiltered.filter { it.format == BookFormat.EPUB.name }
            LibraryFilter.PDF -> colFiltered.filter { it.format == BookFormat.PDF.name }
            LibraryFilter.FINISHED -> colFiltered.filter { it.isFinished }
            LibraryFilter.DOWNLOADED -> colFiltered // All books are offline local files
        }

        when (sortMode) {
            LibrarySortMode.RECENT -> typeFiltered.sortedByDescending { maxOf(it.lastOpenedAt, it.addedAt) }
            LibrarySortMode.TITLE -> typeFiltered.sortedBy { it.title.lowercase() }
            LibrarySortMode.AUTHOR -> typeFiltered.sortedBy { it.author.lowercase() }
            LibrarySortMode.MANUAL -> typeFiltered.sortedWith(
                compareBy<BookEntity> { it.manualSortOrder }.thenByDescending { it.addedAt }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun selectCollection(collectionId: String?) {
        _selectedCollectionId.value = collectionId
    }

    fun setViewMode(mode: LibraryViewMode) {
        viewModelScope.launch { prefs.setLibraryViewMode(mode) }
    }

    fun setSortMode(mode: LibrarySortMode) {
        viewModelScope.launch { prefs.setLibrarySortMode(mode) }
    }

    fun setGroupSeries(enabled: Boolean) {
        viewModelScope.launch { prefs.setGroupSeriesInLibrary(enabled) }
    }

    fun setAppThemeMode(mode: AppearanceMode) {
        viewModelScope.launch { prefs.setAppThemeMode(mode) }
    }

    fun setReduceTransparency(enabled: Boolean) {
        viewModelScope.launch { prefs.setReduceTransparency(enabled) }
    }

    fun setHighContrast(enabled: Boolean) {
        viewModelScope.launch { prefs.setHighContrast(enabled) }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch { prefs.setDailyGoalMinutes(minutes) }
    }

    fun resetTodayReadingTime() {
        viewModelScope.launch {
            repo.resetTodayReadingTime()
            _toastMessage.value = "已重置今日阅读计时"
        }
    }

    fun setYearlyBookGoal(count: Int) {
        viewModelScope.launch { prefs.setYearlyBookGoal(count) }
    }

    fun importBooks(uris: List<Uri>, onImportedFirst: ((BookEntity) -> Unit)? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            var successCount = 0
            var firstBook: BookEntity? = null
            var lastError: String? = null
            for (uri in uris) {
                val res = repo.importBookFromUri(uri)
                res.onSuccess { book ->
                    successCount++
                    if (firstBook == null) firstBook = book
                }.onFailure { e ->
                    lastError = e.message
                }
            }
            _isImporting.value = false
            if (successCount > 0) {
                _toastMessage.value = if (successCount == 1) {
                    "已导入《${firstBook?.title}》"
                } else {
                    "已成功导入 $successCount 本图书"
                }
                firstBook?.let { onImportedFirst?.invoke(it) }
            } else {
                _toastMessage.value = lastError ?: "导入失败，请确认文件为 EPUB 或 PDF 格式"
            }
        }
    }

    fun importGuideSampleBook() {
        viewModelScope.launch {
            _isImporting.value = true
            repo.ensureAllFormatSampleBooks(forceRecreate = true)
                .onSuccess { n -> _toastMessage.value = "已生成全部 $n 本多格式测试样书（EPUB/TXT/FB2/MOBI/AZW3/PDF）" }
                .onFailure { _toastMessage.value = "生成样书失败：${it.message}" }
            _isImporting.value = false
        }
    }

    fun openTutorialBook(resetToStart: Boolean = true, onReady: (BookEntity) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            val res = repo.ensureBuiltInTutorialBook(resetToStart = resetToStart)
            _isImporting.value = false
            res.onSuccess { book ->
                onReady(book)
            }.onFailure { err ->
                _toastMessage.value = "打开教程书失败：${err.message}"
            }
        }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            repo.importCustomFont(uri)
                .onSuccess { _toastMessage.value = "已导入字体「${it.name}」" }
                .onFailure { _toastMessage.value = it.message ?: "导入字体失败" }
        }
    }

    fun deleteCustomFont(font: CustomFontItem) {
        viewModelScope.launch {
            repo.deleteCustomFont(font)
            _toastMessage.value = "已移除字体「${font.name}」"
        }
    }

    fun toggleWantToRead(book: BookEntity) {
        viewModelScope.launch {
            val next = !book.isWantToRead
            repo.setBookWantToRead(book.id, next)
            _toastMessage.value = if (next) "已加入「想读」" else "已移出「想读」"
        }
    }

    fun toggleFinished(book: BookEntity) {
        viewModelScope.launch {
            val next = !book.isFinished
            repo.setBookFinished(book.id, next)
            _toastMessage.value = if (next) "已标记为「已读完」" else "已取消已读完标记"
        }
    }

    fun updateBookMetadata(bookId: String, title: String, author: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        viewModelScope.launch {
            repo.updateBookMetadata(bookId, cleanTitle, author)
            _toastMessage.value = "已更新书名与作者"
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            repo.deleteBook(book)
            _toastMessage.value = "已删除《${book.title}》"
        }
    }

    fun deleteBooks(books: List<BookEntity>) {
        viewModelScope.launch {
            repo.deleteBooks(books)
            _toastMessage.value = "已删除 ${books.size} 本图书"
        }
    }

    fun createCollection(name: String) {
        viewModelScope.launch {
            repo.createCollection(name)
            _toastMessage.value = "已创建合集「$name」"
        }
    }

    fun renameCollection(collection: CollectionEntity, newName: String) {
        viewModelScope.launch {
            repo.renameCollection(collection, newName)
        }
    }

    fun deleteCollection(collectionId: String) {
        viewModelScope.launch {
            if (_selectedCollectionId.value == collectionId) {
                _selectedCollectionId.value = null
            }
            repo.deleteCollection(collectionId)
            _toastMessage.value = "已删除合集"
        }
    }

    fun toggleBookInCollection(bookId: String, collectionId: String, add: Boolean) {
        viewModelScope.launch {
            repo.toggleBookInCollection(bookId, collectionId, add)
        }
    }

    fun reorderManualBooks(fromIndex: Int, toIndex: Int) {
        val current = filteredSortedBooks.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        commitManualBookOrder(current.map { it.id })
    }

    fun commitManualBookOrder(orderedVisibleIds: List<String>) {
        if (orderedVisibleIds.size < 2) return
        val allCurrent = allBooks.value.sortedWith(
            compareBy<BookEntity> { it.manualSortOrder }.thenByDescending { it.addedAt }
        )
        val byId = allCurrent.associateBy { it.id }
        val validVisible = orderedVisibleIds.mapNotNull { byId[it] }
        if (validVisible.size < 2) return

        val visibleIdSet = validVisible.map { it.id }.toSet()
        val merged = if (visibleIdSet.size == allCurrent.size) {
            validVisible
        } else {
            val iter = validVisible.iterator()
            allCurrent.map { book ->
                if (book.id in visibleIdSet && iter.hasNext()) iter.next() else book
            }
        }
        viewModelScope.launch {
            prefs.setLibrarySortMode(LibrarySortMode.MANUAL)
            repo.updateManualOrder(merged)
        }
    }

    fun importBookSourcesFromUrl(url: String, onDone: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repo.importBookSourcesFromUrl(url)
            res.onSuccess { s ->
                val msg = buildString {
                    append("成功导入 ${s.savedCount} 条书源")
                    if (s.nativeReadyCount > 0) append("（${s.nativeReadyCount} 条纯原生可用")
                    if (s.jsTaggedCount > 0) append(if (s.nativeReadyCount > 0) "，${s.jsTaggedCount} 条含 JS" else "（${s.jsTaggedCount} 条含 JS")
                    if (s.nativeReadyCount > 0 || s.jsTaggedCount > 0) append("）")
                }
                _toastMessage.value = msg
                onDone?.invoke(true, msg)
            }.onFailure { e ->
                val msg = e.message ?: "书源网络导入失败"
                _toastMessage.value = msg
                onDone?.invoke(false, msg)
            }
        }
    }

    fun importBookSourcesFromUri(uri: Uri) {
        viewModelScope.launch {
            repo.importBookSourcesFromUri(uri)
                .onSuccess { s ->
                    _toastMessage.value = "已从本地导入 ${s.savedCount} 条书源（${s.nativeReadyCount} 条纯原生可用）"
                }
                .onFailure { e ->
                    _toastMessage.value = e.message ?: "本地书源解析失败"
                }
        }
    }

    fun importBookSourcesFromRawJson(rawJson: String, onDone: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            repo.importBookSourcesFromRawJson(rawJson)
                .onSuccess { s ->
                    val msg = "已导入 ${s.savedCount} 条书源（${s.nativeReadyCount} 条纯原生可用）"
                    _toastMessage.value = msg
                    onDone?.invoke(true, msg)
                }
                .onFailure { e ->
                    val msg = e.message ?: "JSON 书源解析失败"
                    _toastMessage.value = msg
                    onDone?.invoke(false, msg)
                }
        }
    }

    fun toggleBookSourceEnabled(url: String, enabled: Boolean) {
        viewModelScope.launch { repo.setBookSourceEnabled(url, enabled) }
    }

    fun setAllBookSourcesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.setAllBookSourcesEnabled(enabled)
            _toastMessage.value = if (enabled) "已启用全部书源" else "已停用全部书源"
        }
    }

    fun disableJsBookSources() {
        viewModelScope.launch {
            val n = repo.disableJsBookSources()
            _toastMessage.value = if (n > 0) "已停用 $n 条含 JS 规则书源" else "当前无启用的含 JS 书源"
        }
    }

    fun deleteBookSource(url: String) {
        viewModelScope.launch {
            repo.deleteBookSource(url)
            _toastMessage.value = "已删除书源"
        }
    }

    fun deleteJsBookSources() {
        viewModelScope.launch {
            repo.deleteJsBookSources()
            _toastMessage.value = "已清理所有含 JS 规则书源"
        }
    }

    fun deleteAllBookSources() {
        viewModelScope.launch {
            repo.deleteAllBookSources()
            _toastMessage.value = "已清空全部书源"
        }
    }
}
