package com.aura.reader.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aura.reader.data.model.Bookmark
import com.aura.reader.data.model.PageTurnAnimation
import com.aura.reader.data.model.Quote
import com.aura.reader.data.model.ReaderFontFamily
import com.aura.reader.data.model.AppDesignStyle
import com.aura.reader.data.model.ReaderSettings
import com.aura.reader.data.model.AppSettings
import com.aura.reader.ui.theme.AppLanguage
import com.aura.reader.data.model.ReaderThemeMode
import com.aura.reader.data.model.TwoColumnMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import androidx.compose.runtime.Immutable

private val Context.dataStore by preferencesDataStore(name = "reader_preferences")

@Immutable
data class DayReadingStat(
    val dateStr: String,
    val dayOfWeek: Int,
    val minutes: Int,
    val isToday: Boolean
)

@Immutable
data class ReadingStatsData(
    val todayMinutes: Int = 0,
    val totalMinutes: Int = 0,
    val currentStreakDays: Int = 0,
    val dailyAverageMinutes: Int = 0,
    val weeklyStats: List<DayReadingStat> = emptyList(),
    val activeDaysCount: Int = 0,
    val longestStreakDays: Int = 0,
    val bestDayMinutes: Int = 0,
    val bestDayDate: String = "",
    val last28Days: List<DayReadingStat> = emptyList(),
    val heatmap84Days: List<DayReadingStat> = emptyList(),
    val frozenDates: Set<String> = emptySet(),
    val isTodayFrozen: Boolean = false
)

class PreferencesManager(private val context: Context) {
    internal val libraryMutex = kotlinx.coroutines.sync.Mutex()


    companion object {
        val FONT_SIZE_KEY = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT_KEY = floatPreferencesKey("line_height_multiplier")
        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        val FONT_FAMILY_KEY = stringPreferencesKey("font_family")
        val KEEP_SCREEN_ON_KEY = booleanPreferencesKey("keep_screen_on")
        val LIGHT_IMAGE_BG_KEY = booleanPreferencesKey("light_image_background")
        val PAGING_MODE_KEY = booleanPreferencesKey("paging_mode")
        val AUTO_HYPHENATION_KEY = booleanPreferencesKey("auto_hyphenation")
        val TWO_COLUMN_MODE_KEY = stringPreferencesKey("two_column_mode")
        val PAGE_ANIMATION_KEY = stringPreferencesKey("page_animation")
        val HAPTIC_FEEDBACK_KEY = booleanPreferencesKey("haptic_feedback_enabled")
        val FONT_NAME_KEY = stringPreferencesKey("font_name")
        val SYNC_THEMES_WITH_APP_KEY = booleanPreferencesKey("sync_themes_with_app")
        val APP_THEME_MODE_KEY = stringPreferencesKey("app_theme_mode")
        val RECENT_BOOKS_KEY = stringPreferencesKey("recent_books_json")
        val READING_STATS_KEY = stringPreferencesKey("reading_stats_json")
        val BOOKMARKS_KEY = stringPreferencesKey("bookmarks_json")
        val QUOTES_KEY = stringPreferencesKey("quotes_json")
        val APP_LANGUAGE_KEY = stringPreferencesKey("app_language")
        val UPDATE_NOTIFICATIONS_KEY = booleanPreferencesKey("update_notifications_enabled")
        val READING_STATS_ENABLED_KEY = booleanPreferencesKey("reading_stats_enabled")
        val MATERIAL_YOU_ENABLED_KEY = booleanPreferencesKey("material_you_enabled")
        val COLOR_PRESET_KEY = stringPreferencesKey("color_preset")
        val OPDS_HISTORY_KEY = stringPreferencesKey("opds_search_history")
        val LIBRARY_SEARCH_HISTORY_KEY = stringPreferencesKey("library_search_history")
        val OPDS_BASE_URL_KEY = stringPreferencesKey("opds_base_url")
        val CUSTOM_OPDS_ENABLED_KEY = booleanPreferencesKey("custom_opds_enabled")
        val USER_COLLECTIONS_KEY = stringPreferencesKey("user_collections_json")
        val AVERAGE_WPM_KEY = floatPreferencesKey("user_average_wpm")
        val LIBRARY_VIEW_MODE_KEY = stringPreferencesKey("library_view_mode")
        val DEVELOPER_MODE_KEY = booleanPreferencesKey("developer_mode_enabled")
        val UPDATE_CHANNEL_KEY = stringPreferencesKey("update_channel")
        val VPN_NOTICE_DISMISSED_KEY = booleanPreferencesKey("vpn_notice_dismissed")
        val LIBRARY_SORT_ORDER_KEY = stringPreferencesKey("library_sort_order")
        val CUSTOM_BOOK_ORDER_KEY = stringPreferencesKey("custom_book_order_json")
        val SKIPPED_UPDATE_VERSION_KEY = stringPreferencesKey("skipped_update_version")
        val APP_FONT_KEY = stringPreferencesKey("app_ui_font")
        val SERIF_FONT_NAME_KEY = stringPreferencesKey("serif_font_name")
        val SANS_SERIF_FONT_NAME_KEY = stringPreferencesKey("sans_serif_font_name")
        val MONOSPACE_FONT_NAME_KEY = stringPreferencesKey("monospace_font_name")
        val MANGA_MODE_RTL_KEY = booleanPreferencesKey("manga_mode_rtl")
        val ANONYMOUS_ANALYTICS_KEY = booleanPreferencesKey("anonymous_analytics_enabled")
        val HAS_TRACKED_FIRST_OPEN_KEY = booleanPreferencesKey("has_tracked_first_open")
        val LAST_TRACKED_VERSION_CODE_KEY = intPreferencesKey("last_tracked_version_code")
        val APP_DESIGN_STYLE_KEY = stringPreferencesKey("app_design_style")
        val GLASS_CLARITY_KEY = floatPreferencesKey("glass_clarity")
        val HAS_COMPLETED_ONBOARDING_KEY = booleanPreferencesKey("has_completed_onboarding")
        val TTS_VOICE_NAME_KEY = stringPreferencesKey("tts_selected_voice_name")
        val TTS_SPEED_KEY = floatPreferencesKey("tts_speed")
        val TTS_PITCH_KEY = floatPreferencesKey("tts_pitch")
        val TTS_HIGHLIGHT_DELAY_KEY = intPreferencesKey("tts_highlight_delay_ms")
        val TTS_WORD_HIGHLIGHT_KEY = booleanPreferencesKey("tts_word_highlight_enabled")
        val SEASONAL_EFFECTS_ENABLED_KEY = booleanPreferencesKey("seasonal_effects_enabled")
        val HOLIDAY_OVERRIDE_KEY = stringPreferencesKey("holiday_season_override")
        val LAST_HOLIDAY_SOUND_SEASON_KEY = stringPreferencesKey("last_holiday_sound_season")
        val PRIVATE_FOLDER_PASSWORD_HASH_KEY = stringPreferencesKey("private_folder_password_hash")
        val PRIVATE_BOOK_IDS_KEY = stringPreferencesKey("private_book_ids_json")
        val BOTTOM_PROGRESS_MODE_KEY = intPreferencesKey("reader_bottom_progress_mode")
        val READER_TAP_ZONES_HINT_SHOWN_KEY = booleanPreferencesKey("reader_tap_zones_hint_shown")
        val AUTO_FETCH_METADATA_KEY = booleanPreferencesKey("auto_fetch_metadata")
        val BOOK_PAGING_MODES_KEY = stringPreferencesKey("book_paging_modes_json")
        val SAVED_WORDS_KEY = stringPreferencesKey("saved_words_json")
        val EINK_MODE_ENABLED_KEY = booleanPreferencesKey("eink_mode_enabled")
        val PAGE_TURN_SOUND_KEY = stringPreferencesKey("page_turn_sound")
        val PARAGRAPH_SPACING_DP_KEY = floatPreferencesKey("paragraph_spacing_dp")
        val HORIZONTAL_MARGIN_DP_KEY = floatPreferencesKey("horizontal_margin_dp")
        val TEXT_ALIGN_KEY = stringPreferencesKey("reader_text_align")
        val BOOK_CHARACTERS_KEY = stringPreferencesKey("book_characters_json")
        val STREAK_FREEZE_DATES_KEY = stringPreferencesKey("streak_freeze_dates_json")
    }

    val hasCompletedOnboarding: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[HAS_COMPLETED_ONBOARDING_KEY] ?: false
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[HAS_COMPLETED_ONBOARDING_KEY] = completed
        }
    }

    val ttsSelectedVoiceName: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[TTS_VOICE_NAME_KEY]
    }

    suspend fun setTtsSelectedVoice(name: String?) {
        context.dataStore.edit { prefs ->
            if (name == null) {
                prefs.remove(TTS_VOICE_NAME_KEY)
            } else {
                prefs[TTS_VOICE_NAME_KEY] = name
            }
        }
    }

    val ttsSpeed: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[TTS_SPEED_KEY] ?: 1.0f
    }

    suspend fun setTtsSpeed(speed: Float) {
        context.dataStore.edit { prefs ->
            prefs[TTS_SPEED_KEY] = speed
        }
    }

    val ttsPitch: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[TTS_PITCH_KEY] ?: 1.0f
    }

    suspend fun setTtsPitch(pitch: Float) {
        context.dataStore.edit { prefs ->
            prefs[TTS_PITCH_KEY] = pitch
        }
    }

    val ttsHighlightDelayMs: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[TTS_HIGHLIGHT_DELAY_KEY] ?: -1
    }

    suspend fun setTtsHighlightDelay(delayMs: Int) {
        context.dataStore.edit { prefs ->
            prefs[TTS_HIGHLIGHT_DELAY_KEY] = delayMs
        }
    }

    val ttsWordHighlightEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[TTS_WORD_HIGHLIGHT_KEY] ?: true
    }

    suspend fun setTtsWordHighlightEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[TTS_WORD_HIGHLIGHT_KEY] = enabled
        }
    }

    val appFont: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[APP_FONT_KEY] ?: "GOOGLE_SANS"
    }

    suspend fun setAppFont(font: String) {
        context.dataStore.edit { prefs ->
            prefs[APP_FONT_KEY] = font
        }
    }

    fun getCustomFontsDir(): java.io.File = java.io.File(context.filesDir, "custom_fonts").apply { mkdirs() }

    fun getCustomFonts(): List<java.io.File> {
        val dir = getCustomFontsDir()
        return dir.listFiles { file ->
            file.isFile && (file.extension.equals("ttf", ignoreCase = true) || file.extension.equals("otf", ignoreCase = true))
        }?.sortedBy { it.nameWithoutExtension.lowercase() } ?: emptyList()
    }

    suspend fun importCustomFont(uri: android.net.Uri): Result<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            var name = "font_${System.currentTimeMillis()}.ttf"
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIdx != -1) {
                        val fetched = cursor.getString(nameIdx)
                        if (!fetched.isNullOrBlank()) {
                            name = fetched
                        }
                    }
                }
            }
            val sanitizedName = name.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            val dir = getCustomFontsDir()
            val targetFile = java.io.File(dir, sanitizedName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: error("Cannot open input stream for $uri")

            val tf = android.graphics.Typeface.createFromFile(targetFile)
            if (tf == null) {
                targetFile.delete()
                error("Invalid font file")
            }
            sanitizedName
        }
    }

    suspend fun deleteCustomFont(fontFileName: String): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val file = java.io.File(getCustomFontsDir(), fontFileName)
        val deleted = file.delete()
        context.dataStore.edit { prefs ->
            if (prefs[APP_FONT_KEY] == "CUSTOM:$fontFileName") {
                prefs[APP_FONT_KEY] = "GOOGLE_SANS"
            }
        }
        deleted
    }

    val libraryViewMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[LIBRARY_VIEW_MODE_KEY] ?: "LIST"
    }

    suspend fun setLibraryViewMode(mode: String) {
        context.dataStore.edit { prefs ->
            prefs[LIBRARY_VIEW_MODE_KEY] = mode
        }
    }

    val readingStatsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[READING_STATS_ENABLED_KEY] ?: true
    }

    suspend fun setReadingStatsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[READING_STATS_ENABLED_KEY] = enabled
        }
    }

    val materialYouEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[MATERIAL_YOU_ENABLED_KEY] ?: false
    }

    suspend fun setMaterialYouEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[MATERIAL_YOU_ENABLED_KEY] = enabled
        }
    }

    val colorPreset: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[COLOR_PRESET_KEY] ?: "PURPLE"
    }

    suspend fun setColorPreset(preset: String) {
        context.dataStore.edit { prefs ->
            prefs[COLOR_PRESET_KEY] = preset
        }
    }

    val appLanguage: Flow<com.aura.reader.ui.theme.AppLanguage> = context.dataStore.data.map { prefs ->
        val code = prefs[APP_LANGUAGE_KEY] ?: com.aura.reader.ui.theme.AppLanguage.RU.code
        com.aura.reader.ui.theme.AppLanguage.fromCode(code)
    }

    suspend fun updateAppLanguage(language: com.aura.reader.ui.theme.AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[APP_LANGUAGE_KEY] = language.code
        }
    }

    val updateNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[UPDATE_NOTIFICATIONS_KEY] ?: true
    }

    suspend fun setUpdateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[UPDATE_NOTIFICATIONS_KEY] = enabled
        }
    }

    val anonymousAnalyticsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[ANONYMOUS_ANALYTICS_KEY] ?: false
    }

    suspend fun setAnonymousAnalyticsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[ANONYMOUS_ANALYTICS_KEY] = enabled
        }
    }

    val hasTrackedFirstOpen: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[HAS_TRACKED_FIRST_OPEN_KEY] ?: false
    }

    suspend fun setHasTrackedFirstOpen(tracked: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[HAS_TRACKED_FIRST_OPEN_KEY] = tracked
        }
    }

    val lastTrackedVersionCode: Flow<Int?> = context.dataStore.data.map { prefs ->
        prefs[LAST_TRACKED_VERSION_CODE_KEY]
    }

    suspend fun setLastTrackedVersionCode(versionCode: Int) {
        context.dataStore.edit { prefs ->
            prefs[LAST_TRACKED_VERSION_CODE_KEY] = versionCode
        }
    }

    val readerSettings: Flow<ReaderSettings> = context.dataStore.data.map { prefs ->
        val fontSize = prefs[FONT_SIZE_KEY] ?: 18f
        val lineHeight = prefs[LINE_HEIGHT_KEY] ?: 1.5f
        val themeModeStr = prefs[THEME_MODE_KEY] ?: ReaderThemeMode.SYSTEM_DYNAMIC.name
        val fontFamilyStr = prefs[FONT_FAMILY_KEY] ?: ReaderFontFamily.SERIF.name
        val keepScreenOn = prefs[KEEP_SCREEN_ON_KEY] ?: true
        val lightImageBackground = prefs[LIGHT_IMAGE_BG_KEY] ?: true
        val pagingMode = prefs[PAGING_MODE_KEY] ?: false
        val autoHyphenation = prefs[AUTO_HYPHENATION_KEY] ?: true
        val twoColumnModeStr = prefs[TWO_COLUMN_MODE_KEY] ?: TwoColumnMode.AUTO.name
        val pageAnimationStr = prefs[PAGE_ANIMATION_KEY] ?: PageTurnAnimation.SLIDE.name
        val hapticFeedbackEnabled = prefs[HAPTIC_FEEDBACK_KEY] ?: true

        val themeMode = try {
            ReaderThemeMode.valueOf(themeModeStr)
        } catch (e: Exception) {
            ReaderThemeMode.SYSTEM_DYNAMIC
        }

        val fontFamily = try {
            ReaderFontFamily.valueOf(fontFamilyStr)
        } catch (e: Exception) {
            ReaderFontFamily.SERIF
        }

        val twoColumnMode = try {
            TwoColumnMode.valueOf(twoColumnModeStr)
        } catch (e: Exception) {
            TwoColumnMode.AUTO
        }

        val pageAnimation = try {
            PageTurnAnimation.valueOf(pageAnimationStr)
        } catch (e: Exception) {
            PageTurnAnimation.SLIDE
        }

        val fontName = prefs[FONT_NAME_KEY] ?: ""
        val serifFontName = prefs[SERIF_FONT_NAME_KEY] ?: ""
        val sansSerifFontName = prefs[SANS_SERIF_FONT_NAME_KEY] ?: ""
        val monospaceFontName = prefs[MONOSPACE_FONT_NAME_KEY] ?: ""
        val syncThemesWithApp = prefs[SYNC_THEMES_WITH_APP_KEY] ?: false
        val appThemeModeStr = prefs[APP_THEME_MODE_KEY] ?: ReaderThemeMode.SYSTEM_DYNAMIC.name

        val appDesignStyleStr = prefs[APP_DESIGN_STYLE_KEY] ?: AppDesignStyle.LIQUID_GLASS.name
        val appDesignStyle = try {
            AppDesignStyle.valueOf(appDesignStyleStr)
        } catch (e: Exception) {
            AppDesignStyle.LIQUID_GLASS
        }

        val appThemeMode = try {
            ReaderThemeMode.valueOf(appThemeModeStr)
        } catch (e: Exception) {
            ReaderThemeMode.SYSTEM_DYNAMIC
        }

        val bottomProgressMode = prefs[BOTTOM_PROGRESS_MODE_KEY] ?: 0
        val mangaModeRtl = prefs[MANGA_MODE_RTL_KEY] ?: false
        val pageTurnSound = try {
            com.aura.reader.data.model.PageTurnSoundStyle.valueOf(
                prefs[PAGE_TURN_SOUND_KEY] ?: com.aura.reader.data.model.PageTurnSoundStyle.OFF.name
            )
        } catch (_: Exception) {
            com.aura.reader.data.model.PageTurnSoundStyle.OFF
        }
        val paragraphSpacingDp = (prefs[PARAGRAPH_SPACING_DP_KEY] ?: 8f).coerceIn(2f, 24f)
        val horizontalMarginDp = (prefs[HORIZONTAL_MARGIN_DP_KEY] ?: 24f).coerceIn(8f, 44f)
        val textAlign = try {
            com.aura.reader.data.model.ReaderTextAlign.valueOf(
                prefs[TEXT_ALIGN_KEY] ?: com.aura.reader.data.model.ReaderTextAlign.JUSTIFY.name
            )
        } catch (_: Exception) {
            com.aura.reader.data.model.ReaderTextAlign.JUSTIFY
        }

        ReaderSettings(
            fontSizeSp = fontSize,
            lineHeightMultiplier = lineHeight,
            themeMode = themeMode,
            fontFamily = fontFamily,
            keepScreenOn = keepScreenOn,
            lightImageBackground = lightImageBackground,
            pagingMode = pagingMode,
            autoHyphenation = autoHyphenation,
            twoColumnMode = twoColumnMode,
            pageAnimation = pageAnimation,
            hapticFeedbackEnabled = hapticFeedbackEnabled,
            fontName = fontName,
            serifFontName = serifFontName,
            sansSerifFontName = sansSerifFontName,
            monospaceFontName = monospaceFontName,
            syncThemesWithApp = syncThemesWithApp,
            appThemeMode = appThemeMode,
            appDesignStyle = appDesignStyle,
            glassClarity = prefs[GLASS_CLARITY_KEY] ?: 0.85f,
            bottomProgressMode = bottomProgressMode,
            mangaModeRtl = mangaModeRtl,
            pageTurnSound = pageTurnSound,
            paragraphSpacingDp = paragraphSpacingDp,
            horizontalMarginDp = horizontalMarginDp,
            textAlign = textAlign
        )
    }

    val appSettings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val appThemeModeStr = prefs[APP_THEME_MODE_KEY] ?: ReaderThemeMode.SYSTEM_DYNAMIC.name
        val appThemeMode = try {
            ReaderThemeMode.valueOf(appThemeModeStr)
        } catch (e: Exception) {
            ReaderThemeMode.SYSTEM_DYNAMIC
        }

        val langCode = prefs[APP_LANGUAGE_KEY] ?: AppLanguage.RU.code
        val lang = AppLanguage.entries.find { it.code == langCode } ?: AppLanguage.RU

        val appDesignStyleStr = prefs[APP_DESIGN_STYLE_KEY] ?: AppDesignStyle.LIQUID_GLASS.name
        val appDesignStyle = try {
            AppDesignStyle.valueOf(appDesignStyleStr)
        } catch (e: Exception) {
            AppDesignStyle.LIQUID_GLASS
        }

        AppSettings(
            themeMode = appThemeMode,
            language = lang,
            appDesignStyle = appDesignStyle,
            glassClarity = prefs[GLASS_CLARITY_KEY] ?: 0.85f,
            appFont = prefs[APP_FONT_KEY] ?: "GOOGLE_SANS",
            updateNotificationsEnabled = prefs[UPDATE_NOTIFICATIONS_KEY] ?: true,
            anonymousAnalyticsEnabled = prefs[ANONYMOUS_ANALYTICS_KEY] ?: false,
            readingStatsEnabled = prefs[READING_STATS_ENABLED_KEY] ?: true,
            materialYouEnabled = prefs[MATERIAL_YOU_ENABLED_KEY] ?: false,
            colorPreset = prefs[COLOR_PRESET_KEY] ?: "PURPLE",
            seasonalEffectsEnabled = prefs[SEASONAL_EFFECTS_ENABLED_KEY] ?: true,
            holidayOverride = prefs[HOLIDAY_OVERRIDE_KEY] ?: "AUTO",
            customOpdsEnabled = prefs[CUSTOM_OPDS_ENABLED_KEY] ?: false,
            customOpdsUrl = prefs[OPDS_BASE_URL_KEY] ?: "",
            developerModeEnabled = prefs[DEVELOPER_MODE_KEY] ?: false,
            updateChannel = prefs[UPDATE_CHANNEL_KEY] ?: "RELEASE",
            autoFetchMetadataEnabled = prefs[AUTO_FETCH_METADATA_KEY] ?: true,
            libraryViewMode = prefs[LIBRARY_VIEW_MODE_KEY] ?: "LIST",
            eInkModeEnabled = prefs[EINK_MODE_ENABLED_KEY] ?: false
        )
    }

    suspend fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        val current = appSettings.first()
        val updated = transform(current)
        context.dataStore.edit { prefs ->
            prefs[APP_THEME_MODE_KEY] = updated.themeMode.name
            prefs[APP_LANGUAGE_KEY] = updated.language.code
            prefs[APP_DESIGN_STYLE_KEY] = updated.appDesignStyle.name
            prefs[GLASS_CLARITY_KEY] = updated.glassClarity
            prefs[APP_FONT_KEY] = updated.appFont
            prefs[UPDATE_NOTIFICATIONS_KEY] = updated.updateNotificationsEnabled
            prefs[ANONYMOUS_ANALYTICS_KEY] = updated.anonymousAnalyticsEnabled
            prefs[READING_STATS_ENABLED_KEY] = updated.readingStatsEnabled
            prefs[MATERIAL_YOU_ENABLED_KEY] = updated.materialYouEnabled
            prefs[COLOR_PRESET_KEY] = updated.colorPreset
            prefs[SEASONAL_EFFECTS_ENABLED_KEY] = updated.seasonalEffectsEnabled
            prefs[HOLIDAY_OVERRIDE_KEY] = updated.holidayOverride
            prefs[CUSTOM_OPDS_ENABLED_KEY] = updated.customOpdsEnabled
            prefs[OPDS_BASE_URL_KEY] = updated.customOpdsUrl
            prefs[DEVELOPER_MODE_KEY] = updated.developerModeEnabled
            prefs[UPDATE_CHANNEL_KEY] = updated.updateChannel
            prefs[AUTO_FETCH_METADATA_KEY] = updated.autoFetchMetadataEnabled
            prefs[LIBRARY_VIEW_MODE_KEY] = updated.libraryViewMode
            prefs[EINK_MODE_ENABLED_KEY] = updated.eInkModeEnabled
        }
    }

    suspend fun updateBottomProgressMode(mode: Int) {
        context.dataStore.edit { prefs ->
            prefs[BOTTOM_PROGRESS_MODE_KEY] = mode
        }
    }

    suspend fun updateFontSize(fontSizeSp: Float) {
        context.dataStore.edit { prefs ->
            prefs[FONT_SIZE_KEY] = fontSizeSp
        }
    }

    suspend fun updateLineHeight(multiplier: Float) {
        context.dataStore.edit { prefs ->
            prefs[LINE_HEIGHT_KEY] = multiplier
        }
    }

    suspend fun updateThemeMode(themeMode: ReaderThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[THEME_MODE_KEY] = themeMode.name
            if (prefs[SYNC_THEMES_WITH_APP_KEY] == true) {
                prefs[APP_THEME_MODE_KEY] = themeMode.name
            }
        }
    }

    suspend fun setAppDesignStyle(style: AppDesignStyle) {
        context.dataStore.edit { prefs ->
            prefs[APP_DESIGN_STYLE_KEY] = style.name
        }
    }

    suspend fun setGlassClarity(clarity: Float) {
        context.dataStore.edit { prefs ->
            prefs[GLASS_CLARITY_KEY] = clarity.coerceIn(0.2f, 1.0f)
        }
    }

    suspend fun updateAppThemeMode(themeMode: ReaderThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[APP_THEME_MODE_KEY] = themeMode.name
            if (prefs[SYNC_THEMES_WITH_APP_KEY] == true) {
                prefs[THEME_MODE_KEY] = themeMode.name
            }
        }
    }

    suspend fun updateSyncThemesWithApp(sync: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[SYNC_THEMES_WITH_APP_KEY] = sync
            if (sync) {
                val currentReader = prefs[THEME_MODE_KEY] ?: ReaderThemeMode.SYSTEM_DYNAMIC.name
                prefs[APP_THEME_MODE_KEY] = currentReader
            }
        }
    }

    suspend fun updateFontName(fontName: String) {
        context.dataStore.edit { prefs ->
            prefs[FONT_NAME_KEY] = fontName
            val currentFamilyStr = prefs[FONT_FAMILY_KEY] ?: ReaderFontFamily.SERIF.name
            val currentFamily = try {
                ReaderFontFamily.valueOf(currentFamilyStr)
            } catch (e: Exception) {
                ReaderFontFamily.SERIF
            }
            when (currentFamily) {
                ReaderFontFamily.SERIF -> prefs[SERIF_FONT_NAME_KEY] = fontName
                ReaderFontFamily.SANS_SERIF -> prefs[SANS_SERIF_FONT_NAME_KEY] = fontName
                ReaderFontFamily.MONOSPACE -> prefs[MONOSPACE_FONT_NAME_KEY] = fontName
                ReaderFontFamily.SYSTEM_DEFAULT -> {}
            }
        }
    }

    suspend fun updateFontFamily(fontFamily: ReaderFontFamily) {
        context.dataStore.edit { prefs ->
            prefs[FONT_FAMILY_KEY] = fontFamily.name
            val rememberedFont = when (fontFamily) {
                ReaderFontFamily.SERIF -> prefs[SERIF_FONT_NAME_KEY] ?: ""
                ReaderFontFamily.SANS_SERIF -> prefs[SANS_SERIF_FONT_NAME_KEY] ?: ""
                ReaderFontFamily.MONOSPACE -> prefs[MONOSPACE_FONT_NAME_KEY] ?: ""
                ReaderFontFamily.SYSTEM_DEFAULT -> ""
            }
            prefs[FONT_NAME_KEY] = rememberedFont
        }
    }

    suspend fun updateLightImageBackground(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[LIGHT_IMAGE_BG_KEY] = enabled
        }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEEP_SCREEN_ON_KEY] = enabled
        }
    }

    val bookPagingModesJson: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[BOOK_PAGING_MODES_KEY]
    }

    suspend fun setPagingModeForBook(bookId: String, pagingMode: Boolean) {
        context.dataStore.edit { prefs ->
            val currentJson = prefs[BOOK_PAGING_MODES_KEY]
            val json = if (!currentJson.isNullOrBlank()) {
                try {
                    org.json.JSONObject(currentJson)
                } catch (_: Exception) {
                    org.json.JSONObject()
                }
            } else {
                org.json.JSONObject()
            }
            json.put(bookId, pagingMode)
            prefs[BOOK_PAGING_MODES_KEY] = json.toString()
        }
    }

    suspend fun updatePagingMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PAGING_MODE_KEY] = enabled
        }
    }

    suspend fun updateMangaModeRtl(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[MANGA_MODE_RTL_KEY] = enabled
        }
    }

    suspend fun updateAutoHyphenation(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[AUTO_HYPHENATION_KEY] = enabled
        }
    }

    suspend fun updateTwoColumnMode(mode: TwoColumnMode) {
        context.dataStore.edit { prefs ->
            prefs[TWO_COLUMN_MODE_KEY] = mode.name
        }
    }

    suspend fun updatePageAnimation(animation: PageTurnAnimation) {
        context.dataStore.edit { prefs ->
            prefs[PAGE_ANIMATION_KEY] = animation.name
        }
    }

    suspend fun updateHapticFeedbackEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[HAPTIC_FEEDBACK_KEY] = enabled
        }
    }

    suspend fun updatePageTurnSound(style: com.aura.reader.data.model.PageTurnSoundStyle) {
        context.dataStore.edit { prefs ->
            prefs[PAGE_TURN_SOUND_KEY] = style.name
        }
    }

    suspend fun updateParagraphSpacingDp(dp: Float) {
        context.dataStore.edit { prefs ->
            prefs[PARAGRAPH_SPACING_DP_KEY] = dp.coerceIn(2f, 24f)
        }
    }

    suspend fun updateHorizontalMarginDp(dp: Float) {
        context.dataStore.edit { prefs ->
            prefs[HORIZONTAL_MARGIN_DP_KEY] = dp.coerceIn(8f, 44f)
        }
    }

    suspend fun updateTextAlign(align: com.aura.reader.data.model.ReaderTextAlign) {
        context.dataStore.edit { prefs ->
            prefs[TEXT_ALIGN_KEY] = align.name
        }
    }

    // --- Reading Time Stats ---
    val readingStatsJson: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[READING_STATS_KEY]
    }

    private fun getTodayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    val todayReadingMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        val json = prefs[READING_STATS_KEY] ?: "{}"
        try {
            val obj = JSONObject(json)
            val today = getTodayDateString()
            val seconds = obj.optLong(today, 0L)
            (seconds / 60).toInt()
        } catch (e: Exception) {
            0
        }
    }

    suspend fun addReadingSeconds(seconds: Long) {
        if (seconds <= 0) return
        val today = getTodayDateString()
        context.dataStore.edit { prefs ->
            if (prefs[READING_STATS_ENABLED_KEY] == false) return@edit
            val json = prefs[READING_STATS_KEY] ?: "{}"
            val obj = try { JSONObject(json) } catch (e: Exception) { JSONObject() }
            val current = obj.optLong(today, 0L)
            obj.put(today, current + seconds)
            prefs[READING_STATS_KEY] = obj.toString()
        }
    }

    suspend fun resetReadingStats() {
        context.dataStore.edit { prefs ->
            prefs.remove(READING_STATS_KEY)
        }
    }

    val readingStatsData: Flow<ReadingStatsData> = context.dataStore.data.map { prefs ->
        val json = prefs[READING_STATS_KEY] ?: "{}"
        val frozenRaw = prefs[STREAK_FREEZE_DATES_KEY] ?: "[]"
        try {
            val obj = JSONObject(json)
            val frozenDates = mutableSetOf<String>()
            try {
                val fArr = JSONArray(frozenRaw)
                for (i in 0 until fArr.length()) frozenDates.add(fArr.getString(i))
            } catch (_: Exception) {}

            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val todayCal = Calendar.getInstance()
            val todayStr = sdf.format(todayCal.time)
            val todaySeconds = obj.optLong(todayStr, 0L)
            val todayMins = (todaySeconds / 60).toInt()

            var totalSecs = 0L
            var activeDays = 0
            var bestDaySecs = 0L
            var bestDayDate = ""
            val activeDateSet = mutableSetOf<String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val s = obj.optLong(k, 0L)
                if (s > 0) {
                    totalSecs += s
                    activeDays++
                    activeDateSet.add(k)
                    if (s > bestDaySecs) {
                        bestDaySecs = s
                        bestDayDate = k
                    }
                }
            }
            val totalMins = (totalSecs / 60).toInt()
            val avgMins = if (activeDays > 0) (totalMins / activeDays) else todayMins

            fun hasCredit(dateStr: String): Boolean =
                obj.optLong(dateStr, 0L) > 0 || dateStr in frozenDates

            var streak = 0
            val checkCal = Calendar.getInstance()
            if (!hasCredit(todayStr)) {
                checkCal.add(Calendar.DAY_OF_YEAR, -1)
            }
            while (true) {
                val dStr = sdf.format(checkCal.time)
                if (hasCredit(dStr)) {
                    streak++
                    checkCal.add(Calendar.DAY_OF_YEAR, -1)
                } else {
                    break
                }
            }

            // Longest streak across all recorded + frozen days
            val allCredited = (activeDateSet + frozenDates).sorted()
            var longestStreak = streak
            if (allCredited.isNotEmpty()) {
                var run = 1
                var prevMs = sdf.parse(allCredited[0])?.time
                for (i in 1 until allCredited.size) {
                    val curMs = sdf.parse(allCredited[i])?.time
                    if (prevMs != null && curMs != null) {
                        val diffDays = kotlin.math.round((curMs - prevMs).toDouble() / 86_400_000.0).toInt()
                        if (diffDays == 1) {
                            run++
                        } else if (diffDays > 1) {
                            if (run > longestStreak) longestStreak = run
                            run = 1
                        }
                    }
                    prevMs = curMs
                }
                if (run > longestStreak) longestStreak = run
            }

            fun buildRange(daysBack: Int): List<DayReadingStat> {
                val out = ArrayList<DayReadingStat>(daysBack)
                for (offset in (daysBack - 1) downTo 0) {
                    val dayCal = Calendar.getInstance()
                    dayCal.add(Calendar.DAY_OF_YEAR, -offset)
                    val dStr = sdf.format(dayCal.time)
                    val s = obj.optLong(dStr, 0L)
                    out.add(
                        DayReadingStat(
                            dateStr = dStr,
                            dayOfWeek = dayCal.get(Calendar.DAY_OF_WEEK),
                            minutes = (s / 60).toInt(),
                            isToday = (offset == 0)
                        )
                    )
                }
                return out
            }

            val heatmap84 = buildRange(84)
            val last28 = heatmap84.takeLast(28)
            val weekly = heatmap84.takeLast(7)

            ReadingStatsData(
                todayMinutes = todayMins,
                totalMinutes = totalMins,
                currentStreakDays = streak,
                dailyAverageMinutes = avgMins,
                weeklyStats = weekly,
                activeDaysCount = activeDays,
                longestStreakDays = longestStreak,
                bestDayMinutes = (bestDaySecs / 60).toInt(),
                bestDayDate = bestDayDate,
                last28Days = last28,
                heatmap84Days = heatmap84,
                frozenDates = frozenDates,
                isTodayFrozen = todayStr in frozenDates
            )
        } catch (e: Exception) {
            ReadingStatsData()
        }
    }

    val userAverageWpm: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[AVERAGE_WPM_KEY] ?: 200f
    }

    suspend fun updateAverageWpm(wpm: Float) {
        context.dataStore.edit { prefs ->
            prefs[AVERAGE_WPM_KEY] = wpm.coerceIn(80f, 600f)
        }
    }

    suspend fun resetAverageWpm() {
        context.dataStore.edit { prefs ->
            prefs[AVERAGE_WPM_KEY] = 200f
        }
    }


    // --- Bookmarks Management ---
    val bookmarks: Flow<List<Bookmark>> = context.dataStore.data.map { prefs ->
        val json = prefs[BOOKMARKS_KEY] ?: "[]"
        try {
            val arr = JSONArray(json)
            val list = mutableListOf<Bookmark>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Bookmark(
                        id = o.getString("id"),
                        bookId = o.getString("bookId"),
                        chapterIndex = o.getInt("chapterIndex"),
                        scrollOffset = o.optInt("scrollOffset", 0),
                        chapterTitle = o.getString("chapterTitle"),
                        previewText = o.optString("previewText", ""),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun addBookmark(bookmark: Bookmark) {
        context.dataStore.edit { prefs ->
            val json = prefs[BOOKMARKS_KEY] ?: "[]"
            val arr = try { JSONArray(json) } catch (e: Exception) { JSONArray() }
            val o = JSONObject().apply {
                put("id", bookmark.id)
                put("bookId", bookmark.bookId)
                put("chapterIndex", bookmark.chapterIndex)
                put("scrollOffset", bookmark.scrollOffset)
                put("chapterTitle", bookmark.chapterTitle)
                put("previewText", bookmark.previewText)
                put("timestamp", bookmark.timestamp)
            }
            arr.put(o)
            prefs[BOOKMARKS_KEY] = arr.toString()
        }
    }

    suspend fun removeBookmark(id: String) {
        context.dataStore.edit { prefs ->
            val json = prefs[BOOKMARKS_KEY] ?: "[]"
            val arr = try { JSONArray(json) } catch (e: Exception) { JSONArray() }
            val newArr = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.getString("id") != id) {
                    newArr.put(o)
                }
            }
            prefs[BOOKMARKS_KEY] = newArr.toString()
        }
    }

    // --- Quotes Management ---
    val quotes: Flow<List<Quote>> = context.dataStore.data.map { prefs ->
        val json = prefs[QUOTES_KEY] ?: "[]"
        try {
            val arr = JSONArray(json)
            val list = mutableListOf<Quote>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Quote(
                        id = o.getString("id"),
                        bookId = o.getString("bookId"),
                        bookTitle = o.getString("bookTitle"),
                        chapterIndex = o.getInt("chapterIndex"),
                        text = o.getString("text"),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                        color = o.optLong("color", 0xFFFFF59DL),
                        blockIndex = o.optInt("blockIndex", -1)
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun addQuote(quote: Quote) {
        context.dataStore.edit { prefs ->
            val json = prefs[QUOTES_KEY] ?: "[]"
            val arr = try { JSONArray(json) } catch (e: Exception) { JSONArray() }
            val o = JSONObject().apply {
                put("id", quote.id)
                put("bookId", quote.bookId)
                put("bookTitle", quote.bookTitle)
                put("chapterIndex", quote.chapterIndex)
                put("text", quote.text)
                put("timestamp", quote.timestamp)
                put("color", quote.color)
                put("blockIndex", quote.blockIndex)
            }
            arr.put(o)
            prefs[QUOTES_KEY] = arr.toString()
        }
    }

    suspend fun removeQuote(id: String) {
        context.dataStore.edit { prefs ->
            val json = prefs[QUOTES_KEY] ?: "[]"
            val arr = try { JSONArray(json) } catch (e: Exception) { JSONArray() }
            val newArr = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.getString("id") != id) {
                    newArr.put(o)
                }
            }
            prefs[QUOTES_KEY] = newArr.toString()
        }
    }

    // --- Saved Words Management ---
    val savedWords: Flow<List<com.aura.reader.data.model.SavedWord>> = context.dataStore.data.map { prefs ->
        val json = prefs[SAVED_WORDS_KEY] ?: "[]"
        try {
            val arr = JSONArray(json)
            val list = mutableListOf<com.aura.reader.data.model.SavedWord>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    com.aura.reader.data.model.SavedWord(
                        id = o.getString("id"),
                        bookId = o.optString("bookId"),
                        bookTitle = o.optString("bookTitle"),
                        word = o.getString("word"),
                        definition = o.getString("definition"),
                        contextText = o.optString("contextText"),
                        chapterIndex = o.optInt("chapterIndex", 0),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                        isMastered = o.optBoolean("isMastered", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun addSavedWord(word: com.aura.reader.data.model.SavedWord) {
        context.dataStore.edit { prefs ->
            val json = prefs[SAVED_WORDS_KEY] ?: "[]"
            val arr = try { JSONArray(json) } catch (_: Exception) { JSONArray() }
            val o = JSONObject().apply {
                put("id", word.id)
                put("bookId", word.bookId)
                put("bookTitle", word.bookTitle)
                put("word", word.word)
                put("definition", word.definition)
                put("contextText", word.contextText)
                put("chapterIndex", word.chapterIndex)
                put("timestamp", word.timestamp)
                put("isMastered", word.isMastered)
            }
            var updated = false
            for (i in 0 until arr.length()) {
                val existing = arr.getJSONObject(i)
                if (existing.optString("word").equals(word.word, ignoreCase = true) &&
                    existing.optString("bookId") == word.bookId
                ) {
                    arr.put(i, o)
                    updated = true
                    break
                }
            }
            if (!updated) {
                arr.put(o)
            }
            prefs[SAVED_WORDS_KEY] = arr.toString()
        }
    }

    suspend fun removeSavedWord(id: String) {
        context.dataStore.edit { prefs ->
            val json = prefs[SAVED_WORDS_KEY] ?: "[]"
            val arr = try { JSONArray(json) } catch (_: Exception) { JSONArray() }
            val newArr = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.getString("id") != id) {
                    newArr.put(o)
                }
            }
            prefs[SAVED_WORDS_KEY] = newArr.toString()
        }
    }

    suspend fun toggleSavedWordMastered(id: String) {
        context.dataStore.edit { prefs ->
            val json = prefs[SAVED_WORDS_KEY] ?: "[]"
            val arr = try { JSONArray(json) } catch (_: Exception) { JSONArray() }
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("id") == id) {
                    o.put("isMastered", !o.optBoolean("isMastered", false))
                    arr.put(i, o)
                    break
                }
            }
            prefs[SAVED_WORDS_KEY] = arr.toString()
        }
    }

    // --- Recent Books ---
    val recentBooksJson: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[RECENT_BOOKS_KEY]
    }

    suspend fun saveRecentBooksJson(json: String) {
        context.dataStore.edit { prefs ->
            prefs[RECENT_BOOKS_KEY] = json
        }
    }

    /** Apply a validated backup in one atomic edit. Existing books are retained. */
    internal suspend fun restoreBackupMetadata(manifest: JSONObject) {
        context.dataStore.edit { prefs ->
            fun merge(current: String?, incoming: JSONArray): String {
                val byId = linkedMapOf<String, JSONObject>()
                val old = JSONArray(current ?: "[]")
                for (i in 0 until old.length()) {
                    val item = old.getJSONObject(i)
                    byId[item.getString("id")] = item
                }
                for (i in 0 until incoming.length()) {
                    val item = incoming.getJSONObject(i)
                    byId[item.getString("id")] = item
                }
                return JSONArray(byId.values.toList()).toString()
            }
            prefs[RECENT_BOOKS_KEY] = merge(prefs[RECENT_BOOKS_KEY], JSONArray(manifest.getString("recentBooksJson")))
            manifest.optJSONArray("bookmarks")?.let { prefs[BOOKMARKS_KEY] = merge(prefs[BOOKMARKS_KEY], it) }
            manifest.optJSONArray("quotes")?.let { prefs[QUOTES_KEY] = merge(prefs[QUOTES_KEY], it) }
            manifest.optJSONArray("savedWords")?.let { prefs[SAVED_WORDS_KEY] = merge(prefs[SAVED_WORDS_KEY], it) }
            manifest.optJSONArray("userCollections")?.let { incoming ->
                val names = linkedSetOf<String>()
                val old = JSONArray(prefs[USER_COLLECTIONS_KEY] ?: "[]")
                for (i in 0 until old.length()) names.add(old.getString(i))
                for (i in 0 until incoming.length()) names.add(incoming.getString(i))
                prefs[USER_COLLECTIONS_KEY] = JSONArray(names.toList()).toString()
            }
            manifest.optJSONObject("readingStats")?.let { incoming ->
                val current = try { JSONObject(prefs[READING_STATS_KEY] ?: "{}") } catch (e: Exception) { JSONObject() }
                for (key in incoming.keys()) {
                    val incomingSec = incoming.optLong(key, 0L)
                    val currSec = current.optLong(key, 0L)
                    current.put(key, maxOf(currSec, incomingSec))
                }
                prefs[READING_STATS_KEY] = current.toString()
            }
            manifest.optJSONObject("settings")?.let { settings ->
                if (settings.has("fontSize")) prefs[FONT_SIZE_KEY] = settings.getDouble("fontSize").toFloat()
                if (settings.has("lineHeight")) prefs[LINE_HEIGHT_KEY] = settings.getDouble("lineHeight").toFloat()
                if (settings.has("themeMode")) prefs[THEME_MODE_KEY] = settings.getString("themeMode")
                if (settings.has("fontFamily")) prefs[FONT_FAMILY_KEY] = settings.getString("fontFamily")
                if (settings.has("keepScreenOn")) prefs[KEEP_SCREEN_ON_KEY] = settings.getBoolean("keepScreenOn")
                if (settings.has("pagingMode")) prefs[PAGING_MODE_KEY] = settings.getBoolean("pagingMode")
                if (settings.has("statsEnabled")) prefs[READING_STATS_ENABLED_KEY] = settings.getBoolean("statsEnabled")
                if (settings.has("materialYou")) prefs[MATERIAL_YOU_ENABLED_KEY] = settings.getBoolean("materialYou")
                if (settings.has("colorPreset")) prefs[COLOR_PRESET_KEY] = settings.getString("colorPreset")
                if (settings.has("updateNotifications")) prefs[UPDATE_NOTIFICATIONS_KEY] = settings.getBoolean("updateNotifications")
                if (settings.has("catalogUrl")) prefs[OPDS_BASE_URL_KEY] = settings.getString("catalogUrl")
                if (settings.has("appLanguage")) prefs[APP_LANGUAGE_KEY] = settings.getString("appLanguage")
                if (settings.has("fontName")) prefs[FONT_NAME_KEY] = settings.getString("fontName")
                if (settings.has("serifFontName")) prefs[SERIF_FONT_NAME_KEY] = settings.getString("serifFontName")
                if (settings.has("sansSerifFontName")) prefs[SANS_SERIF_FONT_NAME_KEY] = settings.getString("sansSerifFontName")
                if (settings.has("monospaceFontName")) prefs[MONOSPACE_FONT_NAME_KEY] = settings.getString("monospaceFontName")
                if (settings.has("lightImageBackground")) prefs[LIGHT_IMAGE_BG_KEY] = settings.getBoolean("lightImageBackground")
                if (settings.has("autoHyphenation")) prefs[AUTO_HYPHENATION_KEY] = settings.getBoolean("autoHyphenation")
                if (settings.has("twoColumnMode")) prefs[TWO_COLUMN_MODE_KEY] = settings.getString("twoColumnMode")
                if (settings.has("pageAnimation")) prefs[PAGE_ANIMATION_KEY] = settings.getString("pageAnimation")
                if (settings.has("hapticFeedbackEnabled")) prefs[HAPTIC_FEEDBACK_KEY] = settings.getBoolean("hapticFeedbackEnabled")
                if (settings.has("syncThemesWithApp")) prefs[SYNC_THEMES_WITH_APP_KEY] = settings.getBoolean("syncThemesWithApp")
                if (settings.has("appThemeMode")) prefs[APP_THEME_MODE_KEY] = settings.getString("appThemeMode")
                if (settings.has("appDesignStyle")) prefs[APP_DESIGN_STYLE_KEY] = settings.getString("appDesignStyle")
                if (settings.has("glassClarity")) prefs[GLASS_CLARITY_KEY] = settings.getDouble("glassClarity").toFloat()
                if (settings.has("libraryViewMode")) prefs[LIBRARY_VIEW_MODE_KEY] = settings.getString("libraryViewMode")
                if (settings.has("librarySortOrder")) prefs[LIBRARY_SORT_ORDER_KEY] = settings.getString("librarySortOrder")
                if (settings.has("customBookOrder")) prefs[CUSTOM_BOOK_ORDER_KEY] = settings.getString("customBookOrder")
                if (settings.has("autoFetchMetadata")) prefs[AUTO_FETCH_METADATA_KEY] = settings.getBoolean("autoFetchMetadata")
                if (settings.has("customOpdsEnabled")) prefs[CUSTOM_OPDS_ENABLED_KEY] = settings.getBoolean("customOpdsEnabled")
                if (settings.has("userAverageWpm")) prefs[AVERAGE_WPM_KEY] = settings.getDouble("userAverageWpm").toFloat()
                if (settings.has("seasonalEffectsEnabled")) prefs[SEASONAL_EFFECTS_ENABLED_KEY] = settings.getBoolean("seasonalEffectsEnabled")
                if (settings.has("mangaModeRtl")) prefs[MANGA_MODE_RTL_KEY] = settings.getBoolean("mangaModeRtl")
                if (settings.has("eInkModeEnabled")) prefs[EINK_MODE_ENABLED_KEY] = settings.getBoolean("eInkModeEnabled")
                if (manifest.has("bookPagingModes")) prefs[BOOK_PAGING_MODES_KEY] = manifest.getJSONObject("bookPagingModes").toString()
            }
        }
    }

    // --- OPDS Catalog Integration ---
    val catalogSearchHistory: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[OPDS_HISTORY_KEY] ?: return@map emptyList()
        try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveCatalogSearchQuery(query: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[OPDS_HISTORY_KEY] ?: "[]"
            val current = try {
                val arr = JSONArray(raw)
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) list.add(arr.getString(i))
                list
            } catch (e: Exception) {
                mutableListOf<String>()
            }
            current.remove(query)
            current.add(0, query)
            val trimmed = current.take(10)
            val newArr = JSONArray()
            for (item in trimmed) newArr.put(item)
            prefs[OPDS_HISTORY_KEY] = newArr.toString()
        }
    }

    suspend fun removeCatalogSearchQuery(query: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[OPDS_HISTORY_KEY] ?: "[]"
            val current = try {
                val arr = JSONArray(raw)
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) list.add(arr.getString(i))
                list
            } catch (e: Exception) {
                mutableListOf<String>()
            }
            current.remove(query)
            val newArr = JSONArray()
            for (item in current) newArr.put(item)
            prefs[OPDS_HISTORY_KEY] = newArr.toString()
        }
    }

    suspend fun clearCatalogSearchHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(OPDS_HISTORY_KEY)
        }
    }

    val librarySearchHistory: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[LIBRARY_SEARCH_HISTORY_KEY] ?: return@map emptyList()
        try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveLibrarySearchQuery(query: String) {
        val q = query.trim()
        if (q.isBlank()) return
        context.dataStore.edit { prefs ->
            val raw = prefs[LIBRARY_SEARCH_HISTORY_KEY] ?: "[]"
            val current = try {
                val arr = JSONArray(raw)
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) list.add(arr.getString(i))
                list
            } catch (e: Exception) {
                mutableListOf<String>()
            }
            current.remove(q)
            current.add(0, q)
            val trimmed = current.take(10)
            val newArr = JSONArray()
            for (item in trimmed) newArr.put(item)
            prefs[LIBRARY_SEARCH_HISTORY_KEY] = newArr.toString()
        }
    }

    suspend fun removeLibrarySearchQuery(query: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[LIBRARY_SEARCH_HISTORY_KEY] ?: "[]"
            val current = try {
                val arr = JSONArray(raw)
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) list.add(arr.getString(i))
                list
            } catch (e: Exception) {
                mutableListOf<String>()
            }
            current.remove(query)
            val newArr = JSONArray()
            for (item in current) newArr.put(item)
            prefs[LIBRARY_SEARCH_HISTORY_KEY] = newArr.toString()
        }
    }

    suspend fun clearLibrarySearchHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(LIBRARY_SEARCH_HISTORY_KEY)
        }
    }

    val catalogBaseUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[OPDS_BASE_URL_KEY] ?: com.aura.reader.data.opds.OpdsService.DEFAULT_BASE_URL
    }

    suspend fun setCatalogBaseUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[OPDS_BASE_URL_KEY] = url.trim()
        }
    }

    val customOpdsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[CUSTOM_OPDS_ENABLED_KEY] ?: false
    }

    suspend fun setCustomOpdsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[CUSTOM_OPDS_ENABLED_KEY] = enabled
        }
    }

    // --- User Collections ---
    val userCollections: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[USER_COLLECTIONS_KEY] ?: return@map emptyList()
        try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveUserCollections(collections: List<String>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            for (c in collections) arr.put(c)
            prefs[USER_COLLECTIONS_KEY] = arr.toString()
        }
    }

    suspend fun addUserCollection(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val raw = prefs[USER_COLLECTIONS_KEY] ?: "[]"
            val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            if (!list.contains(trimmed)) {
                list.add(trimmed)
                val newArr = JSONArray()
                for (item in list) newArr.put(item)
                prefs[USER_COLLECTIONS_KEY] = newArr.toString()
            }
        }
    }

    suspend fun removeUserCollection(name: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[USER_COLLECTIONS_KEY] ?: "[]"
            val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
            val newArr = JSONArray()
            for (i in 0 until arr.length()) {
                val item = arr.getString(i)
                if (item != name) newArr.put(item)
            }
            prefs[USER_COLLECTIONS_KEY] = newArr.toString()
        }
    }

    // --- Developer Mode & Beta Channel ---
    val developerModeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[DEVELOPER_MODE_KEY] ?: false
    }

    suspend fun setDeveloperModeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[DEVELOPER_MODE_KEY] = enabled
        }
    }

    val updateChannel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[UPDATE_CHANNEL_KEY] ?: "RELEASE"
    }

    suspend fun setUpdateChannel(channel: String) {
        context.dataStore.edit { prefs ->
            prefs[UPDATE_CHANNEL_KEY] = channel
        }
    }

    // --- Holiday & Seasonal Events ---
    val seasonalEffectsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[SEASONAL_EFFECTS_ENABLED_KEY] ?: true
    }

    suspend fun setSeasonalEffectsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[SEASONAL_EFFECTS_ENABLED_KEY] = enabled
        }
    }

    val holidayOverride: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[HOLIDAY_OVERRIDE_KEY] ?: "AUTO"
    }

    suspend fun setHolidayOverride(override: String) {
        context.dataStore.edit { prefs ->
            prefs[HOLIDAY_OVERRIDE_KEY] = override
        }
    }

    val lastHolidaySoundSeason: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[LAST_HOLIDAY_SOUND_SEASON_KEY] ?: ""
    }

    suspend fun setLastHolidaySoundSeason(seasonId: String) {
        context.dataStore.edit { prefs ->
            prefs[LAST_HOLIDAY_SOUND_SEASON_KEY] = seasonId
        }
    }

    val skippedUpdateVersion: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[SKIPPED_UPDATE_VERSION_KEY] ?: ""
    }

    suspend fun setSkippedUpdateVersion(version: String) {
        context.dataStore.edit { prefs ->
            prefs[SKIPPED_UPDATE_VERSION_KEY] = version
        }
    }

    // --- VPN Notice ---
    val vpnNoticeDismissed: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[VPN_NOTICE_DISMISSED_KEY] ?: false
    }

    suspend fun setVpnNoticeDismissed(dismissed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[VPN_NOTICE_DISMISSED_KEY] = dismissed
        }
    }

    // --- Library Sorting & Custom Order ---
    val librarySortOrder: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[LIBRARY_SORT_ORDER_KEY] ?: "RECENT"
    }

    suspend fun setLibrarySortOrder(order: String) {
        context.dataStore.edit { prefs ->
            prefs[LIBRARY_SORT_ORDER_KEY] = order
        }
    }

    val customBookOrder: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[CUSTOM_BOOK_ORDER_KEY] ?: "[]"
        try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveCustomBookOrder(order: List<String>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            for (id in order) arr.put(id)
            prefs[CUSTOM_BOOK_ORDER_KEY] = arr.toString()
        }
    }

    // --- Private Folder ---
    val privateFolderPasswordHash: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PRIVATE_FOLDER_PASSWORD_HASH_KEY] ?: ""
    }

    val privateBookIds: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[PRIVATE_BOOK_IDS_KEY] ?: "[]"
        try {
            val arr = JSONArray(raw)
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) set.add(arr.getString(i))
            set
        } catch (e: Exception) {
            emptySet()
        }
    }

    private fun hashLegacy(password: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hashWithSalt(password: String, saltHex: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val combined = "$saltHex:$password".toByteArray(Charsets.UTF_8)
        val hashHex = digest.digest(combined).joinToString("") { "%02x".format(it) }
        return "$saltHex\$$hashHex"
    }

    suspend fun setPrivateFolderPassword(password: String) {
        val saltBytes = ByteArray(16)
        java.security.SecureRandom().nextBytes(saltBytes)
        val saltHex = saltBytes.joinToString("") { "%02x".format(it) }
        val saltedHash = hashWithSalt(password, saltHex)
        context.dataStore.edit { prefs ->
            prefs[PRIVATE_FOLDER_PASSWORD_HASH_KEY] = saltedHash
        }
    }

    suspend fun verifyPrivateFolderPassword(password: String): Boolean {
        val currentHash = context.dataStore.data.first()[PRIVATE_FOLDER_PASSWORD_HASH_KEY] ?: ""
        if (currentHash.isEmpty()) return false
        return if (currentHash.contains("$")) {
            val parts = currentHash.split("$", limit = 2)
            val saltHex = parts[0]
            val expectedHash = parts[1]
            val calculated = hashWithSalt(password, saltHex).substringAfter("$")
            calculated == expectedHash
        } else {
            // Backward-compatible check with automatic salted upgrade
            if (hashLegacy(password) == currentHash) {
                setPrivateFolderPassword(password)
                true
            } else {
                false
            }
        }
    }

    suspend fun addBooksToPrivateFolder(bookIds: Collection<String>) {
        context.dataStore.edit { prefs ->
            val current = mutableSetOf<String>()
            val raw = prefs[PRIVATE_BOOK_IDS_KEY] ?: "[]"
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) current.add(arr.getString(i))
            } catch (_: Exception) {}
            current.addAll(bookIds)
            val out = JSONArray()
            for (id in current) out.put(id)
            prefs[PRIVATE_BOOK_IDS_KEY] = out.toString()
        }
    }

    suspend fun removeBookFromPrivateFolder(bookId: String) {
        context.dataStore.edit { prefs ->
            val current = mutableSetOf<String>()
            val raw = prefs[PRIVATE_BOOK_IDS_KEY] ?: "[]"
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) current.add(arr.getString(i))
            } catch (_: Exception) {}
            current.remove(bookId)
            val out = JSONArray()
            for (id in current) out.put(id)
            prefs[PRIVATE_BOOK_IDS_KEY] = out.toString()
        }
    }

    suspend fun removeBooksFromPrivateFolder(bookIds: Collection<String>) {
        context.dataStore.edit { prefs ->
            val current = mutableSetOf<String>()
            val raw = prefs[PRIVATE_BOOK_IDS_KEY] ?: "[]"
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) current.add(arr.getString(i))
            } catch (_: Exception) {}
            current.removeAll(bookIds.toSet())
            val out = JSONArray()
            for (id in current) out.put(id)
            prefs[PRIVATE_BOOK_IDS_KEY] = out.toString()
        }
    }

    // --- Per-Book Characters Directory ---

    val bookCharacters: Flow<List<com.aura.reader.data.model.BookCharacter>> = context.dataStore.data.map { prefs ->
        val raw = prefs[BOOK_CHARACTERS_KEY] ?: "[]"
        try {
            val arr = JSONArray(raw)
            val list = mutableListOf<com.aura.reader.data.model.BookCharacter>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    com.aura.reader.data.model.BookCharacter(
                        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                        bookId = obj.getString("bookId"),
                        name = obj.getString("name"),
                        role = obj.optString("role", ""),
                        notes = obj.optString("notes", ""),
                        firstChapterIndex = obj.optInt("firstChapterIndex", 0),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
            list.sortedBy { it.name.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveBookCharacter(character: com.aura.reader.data.model.BookCharacter) {
        context.dataStore.edit { prefs ->
            val raw = prefs[BOOK_CHARACTERS_KEY] ?: "[]"
            val list = mutableListOf<com.aura.reader.data.model.BookCharacter>()
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        com.aura.reader.data.model.BookCharacter(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            bookId = obj.getString("bookId"),
                            name = obj.getString("name"),
                            role = obj.optString("role", ""),
                            notes = obj.optString("notes", ""),
                            firstChapterIndex = obj.optInt("firstChapterIndex", 0),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            } catch (_: Exception) {}
            val idx = list.indexOfFirst { it.id == character.id }
            if (idx >= 0) list[idx] = character else list.add(character)
            val out = JSONArray()
            for (c in list) {
                out.put(JSONObject().apply {
                    put("id", c.id)
                    put("bookId", c.bookId)
                    put("name", c.name)
                    put("role", c.role)
                    put("notes", c.notes)
                    put("firstChapterIndex", c.firstChapterIndex)
                    put("timestamp", c.timestamp)
                })
            }
            prefs[BOOK_CHARACTERS_KEY] = out.toString()
        }
    }

    suspend fun removeBookCharacter(id: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[BOOK_CHARACTERS_KEY] ?: "[]"
            val out = JSONArray()
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    if (obj.optString("id") != id) out.put(obj)
                }
            } catch (_: Exception) {}
            prefs[BOOK_CHARACTERS_KEY] = out.toString()
        }
    }

    // --- Streak Freeze Dates (YYYY-MM-DD) ---

    val streakFreezeDates: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[STREAK_FREEZE_DATES_KEY] ?: "[]"
        try {
            val arr = JSONArray(raw)
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) set.add(arr.getString(i))
            set
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun toggleStreakFreezeDate(dateKey: String): Boolean {
        var added = false
        context.dataStore.edit { prefs ->
            val raw = prefs[STREAK_FREEZE_DATES_KEY] ?: "[]"
            val set = mutableSetOf<String>()
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) set.add(arr.getString(i))
            } catch (_: Exception) {}
            if (dateKey in set) {
                set.remove(dateKey)
                added = false
            } else {
                set.add(dateKey)
                added = true
            }
            val out = JSONArray()
            for (d in set.sorted()) out.put(d)
            prefs[STREAK_FREEZE_DATES_KEY] = out.toString()
        }
        return added
    }

    // --- Reader Tap Zones Tutorial ---
    val readerTapZonesHintShown: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[READER_TAP_ZONES_HINT_SHOWN_KEY] ?: false
    }

    suspend fun setReaderTapZonesHintShown(shown: Boolean = true) {
        context.dataStore.edit { prefs ->
            prefs[READER_TAP_ZONES_HINT_SHOWN_KEY] = shown
        }
    }

    val autoFetchMetadataEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[AUTO_FETCH_METADATA_KEY] ?: true
    }

    suspend fun setAutoFetchMetadataEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[AUTO_FETCH_METADATA_KEY] = enabled
        }
    }
}
