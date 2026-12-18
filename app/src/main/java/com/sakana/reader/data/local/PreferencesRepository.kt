package com.sakana.reader.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sakana.reader.data.model.AppearanceMode
import com.sakana.reader.data.model.CustomFontItem
import com.sakana.reader.data.model.LibrarySortMode
import com.sakana.reader.data.model.LibraryViewMode
import com.sakana.reader.data.model.PageTurnMode
import com.sakana.reader.data.model.ReaderPresetTheme
import com.sakana.reader.data.model.ReaderSettings
import com.sakana.reader.data.model.ReadingGoalSettings
import com.sakana.reader.data.model.normalizeTapZones
import com.sakana.reader.data.model.parseCustomHighlightColorsJson
import com.sakana.reader.data.model.parseTapZones
import com.sakana.reader.data.model.serializeCustomHighlightColorsJson
import com.sakana.reader.data.model.serializeTapZones
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(name = "reader_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val PRESET_THEME = stringPreferencesKey("preset_theme")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val PAGE_TURN_MODE = stringPreferencesKey("page_turn_mode")
        val FONT_SIZE = floatPreferencesKey("font_size")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val BOLD_TEXT = booleanPreferencesKey("bold_text")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val LETTER_SPACING = floatPreferencesKey("letter_spacing")
        val WORD_SPACING = floatPreferencesKey("word_spacing")
        val MARGIN_HORIZONTAL = floatPreferencesKey("margin_horizontal")
        val MARGIN_VERTICAL = floatPreferencesKey("margin_vertical")
        val JUSTIFY_TEXT = booleanPreferencesKey("justify_text")
        val TWO_COLUMN_LANDSCAPE = booleanPreferencesKey("two_column_landscape")
        val BRIGHTNESS_OVERRIDE = floatPreferencesKey("brightness_override")
        val LINE_GUIDE_ENABLED = booleanPreferencesKey("line_guide_enabled")
        val LINE_GUIDE_LINES = intPreferencesKey("line_guide_lines")
        val LINE_GUIDE_DIM = floatPreferencesKey("line_guide_dim")
        val TAP_ZONES = stringPreferencesKey("tap_zones")
        val VOLUME_KEY_PAGING = booleanPreferencesKey("volume_key_paging")
        val VOLUME_KEY_INVERT = booleanPreferencesKey("volume_key_invert")
        val CUSTOM_HIGHLIGHT_COLORS_JSON = stringPreferencesKey("custom_highlight_colors_json")

        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val YEARLY_BOOK_GOAL = intPreferencesKey("yearly_book_goal")

        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val LIBRARY_SORT_MODE = stringPreferencesKey("library_sort_mode")
        val LIBRARY_GROUP_SERIES = booleanPreferencesKey("library_group_series")
        val CUSTOM_FONTS_JSON = stringPreferencesKey("custom_fonts_json")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val DEFAULT_FAST_FADE_MIGRATED_V113 = booleanPreferencesKey("default_fast_fade_migrated_v113")
        val ONBOARDING_COMPLETED_V14 = booleanPreferencesKey("onboarding_completed_v14")
    }

    suspend fun migrateDefaultPageTurnIfNeeded() {
        context.readerDataStore.edit { prefs ->
            if (prefs[Keys.DEFAULT_FAST_FADE_MIGRATED_V113] != true) {
                prefs[Keys.PAGE_TURN_MODE] = PageTurnMode.FAST_FADE.name
                prefs[Keys.DEFAULT_FAST_FADE_MIGRATED_V113] = true
            }
        }
    }

    val readerSettings: Flow<ReaderSettings> = context.readerDataStore.data.map { prefs ->
        val unifiedAppearance = runCatching {
            AppearanceMode.valueOf(
                prefs[Keys.APP_THEME_MODE] ?: prefs[Keys.APPEARANCE_MODE] ?: AppearanceMode.SYSTEM.name
            )
        }.getOrDefault(AppearanceMode.SYSTEM)
        ReaderSettings(
            presetTheme = ReaderPresetTheme.fromStoredName(prefs[Keys.PRESET_THEME]),
            appearanceMode = unifiedAppearance,
            pageTurnMode = runCatching {
                PageTurnMode.valueOf(prefs[Keys.PAGE_TURN_MODE] ?: PageTurnMode.FAST_FADE.name)
            }.getOrDefault(PageTurnMode.FAST_FADE),
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 18f,
            fontFamilyId = prefs[Keys.FONT_FAMILY] ?: "serif",
            boldText = prefs[Keys.BOLD_TEXT] ?: false,
            lineHeight = prefs[Keys.LINE_HEIGHT] ?: 1.65f,
            letterSpacingEm = prefs[Keys.LETTER_SPACING] ?: 0.02f,
            wordSpacingEm = prefs[Keys.WORD_SPACING] ?: 0.0f,
            marginHorizontalDp = prefs[Keys.MARGIN_HORIZONTAL] ?: 22f,
            marginVerticalDp = prefs[Keys.MARGIN_VERTICAL] ?: 18f,
            justifyText = prefs[Keys.JUSTIFY_TEXT] ?: true,
            twoColumnLandscape = prefs[Keys.TWO_COLUMN_LANDSCAPE] ?: true,
            brightnessOverride = prefs[Keys.BRIGHTNESS_OVERRIDE] ?: -1f,
            lineGuideEnabled = prefs[Keys.LINE_GUIDE_ENABLED] ?: false,
            lineGuideLines = prefs[Keys.LINE_GUIDE_LINES] ?: 1,
            lineGuideDimAlpha = prefs[Keys.LINE_GUIDE_DIM] ?: 0.58f,
            tapZones = parseTapZones(prefs[Keys.TAP_ZONES]),
            volumeKeyPaging = prefs[Keys.VOLUME_KEY_PAGING] ?: true,
            volumeKeyInvert = prefs[Keys.VOLUME_KEY_INVERT] ?: false,
            customHighlightColors = parseCustomHighlightColorsJson(prefs[Keys.CUSTOM_HIGHLIGHT_COLORS_JSON]),
        )
    }

    val goalSettings: Flow<ReadingGoalSettings> = context.readerDataStore.data.map { prefs ->
        ReadingGoalSettings(
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 30,
            yearlyBookGoal = prefs[Keys.YEARLY_BOOK_GOAL] ?: 3,
        )
    }

    val libraryViewMode: Flow<LibraryViewMode> = context.readerDataStore.data.map { prefs ->
        runCatching {
            LibraryViewMode.valueOf(prefs[Keys.LIBRARY_VIEW_MODE] ?: LibraryViewMode.LIST.name)
        }.getOrDefault(LibraryViewMode.LIST)
    }

    val librarySortMode: Flow<LibrarySortMode> = context.readerDataStore.data.map { prefs ->
        runCatching {
            LibrarySortMode.valueOf(prefs[Keys.LIBRARY_SORT_MODE] ?: LibrarySortMode.MANUAL.name)
        }.getOrDefault(LibrarySortMode.MANUAL)
    }

    val groupSeriesInLibrary: Flow<Boolean> = context.readerDataStore.data.map { prefs ->
        prefs[Keys.LIBRARY_GROUP_SERIES] ?: true
    }

    val appThemeMode: Flow<AppearanceMode> = context.readerDataStore.data.map { prefs ->
        runCatching {
            AppearanceMode.valueOf(
                prefs[Keys.APP_THEME_MODE] ?: prefs[Keys.APPEARANCE_MODE] ?: AppearanceMode.SYSTEM.name
            )
        }.getOrDefault(AppearanceMode.SYSTEM)
    }

    val onboardingCompleted: Flow<Boolean> = context.readerDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED_V14] ?: false
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.readerDataStore.edit { it[Keys.ONBOARDING_COMPLETED_V14] = done }
    }

    val customFonts: Flow<List<CustomFontItem>> = context.readerDataStore.data.map { prefs ->
        val raw = prefs[Keys.CUSTOM_FONTS_JSON] ?: return@map emptyList()
        runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        CustomFontItem(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            filePath = o.getString("filePath"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun updateReaderSettings(transform: (ReaderSettings) -> ReaderSettings) {
        context.readerDataStore.edit { prefs ->
            val current = ReaderSettings(
                presetTheme = ReaderPresetTheme.fromStoredName(prefs[Keys.PRESET_THEME]),
                appearanceMode = runCatching {
                    AppearanceMode.valueOf(
                        prefs[Keys.APP_THEME_MODE] ?: prefs[Keys.APPEARANCE_MODE] ?: AppearanceMode.SYSTEM.name
                    )
                }.getOrDefault(AppearanceMode.SYSTEM),
                pageTurnMode = runCatching {
                    PageTurnMode.valueOf(prefs[Keys.PAGE_TURN_MODE] ?: PageTurnMode.FAST_FADE.name)
                }.getOrDefault(PageTurnMode.FAST_FADE),
                fontSizeSp = prefs[Keys.FONT_SIZE] ?: 18f,
                fontFamilyId = prefs[Keys.FONT_FAMILY] ?: "serif",
                boldText = prefs[Keys.BOLD_TEXT] ?: false,
                lineHeight = prefs[Keys.LINE_HEIGHT] ?: 1.65f,
                letterSpacingEm = prefs[Keys.LETTER_SPACING] ?: 0.02f,
                wordSpacingEm = prefs[Keys.WORD_SPACING] ?: 0.0f,
                marginHorizontalDp = prefs[Keys.MARGIN_HORIZONTAL] ?: 22f,
                marginVerticalDp = prefs[Keys.MARGIN_VERTICAL] ?: 18f,
                justifyText = prefs[Keys.JUSTIFY_TEXT] ?: true,
                twoColumnLandscape = prefs[Keys.TWO_COLUMN_LANDSCAPE] ?: true,
                brightnessOverride = prefs[Keys.BRIGHTNESS_OVERRIDE] ?: -1f,
                lineGuideEnabled = prefs[Keys.LINE_GUIDE_ENABLED] ?: false,
                lineGuideLines = prefs[Keys.LINE_GUIDE_LINES] ?: 1,
                lineGuideDimAlpha = prefs[Keys.LINE_GUIDE_DIM] ?: 0.58f,
                tapZones = parseTapZones(prefs[Keys.TAP_ZONES]),
                volumeKeyPaging = prefs[Keys.VOLUME_KEY_PAGING] ?: true,
                volumeKeyInvert = prefs[Keys.VOLUME_KEY_INVERT] ?: false,
                customHighlightColors = parseCustomHighlightColorsJson(prefs[Keys.CUSTOM_HIGHLIGHT_COLORS_JSON]),
            )
            val next = transform(current)
            prefs[Keys.PRESET_THEME] = next.presetTheme.name
            // Keep Home & Reader light/dark appearance bidirectionally synchronized!
            prefs[Keys.APPEARANCE_MODE] = next.appearanceMode.name
            prefs[Keys.APP_THEME_MODE] = next.appearanceMode.name
            prefs[Keys.PAGE_TURN_MODE] = next.pageTurnMode.name
            prefs[Keys.FONT_SIZE] = next.fontSizeSp
            prefs[Keys.FONT_FAMILY] = next.fontFamilyId
            prefs[Keys.BOLD_TEXT] = next.boldText
            prefs[Keys.LINE_HEIGHT] = next.lineHeight
            prefs[Keys.LETTER_SPACING] = next.letterSpacingEm
            prefs[Keys.WORD_SPACING] = next.wordSpacingEm
            prefs[Keys.MARGIN_HORIZONTAL] = next.marginHorizontalDp
            prefs[Keys.MARGIN_VERTICAL] = next.marginVerticalDp
            prefs[Keys.JUSTIFY_TEXT] = next.justifyText
            prefs[Keys.TWO_COLUMN_LANDSCAPE] = next.twoColumnLandscape
            prefs[Keys.BRIGHTNESS_OVERRIDE] = next.brightnessOverride
            prefs[Keys.LINE_GUIDE_ENABLED] = next.lineGuideEnabled
            prefs[Keys.LINE_GUIDE_LINES] = next.lineGuideLines
            prefs[Keys.LINE_GUIDE_DIM] = next.lineGuideDimAlpha
            prefs[Keys.TAP_ZONES] = serializeTapZones(normalizeTapZones(next.tapZones))
            prefs[Keys.VOLUME_KEY_PAGING] = next.volumeKeyPaging
            prefs[Keys.VOLUME_KEY_INVERT] = next.volumeKeyInvert
            prefs[Keys.CUSTOM_HIGHLIGHT_COLORS_JSON] = serializeCustomHighlightColorsJson(next.customHighlightColors)
        }
    }

    suspend fun applyPresetTheme(theme: ReaderPresetTheme) {
        // Preset themes strictly change background/color palette without touching user's typography & layout!
        updateReaderSettings {
            it.copy(presetTheme = theme)
        }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.readerDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(5, 360) }
    }

    suspend fun setYearlyBookGoal(count: Int) {
        context.readerDataStore.edit { it[Keys.YEARLY_BOOK_GOAL] = count.coerceIn(1, 365) }
    }

    suspend fun setLibraryViewMode(mode: LibraryViewMode) {
        context.readerDataStore.edit { it[Keys.LIBRARY_VIEW_MODE] = mode.name }
    }

    suspend fun setLibrarySortMode(mode: LibrarySortMode) {
        context.readerDataStore.edit { it[Keys.LIBRARY_SORT_MODE] = mode.name }
    }

    suspend fun setGroupSeriesInLibrary(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.LIBRARY_GROUP_SERIES] = enabled }
    }

    suspend fun setAppThemeMode(mode: AppearanceMode) {
        context.readerDataStore.edit {
            // Keep Home & Reader light/dark appearance bidirectionally synchronized!
            it[Keys.APP_THEME_MODE] = mode.name
            it[Keys.APPEARANCE_MODE] = mode.name
        }
    }

    suspend fun addCustomFont(font: CustomFontItem) {
        context.readerDataStore.edit { prefs ->
            val currentArr = runCatching {
                JSONArray(prefs[Keys.CUSTOM_FONTS_JSON] ?: "[]")
            }.getOrDefault(JSONArray())
            val obj = JSONObject().apply {
                put("id", font.id)
                put("name", font.name)
                put("filePath", font.filePath)
            }
            currentArr.put(obj)
            prefs[Keys.CUSTOM_FONTS_JSON] = currentArr.toString()
        }
    }

    suspend fun removeCustomFont(fontId: String) {
        context.readerDataStore.edit { prefs ->
            val currentArr = runCatching {
                JSONArray(prefs[Keys.CUSTOM_FONTS_JSON] ?: "[]")
            }.getOrDefault(JSONArray())
            val nextArr = JSONArray()
            for (i in 0 until currentArr.length()) {
                val o = currentArr.getJSONObject(i)
                if (o.getString("id") != fontId) {
                    nextArr.put(o)
                }
            }
            prefs[Keys.CUSTOM_FONTS_JSON] = nextArr.toString()
        }
    }
}
