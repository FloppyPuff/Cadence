package app.cadence.android.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.schedule.TodayLayoutStyle
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.LinenDisplayFont
import app.cadence.android.ui.theme.LinenThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_prefs",
)

data class UserPreferences(
    val activeScheduleId: Long? = null,
    val themeMode: LinenThemeMode = LinenThemeMode.SYSTEM,
    val colorScheme: LinenColorScheme = LinenColorScheme.SOFT_BENTO,
    val displayFont: LinenDisplayFont = LinenDisplayFont.Default,
    val hapticsEnabled: Boolean = true,
    val motionSpeed: MotionSpeedPreset = MotionSpeedPreset.SMOOTH,
    val todayLayoutStyle: TodayLayoutStyle = TodayLayoutStyle.Default,
    val notificationGuideCompleted: Boolean = false,
    val christmasSnowEnabled: Boolean = true,
    val glassBlurEnabled: Boolean = true,
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore: DataStore<Preferences> get() = context.userPreferencesDataStore

    // 兼容旧版覆盖安装：旧持久化键 `use_dynamic_color` 自动安全忽略；废弃枚举平滑回落至双精品配色。
    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            activeScheduleId = prefs[KEY_ACTIVE_SCHEDULE_ID],
            themeMode = prefs[KEY_THEME_MODE]
                ?.let { raw -> runCatching { LinenThemeMode.valueOf(raw) }.getOrNull() }
                ?: LinenThemeMode.SYSTEM,
            colorScheme = when (val raw = prefs[KEY_COLOR_SCHEME]) {
                null -> LinenColorScheme.SOFT_BENTO
                "MINIMAL_MONO" -> LinenColorScheme.PURE_MONO
                else -> runCatching { LinenColorScheme.valueOf(raw) }.getOrDefault(LinenColorScheme.SOFT_BENTO)
            },
            displayFont = LinenDisplayFont.fromStorage(prefs[KEY_DISPLAY_FONT]),
            hapticsEnabled = prefs[KEY_HAPTICS_ENABLED] ?: true,
            // 旧版已移除的「OFF（关闭）」档会在这里安全回落为默认 SMOOTH。
            motionSpeed = prefs[KEY_MOTION_SPEED]
                ?.let { raw -> runCatching { MotionSpeedPreset.valueOf(raw) }.getOrNull() }
                ?: MotionSpeedPreset.SMOOTH,
            todayLayoutStyle = TodayLayoutStyle.fromStorage(prefs[KEY_TODAY_LAYOUT_STYLE]),
            notificationGuideCompleted = prefs[KEY_NOTIFICATION_GUIDE_COMPLETED] ?: false,
            christmasSnowEnabled = prefs[KEY_CHRISTMAS_SNOW_ENABLED] ?: true,
            glassBlurEnabled = prefs[KEY_GLASS_BLUR_ENABLED] ?: true,
        )
    }

    suspend fun setActiveScheduleId(scheduleId: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_SCHEDULE_ID] = scheduleId
        }
    }

    suspend fun setThemeMode(mode: LinenThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setColorScheme(scheme: LinenColorScheme) {
        dataStore.edit { prefs ->
            prefs[KEY_COLOR_SCHEME] = scheme.name
        }
    }

    suspend fun setDisplayFont(font: LinenDisplayFont) {
        dataStore.edit { prefs ->
            prefs[KEY_DISPLAY_FONT] = font.name
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setMotionSpeed(preset: MotionSpeedPreset) {
        dataStore.edit { prefs ->
            prefs[KEY_MOTION_SPEED] = preset.name
        }
    }

    suspend fun setTodayLayoutStyle(style: TodayLayoutStyle) {
        dataStore.edit { prefs ->
            prefs[KEY_TODAY_LAYOUT_STYLE] = style.name
        }
    }

    suspend fun setNotificationGuideCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_NOTIFICATION_GUIDE_COMPLETED] = completed
        }
    }

    suspend fun setChristmasSnowEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_CHRISTMAS_SNOW_ENABLED] = enabled
        }
    }

    suspend fun setGlassBlurEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_GLASS_BLUR_ENABLED] = enabled
        }
    }

    companion object {
        private val KEY_ACTIVE_SCHEDULE_ID = longPreferencesKey("active_schedule_id")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_COLOR_SCHEME = stringPreferencesKey("color_scheme")
        private val KEY_DISPLAY_FONT = stringPreferencesKey("display_font")
        private val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        private val KEY_MOTION_SPEED = stringPreferencesKey("motion_speed")
        private val KEY_TODAY_LAYOUT_STYLE = stringPreferencesKey("today_layout_style")
        private val KEY_NOTIFICATION_GUIDE_COMPLETED = booleanPreferencesKey("notification_guide_completed")
        private val KEY_CHRISTMAS_SNOW_ENABLED = booleanPreferencesKey("christmas_snow_enabled")
        private val KEY_GLASS_BLUR_ENABLED = booleanPreferencesKey("glass_blur_enabled")
    }
}
