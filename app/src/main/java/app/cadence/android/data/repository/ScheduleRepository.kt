package app.cadence.android.data.repository

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateWithSlots
import app.cadence.android.data.local.prefs.UserPreferences
import app.cadence.android.data.parser.BackupRestoreMode
import app.cadence.android.data.parser.ParsedCourseItem
import app.cadence.android.data.parser.ScheduleBackupPayload
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.schedule.TodayLayoutStyle
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.LinenDisplayFont
import app.cadence.android.ui.theme.LinenThemeMode
import kotlinx.coroutines.flow.Flow

interface ScheduleRepository {
    val userPreferences: Flow<UserPreferences>

    suspend fun ensureInitialized(): Long

    fun observeAllSchedules(): Flow<List<ScheduleTableEntity>>
    fun observeActiveSchedule(): Flow<ScheduleTableEntity?>
    fun observeTimeTableTemplates(): Flow<List<TimeTableTemplateWithSlots>>
    fun observeTimeTableTemplate(templateId: Long): Flow<TimeTableTemplateWithSlots?>
    fun observeCoursesWithNodes(scheduleId: Long): Flow<List<CourseWithNodes>>
    fun observeSwaps(scheduleId: Long): Flow<List<ScheduleSwapEntity>>

    suspend fun selectActiveSchedule(scheduleId: Long)
    suspend fun createSchedule(schedule: ScheduleTableEntity): Long
    suspend fun updateSchedule(schedule: ScheduleTableEntity)
    suspend fun deleteSchedule(schedule: ScheduleTableEntity)
    suspend fun deleteScheduleSafely(schedule: ScheduleTableEntity): Result<Unit>

    suspend fun upsertCourse(course: CourseEntity, nodes: List<CourseTimeNodeEntity>): Long
    suspend fun deleteCourse(courseId: Long)
    suspend fun deleteCourseNode(courseId: Long, nodeId: Long)

    suspend fun saveTemplateWithSlots(template: TimeTableTemplateEntity, slots: List<TimeSlotEntity>): Long
    suspend fun deleteTemplate(template: TimeTableTemplateEntity)
    suspend fun deleteTemplateSafely(template: TimeTableTemplateEntity): Result<Unit>

    suspend fun upsertSwap(swap: ScheduleSwapEntity): Long
    suspend fun deleteSwap(swapId: Long)

    suspend fun importParsedCourses(
        items: List<ParsedCourseItem>,
        targetScheduleId: Long?,
        newScheduleName: String?,
        mergeSameName: Boolean,
    ): Long

    suspend fun exportFullBackup(): ScheduleBackupPayload
    suspend fun restoreFullBackup(payload: ScheduleBackupPayload, mode: BackupRestoreMode): Int

    suspend fun setThemeMode(mode: LinenThemeMode)
    suspend fun setColorScheme(scheme: LinenColorScheme)
    suspend fun setDisplayFont(font: LinenDisplayFont)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setMotionSpeed(preset: MotionSpeedPreset)
    suspend fun setTodayLayoutStyle(style: TodayLayoutStyle)
    suspend fun setNotificationGuideCompleted(completed: Boolean)
    suspend fun setChristmasSnowEnabled(enabled: Boolean)
    suspend fun setGlassBlurEnabled(enabled: Boolean)
}
