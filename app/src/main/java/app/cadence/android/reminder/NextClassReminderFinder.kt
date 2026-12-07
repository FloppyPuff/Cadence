package app.cadence.android.reminder

import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import app.cadence.android.domain.util.TimeSlotHelper
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

data class UpcomingClassReminder(
    val scheduleId: Long,
    val courseId: Long,
    val nodeId: Long,
    val courseName: String,
    val room: String,
    val teacher: String,
    val classStartDateTime: LocalDateTime,
    val triggerDateTime: LocalDateTime,
    val startTimeText: String,
    val endTimeText: String = "",
    val classEndDateTime: LocalDateTime = classStartDateTime.plusMinutes(90),
    val startNode: Int = 1,
    val endNode: Int = 2,
    val colorHex: String = "",
    val subSlots: List<ClassSubSlot> = emptyList(),
)

/**
 * 纯函数课前提醒与小组件边界时间点检索器（自动遵守调休与放假覆盖）。
 */
class NextClassReminderFinder @Inject constructor(
    private val getDayCourses: GetDayCoursesUseCase,
) {

    /**
     * 构造某一天全部有效课程的提醒与单节分段元数据（按开课时间升序）。
     */
    fun getDayClassReminders(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        timeSlots: List<TimeSlotEntity>,
        targetDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<UpcomingClassReminder> {
        val leadMinutes = schedule.reminderMinutesBefore.coerceIn(0, 30).toLong()
        val slotMap = timeSlots.associateBy { it.nodeIndex }
        val dayResult = getDayCourses(
            schedule = schedule,
            coursesWithNodes = courses,
            swaps = swaps,
            targetDate = targetDate,
            includeNonCurrentWeek = false,
        )
        if (dayResult.isDayOff || dayResult.courses.isEmpty()) return emptyList()

        return dayResult.courses.map { item ->
            val startTime = slotMap[item.startNode]?.startTime
                ?.let(TimeSlotHelper::parseTimeOrNull)
                ?: LocalTime.of(8, 0).plusMinutes(((item.startNode - 1) * 55).toLong())
            val endTime = slotMap[item.endNode]?.endTime
                ?.let(TimeSlotHelper::parseTimeOrNull)
                ?: startTime.plusMinutes((item.node.step.coerceAtLeast(1) * 45).toLong())
            val classStart = LocalDateTime.of(targetDate, startTime)
            val classEnd = LocalDateTime.of(targetDate, endTime).let {
                if (it.isAfter(classStart)) it else classStart.plusMinutes(45)
            }
            val subSlots = buildSubSlots(
                date = targetDate,
                startNode = item.startNode,
                endNode = item.endNode,
                slotMap = slotMap,
                zoneId = zoneId,
            )
            UpcomingClassReminder(
                scheduleId = schedule.id,
                courseId = item.course.id,
                nodeId = item.node.id,
                courseName = item.course.name,
                room = item.node.room,
                teacher = item.node.teacher,
                classStartDateTime = classStart,
                triggerDateTime = classStart.minusMinutes(leadMinutes),
                startTimeText = TimeSlotHelper.formatTime(startTime),
                endTimeText = TimeSlotHelper.formatTime(endTime),
                classEndDateTime = classEnd,
                startNode = item.startNode,
                endNode = item.endNode,
                colorHex = item.course.colorHex,
                subSlots = subSlots,
            )
        }.sortedBy { it.classStartDateTime }
    }

    /**
     * 检索未来 14 天内下一节触发时间严格晚于 [now] 的单次课前提醒。
     */
    fun findNextReminder(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        timeSlots: List<TimeSlotEntity>,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): UpcomingClassReminder? {
        val today = now.toLocalDate()
        var best: UpcomingClassReminder? = null

        for (offset in 0L..14L) {
            val date = today.plusDays(offset)
            val dayReminders = getDayClassReminders(schedule, courses, swaps, timeSlots, date, zoneId)
            if (dayReminders.isEmpty()) continue

            for (reminder in dayReminders) {
                if (!reminder.triggerDateTime.isAfter(now)) continue
                if (best == null || reminder.triggerDateTime.isBefore(best.triggerDateTime)) {
                    best = reminder
                }
            }
            if (best != null) break
        }
        return best
    }

    /**
     * 检索当前时刻 [now] 正在上课中的课程（用于开课整点将流体云从「即将上课」平滑推进至「正在上课」）。
     */
    fun findActiveInProgressClass(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        timeSlots: List<TimeSlotEntity>,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): UpcomingClassReminder? {
        val todayReminders = getDayClassReminders(schedule, courses, swaps, timeSlots, now.toLocalDate(), zoneId)
        return todayReminders.firstOrNull { item ->
            !now.isBefore(item.classStartDateTime.minusSeconds(30)) &&
                now.isBefore(item.classEndDateTime.minusSeconds(30))
        }
    }

    /**
     * 计算下一次精准刷新的时间点：
     * - 基础模式（小组件）：今天剩余课程的开课时间、结课时间+5s 与次日 00:01 中距离 [now] 最近的一个；
     * - 流体云增强模式（[includeLiveUpdateSubBoundaries] = true）：额外纳入连堂课小节起止节点
     *   与紧邻课程下课前 [handoffLeadMinutes] 分钟的交棒时刻，实现零轮询精准接力。
     */
    fun findNextWidgetBoundary(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        timeSlots: List<TimeSlotEntity>,
        now: LocalDateTime = LocalDateTime.now(),
        includeLiveUpdateSubBoundaries: Boolean = false,
        handoffLeadMinutes: Long = LiveUpdateStateMachine.DEFAULT_HANDOFF_LEAD_MINUTES,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): LocalDateTime {
        val today = now.toLocalDate()
        val midnightNext = LocalDateTime.of(today.plusDays(1), LocalTime.of(0, 1))
        val todayReminders = getDayClassReminders(schedule, courses, swaps, timeSlots, today, zoneId)
        if (todayReminders.isEmpty()) {
            return midnightNext
        }

        val slotMap = timeSlots.associateBy { it.nodeIndex }
        val candidates = mutableListOf(midnightNext)
        for (item in todayReminders) {
            if (item.classStartDateTime.isAfter(now)) candidates.add(item.classStartDateTime)
            val endDt = item.classEndDateTime.plusSeconds(5)
            if (endDt.isAfter(now)) candidates.add(endDt)

            if (includeLiveUpdateSubBoundaries && item.endNode > item.startNode) {
                for (node in item.startNode..item.endNode) {
                    val slot = slotMap[node] ?: continue
                    val subStart = TimeSlotHelper.parseTimeOrNull(slot.startTime)
                        ?.let { LocalDateTime.of(today, it) }
                    val subEnd = TimeSlotHelper.parseTimeOrNull(slot.endTime)
                        ?.let { LocalDateTime.of(today, it) }
                    if (subStart != null && subStart.isAfter(now)) candidates.add(subStart)
                    if (subEnd != null && subEnd.isAfter(now)) candidates.add(subEnd)
                }
            }
        }

        if (includeLiveUpdateSubBoundaries) {
            val handoffs = LiveUpdateStateMachine.computeHandoffBoundaries(
                todayCourses = todayReminders,
                handoffLeadMinutes = handoffLeadMinutes,
            )
            for (handoff in handoffs) {
                if (handoff.isAfter(now)) candidates.add(handoff)
            }
        }

        return candidates.min()
    }

    private fun buildSubSlots(
        date: LocalDate,
        startNode: Int,
        endNode: Int,
        slotMap: Map<Int, TimeSlotEntity>,
        zoneId: ZoneId,
    ): List<ClassSubSlot> {
        if (endNode <= startNode) return emptyList()
        val slots = mutableListOf<ClassSubSlot>()
        for (node in startNode..endNode) {
            val entity = slotMap[node] ?: continue
            val st = TimeSlotHelper.parseTimeOrNull(entity.startTime) ?: continue
            val et = TimeSlotHelper.parseTimeOrNull(entity.endTime) ?: continue
            val startMs = LocalDateTime.of(date, st).atZone(zoneId).toInstant().toEpochMilli()
            val endMs = LocalDateTime.of(date, et).atZone(zoneId).toInstant().toEpochMilli()
            if (endMs > startMs) {
                slots.add(ClassSubSlot(startMillis = startMs, endMillis = endMs))
            }
        }
        return if (slots.size >= 2) slots else emptyList()
    }
}
