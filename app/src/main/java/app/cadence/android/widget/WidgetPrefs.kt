package app.cadence.android.widget

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

enum class WidgetThemeMode(val label: String) {
    FOLLOW_SYSTEM("跟随系统"),
    PAPER_LIGHT("浅色"),
    OBSIDIAN_DARK("深色"),
    MATERIAL_YOU("动态取色"),
    CUSTOM_ALPHA("半透明"),
    CHRISTMAS("圣诞"),
}

enum class WidgetTextColorMode(val label: String) {
    AUTO("自动"),
    FORCE_LIGHT("浅色"),
    FORCE_DARK("深色"),
}

object WidgetPrefsKeys {
    val SCHEDULE_ID = longPreferencesKey("schedule_id")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val BACKGROUND_ALPHA = floatPreferencesKey("bg_alpha")
    val TEXT_COLOR_MODE = stringPreferencesKey("text_color_mode")
    val FONT_SIZE_DELTA = intPreferencesKey("font_size_delta") // -1, 0, +1
    val HIDE_FINISHED = booleanPreferencesKey("hide_finished")
    val AUTO_SWITCH_TOMORROW = booleanPreferencesKey("auto_tomorrow")
    val SHOW_WEEKEND = booleanPreferencesKey("show_weekend")
    val VIEW_DAY_OFFSET = intPreferencesKey("view_day_offset") // 0 = 今日, 1 = 明日
    val SUPPRESS_AUTO_TOMORROW_DATE = stringPreferencesKey("suppress_auto_tomorrow_date")
}

data class WidgetInstanceConfig(
    val scheduleId: Long = -1L,
    val themeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_SYSTEM,
    val backgroundAlpha: Float = 0.95f,
    val textColorMode: WidgetTextColorMode = WidgetTextColorMode.AUTO,
    val fontSizeDelta: Int = 0,
    val hideFinished: Boolean = false,
    val autoSwitchTomorrow: Boolean = true,
    val showWeekend: Boolean = true,
    val viewDayOffset: Int = 0,
    val suppressAutoTomorrowDate: String? = null,
) {
    companion object {
        fun fromPreferences(prefs: Preferences): WidgetInstanceConfig {
            val theme = prefs[WidgetPrefsKeys.THEME_MODE]
                ?.let { runCatching { WidgetThemeMode.valueOf(it) }.getOrNull() }
                ?: WidgetThemeMode.FOLLOW_SYSTEM
            val textMode = prefs[WidgetPrefsKeys.TEXT_COLOR_MODE]
                ?.let { runCatching { WidgetTextColorMode.valueOf(it) }.getOrNull() }
                ?: WidgetTextColorMode.AUTO
            return WidgetInstanceConfig(
                scheduleId = prefs[WidgetPrefsKeys.SCHEDULE_ID] ?: -1L,
                themeMode = theme,
                backgroundAlpha = (prefs[WidgetPrefsKeys.BACKGROUND_ALPHA] ?: 0.95f).coerceIn(0f, 1f),
                textColorMode = textMode,
                fontSizeDelta = (prefs[WidgetPrefsKeys.FONT_SIZE_DELTA] ?: 0).coerceIn(-1, 2),
                hideFinished = prefs[WidgetPrefsKeys.HIDE_FINISHED] ?: false,
                autoSwitchTomorrow = prefs[WidgetPrefsKeys.AUTO_SWITCH_TOMORROW] ?: true,
                showWeekend = prefs[WidgetPrefsKeys.SHOW_WEEKEND] ?: true,
                viewDayOffset = (prefs[WidgetPrefsKeys.VIEW_DAY_OFFSET] ?: 0).coerceIn(0, 1),
                suppressAutoTomorrowDate = prefs[WidgetPrefsKeys.SUPPRESS_AUTO_TOMORROW_DATE],
            )
        }
    }
}
