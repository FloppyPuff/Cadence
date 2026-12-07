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
    val useDynamicColor: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val motionSpeed: MotionSpeedPreset = MotionSpeedPreset.SMOOTH,
    val notificationGuideCompleted: Boolean = false,
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore: DataStore<Preferences> get() = context.userPreferencesDataStore

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            activeScheduleId = prefs[KEY_ACTIVE_SCHEDULE_ID],
            themeMode = prefs[KEY_THEME_MODE]
                ?.let { raw -> runCatching { LinenThemeMode.valueOf(raw) }.getOrNull() }
                ?: LinenThemeMode.SYSTEM,
            useDynamicColor = prefs[KEY_USE_DYNAMIC_COLOR] ?: false,
            hapticsEnabled = prefs[KEY_HAPTICS_ENABLED] ?: true,
            motionSpeed = prefs[KEY_MOTION_SPEED]
                ?.let { raw -> runCatching { MotionSpeedPreset.valueOf(raw) }.getOrNull() }
                ?: MotionSpeedPreset.SMOOTH,
            notificationGuideCompleted = prefs[KEY_NOTIFICATION_GUIDE_COMPLETED] ?: false,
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

    suspend fun setUseDynamicColor(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_USE_DYNAMIC_COLOR] = enabled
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

    suspend fun setNotificationGuideCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_NOTIFICATION_GUIDE_COMPLETED] = completed
        }
    }

    companion object {
        private val KEY_ACTIVE_SCHEDULE_ID = longPreferencesKey("active_schedule_id")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        private val KEY_MOTION_SPEED = stringPreferencesKey("motion_speed")
        private val KEY_NOTIFICATION_GUIDE_COMPLETED = booleanPreferencesKey("notification_guide_completed")
    }
}
