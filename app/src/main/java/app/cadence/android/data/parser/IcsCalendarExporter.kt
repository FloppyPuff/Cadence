package app.cadence.android.data.parser

import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import app.cadence.android.domain.util.CourseNoteFormatter
import app.cadence.android.domain.util.TimeSlotHelper
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class IcsExportResult(
    val content: String,
    val eventCount: Int,
)

/**
 * 标准 RFC 5545 `.ics` 日历导出器。
 *
 * 将当前课表按整个学期的真实日期逐日展开，并完整应用 [GetDayCoursesUseCase] 的调休与放假覆盖：
 * - `DAY_OFF` 放假日自动跳过不生成事件；
 * - `REPLACE_WITH_DATE` 调休日按借用日课表生成真实上课事件。
 */
class IcsCalendarExporter @Inject constructor(
    private val getDayCourses: GetDayCoursesUseCase,
) {
    private val localDateTimeFmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val utcStampFmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

    fun export(
        schedule: ScheduleTableEntity,
        coursesWithNodes: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        timeSlots: List<TimeSlotEntity>,
        generatedAtUtc: LocalDateTime = LocalDateTime.now(ZoneOffset.UTC),
    ): IcsExportResult {
        val termStart = LocalDate.parse(schedule.startDate)
        val totalDays = schedule.totalWeeks.coerceAtLeast(1) * 7
        val slotMap = timeSlots.associateBy { it.nodeIndex }
        val dtStamp = generatedAtUtc.format(utcStampFmt)

        val sb = StringBuilder()
        fun appendLine(line: String) {
            sb.append(line).append("\r\n")
        }

        appendLine("BEGIN:VCALENDAR")
        appendLine("VERSION:2.0")
        appendLine("PRODID:-//Cadence//Offline Timetable//ZH")
        appendLine("CALSCALE:GREGORIAN")
        appendLine("METHOD:PUBLISH")
        appendLine("X-WR-CALNAME:${escapeIcsText(schedule.name)}")
        appendLine("X-WR-TIMEZONE:Asia/Shanghai")
        appendLine("BEGIN:VTIMEZONE")
        appendLine("TZID:Asia/Shanghai")
        appendLine("BEGIN:STANDARD")
        appendLine("DTSTART:19700101T000000")
        appendLine("TZOFFSETFROM:+0800")
        appendLine("TZOFFSETTO:+0800")
        appendLine("TZNAME:CST")
        appendLine("END:STANDARD")
        appendLine("END:VTIMEZONE")

        var eventCount = 0

        for (dayOffset in 0 until totalDays) {
            val currentDate = termStart.plusDays(dayOffset.toLong())
            val dayResult = getDayCourses(
                schedule = schedule,
                coursesWithNodes = coursesWithNodes,
                swaps = swaps,
                targetDate = currentDate,
                includeNonCurrentWeek = false,
            )
            if (dayResult.isDayOff || dayResult.courses.isEmpty()) continue

            for (item in dayResult.courses) {
                val startTime = slotMap[item.startNode]?.startTime
                    ?.let(TimeSlotHelper::parseTimeOrNull)
                    ?: LocalTime.of(8, 0).plusMinutes(((item.startNode - 1) * 55).toLong())
                val endTime = slotMap[item.endNode]?.endTime
                    ?.let(TimeSlotHelper::parseTimeOrNull)
                    ?: startTime.plusMinutes((item.node.step.coerceAtLeast(1) * 45).toLong())

                val dtStart = LocalDateTime.of(currentDate, startTime).format(localDateTimeFmt)
                val dtEnd = LocalDateTime.of(currentDate, endTime).format(localDateTimeFmt)
                val uid = "cadence-${schedule.id}-${item.course.id}-${item.node.id}-${currentDate}@cadence.local"

                val descParts = buildList {
                    if (item.node.teacher.isNotBlank()) add("教师：${item.node.teacher}")
                    add("节次：第${item.startNode}-${item.endNode}节")
                    if (dayResult.replacedFromDate != null) {
                        add("调休：按 ${dayResult.replacedFromDate} 课表上课")
                    }
                    val cleanedNote = CourseNoteFormatter.cleanNote(item.course.note)
                    if (cleanedNote.isNotBlank()) add("备注：$cleanedNote")
                }

                appendLine("BEGIN:VEVENT")
                appendLine("UID:$uid")
                appendLine("DTSTAMP:$dtStamp")
                appendLine("DTSTART;TZID=Asia/Shanghai:$dtStart")
                appendLine("DTEND;TZID=Asia/Shanghai:$dtEnd")
                appendLine("SUMMARY:${escapeIcsText(item.course.name)}")
                if (item.node.room.isNotBlank()) {
                    appendLine("LOCATION:${escapeIcsText(item.node.room)}")
                }
                if (descParts.isNotEmpty()) {
                    appendLine("DESCRIPTION:${escapeIcsText(descParts.joinToString("\\n"))}")
                }
                appendLine("END:VEVENT")
                eventCount++
            }
        }

        appendLine("END:VCALENDAR")
        return IcsExportResult(content = sb.toString(), eventCount = eventCount)
    }

    private fun escapeIcsText(raw: String): String {
        return raw
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
    }
}
