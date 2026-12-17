package app.cadence.android.ui.schedule

import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.domain.util.CourseNoteFormatter
import app.cadence.android.ui.motion.SharedMotionKeys
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** 「今日」两套版式共用的单日课程节点状态。 */
internal enum class TodayCoursePhase {
    DONE,
    ONGOING,
    UPCOMING,
}

/** 当前浏览日期相对真实今日的关系，用于今日/过去/未来语境化标题与归档态。 */
internal enum class TodayDayRelation {
    PAST,
    TODAY,
    FUTURE,
}

internal fun todayDayRelation(
    date: LocalDate,
    today: LocalDate,
): TodayDayRelation = when {
    date.isBefore(today) -> TodayDayRelation.PAST
    date.isAfter(today) -> TodayDayRelation.FUTURE
    else -> TodayDayRelation.TODAY
}

/**
 * 今日页的课程节点投影：合并 [DayCourseItem] 与作息表时间，避免两套版式各自重复解析。
 * [isLab] 由课程名包含「实验」推断（当前数据模型没有独立的课程类型字段）。
 */
internal data class TodayCourseUi(
    val item: DayCourseItem,
    val start: LocalTime?,
    val end: LocalTime?,
    val startClock: String?,
    val endClock: String?,
    val periods: Int,
    val isLab: Boolean,
) {
    val courseId: Long get() = item.course.id
    val name: String get() = item.course.name
    val room: String get() = item.node.room.trim()
    val teacher: String get() = item.node.teacher.trim()
    val startNode: Int get() = item.startNode
    val endNode: Int get() = item.endNode
    val startSortKey: LocalTime get() = start ?: LocalTime.MAX

    val sectionShort: String
        get() = if (startNode == endNode) {
            "%02d".format(startNode)
        } else {
            "%02d–%02d".format(startNode, endNode)
        }

    val sectionLabel: String
        get() = if (startNode == endNode) {
            "第 $startNode 节"
        } else {
            "第 $startNode–$endNode 节"
        }

    /** 起止时间区间（en-dash）；缺失结束时间时回退单点开始时间。 */
    val timeRangeText: String?
        get() = when {
            startClock != null && endClock != null -> "$startClock–$endClock"
            startClock != null -> startClock
            else -> null
        }

    fun phase(now: LocalTime?, isToday: Boolean): TodayCoursePhase {
        if (!isToday || now == null || start == null || end == null) return TodayCoursePhase.UPCOMING
        return when {
            !now.isBefore(end) -> TodayCoursePhase.DONE
            !now.isBefore(start) -> TodayCoursePhase.ONGOING
            else -> TodayCoursePhase.UPCOMING
        }
    }

    /** 结合日期关系解析展示相位：过去日期统一归档为已完成，未来日期统一待开始。 */
    fun phaseFor(now: LocalTime?, relation: TodayDayRelation): TodayCoursePhase = when (relation) {
        TodayDayRelation.PAST -> TodayCoursePhase.DONE
        TodayDayRelation.FUTURE -> TodayCoursePhase.UPCOMING
        TodayDayRelation.TODAY -> phase(now, isToday = true)
    }

    /** 当前节次进度 `0f..1f`（仅进行中的课程有意义）。 */
    fun progress(now: LocalTime?): Float {
        if (now == null || start == null || end == null) return 0f
        val totalSeconds = Duration.between(start, end).seconds
        if (totalSeconds <= 0L) return 0f
        return (Duration.between(start, now).seconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    }

    fun minutesUntilEnd(now: LocalTime): Long =
        Duration.between(now, end ?: now).toMinutes().coerceAtLeast(1L)

    fun minutesUntilStart(now: LocalTime): Long =
        Duration.between(now, start ?: now).toMinutes().coerceAtLeast(1L)

    fun anchorKey(sourceTag: String): String = SharedMotionKeys.courseCard(
        source = sourceTag,
        courseId = courseId,
        dayOfWeek = item.node.dayOfWeek,
        startSection = startNode,
    )
}

internal fun buildTodayCourses(
    courses: List<DayCourseItem>,
    slotMap: Map<Int, TimeSlotEntity>,
): List<TodayCourseUi> = courses.map { item ->
    val startClock = slotMap[item.startNode]?.startTime
    val endClock = slotMap[item.endNode]?.endTime
    TodayCourseUi(
        item = item,
        start = parseTodayClock(startClock),
        end = parseTodayClock(endClock),
        startClock = startClock,
        endClock = endClock,
        periods = (item.endNode - item.startNode + 1).coerceAtLeast(1),
        isLab = CourseNoteFormatter.isLabCourseName(item.course.name),
    )
}.sortedWith(
    compareBy<TodayCourseUi> { it.startSortKey }
        .thenBy { it.startNode }
        .thenBy { it.item.node.id },
)

private fun parseTodayClock(raw: String?): LocalTime? =
    raw?.let { value -> runCatching { LocalTime.parse(value) }.getOrNull() }

/** 倒计时文案：`<60 分钟` 用分钟，超过 1 小时用「X 小时 Y 分」。 */
internal fun formatTodayCountdown(minutes: Long): String {
    val safe = minutes.coerceAtLeast(1L)
    return if (safe < 60L) {
        "$safe 分钟"
    } else {
        val h = safe / 60L
        val m = safe % 60L
        if (m == 0L) "$h 小时" else "$h 小时 $m 分"
    }
}
