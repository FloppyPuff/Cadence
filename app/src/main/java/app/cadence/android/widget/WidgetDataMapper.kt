package app.cadence.android.widget

import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.TermPhase
import app.cadence.android.domain.usecase.BuildWeekGridUseCase
import app.cadence.android.domain.usecase.CalculateCurrentWeekUseCase
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import app.cadence.android.domain.usecase.WeekGridData
import app.cadence.android.domain.util.CourseNoteFormatter
import app.cadence.android.domain.util.TimeSlotHelper
import app.cadence.android.domain.util.WeekRangeFormatter
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

enum class FocusWidgetState {
    IN_PROGRESS,
    UPCOMING,
    TODAY_FINISHED,
    TODAY_EMPTY,
    DAY_OFF,
    NOT_STARTED,
    ENDED,
}

enum class WidgetCourseStatus {
    IN_PROGRESS,
    UPCOMING,
    FINISHED,
    FUTURE_DAY,
}

data class WidgetCourseRowModel(
    val courseId: Long,
    val nodeId: Long,
    val name: String,
    val room: String,
    val teacher: String,
    val colorHex: String,
    val startNode: Int,
    val endNode: Int,
    val startTimeText: String,
    val endTimeText: String,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val status: WidgetCourseStatus,
    val progressFraction: Float = 0f,
    val remainingMinutes: Long = 0L,
    val minutesUntilStart: Long = 0L,
) {
    val nodeRangeText: String
        get() = if (startNode == endNode) "${startNode}节" else "${startNode}-${endNode}节"
}

data class NextUpcomingSummary(
    val date: LocalDate,
    val dayLabel: String,
    val startTimeText: String,
    val courseName: String,
    val room: String,
    val colorHex: String = "#3B5BFD",
    /** 实验课以课名末尾「实验」判定（旧 note 不再参与类型判断）。 */
    val isLab: Boolean = false,
    /** 节次范围，如 `01-02`；单节为 `03`。 */
    val sectionRange: String = "",
)

data class WidgetDayProjection(
    val scheduleId: Long,
    val scheduleName: String,
    val targetDate: LocalDate,
    val isTomorrow: Boolean,
    val autoSwitchedToTomorrow: Boolean,
    val weekNumber: Int,
    val termPhase: TermPhase,
    val daysUntilStart: Int,
    val isDayOff: Boolean,
    val isSwapped: Boolean,
    val swapBadgeText: String?,
    val swapReason: String?,
    val totalCount: Int,
    val visibleCourses: List<WidgetCourseRowModel>,
    val nextUpcomingSummary: NextUpcomingSummary?,
) {
    /** 今日原本有课，但全部已结束且被 hideFinished 过滤隐藏（区别于真正 0 节的“今日无排课”） */
    val isTodayFinishedHidden: Boolean
        get() = !isTomorrow && !isDayOff && totalCount > 0 && visibleCourses.isEmpty()
}

data class WidgetFocusProjection(
    val scheduleId: Long,
    val weekBadge: String,
    val state: FocusWidgetState,
    val hasTomorrowClasses: Boolean,
    val focusDate: LocalDate,
    val isSwapped: Boolean,
    val termPhase: TermPhase,
    val daysUntilStart: Int,
    val isDayOff: Boolean,
    val swapReason: String?,
    val autoSwitchedToTomorrow: Boolean,
    val focusedCourse: WidgetCourseRowModel?,
    val nextUpcomingSummary: NextUpcomingSummary?,
    /** 焦点日「尚未结束」的课程（已上完的自动剔除），供 2×2 静态光谱按真实时长画段。 */
    val spectrumCourses: List<WidgetCourseRowModel> = emptyList(),
)

data class WidgetDualDayProjection(
    val scheduleId: Long,
    val weekNumber: Int,
    val today: WidgetDayProjection,
    val tomorrow: WidgetDayProjection,
)

data class WidgetWeekProjection(
    val scheduleId: Long,
    val scheduleName: String,
    val weekNumber: Int,
    val renderMaxPeriod: Int,
    val grid: WeekGridData,
)

/**
 * 统一的小组件 7 态数据投影层：
 * 完整复用主应用 [CalculateCurrentWeekUseCase]、[GetDayCoursesUseCase] 与 [BuildWeekGridUseCase]，
 * 覆盖进行中、已结束隐藏/降噪、智能切明日、全天无课检索未来 14 天、未开学/已结课、调休角标与空课表兜底。
 */
class WidgetDataMapper @Inject constructor(
    private val calculateCurrentWeek: CalculateCurrentWeekUseCase,
    private val getDayCourses: GetDayCoursesUseCase,
    private val buildWeekGrid: BuildWeekGridUseCase,
) {

    fun projectDay(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        timeSlots: List<TimeSlotEntity>,
        config: WidgetInstanceConfig,
        now: LocalDateTime = LocalDateTime.now(),
        forcedDayOffset: Int? = null,
    ): WidgetDayProjection {
        val today = now.toLocalDate()
        val nowTime = now.toLocalTime()
        val slotMap = timeSlots.associateBy { it.nodeIndex }
        val startDate = runCatching { LocalDate.parse(schedule.startDate) }.getOrDefault(today)
        val weekInfo = calculateCurrentWeek(startDate, schedule.totalWeeks, today)

        val explicitOffset = forcedDayOffset ?: config.viewDayOffset
        var targetDate = today.plusDays(explicitOffset.toLong())
        var autoSwitched = false

        var rawResult = buildSingleDayRows(schedule, courses, swaps, slotMap, targetDate, today, nowTime)

        // 智能切明日（参照 WakeUp 逻辑）：
        // 在查看今日（offset==0）、开启自动切明日、未在今日手动切回过的前提下：
        // 1) 今日原本有课且已全部上完 -> 自动切至明日；
        // 2) 今日原本无课（含空课日、放假日或开学前一天）且明日有课 -> 自动切至明日直接展示明日课程。
        // 若今日原本无课且明日也无课，则保留在今日空态并提示未来 14 天最近一节课。
        val suppressAutoToday = config.suppressAutoTomorrowDate == today.toString()
        val todayAllFinished = rawResult.rows.isNotEmpty() &&
            rawResult.rows.all { it.status == WidgetCourseStatus.FINISHED }
        val todayEmpty = rawResult.rows.isEmpty()
        if (explicitOffset == 0 && config.autoSwitchTomorrow && !suppressAutoToday &&
            weekInfo.phase != TermPhase.ENDED &&
            (todayAllFinished || todayEmpty)
        ) {
            val tomorrowDate = today.plusDays(1)
            val tomorrowRaw = buildSingleDayRows(schedule, courses, swaps, slotMap, tomorrowDate, today, nowTime)
            val tomorrowHasClasses = !tomorrowRaw.isDayOff && tomorrowRaw.rows.isNotEmpty()
            val shouldSwitch = if (todayAllFinished) {
                true
            } else {
                // 今日原本无课：仅当明日确实有课时切换展示明日课程（避免未开学或连续空课时误切至“明日无排课”）
                tomorrowHasClasses
            }
            if (shouldSwitch) {
                targetDate = tomorrowDate
                autoSwitched = true
                rawResult = tomorrowRaw
            }
        }

        val visibleRows = if (config.hideFinished && targetDate == today) {
            rawResult.rows.filter { it.status != WidgetCourseStatus.FINISHED }
        } else {
            rawResult.rows
        }

        val nextSummary = if (visibleRows.isEmpty()) {
            val scanStart = if (targetDate.isAfter(today)) targetDate.plusDays(1) else today
            val scanTime = if (targetDate.isAfter(today)) LocalTime.MIN else nowTime
            findNextUpcomingCourse(schedule, courses, swaps, slotMap, today, scanTime, scanStart)
        } else {
            null
        }

        val targetWeekInfo = calculateCurrentWeek(startDate, schedule.totalWeeks, targetDate)
        val swapBadge = when {
            rawResult.isDayOff -> "休"
            rawResult.replacedFromDate != null -> "调·按${WeekRangeFormatter.dayOfWeekFullLabel(rawResult.replacedFromDate.dayOfWeek.value)}"
            else -> null
        }

        return WidgetDayProjection(
            scheduleId = schedule.id,
            scheduleName = schedule.name,
            targetDate = targetDate,
            isTomorrow = targetDate == today.plusDays(1),
            autoSwitchedToTomorrow = autoSwitched,
            weekNumber = targetWeekInfo.displayWeek,
            termPhase = weekInfo.phase,
            daysUntilStart = weekInfo.daysUntilStart,
            isDayOff = rawResult.isDayOff,
            isSwapped = rawResult.isDayOff || rawResult.replacedFromDate != null,
            swapBadgeText = swapBadge,
            swapReason = rawResult.swapReason,
            totalCount = rawResult.rows.size,
            visibleCourses = visibleRows,
            nextUpcomingSummary = nextSummary,
        )
    }

    fun projectFocus(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        timeSlots: List<TimeSlotEntity>,
        @Suppress("UNUSED_PARAMETER") config: WidgetInstanceConfig,
        now: LocalDateTime = LocalDateTime.now(),
    ): WidgetFocusProjection {
        val today = now.toLocalDate()
        val nowTime = now.toLocalTime()
        val slotMap = timeSlots.associateBy { it.nodeIndex }
        val startDate = runCatching { LocalDate.parse(schedule.startDate) }.getOrDefault(today)
        val weekInfo = calculateCurrentWeek(startDate, schedule.totalWeeks, today)

        val todayRaw = buildSingleDayRows(schedule, courses, swaps, slotMap, today, today, nowTime)
        val tomorrowDate = today.plusDays(1)
        val tomorrowRaw = buildSingleDayRows(schedule, courses, swaps, slotMap, tomorrowDate, today, nowTime)
        val hasTomorrowClasses = !tomorrowRaw.isDayOff && tomorrowRaw.rows.isNotEmpty()
        val isTodaySwapped = todayRaw.isDayOff || todayRaw.replacedFromDate != null

        val inProgress = todayRaw.rows.firstOrNull { it.status == WidgetCourseStatus.IN_PROGRESS }
        val upcoming = todayRaw.rows.firstOrNull { it.status == WidgetCourseStatus.UPCOMING }
        val nextUpcoming = findNextUpcomingCourse(schedule, courses, swaps, slotMap, today, nowTime, today)

        val (state, focusedCourse, focusDate, autoSwitched) = when {
            inProgress != null -> FocusResolution(FocusWidgetState.IN_PROGRESS, inProgress, today, false)
            upcoming != null -> FocusResolution(FocusWidgetState.UPCOMING, upcoming, today, false)
            weekInfo.phase == TermPhase.NOT_STARTED -> FocusResolution(FocusWidgetState.NOT_STARTED, null, today, false)
            weekInfo.phase == TermPhase.ENDED -> FocusResolution(FocusWidgetState.ENDED, null, today, false)
            todayRaw.isDayOff -> FocusResolution(FocusWidgetState.DAY_OFF, null, today, false)
            todayRaw.rows.isNotEmpty() -> {
                if (hasTomorrowClasses) {
                    FocusResolution(
                        FocusWidgetState.TODAY_FINISHED,
                        tomorrowRaw.rows.first(),
                        tomorrowDate,
                        true,
                    )
                } else {
                    FocusResolution(FocusWidgetState.TODAY_FINISHED, null, today, false)
                }
            }
            else -> FocusResolution(FocusWidgetState.TODAY_EMPTY, null, today, false)
        }

        // 已结束课程不再进入光谱：今天只看剩余课；今日完结并切到明日时看明日全天
        val spectrumCourses = when {
            focusDate == today -> todayRaw.rows.filter { it.status != WidgetCourseStatus.FINISHED }
            focusDate == tomorrowDate -> tomorrowRaw.rows
            else -> emptyList()
        }

        return WidgetFocusProjection(
            scheduleId = schedule.id,
            weekBadge = "W${weekInfo.displayWeek}",
            state = state,
            hasTomorrowClasses = hasTomorrowClasses,
            focusDate = focusDate,
            isSwapped = isTodaySwapped,
            termPhase = weekInfo.phase,
            daysUntilStart = weekInfo.daysUntilStart,
            isDayOff = todayRaw.isDayOff,
            swapReason = todayRaw.swapReason,
            autoSwitchedToTomorrow = autoSwitched,
            focusedCourse = focusedCourse,
            nextUpcomingSummary = nextUpcoming,
            spectrumCourses = spectrumCourses,
        )
    }

    private data class FocusResolution(
        val state: FocusWidgetState,
        val focusedCourse: WidgetCourseRowModel?,
        val focusDate: LocalDate,
        val autoSwitched: Boolean,
    )

    fun projectDualDay(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        timeSlots: List<TimeSlotEntity>,
        config: WidgetInstanceConfig,
        now: LocalDateTime = LocalDateTime.now(),
    ): WidgetDualDayProjection {
        val todayProj = projectDay(
            schedule = schedule,
            courses = courses,
            swaps = swaps,
            timeSlots = timeSlots,
            config = config.copy(autoSwitchTomorrow = false, viewDayOffset = 0),
            now = now,
            forcedDayOffset = 0,
        )
        val tomorrowProj = projectDay(
            schedule = schedule,
            courses = courses,
            swaps = swaps,
            timeSlots = timeSlots,
            config = config.copy(autoSwitchTomorrow = false, viewDayOffset = 1),
            now = now,
            forcedDayOffset = 1,
        )
        return WidgetDualDayProjection(
            scheduleId = schedule.id,
            weekNumber = todayProj.weekNumber,
            today = todayProj,
            tomorrow = tomorrowProj,
        )
    }

    fun projectWeek(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        config: WidgetInstanceConfig,
        today: LocalDate = LocalDate.now(),
    ): WidgetWeekProjection {
        val startDate = runCatching { LocalDate.parse(schedule.startDate) }.getOrDefault(today)
        val weekInfo = calculateCurrentWeek(startDate, schedule.totalWeeks, today)
        val effectiveSchedule = schedule.copy(showWeekend = config.showWeekend)
        val grid = buildWeekGrid(
            schedule = effectiveSchedule,
            coursesWithNodes = courses,
            swaps = swaps,
            weekNumber = weekInfo.displayWeek,
            today = today,
        )
        val displayedMaxEndNode = grid.columns
            .flatMap { it.conflictGroups }
            .flatMap { it.allItems }
            .maxOfOrNull { it.endNode } ?: 0
        val renderMaxPeriod = maxOf(schedule.maxNodesPerDay, displayedMaxEndNode).coerceIn(6, 16)
        return WidgetWeekProjection(
            scheduleId = schedule.id,
            scheduleName = schedule.name,
            weekNumber = weekInfo.displayWeek,
            renderMaxPeriod = renderMaxPeriod,
            grid = grid,
        )
    }

    /**
     * 检索未来 14 天内距离现在最近的一节课，用于「全天无课」空态副文案。
     */
    fun findNextUpcomingCourse(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        slotMap: Map<Int, TimeSlotEntity>,
        today: LocalDate,
        nowTime: LocalTime,
        scanStartDate: LocalDate = today,
    ): NextUpcomingSummary? {
        for (offset in 0L..14L) {
            val date = scanStartDate.plusDays(offset)
            val result = buildSingleDayRows(schedule, courses, swaps, slotMap, date, today, nowTime)
            if (result.isDayOff) continue
            val next = result.rows.firstOrNull { row ->
                date.isAfter(today) || row.startTime.isAfter(nowTime)
            } ?: continue

            val dayOffsetFromToday = java.time.temporal.ChronoUnit.DAYS.between(today, date)
            val dayLabel = when (dayOffsetFromToday) {
                0L -> "今天"
                1L -> "明天"
                else -> WeekRangeFormatter.dayOfWeekFullLabel(date.dayOfWeek.value)
            }
            return NextUpcomingSummary(
                date = date,
                dayLabel = dayLabel,
                startTimeText = next.startTimeText,
                courseName = next.name,
                room = next.room,
                colorHex = next.colorHex,
                isLab = CourseNoteFormatter.isLabCourseName(next.name),
                sectionRange = formatWidgetSectionRange(next.startNode, next.endNode),
            )
        }
        return null
    }

    private fun formatWidgetSectionRange(startNode: Int, endNode: Int): String =
        if (startNode == endNode) {
            "%02d".format(startNode)
        } else {
            "%02d-%02d".format(startNode, endNode)
        }

    private data class BuiltDayRows(
        val isDayOff: Boolean,
        val replacedFromDate: LocalDate?,
        val swapReason: String?,
        val rows: List<WidgetCourseRowModel>,
    )

    private fun buildSingleDayRows(
        schedule: ScheduleTableEntity,
        courses: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        slotMap: Map<Int, TimeSlotEntity>,
        targetDate: LocalDate,
        today: LocalDate,
        nowTime: LocalTime,
    ): BuiltDayRows {
        val dayResult = getDayCourses(
            schedule = schedule,
            coursesWithNodes = courses,
            swaps = swaps,
            targetDate = targetDate,
            includeNonCurrentWeek = false,
        )
        if (dayResult.isDayOff) {
            return BuiltDayRows(
                isDayOff = true,
                replacedFromDate = null,
                swapReason = dayResult.swapReason,
                rows = emptyList(),
            )
        }

        val rows = dayResult.courses
            .sortedWith(compareBy({ it.startNode }, { it.node.id }))
            .map { item ->
                val startTime = slotMap[item.startNode]?.startTime
                    ?.let(TimeSlotHelper::parseTimeOrNull)
                    ?: LocalTime.of(8, 0).plusMinutes(((item.startNode - 1) * 55).toLong())
                val endTime = slotMap[item.endNode]?.endTime
                    ?.let(TimeSlotHelper::parseTimeOrNull)
                    ?: startTime.plusMinutes((item.node.step.coerceAtLeast(1) * 45).toLong())

                val (status, progress, remaining, untilStart) = when {
                    targetDate.isAfter(today) -> Quad(WidgetCourseStatus.FUTURE_DAY, 0f, 0L, 0L)
                    targetDate.isBefore(today) -> Quad(WidgetCourseStatus.FINISHED, 1f, 0L, 0L)
                    !nowTime.isBefore(startTime) && !nowTime.isAfter(endTime) -> {
                        val totalSec = Duration.between(startTime, endTime).seconds.coerceAtLeast(1L)
                        val elapsedSec = Duration.between(startTime, nowTime).seconds.coerceIn(0L, totalSec)
                        val remMin = Duration.between(nowTime, endTime).toMinutes().coerceAtLeast(1L)
                        Quad(WidgetCourseStatus.IN_PROGRESS, elapsedSec.toFloat() / totalSec.toFloat(), remMin, 0L)
                    }
                    nowTime.isAfter(endTime) -> Quad(WidgetCourseStatus.FINISHED, 1f, 0L, 0L)
                    else -> {
                        val untilMin = Duration.between(nowTime, startTime).toMinutes().coerceAtLeast(1L)
                        Quad(WidgetCourseStatus.UPCOMING, 0f, 0L, untilMin)
                    }
                }

                WidgetCourseRowModel(
                    courseId = item.course.id,
                    nodeId = item.node.id,
                    name = item.course.name,
                    room = item.node.room,
                    teacher = item.node.teacher,
                    colorHex = item.course.colorHex,
                    startNode = item.startNode,
                    endNode = item.endNode,
                    startTimeText = TimeSlotHelper.formatTime(startTime),
                    endTimeText = TimeSlotHelper.formatTime(endTime),
                    startTime = startTime,
                    endTime = endTime,
                    status = status,
                    progressFraction = progress,
                    remainingMinutes = remaining,
                    minutesUntilStart = untilStart,
                )
            }

        return BuiltDayRows(
            isDayOff = false,
            replacedFromDate = dayResult.replacedFromDate,
            swapReason = dayResult.swapReason,
            rows = rows,
        )
    }

    private data class Quad(
        val status: WidgetCourseStatus,
        val progress: Float,
        val remaining: Long,
        val untilStart: Long,
    )
}
