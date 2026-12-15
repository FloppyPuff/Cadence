package app.cadence.android.domain.util

import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.floor

/**
 * 课程卡片自适应高度排版决策结果（基于实际可用内容高度动态防裁切）。
 */
data class CourseCardLayoutPolicy(
    val titleFontSizeSp: Float,
    val titleLineHeightSp: Float,
    val titleMaxLines: Int,
    val roomFontSizeSp: Float,
    val roomLineHeightSp: Float,
    val showRoom: Boolean,
    val roomMaxLines: Int,
    val teacherFontSizeSp: Float,
    val teacherLineHeightSp: Float,
    val showTeacher: Boolean,
    val noteFontSizeSp: Float = 9.5f,
    val noteLineHeightSp: Float = 11.5f,
    val showNote: Boolean = false,
    val showNonCurrentBadge: Boolean,
)

/**
 * 课表卡片、当前时间线与周历有课态的纯 Kotlin 格式化与计算工具（便于单元测试）。
 */
object CourseCardFormatter {

    private val CJK_BEFORE_ALNUM_SPACE = Regex("([\\u4E00-\\u9FFF])\\s+([A-Za-z0-9\\u4E00-\\u9FFF])")
    private val ALNUM_BEFORE_CJK_SPACE = Regex("([A-Za-z0-9])\\s+([\\u4E00-\\u9FFF])")
    private val ROOM_CODE_INNER_SPACE = Regex("([A-Za-z0-9])\\s+(\\d+[A-Za-z]?)")
    private val MULTI_WHITESPACE = Regex("\\s+")
    private val HAS_CJK = Regex("[\\u4E00-\\u9FFF]")
    private val TEACHER_SEPARATOR = Regex("\\s*[,，;；/、]+\\s*")

    /**
     * 统一格式化多名授课教师：将英文逗号/中文逗号/分号/斜杠等分隔符规范为中文顿号 `、`
     * （如 `易安宁,胡美君` -> `易安宁、胡美君`）。
     */
    fun formatTeachers(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed
            .split(TEACHER_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("、")
    }

    /**
     * 计算课程卡片左侧主题色竖条的上下内缩（dp）：
     * 随卡片圆角半径动态增大（`max(8.dp, cornerRadius * 0.72f)`），确保大圆角（如 16dp）下
     * 竖条两端不紧顶圆角弧线，同时对单节矮卡片保留最小竖条长度安全上限。
     */
    fun computeAccentBarVerticalInsetDp(
        cardHeightDp: Float,
        cornerRadiusDp: Float,
    ): Float {
        val safeHeight = cardHeightDp.coerceAtLeast(0f)
        val safeCorner = cornerRadiusDp.coerceAtLeast(0f)
        val targetInset = maxOf(8f, safeCorner * 0.72f)
        val maxAllowedInset = ((safeHeight - 8f).coerceAtLeast(0f)) / 2f
        return targetInset.coerceAtMost(maxAllowedInset)
    }

    /**
     * 将「流体云上课提醒 -> 下次实况」的副信息格式化为清晰两行：
     * - 第一行：`{日期}（{周几}）{弹出时间} 提前弹出`（0 分钟时为 `准时弹出`）
     * - 第二行：`{上课时间} 上课 · {紧凑教室名}`（无教室时省略后半段）
     */
    fun formatNextReminderLines(
        triggerDateLabel: String,
        dayOfWeekFullLabel: String,
        triggerTimeLabel: String,
        leadMinutes: Int,
        classStartTimeLabel: String,
        rawRoom: String,
    ): Pair<String, String> {
        val modeHint = if (leadMinutes <= 0) "准时弹出" else "提前弹出"
        val firstLine = "$triggerDateLabel（$dayOfWeekFullLabel）$triggerTimeLabel $modeHint"
        val compactRoom = formatRoomCompact(rawRoom)
        val secondLine = if (compactRoom.isNotEmpty()) {
            "$classStartTimeLabel 上课 · $compactRoom"
        } else {
            "$classStartTimeLabel 上课"
        }
        return firstLine to secondLine
    }

    /**
     * 将教室名格式化为紧凑易读短名：
     * - 移除前导 `@` 符号与首尾空白；
     * - 压缩中文与字母/数字之间的冗余空格（如 `@北 2A217` -> `北2A217`、`北 3A 203` -> `北3A203`）；
     * - 纯英文教室保留词间单空格（如 `Room 101` -> `Room 101`）。
     */
    fun formatRoomCompact(raw: String): String {
        val cleaned = raw.trim().trimStart('@').trim()
        if (cleaned.isEmpty()) return ""
        val collapsed = cleaned.replace(MULTI_WHITESPACE, " ")
        if (!HAS_CJK.containsMatchIn(collapsed)) {
            return collapsed
        }
        var result = collapsed
        var prev: String
        do {
            prev = result
            result = result
                .replace(CJK_BEFORE_ALNUM_SPACE, "$1$2")
                .replace(ALNUM_BEFORE_CJK_SPACE, "$1$2")
                .replace(ROOM_CODE_INNER_SPACE, "$1$2")
        } while (result != prev)
        return result
    }

    /**
     * 基于课程卡片可用内容高度（dp）与字号设置，动态计算课名行数、教室与教师可见性，
     * 确保底行文字永不被半截裁切。
     */
    fun computeCardLayoutPolicy(
        contentHeightDp: Float,
        fontSizeSp: Int,
        hasRoom: Boolean,
        hasTeacher: Boolean,
        isCurrentWeek: Boolean,
        hasConflictBadge: Boolean = false,
        hasNote: Boolean = false,
        spanNodes: Int? = null,
    ): CourseCardLayoutPolicy {
        val clampedFont = fontSizeSp.coerceIn(9, 16)
        val scale = clampedFont / 12f
        val titleSize = if (spanNodes != null) {
            (11.0f * scale).coerceIn(9.0f, 15.0f)
        } else {
            (11.5f * scale).coerceIn(9.5f, 15.5f)
        }
        val titleLineH = if (spanNodes != null) {
            (13.5f * scale).coerceIn(11.5f, 18.5f)
        } else {
            titleSize * 1.24f
        }
        val roomSize = if (spanNodes != null) {
            (9.5f * scale).coerceIn(8.0f, 13.0f)
        } else {
            (10.5f * scale).coerceIn(8.5f, 13.5f)
        }
        val roomLineH = roomSize * 1.22f
        val teacherSize = (10f * scale).coerceIn(8.5f, 12.5f)
        val teacherLineH = teacherSize * 1.22f
        val noteSize = (9.5f * scale).coerceIn(8.0f, 12.0f)
        val noteLineH = noteSize * 1.22f

        val roomGapDp = if (spanNodes != null) 3.5f else 3f
        val teacherGapDp = 2f
        val noteGapDp = 2f
        val badgeHeightDp = 13.5f

        val safeHeight = contentHeightDp.coerceAtLeast(0f)

        // 先判断是否放得下 1 行课名 + 1 行教室
        val showRoom = hasRoom && safeHeight >= (titleLineH + roomGapDp + roomLineH)
        val minRoomReserved = if (showRoom) roomGapDp + roomLineH else 0f

        // 教师行仅在至少能完整展示 2 行课名 + 教室 + 教师时才显示，彻底杜绝单节/紧凑卡片裁半行
        val minForTeacher = titleLineH * 2f + minRoomReserved + teacherGapDp + teacherLineH + 2f
        val showTeacher = hasTeacher && safeHeight >= minForTeacher
        val teacherReserved = if (showTeacher) teacherGapDp + teacherLineH else 0f

        // 备注行仅在课名 + 地点 + 教师之外仍有充足高度时显示单行，杜绝裁切
        val minForNote = titleLineH * 2f + minRoomReserved + teacherReserved + noteGapDp + noteLineH + 2f
        val showNote = hasNote && safeHeight >= minForNote
        val noteReserved = if (showNote) noteGapDp + noteLineH else 0f

        // 非本周极小底部标签：仅在空间充裕（无冲突角标且留有充足余量）时显示
        val minForNonCurrentBadge = titleLineH * 2f + minRoomReserved + teacherReserved + noteReserved + badgeHeightDp + 6f
        val showNonCurrentBadge = !isCurrentWeek && !hasConflictBadge && safeHeight >= minForNonCurrentBadge
        val badgeReserved = if (showNonCurrentBadge) badgeHeightDp else 0f

        val heightForTitleAndExtraRoom = (safeHeight - minRoomReserved - teacherReserved - noteReserved - badgeReserved)
            .coerceAtLeast(titleLineH)

        val maxTitleLinesCap = when {
            spanNodes == null -> 3
            spanNodes <= 1 -> 2
            spanNodes == 2 -> 4
            else -> 5
        }
        val rawTitleLines = floor(heightForTitleAndExtraRoom / titleLineH).toInt().coerceAtLeast(1)
        val titleMaxLines = rawTitleLines.coerceIn(1, maxTitleLinesCap)

        val leftoverAfterTitle = (heightForTitleAndExtraRoom - titleMaxLines * titleLineH).coerceAtLeast(0f)
        val roomMaxLines = if (showRoom && leftoverAfterTitle >= roomLineH) 2 else 1

        return CourseCardLayoutPolicy(
            titleFontSizeSp = titleSize,
            titleLineHeightSp = titleLineH,
            titleMaxLines = titleMaxLines,
            roomFontSizeSp = roomSize,
            roomLineHeightSp = roomLineH,
            showRoom = showRoom,
            roomMaxLines = roomMaxLines,
            teacherFontSizeSp = teacherSize,
            teacherLineHeightSp = teacherLineH,
            showTeacher = showTeacher,
            noteFontSizeSp = noteSize,
            noteLineHeightSp = noteLineH,
            showNote = showNote,
            showNonCurrentBadge = showNonCurrentBadge,
        )
    }

    /**
     * 计算当前时间 [now] 在周课表网格中的归一化行位置（单位：节，范围 `0f..maxNodes.toFloat()`）：
     * - 上课期间：按当前节的起止时间线性插值 `(nodeIndex - 1) + progress`；
     * - 课间休息：定位于相邻两节之间的分界线 `prev.nodeIndex`（若中间存在跳节则按间隙线性过渡）；
     * - 早于第 1 节开课或晚于最后一节下课：返回 `null`（不在上课时段内，隐藏时间线）。
     */
    fun computeCurrentTimeLineRow(
        now: LocalTime,
        timeSlots: List<TimeSlotEntity>,
        maxNodes: Int,
    ): Float? {
        if (maxNodes <= 0 || timeSlots.isEmpty()) return null

        val parsed = timeSlots
            .filter { it.nodeIndex in 1..maxNodes }
            .sortedBy { it.nodeIndex }
            .mapNotNull { slot ->
                val start = TimeSlotHelper.parseTimeOrNull(slot.startTime) ?: return@mapNotNull null
                val end = TimeSlotHelper.parseTimeOrNull(slot.endTime) ?: return@mapNotNull null
                if (!end.isAfter(start)) return@mapNotNull null
                ParsedSlot(slot.nodeIndex, start, end)
            }

        if (parsed.isEmpty()) return null
        val first = parsed.first()
        val last = parsed.last()
        if (now.isBefore(first.start) || now.isAfter(last.end)) {
            return null
        }

        for (i in parsed.indices) {
            val cur = parsed[i]
            if (!now.isBefore(cur.start) && !now.isAfter(cur.end)) {
                val totalSecs = Duration.between(cur.start, cur.end).seconds.coerceAtLeast(1L)
                val elapsedSecs = Duration.between(cur.start, now).seconds.coerceIn(0L, totalSecs)
                val progress = elapsedSecs.toFloat() / totalSecs.toFloat()
                return (cur.nodeIndex - 1) + progress
            }
            if (i < parsed.lastIndex) {
                val next = parsed[i + 1]
                if (now.isAfter(cur.end) && now.isBefore(next.start)) {
                    val gapNodes = next.nodeIndex - cur.nodeIndex - 1
                    return if (gapNodes <= 0) {
                        cur.nodeIndex.toFloat()
                    } else {
                        val breakTotal = Duration.between(cur.end, next.start).seconds.coerceAtLeast(1L)
                        val breakElapsed = Duration.between(cur.end, now).seconds.coerceIn(0L, breakTotal)
                        val frac = breakElapsed.toFloat() / breakTotal.toFloat()
                        cur.nodeIndex + gapNodes * frac
                    }
                }
            }
        }
        return null
    }

    /**
     * 批量计算指定日期列表（如「今日」页 7 天周历条）每天是否真实有课：
     * - 完整复用 [GetDayCoursesUseCase]，自动考虑单双周、离散周次以及调休/放假覆盖；
     * - 放假日或当天无当前周排课返回 `false`。
     */
    fun computeDatesHaveCourses(
        schedule: ScheduleTableEntity,
        coursesWithNodes: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        dates: List<LocalDate>,
        getDayCourses: GetDayCoursesUseCase,
    ): Map<LocalDate, Boolean> {
        return dates.associateWith { date ->
            val result = getDayCourses(
                schedule = schedule,
                coursesWithNodes = coursesWithNodes,
                swaps = swaps,
                targetDate = date,
                includeNonCurrentWeek = false,
            )
            !result.isDayOff && result.courses.isNotEmpty()
        }
    }

    private data class ParsedSlot(
        val nodeIndex: Int,
        val start: LocalTime,
        val end: LocalTime,
    )
}
