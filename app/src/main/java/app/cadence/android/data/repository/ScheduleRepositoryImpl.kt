package app.cadence.android.data.repository

import android.content.Context
import androidx.room.withTransaction
import app.cadence.android.data.local.db.DefaultScheduleSeeder
import app.cadence.android.data.local.db.ScheduleDatabase
import app.cadence.android.data.local.db.dao.CourseDao
import app.cadence.android.data.local.db.dao.ScheduleSwapDao
import app.cadence.android.data.local.db.dao.ScheduleTableDao
import app.cadence.android.data.local.db.dao.TimeTableTemplateDao
import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateWithSlots
import app.cadence.android.data.local.prefs.UserPreferences
import app.cadence.android.data.local.prefs.UserPreferencesDataStore
import app.cadence.android.data.parser.BackupRestoreMode
import app.cadence.android.data.parser.ParsedCourseItem
import app.cadence.android.data.parser.ScheduleBackupPayload
import app.cadence.android.domain.util.TimeSlotHelper
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.LinenDisplayFont
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.schedule.TodayLayoutStyle
import app.cadence.android.ui.theme.LinenThemeMode
import app.cadence.android.widget.WidgetRefreshHelper
import app.cadence.android.widget.WidgetUpdateScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduleRepositoryImpl @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val database: ScheduleDatabase,
    private val templateDao: TimeTableTemplateDao,
    private val scheduleDao: ScheduleTableDao,
    private val courseDao: CourseDao,
    private val swapDao: ScheduleSwapDao,
    private val seeder: DefaultScheduleSeeder,
    private val prefsDataStore: UserPreferencesDataStore,
) : ScheduleRepository {

    override val userPreferences: Flow<UserPreferences> = prefsDataStore.preferencesFlow

    override suspend fun ensureInitialized(): Long {
        val fallbackScheduleId = seeder.seedIfEmpty()
        reconcileScheduleAndTemplateNodes()
        val savedActiveId = prefsDataStore.preferencesFlow.first().activeScheduleId
        val validActiveId = savedActiveId?.takeIf { scheduleDao.getById(it) != null }
            ?: fallbackScheduleId
        if (validActiveId != savedActiveId) {
            prefsDataStore.setActiveScheduleId(validActiveId)
        }
        return validActiveId
    }

    /**
     * 启动自愈与一致性对账：确保课表 `maxNodesPerDay` 与所绑定作息模板的节数严格一致，
     * 杜绝出现「课表 13 节但作息仅 12 节」导致的周课表底部无时间空行。
     * - 若超出作息模板的节次并无真实排课：自动将 `maxNodesPerDay` 收敛至模板节数；
     * - 若超出部分确实存在真实排课：自动按 `TimeSlotHelper.suggestNextSlot` 补齐缺失的作息时段。
     */
    private suspend fun reconcileScheduleAndTemplateNodes() {
        database.withTransaction {
            val allSchedules = scheduleDao.getAll()
            val now = System.currentTimeMillis()
            for (schedule in allSchedules) {
                val tpl = templateDao.getByIdWithSlots(schedule.timeTableTemplateId) ?: continue
                val slotCount = tpl.slots.size
                if (slotCount <= 0 || schedule.maxNodesPerDay <= slotCount) continue
                val maxCourseEndNode = courseDao.getCoursesWithNodes(schedule.id)
                    .flatMap { it.nodes }
                    .maxOfOrNull { it.startNode + it.step.coerceAtLeast(1) - 1 }
                    ?: 0
                if (maxCourseEndNode <= slotCount) {
                    scheduleDao.update(
                        schedule.copy(
                            maxNodesPerDay = slotCount.coerceIn(1, 16),
                            updatedAt = now,
                        ),
                    )
                } else {
                    val required = maxOf(schedule.maxNodesPerDay, maxCourseEndNode).coerceIn(1, 16)
                    extendTemplateSlotsIfNeeded(tpl.template.id, required)
                    if (schedule.maxNodesPerDay != required) {
                        scheduleDao.update(
                            schedule.copy(
                                maxNodesPerDay = required,
                                updatedAt = now,
                            ),
                        )
                    }
                }
            }
        }
    }

    private suspend fun extendTemplateSlotsIfNeeded(templateId: Long, targetCount: Int) {
        val clampedTarget = targetCount.coerceIn(1, 16)
        val tpl = templateDao.getByIdWithSlots(templateId) ?: return
        val sorted = tpl.sortedSlots.toMutableList()
        if (sorted.size >= clampedTarget) return
        while (sorted.size < clampedTarget) {
            sorted.add(TimeSlotHelper.suggestNextSlot(sorted, templateId))
        }
        templateDao.replaceTemplateSlots(templateId, sorted)
    }

    override fun observeAllSchedules(): Flow<List<ScheduleTableEntity>> = scheduleDao.observeAll()

    override fun observeActiveSchedule(): Flow<ScheduleTableEntity?> =
        combine(
            scheduleDao.observeAll(),
            prefsDataStore.preferencesFlow,
        ) { schedules, prefs ->
            val targetId = prefs.activeScheduleId
            schedules.firstOrNull { it.id == targetId } ?: schedules.firstOrNull()
        }

    override fun observeTimeTableTemplates(): Flow<List<TimeTableTemplateWithSlots>> =
        templateDao.observeAllWithSlots()

    override fun observeTimeTableTemplate(templateId: Long): Flow<TimeTableTemplateWithSlots?> =
        templateDao.observeByIdWithSlots(templateId)

    override fun observeCoursesWithNodes(scheduleId: Long): Flow<List<CourseWithNodes>> =
        courseDao.observeCoursesWithNodes(scheduleId)

    override fun observeSwaps(scheduleId: Long): Flow<List<ScheduleSwapEntity>> =
        swapDao.observeBySchedule(scheduleId)

    private suspend fun notifySystemIntegrations() {
        runCatching { WidgetUpdateScheduler.syncAllAfterDataChange(appContext) }
    }

    override suspend fun selectActiveSchedule(scheduleId: Long) {
        prefsDataStore.setActiveScheduleId(scheduleId)
        notifySystemIntegrations()
    }

    override suspend fun createSchedule(schedule: ScheduleTableEntity): Long {
        return database.withTransaction {
            extendTemplateSlotsIfNeeded(schedule.timeTableTemplateId, schedule.maxNodesPerDay)
            scheduleDao.insert(schedule.copy(updatedAt = System.currentTimeMillis()))
        }.also {
            notifySystemIntegrations()
        }
    }

    override suspend fun updateSchedule(schedule: ScheduleTableEntity) {
        val existing = scheduleDao.getById(schedule.id)
        val updated = schedule.copy(updatedAt = System.currentTimeMillis())
        database.withTransaction {
            if (existing == null ||
                existing.maxNodesPerDay != updated.maxNodesPerDay ||
                existing.timeTableTemplateId != updated.timeTableTemplateId
            ) {
                extendTemplateSlotsIfNeeded(updated.timeTableTemplateId, updated.maxNodesPerDay)
            }
            scheduleDao.update(updated)
        }
        // 纯外观字段（背景图/模糊/圆角/透明度/节高/字号等）不影响桌面小组件与系统提醒，跳过全量同步风暴
        val affectsSystemIntegrations = existing == null ||
            existing.copy(appearance = updated.appearance, updatedAt = updated.updatedAt) != updated
        if (affectsSystemIntegrations) {
            notifySystemIntegrations()
        }
    }

    override suspend fun deleteSchedule(schedule: ScheduleTableEntity) {
        scheduleDao.delete(schedule)
        notifySystemIntegrations()
    }

    override suspend fun deleteScheduleSafely(schedule: ScheduleTableEntity): Result<Unit> {
        val all = scheduleDao.getAll()
        if (all.size <= 1) {
            return Result.failure(IllegalStateException("至少保留一个课表"))
        }
        val activeId = prefsDataStore.preferencesFlow.first().activeScheduleId
        scheduleDao.delete(schedule)
        if (activeId == schedule.id) {
            val fallback = all.firstOrNull { it.id != schedule.id }
            if (fallback != null) {
                prefsDataStore.setActiveScheduleId(fallback.id)
            }
        }
        notifySystemIntegrations()
        return Result.success(Unit)
    }

    override suspend fun upsertCourse(course: CourseEntity, nodes: List<CourseTimeNodeEntity>): Long {
        return courseDao.upsertCourseWithNodes(course, nodes).also {
            notifySystemIntegrations()
        }
    }

    override suspend fun deleteCourse(courseId: Long) {
        courseDao.deleteCourseById(courseId)
        notifySystemIntegrations()
    }

    override suspend fun deleteCourseNode(courseId: Long, nodeId: Long) {
        courseDao.deleteSingleNodeOrWholeCourse(courseId, nodeId)
        notifySystemIntegrations()
    }

    override suspend fun saveTemplateWithSlots(
        template: TimeTableTemplateEntity,
        slots: List<TimeSlotEntity>,
    ): Long {
        val now = System.currentTimeMillis()
        val templateId = database.withTransaction {
            val id = if (template.id == 0L) {
                templateDao.insertTemplate(template.copy(updatedAt = now))
            } else {
                templateDao.updateTemplate(template.copy(updatedAt = now))
                template.id
            }
            templateDao.replaceTemplateSlots(id, slots)
            // 同步更新所有绑定此作息模板的课表每日节数，确保无多余空行且不裁切已有排课
            if (slots.isNotEmpty()) {
                val boundSchedules = scheduleDao.getAll().filter { it.timeTableTemplateId == id }
                for (sched in boundSchedules) {
                    val maxCourseEndNode = courseDao.getCoursesWithNodes(sched.id)
                        .flatMap { it.nodes }
                        .maxOfOrNull { it.startNode + it.step.coerceAtLeast(1) - 1 }
                        ?: 0
                    val syncedNodes = maxOf(slots.size, maxCourseEndNode).coerceIn(1, 16)
                    if (sched.maxNodesPerDay != syncedNodes) {
                        scheduleDao.update(sched.copy(maxNodesPerDay = syncedNodes, updatedAt = now))
                    }
                }
            }
            id
        }
        notifySystemIntegrations()
        return templateId
    }

    override suspend fun deleteTemplate(template: TimeTableTemplateEntity) {
        templateDao.deleteTemplate(template)
    }

    override suspend fun deleteTemplateSafely(template: TimeTableTemplateEntity): Result<Unit> {
        val total = templateDao.countTemplates()
        if (total <= 1) {
            return Result.failure(IllegalStateException("至少保留一套作息"))
        }
        val boundCount = scheduleDao.countSchedulesUsingTemplate(template.id)
        if (boundCount > 0) {
            return Result.failure(
                IllegalStateException("有 $boundCount 个课表正在使用，请先切换后再删"),
            )
        }
        templateDao.deleteTemplate(template)
        return Result.success(Unit)
    }

    override suspend fun upsertSwap(swap: ScheduleSwapEntity): Long {
        swapDao.deleteByScheduleAndDate(swap.scheduleId, swap.targetDate)
        return swapDao.insert(swap.copy(id = 0L)).also {
            notifySystemIntegrations()
        }
    }

    override suspend fun deleteSwap(swapId: Long) {
        swapDao.deleteById(swapId)
        notifySystemIntegrations()
    }

    override suspend fun importParsedCourses(
        items: List<ParsedCourseItem>,
        targetScheduleId: Long?,
        newScheduleName: String?,
        mergeSameName: Boolean,
    ): Long {
        val validItems = items.filter { it.name.isNotBlank() && it.weeks.isNotEmpty() }
        val maxNodeNeeded = validItems.maxOfOrNull { it.endNode }?.coerceIn(1, 16) ?: 12
        val maxWeekNeeded = validItems.flatMap { it.weeks }.maxOrNull()?.coerceIn(16, 30) ?: 20

        val resolvedScheduleId = database.withTransaction {
            val scheduleId = if (targetScheduleId != null) {
                val existing = scheduleDao.getById(targetScheduleId)
                if (existing != null) {
                    val targetNodes = maxOf(existing.maxNodesPerDay, maxNodeNeeded)
                    extendTemplateSlotsIfNeeded(existing.timeTableTemplateId, targetNodes)
                    if (existing.maxNodesPerDay < targetNodes || existing.totalWeeks < maxWeekNeeded) {
                        scheduleDao.update(
                            existing.copy(
                                maxNodesPerDay = targetNodes,
                                totalWeeks = maxOf(existing.totalWeeks, maxWeekNeeded),
                                updatedAt = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
                targetScheduleId
            } else {
                val templateId = templateDao.getFirstTemplate()?.id ?: seeder.seedIfEmpty().let {
                    templateDao.getFirstTemplate()?.id ?: 1L
                }
                val tplSlotCount = templateDao.getByIdWithSlots(templateId)?.slots?.size ?: 12
                val targetNodes = maxOf(tplSlotCount, maxNodeNeeded).coerceIn(1, 16)
                extendTemplateSlotsIfNeeded(templateId, targetNodes)
                val termMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                scheduleDao.insert(
                    ScheduleTableEntity(
                        name = newScheduleName?.trim()?.takeIf { it.isNotEmpty() } ?: "PDF 导入课表",
                        startDate = termMonday.toString(),
                        totalWeeks = maxOf(20, maxWeekNeeded),
                        maxNodesPerDay = targetNodes,
                        timeTableTemplateId = templateId,
                    ),
                )
            }

            var existingColorIndex = courseDao.countCoursesInSchedule(scheduleId)
            val grouped: List<Pair<String, List<ParsedCourseItem>>> = if (mergeSameName) {
                val map = LinkedHashMap<String, MutableList<ParsedCourseItem>>()
                validItems.forEach { item ->
                    map.getOrPut(item.name.trim()) { mutableListOf() }.add(item)
                }
                map.entries.map { it.key to it.value }
            } else {
                validItems.map { it.name.trim() to listOf(it) }
            }

            for ((courseName, groupItems) in grouped) {
                val colorHex = LinenCoursePalette.pickNextColorHex(existingColorIndex++)
                val mergedNote = groupItems
                    .map { it.note.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString("；")

                val courseId = courseDao.insertCourse(
                    CourseEntity(
                        scheduleId = scheduleId,
                        name = courseName,
                        colorHex = colorHex,
                        note = mergedNote,
                    ),
                )
                val nodes = groupItems.map { item ->
                    val safeStart = item.startNode.coerceIn(1, 16)
                    val safeEnd = item.endNode.coerceIn(safeStart, 16)
                    CourseTimeNodeEntity(
                        courseId = courseId,
                        dayOfWeek = item.dayOfWeek.coerceIn(1, 7),
                        startNode = safeStart,
                        step = (safeEnd - safeStart + 1).coerceAtLeast(1),
                        weeks = item.weeks.distinct().sorted(),
                        room = item.room.trim(),
                        teacher = item.teacher.trim(),
                    )
                }
                courseDao.insertNodes(nodes)
            }
            scheduleId
        }

        prefsDataStore.setActiveScheduleId(resolvedScheduleId)
        notifySystemIntegrations()
        return resolvedScheduleId
    }

    override suspend fun exportFullBackup(): ScheduleBackupPayload {
        return database.withTransaction {
            ScheduleBackupPayload(
                schemaVersion = ScheduleBackupPayload.CURRENT_SCHEMA_VERSION,
                exportedAt = System.currentTimeMillis(),
                templates = templateDao.getAllTemplates(),
                timeSlots = templateDao.getAllSlots(),
                schedules = scheduleDao.getAll(),
                courses = courseDao.getAllCourses(),
                courseNodes = courseDao.getAllNodes(),
                swaps = swapDao.getAllSwaps(),
            )
        }
    }

    override suspend fun restoreFullBackup(
        payload: ScheduleBackupPayload,
        mode: BackupRestoreMode,
    ): Int {
        var firstRestoredScheduleId: Long? = null
        val restoredCount = database.withTransaction {
            if (mode == BackupRestoreMode.OVERWRITE) {
                // 先删 schedule_tables（外键 RESTRICT 依赖 templates），再删 templates
                scheduleDao.deleteAll()
                templateDao.deleteAllTemplates()
            }

            val templateIdMap = HashMap<Long, Long>()
            for (tpl in payload.templates) {
                val newId = templateDao.insertTemplate(
                    tpl.copy(id = 0L, updatedAt = System.currentTimeMillis()),
                )
                templateIdMap[tpl.id] = newId
            }

            val mappedSlots = payload.timeSlots.mapNotNull { slot ->
                val mappedTemplateId = templateIdMap[slot.templateId] ?: return@mapNotNull null
                slot.copy(id = 0L, templateId = mappedTemplateId)
            }
            if (mappedSlots.isNotEmpty()) {
                templateDao.insertSlots(mappedSlots)
            }

            val fallbackTemplateId = templateIdMap.values.firstOrNull()
                ?: templateDao.getFirstTemplate()?.id
                ?: 1L

            val scheduleIdMap = HashMap<Long, Long>()
            for (schedule in payload.schedules) {
                val mappedTemplateId = templateIdMap[schedule.timeTableTemplateId] ?: fallbackTemplateId
                val newScheduleId = scheduleDao.insert(
                    schedule.copy(
                        id = 0L,
                        timeTableTemplateId = mappedTemplateId,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                scheduleIdMap[schedule.id] = newScheduleId
                if (firstRestoredScheduleId == null) {
                    firstRestoredScheduleId = newScheduleId
                }
            }

            val courseIdMap = HashMap<Long, Long>()
            for (course in payload.courses) {
                val mappedScheduleId = scheduleIdMap[course.scheduleId] ?: continue
                val newCourseId = courseDao.insertCourse(
                    course.copy(
                        id = 0L,
                        scheduleId = mappedScheduleId,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                courseIdMap[course.id] = newCourseId
            }

            val mappedNodes = payload.courseNodes.mapNotNull { node ->
                val mappedCourseId = courseIdMap[node.courseId] ?: return@mapNotNull null
                node.copy(id = 0L, courseId = mappedCourseId)
            }
            if (mappedNodes.isNotEmpty()) {
                courseDao.insertNodes(mappedNodes)
            }

            for (swap in payload.swaps) {
                val mappedScheduleId = scheduleIdMap[swap.scheduleId] ?: continue
                swapDao.insert(swap.copy(id = 0L, scheduleId = mappedScheduleId))
            }

            scheduleIdMap.size
        }

        if (mode == BackupRestoreMode.OVERWRITE || prefsDataStore.preferencesFlow.first().activeScheduleId == null) {
            firstRestoredScheduleId?.let { prefsDataStore.setActiveScheduleId(it) }
        }
        notifySystemIntegrations()
        return restoredCount
    }

    override suspend fun setThemeMode(mode: LinenThemeMode) {
        prefsDataStore.setThemeMode(mode)
    }

    override suspend fun setColorScheme(scheme: LinenColorScheme) {
        prefsDataStore.setColorScheme(scheme)
        runCatching { WidgetRefreshHelper.refreshAll(appContext) }
    }

    override suspend fun setDisplayFont(font: LinenDisplayFont) {
        prefsDataStore.setDisplayFont(font)
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        prefsDataStore.setHapticsEnabled(enabled)
    }

    override suspend fun setMotionSpeed(preset: MotionSpeedPreset) {
        prefsDataStore.setMotionSpeed(preset)
    }

    override suspend fun setTodayLayoutStyle(style: TodayLayoutStyle) {
        prefsDataStore.setTodayLayoutStyle(style)
    }

    override suspend fun setNotificationGuideCompleted(completed: Boolean) {
        prefsDataStore.setNotificationGuideCompleted(completed)
    }

    override suspend fun setChristmasSnowEnabled(enabled: Boolean) {
        prefsDataStore.setChristmasSnowEnabled(enabled)
    }

    override suspend fun setGlassBlurEnabled(enabled: Boolean) {
        prefsDataStore.setGlassBlurEnabled(enabled)
    }
}
