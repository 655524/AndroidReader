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
) {
    ORIGINAL(
        displayName = "原始",
        lightBgHex = "#FFFFFF",
        lightTextHex = "#111111",
        lightSecondaryHex = "#6E6E73",
        darkBgHex = "#000000",
        darkTextHex = "#E5E5EA",
        darkSecondaryHex = "#8E8E93",
    ),
    QUIET(
        displayName = "安静",
        lightBgHex = "#F0F1F4",
        lightTextHex = "#26282E",
        lightSecondaryHex = "#747882",
        darkBgHex = "#1A1B1E",
        darkTextHex = "#C2C6CE",
        darkSecondaryHex = "#7A7E87",
    ),
    PAPER(
        displayName = "纸质",
        lightBgHex = "#F6EFE0",
        lightTextHex = "#2E261B",
        lightSecondaryHex = "#7D6E59",
        darkBgHex = "#1E1B17",
        darkTextHex = "#DAD1C2",
        darkSecondaryHex = "#8E8474",
    ),
    EYE_CARE(
        displayName = "护眼",
        lightBgHex = "#E6F0E6",
        lightTextHex = "#1E2E24",
        lightSecondaryHex = "#5A7062",
        darkBgHex = "#121B16",
        darkTextHex = "#CBE0D2",
        darkSecondaryHex = "#769180",
    ),
    CALM(
        displayName = "平静",
        lightBgHex = "#E8DFCB",
        lightTextHex = "#342C22",
        lightSecondaryHex = "#7C7262",
        darkBgHex = "#24201A",
        darkTextHex = "#D5CBB8",
        darkSecondaryHex = "#928978",
    ),
    FOCUS(
        displayName = "专注",
        lightBgHex = "#EBF1F8",
        lightTextHex = "#1B2430",
        lightSecondaryHex = "#5D6B7D",
        darkBgHex = "#111722",
        darkTextHex = "#CFD9E8",
        darkSecondaryHex = "#7A899E",
    );

    fun bgColor(isDark: Boolean): Color = Color(android.graphics.Color.parseColor(if (isDark) darkBgHex else lightBgHex))
    fun textColor(isDark: Boolean): Color = Color(android.graphics.Color.parseColor(if (isDark) darkTextHex else lightTextHex))
    fun bgHex(isDark: Boolean): String = if (isDark) darkBgHex else lightBgHex
    fun textHex(isDark: Boolean): String = if (isDark) darkTextHex else lightTextHex
    fun secondaryHex(isDark: Boolean): String = if (isDark) darkSecondaryHex else lightSecondaryHex

    companion object {
        fun fromStoredName(raw: String?): ReaderPresetTheme {
            if (raw.isNullOrBlank()) return ORIGINAL
            if (raw == "BOLD") return EYE_CARE
            return runCatching { valueOf(raw) }.getOrDefault(ORIGINAL)
        }
    }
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
    BOOKSHELF("书架"),
    GRID("网格"),
    LIST("列表"),
}

enum class TapZoneAction(val label: String, val shortLabel: String) {
    PREV_PAGE("上一页", "上页"),
    NEXT_PAGE("下一页", "下页"),
    TOGGLE_MENU("呼出菜单", "菜单"),
    NONE("无操作", "无");

    fun nextCycle(): TapZoneAction = when (this) {
        PREV_PAGE -> NEXT_PAGE
        NEXT_PAGE -> TOGGLE_MENU
        TOGGLE_MENU -> NONE
        NONE -> PREV_PAGE
    }
}

enum class TapZonePreset(val label: String, val zones: List<TapZoneAction>) {
    CLASSIC(
        label = "默认对称",
        zones = listOf(
            TapZoneAction.PREV_PAGE, TapZoneAction.TOGGLE_MENU, TapZoneAction.NEXT_PAGE,
            TapZoneAction.PREV_PAGE, TapZoneAction.TOGGLE_MENU, TapZoneAction.NEXT_PAGE,
            TapZoneAction.PREV_PAGE, TapZoneAction.TOGGLE_MENU, TapZoneAction.NEXT_PAGE,
        )
    ),
    LEFT_HAND(
        label = "左手单手",
        zones = listOf(
            TapZoneAction.PREV_PAGE, TapZoneAction.TOGGLE_MENU, TapZoneAction.NEXT_PAGE,
            TapZoneAction.PREV_PAGE, TapZoneAction.TOGGLE_MENU, TapZoneAction.NEXT_PAGE,
            TapZoneAction.NEXT_PAGE, TapZoneAction.NEXT_PAGE, TapZoneAction.NEXT_PAGE,
        )
    ),
    RIGHT_HAND(
        label = "右手单手",
        zones = listOf(
            TapZoneAction.PREV_PAGE, TapZoneAction.TOGGLE_MENU, TapZoneAction.PREV_PAGE,
            TapZoneAction.PREV_PAGE, TapZoneAction.TOGGLE_MENU, TapZoneAction.NEXT_PAGE,
            TapZoneAction.PREV_PAGE, TapZoneAction.NEXT_PAGE, TapZoneAction.NEXT_PAGE,
        )
    ),
    FULL_NEXT(
        label = "全屏翻下",
        zones = listOf(
            TapZoneAction.NEXT_PAGE, TapZoneAction.NEXT_PAGE, TapZoneAction.NEXT_PAGE,
            TapZoneAction.NEXT_PAGE, TapZoneAction.TOGGLE_MENU, TapZoneAction.NEXT_PAGE,
            TapZoneAction.NEXT_PAGE, TapZoneAction.NEXT_PAGE, TapZoneAction.NEXT_PAGE,
        )
    );
}

fun normalizeTapZones(raw: List<TapZoneAction>?): List<TapZoneAction> {
    if (raw == null || raw.size != 9) return TapZonePreset.CLASSIC.zones
    return raw
}

fun parseTapZones(serialized: String?): List<TapZoneAction> {
    if (serialized.isNullOrBlank()) return TapZonePreset.CLASSIC.zones
    val parts = serialized.split(",")
    if (parts.size != 9) return TapZonePreset.CLASSIC.zones
    return parts.map { token ->
        runCatching { TapZoneAction.valueOf(token.trim()) }.getOrDefault(TapZoneAction.TOGGLE_MENU)
    }
}

fun serializeTapZones(zones: List<TapZoneAction>): String =
    normalizeTapZones(zones).joinToString(",") { it.name }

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
    val category: String,
    val cssFontFamily: String,
    val assetFileName: String? = null,
    val isVariableWeight: Boolean = false,
    val previewSample: String = "静观书韵 Aa",
)

val BuiltInFonts = listOf(
    BuiltInFontOption("serif", "系统宋体", "衬线", "'Noto Serif CJK SC', 'Songti SC', Georgia, serif"),
    BuiltInFontOption("sans", "系统黑体", "无衬线", "'Noto Sans CJK SC', Roboto, -apple-system, sans-serif"),
    BuiltInFontOption(
        id = "lxgw_wenkai",
        name = "霞鹜文楷",
        category = "楷体",
        cssFontFamily = "'SakanaBundled_lxgw_wenkai', 'Noto Serif CJK SC', serif",
        assetFileName = "lxgw_wenkai.woff2",
        isVariableWeight = false,
    ),
    BuiltInFontOption(
        id = "zhuque_fangsong",
        name = "朱雀仿宋",
        category = "仿宋",
        cssFontFamily = "'SakanaBundled_zhuque_fangsong', 'Noto Serif CJK SC', serif",
        assetFileName = "zhuque_fangsong.woff2",
        isVariableWeight = false,
    ),
    BuiltInFontOption(
        id = "lxgw_zhisong",
        name = "霞鹜新致宋",
        category = "书宋",
        cssFontFamily = "'SakanaBundled_lxgw_zhisong', 'Noto Serif CJK SC', serif",
        assetFileName = "lxgw_zhisong.woff2",
        isVariableWeight = false,
    ),
    BuiltInFontOption(
        id = "lxgw_xihei",
        name = "霞鹜新晰黑",
        category = "人文黑",
        cssFontFamily = "'SakanaBundled_lxgw_xihei', 'Noto Sans CJK SC', sans-serif",
        assetFileName = "lxgw_xihei.woff2",
        isVariableWeight = false,
    ),
    BuiltInFontOption(
        id = "literata",
        name = "Literata",
        category = "英文书刊",
        cssFontFamily = "'SakanaBundled_literata', 'Noto Serif CJK SC', Georgia, serif",
        assetFileName = "literata.woff2",
        isVariableWeight = true,
    ),
    BuiltInFontOption(
        id = "lora",
        name = "Lora",
        category = "优雅衬线",
        cssFontFamily = "'SakanaBundled_lora', 'Noto Serif CJK SC', Georgia, serif",
        assetFileName = "lora.woff2",
        isVariableWeight = true,
    ),
    BuiltInFontOption(
        id = "merriweather",
        name = "Merriweather",
        category = "现代衬线",
        cssFontFamily = "'SakanaBundled_merriweather', 'Noto Serif CJK SC', Georgia, serif",
        assetFileName = "merriweather.woff2",
        isVariableWeight = true,
    ),
    BuiltInFontOption(
        id = "eb_garamond",
        name = "EB Garamond",
        category = "古典衬线",
        cssFontFamily = "'SakanaBundled_eb_garamond', 'Noto Serif CJK SC', Georgia, serif",
        assetFileName = "eb_garamond.woff2",
        isVariableWeight = true,
    ),
    BuiltInFontOption(
        id = "libre_baskerville",
        name = "Baskerville",
        category = "经典书籍",
        cssFontFamily = "'SakanaBundled_libre_baskerville', 'Noto Serif CJK SC', Georgia, serif",
        assetFileName = "libre_baskerville.woff2",
        isVariableWeight = true,
    ),
    BuiltInFontOption(
        id = "mono_serif",
        name = "JetBrains 等宽",
        category = "等宽专注",
        cssFontFamily = "'SakanaBundled_mono_serif', 'Noto Sans Mono CJK SC', monospace",
        assetFileName = "jetbrains_mono.woff2",
        isVariableWeight = true,
    ),
)

fun resolveBuiltInFont(fontId: String): BuiltInFontOption {
    val normalized = when (fontId) {
        "kai" -> "lxgw_wenkai"
        "rounded" -> "lxgw_xihei"
        else -> fontId
    }
    return BuiltInFonts.firstOrNull { it.id == normalized } ?: BuiltInFonts.first()
}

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
    val marginVerticalDp: Float = 18f,
    val justifyText: Boolean = true,
    val twoColumnLandscape: Boolean = true,
    val brightnessOverride: Float = -1f, // -1f = follow system
    val lineGuideEnabled: Boolean = false,
    val lineGuideLines: Int = 1,
    val lineGuideDimAlpha: Float = 0.58f,
    val tapZones: List<TapZoneAction> = TapZonePreset.CLASSIC.zones,
    val volumeKeyPaging: Boolean = true,
    val volumeKeyInvert: Boolean = false,
) {
    fun resolveTapAction(ratioX: Float, ratioY: Float): TapZoneAction {
        val col = (ratioX.coerceIn(0f, 0.9999f) * 3f).toInt().coerceIn(0, 2)
        val row = (ratioY.coerceIn(0f, 0.9999f) * 3f).toInt().coerceIn(0, 2)
        val normalized = normalizeTapZones(tapZones)
        return normalized[row * 3 + col]
    }
}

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
