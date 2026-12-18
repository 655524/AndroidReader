package com.sakana.reader.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val format: String, // "EPUB" or "PDF"
    val epubLayoutMode: String = "REFLOWABLE", // "REFLOWABLE" or "FIXED"
    val filePath: String,
    val extractDirPath: String = "",
    val coverPath: String? = null,
    val dominantColorArgb: Int = 0xFF2C2C2E.toInt(),
    val seriesName: String? = null,
    val seriesIndex: Float? = null,
    val totalPages: Int = 1,
    val currentChapterIndex: Int = 0,
    val currentPage: Int = 0,
    val scrollFraction: Float = 0f,
    val progressPercent: Int = 0,
    val isFinished: Boolean = false,
    val finishedYear: Int? = null,
    val finishedAt: Long? = null,
    val isWantToRead: Boolean = false,
    val isNew: Boolean = true,
    val addedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L,
    val manualSortOrder: Int = 0,
    val fileSizeBytes: Long = 0L,
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isSystem: Boolean = false,
    val systemKey: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "book_collection_cross_ref",
    primaryKeys = ["bookId", "collectionId"],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId"), Index("collectionId")]
)
data class BookCollectionCrossRef(
    val bookId: String,
    val collectionId: String,
)

@Entity(
    tableName = "annotations",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class AnnotationEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val pageIndex: Int,
    val selectedText: String,
    val noteText: String = "",
    val colorName: String, // HighlightColor.name
    val locatorData: String = "", // character offset / PDF normalized rect JSON
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val pageIndex: Int,
    val scrollFraction: Float = 0f,
    val previewText: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "pdf_ink_strokes",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId"), Index("pageIndex")]
)
data class PdfInkStrokeEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val pageIndex: Int,
    val colorArgb: Int,
    val strokeWidthRatio: Float,
    val isHighlighter: Boolean,
    val pointsJson: String, // serialized list of [x,y] pairs normalized to 0..1
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "daily_reading")
data class DailyReadingEntity(
    @PrimaryKey val dateKey: String, // yyyy-MM-dd
    val secondsRead: Int = 0,
    val wordsRead: Int = 0,
    val goalMinutesAtDay: Int = 30,
    val goalMet: Boolean = false,
)

@Entity(
    tableName = "daily_book_reading",
    primaryKeys = ["dateKey", "bookId"],
    indices = [Index("dateKey"), Index("bookId")]
)
data class DailyBookReadingEntity(
    val dateKey: String, // yyyy-MM-dd
    val bookId: String,
    val bookTitle: String,
    val coverColorArgb: Int = 0xFF3A4A5E.toInt(),
    val secondsRead: Int = 0,
    val wordsRead: Int = 0,
    val lastUpdatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "book_sources")
data class BookSourceEntity(
    @PrimaryKey val bookSourceUrl: String,
    val bookSourceName: String,
    val bookSourceGroup: String = "",
    val bookSourceType: Int = 0, // 0 = text, 1 = audio, 2 = image
    val bookSourceComment: String = "",
    val enabled: Boolean = true,
    val weight: Int = 0,
    val customOrder: Int = 0,
    val searchUrl: String = "",
    val headerJson: String = "",
    val ruleSearchJson: String = "",
    val ruleBookInfoJson: String = "",
    val ruleTocJson: String = "",
    val ruleContentJson: String = "",
    val rawJson: String = "",
    val hasJsRules: Boolean = false,
    val lastUpdateTime: Long = System.currentTimeMillis(),
)

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY manualSortOrder ASC, addedAt DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBook(bookId: String): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: String): BookEntity?

    @Query("SELECT * FROM books")
    suspend fun getAllBooksOnce(): List<BookEntity>

    @Query("SELECT COALESCE(MAX(manualSortOrder), 0) FROM books")
    suspend fun getMaxManualOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity)

    @Update
    suspend fun updateBook(book: BookEntity)

    @Update
    suspend fun updateBooks(books: List<BookEntity>)

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Query("DELETE FROM books WHERE id IN (:bookIds)")
    suspend fun deleteBooksByIds(bookIds: List<String>)

    @Query(
        """
        UPDATE books SET
            currentChapterIndex = :chapterIndex,
            currentPage = :pageIndex,
            scrollFraction = :scrollFraction,
            progressPercent = :progressPercent,
            lastOpenedAt = :timestamp,
            isNew = 0
        WHERE id = :bookId
        """
    )
    suspend fun updateReadingProgress(
        bookId: String,
        chapterIndex: Int,
        pageIndex: Int,
        scrollFraction: Float,
        progressPercent: Int,
        timestamp: Long,
    )

    @Query(
        """
        UPDATE books SET
            isFinished = :isFinished,
            finishedYear = :finishedYear,
            finishedAt = :finishedAt,
            progressPercent = CASE WHEN :isFinished = 1 THEN 100 ELSE progressPercent END
        WHERE id = :bookId
        """
    )
    suspend fun updateFinishedState(
        bookId: String,
        isFinished: Boolean,
        finishedYear: Int?,
        finishedAt: Long?,
    )

    @Query("UPDATE books SET isWantToRead = :wantToRead WHERE id = :bookId")
    suspend fun updateWantToRead(bookId: String, wantToRead: Boolean)

    @Query("UPDATE books SET title = :title, author = :author WHERE id = :bookId")
    suspend fun updateBookMetadata(bookId: String, title: String, author: String)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY isSystem DESC, createdAt ASC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM book_collection_cross_ref")
    fun observeCrossRefs(): Flow<List<BookCollectionCrossRef>>

    @Query("SELECT collectionId FROM book_collection_cross_ref WHERE bookId = :bookId")
    suspend fun getCollectionIdsForBook(bookId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: CollectionEntity)

    @Update
    suspend fun updateCollection(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :collectionId AND isSystem = 0")
    suspend fun deleteCustomCollection(collectionId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookToCollection(ref: BookCollectionCrossRef)

    @Delete
    suspend fun removeBookFromCollection(ref: BookCollectionCrossRef)
}

@Dao
interface AnnotationDao {
    @Query("SELECT * FROM annotations WHERE bookId = :bookId ORDER BY chapterIndex ASC, pageIndex ASC, createdAt ASC")
    fun observeAnnotationsForBook(bookId: String): Flow<List<AnnotationEntity>>

    @Query("SELECT COUNT(*) FROM annotations")
    fun observeTotalAnnotationCount(): Flow<Int>

    @Query("SELECT * FROM annotations WHERE bookId = :bookId")
    suspend fun getAnnotationsForBookOnce(bookId: String): List<AnnotationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnnotation(annotation: AnnotationEntity)

    @Query("DELETE FROM annotations WHERE id = :id")
    suspend fun deleteAnnotation(id: String)

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY chapterIndex ASC, pageIndex ASC, createdAt DESC")
    fun observeBookmarksForBook(bookId: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: String)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId AND chapterIndex = :chapterIndex AND pageIndex = :pageIndex")
    suspend fun deleteBookmarkAtLocation(bookId: String, chapterIndex: Int, pageIndex: Int)
}

@Dao
interface PdfInkDao {
    @Query("SELECT * FROM pdf_ink_strokes WHERE bookId = :bookId ORDER BY createdAt ASC")
    fun observeStrokesForBook(bookId: String): Flow<List<PdfInkStrokeEntity>>

    @Query("SELECT * FROM pdf_ink_strokes WHERE bookId = :bookId ORDER BY createdAt ASC")
    suspend fun getStrokesForBookOnce(bookId: String): List<PdfInkStrokeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStroke(stroke: PdfInkStrokeEntity)

    @Query("DELETE FROM pdf_ink_strokes WHERE id = :id")
    suspend fun deleteStroke(id: String)

    @Query("DELETE FROM pdf_ink_strokes WHERE bookId = :bookId AND pageIndex = :pageIndex")
    suspend fun clearStrokesOnPage(bookId: String, pageIndex: Int)
}

@Dao
interface ReadingStatsDao {
    @Query("SELECT * FROM daily_reading ORDER BY dateKey DESC")
    fun observeAllDailyReading(): Flow<List<DailyReadingEntity>>

    @Query("SELECT * FROM daily_reading WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getDay(dateKey: String): DailyReadingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(entity: DailyReadingEntity)

    @Query("SELECT * FROM daily_book_reading ORDER BY dateKey DESC, secondsRead DESC")
    fun observeAllDailyBookReading(): Flow<List<DailyBookReadingEntity>>

    @Query("SELECT * FROM daily_book_reading WHERE dateKey = :dateKey AND bookId = :bookId LIMIT 1")
    suspend fun getDailyBook(dateKey: String, bookId: String): DailyBookReadingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyBook(entity: DailyBookReadingEntity)

    @Query("DELETE FROM daily_book_reading WHERE dateKey = :dateKey")
    suspend fun clearDailyBooksForDay(dateKey: String)
}

@Dao
interface BookSourceDao {
    @Query("SELECT * FROM book_sources ORDER BY enabled DESC, customOrder ASC, weight DESC, bookSourceName ASC")
    fun observeAllSources(): Flow<List<BookSourceEntity>>

    @Query("SELECT * FROM book_sources WHERE enabled = 1 AND bookSourceType = 0 ORDER BY customOrder ASC, weight DESC, bookSourceName ASC")
    suspend fun getEnabledTextSourcesOnce(): List<BookSourceEntity>

    @Query("SELECT * FROM book_sources WHERE bookSourceUrl = :url LIMIT 1")
    suspend fun getSourceByUrl(url: String): BookSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSources(sources: List<BookSourceEntity>)

    @Query("UPDATE book_sources SET enabled = :enabled WHERE bookSourceUrl = :url")
    suspend fun setEnabled(url: String, enabled: Boolean)

    @Query("UPDATE book_sources SET enabled = :enabled")
    suspend fun setAllEnabled(enabled: Boolean)

    @Query("DELETE FROM book_sources WHERE bookSourceUrl = :url")
    suspend fun deleteSource(url: String)

    @Query("DELETE FROM book_sources WHERE hasJsRules = 1")
    suspend fun deleteJsSources()

    @Query("DELETE FROM book_sources")
    suspend fun deleteAllSources()
}

@Database(
    entities = [
        BookEntity::class,
        CollectionEntity::class,
        BookCollectionCrossRef::class,
        AnnotationEntity::class,
        BookmarkEntity::class,
        PdfInkStrokeEntity::class,
        DailyReadingEntity::class,
        DailyBookReadingEntity::class,
        BookSourceEntity::class,
    ],
    version = 3,
    exportSchema = false
)
abstract class ReaderDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun collectionDao(): CollectionDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun pdfInkDao(): PdfInkDao
    abstract fun readingStatsDao(): ReadingStatsDao
    abstract fun bookSourceDao(): BookSourceDao

    companion object {
        @Volatile
        private var INSTANCE: ReaderDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_reading ADD COLUMN wordsRead INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_book_reading` (
                        `dateKey` TEXT NOT NULL,
                        `bookId` TEXT NOT NULL,
                        `bookTitle` TEXT NOT NULL,
                        `coverColorArgb` INTEGER NOT NULL,
                        `secondsRead` INTEGER NOT NULL,
                        `wordsRead` INTEGER NOT NULL,
                        `lastUpdatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`dateKey`, `bookId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_book_reading_dateKey` ON `daily_book_reading` (`dateKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_book_reading_bookId` ON `daily_book_reading` (`bookId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `book_sources` (
                        `bookSourceUrl` TEXT NOT NULL,
                        `bookSourceName` TEXT NOT NULL,
                        `bookSourceGroup` TEXT NOT NULL,
                        `bookSourceType` INTEGER NOT NULL,
                        `bookSourceComment` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `weight` INTEGER NOT NULL,
                        `customOrder` INTEGER NOT NULL,
                        `searchUrl` TEXT NOT NULL,
                        `headerJson` TEXT NOT NULL,
                        `ruleSearchJson` TEXT NOT NULL,
                        `ruleBookInfoJson` TEXT NOT NULL,
                        `ruleTocJson` TEXT NOT NULL,
                        `ruleContentJson` TEXT NOT NULL,
                        `rawJson` TEXT NOT NULL,
                        `hasJsRules` INTEGER NOT NULL,
                        `lastUpdateTime` INTEGER NOT NULL,
                        PRIMARY KEY(`bookSourceUrl`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ReaderDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReaderDatabase::class.java,
                    "sakana_reader.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
