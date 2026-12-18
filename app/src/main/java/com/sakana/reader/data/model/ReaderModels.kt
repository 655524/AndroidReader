package com.sakana.reader.data.model

import androidx.compose.ui.graphics.Color

enum class BookFormat(val label: String) {
    EPUB("图书"),
    PDF("PDF"),
}

enum class EpubLayoutMode {
    REFLOWABLE,
    FIXED,
}

enum class AppearanceMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
    AMBIENT("环境光自动"),
}

enum class PageTurnMode(val label: String, val subtitle: String) {
    SLIDE("层次覆盖", "圆角卡片覆盖 · 深浅层级"),
    CURL("仿真卷页", "3D 物理跟手卷页"),
    FAST_FADE("快速淡入淡出", "轻量无干扰柔和切换"),
    VERTICAL_SCROLL("滚动", "连续上下滚动阅读"),
}

enum class ReaderPresetTheme(
    val displayName: String,
    val lightBgHex: String,
    val lightTextHex: String,
    val lightSecondaryHex: String,
    val darkBgHex: String,
    val darkTextHex: String,
    val darkSecondaryHex: String,
    val defaultFontId: String,
    val defaultBold: Boolean,
    val defaultLineHeight: Float,
) {
    ORIGINAL(
        displayName = "原始",
        lightBgHex = "#FFFFFF",
        lightTextHex = "#111111",
        lightSecondaryHex = "#6E6E73",
        darkBgHex = "#000000",
        darkTextHex = "#E5E5EA",
        darkSecondaryHex = "#8E8E93",
        defaultFontId = "serif",
        defaultBold = false,
        defaultLineHeight = 1.65f,
    ),
    QUIET(
        displayName = "安静",
        lightBgHex = "#F4F5F7",
        lightTextHex = "#2C2E33",
        lightSecondaryHex = "#7A7E87",
        darkBgHex = "#1A1B1E",
        darkTextHex = "#B8BCC4",
        darkSecondaryHex = "#767A82",
        defaultFontId = "sans",
        defaultBold = false,
        defaultLineHeight = 1.72f,
    ),
    PAPER(
        displayName = "纸质",
        lightBgHex = "#F5EFE0",
        lightTextHex = "#2E261B",
        lightSecondaryHex = "#7D6E59",
        darkBgHex = "#1C1A17",
        darkTextHex = "#D8CFC0",
        darkSecondaryHex = "#8C8273",
        defaultFontId = "serif",
        defaultBold = false,
        defaultLineHeight = 1.68f,
    ),
    BOLD(
        displayName = "粗体",
        lightBgHex = "#FFFFFF",
        lightTextHex = "#000000",
        lightSecondaryHex = "#48484A",
        darkBgHex = "#0A0A0C",
        darkTextHex = "#FFFFFF",
        darkSecondaryHex = "#AEAEB2",
        defaultFontId = "sans",
        defaultBold = true,
        defaultLineHeight = 1.60f,
    ),
    CALM(
        displayName = "平静",
        lightBgHex = "#EAE4D3",
        lightTextHex = "#342E25",
        lightSecondaryHex = "#7E7566",
        darkBgHex = "#24211C",
        darkTextHex = "#D2C9B8",
        darkSecondaryHex = "#918878",
        defaultFontId = "serif",
        defaultBold = false,
        defaultLineHeight = 1.78f,
    ),
    FOCUS(
        displayName = "专注",
        lightBgHex = "#FCFAF5",
        lightTextHex = "#1D1B18",
        lightSecondaryHex = "#736F68",
        darkBgHex = "#141416",
        darkTextHex = "#DEDAD0",
        darkSecondaryHex = "#848078",
        defaultFontId = "mono_serif",
        defaultBold = false,
        defaultLineHeight = 1.85f,
    );

    fun bgColor(isDark: Boolean): Color = Color(android.graphics.Color.parseColor(if (isDark) darkBgHex else lightBgHex))
    fun textColor(isDark: Boolean): Color = Color(android.graphics.Color.parseColor(if (isDark) darkTextHex else lightTextHex))
    fun bgHex(isDark: Boolean): String = if (isDark) darkBgHex else lightBgHex
    fun textHex(isDark: Boolean): String = if (isDark) darkTextHex else lightTextHex
    fun secondaryHex(isDark: Boolean): String = if (isDark) darkSecondaryHex else lightSecondaryHex
}

enum class HighlightColor(
    val displayName: String,
    val cssRgba: String,
    val composeColor: Color,
    val isUnderline: Boolean = false,
) {
    YELLOW("黄色", "rgba(255, 214, 10, 0.38)", Color(0xFFFFD60A)),
    GREEN("绿色", "rgba(48, 209, 88, 0.34)", Color(0xFF30D158)),
    BLUE("蓝色", "rgba(10, 132, 255, 0.34)", Color(0xFF0A84FF)),
    PINK("粉色", "rgba(255, 55, 95, 0.34)", Color(0xFFFF375F)),
    PURPLE("紫色", "rgba(191, 90, 242, 0.36)", Color(0xFFBF5AF2)),
    RED_UNDERLINE("红下划线", "rgba(255, 69, 58, 0.92)", Color(0xFFFF453A), isUnderline = true),
}

enum class LibrarySortMode(val label: String) {
    RECENT("最近阅读"),
    TITLE("书名"),
    AUTHOR("作者"),
    MANUAL("手动"),
}

enum class LibraryViewMode(val label: String) {
    GRID("网格"),
    LIST("列表"),
}

enum class LibraryFilter(val label: String) {
    ALL("全部"),
    EPUB("电子书"),
    PDF("PDF"),
    FINISHED("已读完"),
    DOWNLOADED("已下载"),
}

data class CustomFontItem(
    val id: String,
    val name: String,
    val filePath: String,
)

data class BuiltInFontOption(
    val id: String,
    val name: String,
    val cssFontFamily: String,
    val previewSample: String = "静观书韵 Aa",
)

val BuiltInFonts = listOf(
    BuiltInFontOption("serif", "衬线宋体", "'Noto Serif CJK SC', 'Songti SC', Georgia, serif"),
    BuiltInFontOption("sans", "系统黑体", "'Noto Sans CJK SC', Roboto, -apple-system, sans-serif"),
    BuiltInFontOption("kai", "仿宋楷韵", "'KaiTi', 'STKaiti', 'Noto Serif CJK SC', serif"),
    BuiltInFontOption("mono_serif", "等宽专注", "'Roboto Mono', 'Noto Sans Mono CJK SC', monospace"),
    BuiltInFontOption("rounded", "圆润无衬线", "sans-serif-medium, 'Noto Sans CJK SC', sans-serif"),
)

data class ReaderSettings(
    val presetTheme: ReaderPresetTheme = ReaderPresetTheme.ORIGINAL,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val pageTurnMode: PageTurnMode = PageTurnMode.FAST_FADE,
    val fontSizeSp: Float = 18f,
    val fontFamilyId: String = "serif",
    val boldText: Boolean = false,
    val lineHeight: Float = 1.65f,
    val letterSpacingEm: Float = 0.02f,
    val wordSpacingEm: Float = 0.0f,
    val marginHorizontalDp: Float = 22f,
    val justifyText: Boolean = true,
    val twoColumnLandscape: Boolean = true,
    val brightnessOverride: Float = -1f, // -1f = follow system
    val lineGuideEnabled: Boolean = false,
    val lineGuideLines: Int = 1,
    val lineGuideDimAlpha: Float = 0.58f,
)

data class ReadingGoalSettings(
    val dailyGoalMinutes: Int = 30,
    val yearlyBookGoal: Int = 3,
)

data class DayStreakStatus(
    val dateKey: String,
    val dayLabel: String, // 周日..周六
    val isToday: Boolean,
    val isFuture: Boolean,
    val goalMet: Boolean,
    val secondsRead: Int,
)

data class ReadingStatsSummary(
    val todaySeconds: Int = 0,
    val dailyGoalMinutes: Int = 30,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val weekDays: List<DayStreakStatus> = emptyList(),
    val yearlyBookGoal: Int = 3,
    val finishedBooksThisYearCount: Int = 0,
)

data class EpubChapterInfo(
    val index: Int,
    val title: String,
    val href: String,
    val estimatedStartPage: Int,
    val estimatedPageCount: Int,
)

data class EpubTocEntry(
    val title: String,
    val chapterIndex: Int,
    val anchorId: String? = null,
    val depth: Int = 0,
    val estimatedStartPage: Int = 1,
)

data class EpubBookMetadata(
    val title: String,
    val author: String,
    val layoutMode: EpubLayoutMode,
    val seriesName: String?,
    val seriesIndex: Float?,
    val chapters: List<EpubChapterInfo>,
    val tocEntries: List<EpubTocEntry> = emptyList(),
    val totalEstimatedPages: Int,
    val extractDirPath: String,
    val opfDirRelativePath: String,
)

data class BookSearchMatch(
    val chapterIndex: Int,
    val chapterTitle: String,
    val snippet: String,
    val matchText: String,
    val occurrenceInChapter: Int,
    val estimatedPage: Int = 1,
)

data class ReadingJumpPoint(
    val chapterIndex: Int,
    val chapterTitle: String,
    val pageIndex: Int,
    val scrollFraction: Float,
    val globalPage: Int = 1,
)

data class SeriesGroup(
    val seriesName: String,
    val books: List<com.sakana.reader.data.local.BookEntity>,
)
