package app.cadence.android.domain.util

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.SwapType
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.usecase.CalculateCurrentWeekUseCase
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class CourseCardFormatterTest {

    @Test
    fun formatRoomCompact_stripsAtAndCollapsesSpacesAroundCjk() {
        assertEquals("北2A217", CourseCardFormatter.formatRoomCompact("@北 2A217"))
        assertEquals("北3A203", CourseCardFormatter.formatRoomCompact("  北 3A 203  "))
        assertEquals("教一102", CourseCardFormatter.formatRoomCompact("@教一 102"))
        assertEquals("东区综合楼301", CourseCardFormatter.formatRoomCompact("@@ 东区 综合楼 301"))
        assertEquals("Room 101", CourseCardFormatter.formatRoomCompact("@Room  101"))
        assertEquals("", CourseCardFormatter.formatRoomCompact("  @  "))
    }

    @Test
    fun formatTeachers_unifiesSeparatorsToChineseDunhao() {
        assertEquals("易安宁、胡美君", CourseCardFormatter.formatTeachers("易安宁,胡美君"))
        assertEquals("易安宁、胡美君、张三", CourseCardFormatter.formatTeachers(" 易安宁 , 胡美君;张三 "))
        assertEquals("彭春、王健庆", CourseCardFormatter.formatTeachers("彭春/王健庆"))
        assertEquals("蒋巍巍", CourseCardFormatter.formatTeachers("蒋巍巍"))
        assertEquals("", CourseCardFormatter.formatTeachers("   "))
    }

    @Test
    fun computeAccentBarVerticalInsetDp_scalesWithCornerRadiusAndClampsForShortCards() {
        // 小圆角保底 8dp
        assertEquals(8f, CourseCardFormatter.computeAccentBarVerticalInsetDp(cardHeightDp = 100f, cornerRadiusDp = 6f), 0.01f)
        // 大圆角 16dp 动态内缩至 11.52dp，避开圆角弧线
        assertEquals(11.52f, CourseCardFormatter.computeAccentBarVerticalInsetDp(cardHeightDp = 100f, cornerRadiusDp = 16f), 0.01f)
        // 极矮单节卡片不把竖条压没（保留至少 8dp 竖条长度）
        assertEquals(6f, CourseCardFormatter.computeAccentBarVerticalInsetDp(cardHeightDp = 20f, cornerRadiusDp = 16f), 0.01f)
    }

    @Test
    fun formatNextReminderLines_formatsTwoReadableLinesWithCompactRoom() {
        val (line1, line2) = CourseCardFormatter.formatNextReminderLines(
            triggerDateLabel = "12月8日",
            dayOfWeekFullLabel = "周二",
            triggerTimeLabel = "08:15",
            leadMinutes = 15,
            classStartTimeLabel = "08:30",
            rawRoom = "@北 2A217",
        )
        assertEquals("12月8日（周二）08:15 提前弹出", line1)
        assertEquals("08:30 上课 · 北2A217", line2)

        val (zeroLine1, zeroLine2) = CourseCardFormatter.formatNextReminderLines(
            triggerDateLabel = "12月8日",
            dayOfWeekFullLabel = "周二",
            triggerTimeLabel = "08:30",
            leadMinutes = 0,
            classStartTimeLabel = "08:30",
            rawRoom = "   ",
        )
        assertEquals("12月8日（周二）08:30 准时弹出", zeroLine1)
        assertEquals("08:30 上课", zeroLine2)
    }

    @Test
    fun computeCardLayoutPolicy_hidesTeacherWhenCompactAndShowsWhenSpacious() {
        val compact = CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = 42f,
            fontSizeSp = 12,
            hasRoom = true,
            hasTeacher = true,
            isCurrentWeek = true,
        )
        assertTrue(compact.showRoom)
        assertFalse(compact.showTeacher)
        assertTrue(compact.titleMaxLines in 1..2)

        val spacious = CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = 104f,
            fontSizeSp = 12,
            hasRoom = true,
            hasTeacher = true,
            isCurrentWeek = true,
        )
        assertTrue(spacious.showRoom)
        assertTrue(spacious.showTeacher)
        assertTrue(spacious.titleMaxLines in 2..3)
        assertFalse(spacious.showNonCurrentBadge)

        val withNoteSpacious = CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = 112f,
            fontSizeSp = 12,
            hasRoom = true,
            hasTeacher = true,
            isCurrentWeek = true,
            hasNote = true,
        )
        assertTrue(withNoteSpacious.showNote)

        val withNoteTight = CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = 50f,
            fontSizeSp = 12,
            hasRoom = true,
            hasTeacher = false,
            isCurrentWeek = true,
            hasNote = true,
        )
        assertFalse(withNoteTight.showNote)
    }

    @Test
    fun computeCardLayoutPolicy_showsNonCurrentBadgeOnlyWhenSpaciousAndNoConflict() {
        val spaciousNonCurrent = CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = 104f,
            fontSizeSp = 12,
            hasRoom = true,
            hasTeacher = false,
            isCurrentWeek = false,
            hasConflictBadge = false,
        )
        assertTrue(spaciousNonCurrent.showNonCurrentBadge)

        val conflictNonCurrent = CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = 104f,
            fontSizeSp = 12,
            hasRoom = true,
            hasTeacher = false,
            isCurrentWeek = false,
            hasConflictBadge = true,
        )
        assertFalse(conflictNonCurrent.showNonCurrentBadge)

        val tightNonCurrent = CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = 46f,
            fontSizeSp = 12,
            hasRoom = true,
            hasTeacher = false,
            isCurrentWeek = false,
            hasConflictBadge = false,
        )
        assertFalse(tightNonCurrent.showNonCurrentBadge)
    }

    @Test
    fun computeCurrentTimeLineRow_tracksInClassBreakAndOutOfBounds() {
        val slots = listOf(
            TimeSlotEntity(id = 1, templateId = 1, nodeIndex = 1, startTime = "08:00", endTime = "08:45"),
            TimeSlotEntity(id = 2, templateId = 1, nodeIndex = 2, startTime = "08:55", endTime = "09:40"),
            TimeSlotEntity(id = 3, templateId = 1, nodeIndex = 3, startTime = "10:00", endTime = "10:45"),
        )

        // 早于第 1 节开课 / 晚于最后一节下课 -> 隐藏
        assertNull(CourseCardFormatter.computeCurrentTimeLineRow(LocalTime.of(7, 59), slots, 12))
        assertNull(CourseCardFormatter.computeCurrentTimeLineRow(LocalTime.of(10, 46), slots, 12))

        // 第 1 节开课点 & 中点
        assertEquals(0.0f, CourseCardFormatter.computeCurrentTimeLineRow(LocalTime.of(8, 0), slots, 12)!!, 0.01f)
        assertEquals(0.5f, CourseCardFormatter.computeCurrentTimeLineRow(LocalTime.of(8, 22, 30), slots, 12)!!, 0.02f)

        // 1-2 节课间 -> 落于第 1 节与第 2 节分界线 (1.0f)
        assertEquals(1.0f, CourseCardFormatter.computeCurrentTimeLineRow(LocalTime.of(8, 50), slots, 12)!!, 0.01f)

        // 第 3 节结束点 -> 3.0f
        assertEquals(3.0f, CourseCardFormatter.computeCurrentTimeLineRow(LocalTime.of(10, 45), slots, 12)!!, 0.01f)
    }

    @Test
    fun computeDatesHaveCourses_respectsOddEvenWeeksAndSwaps() {
        val calculateCurrentWeek = CalculateCurrentWeekUseCase()
        val getDayCourses = GetDayCoursesUseCase(calculateCurrentWeek)

        val schedule = ScheduleTableEntity(
            id = 1L,
            name = "2026春季学期",
            startDate = "2026-03-02", // 第 1 周周一
            totalWeeks = 18,
            maxNodesPerDay = 12,
            timeTableTemplateId = 1L,
        )
        val courses = listOf(
            // 仅第 1 周周一上课
            CourseWithNodes(
                course = CourseEntity(id = 10L, scheduleId = 1L, name = "计算机网络A", colorHex = "#4E6AF0"),
                nodes = listOf(
                    CourseTimeNodeEntity(
                        id = 100L,
                        courseId = 10L,
                        dayOfWeek = 1,
                        startNode = 1,
                        step = 2,
                        weeks = listOf(1),
                    ),
                ),
            ),
            // 仅第 2 周周三上课（第 1 周非本周，不应点亮第 1 周周三有课圆点）
            CourseWithNodes(
                course = CourseEntity(id = 20L, scheduleId = 1L, name = "数字图像", colorHex = "#6B788E"),
                nodes = listOf(
                    CourseTimeNodeEntity(
                        id = 200L,
                        courseId = 20L,
                        dayOfWeek = 3,
                        startNode = 3,
                        step = 2,
                        weeks = listOf(2),
                    ),
                ),
            ),
        )

        val mon = LocalDate.parse("2026-03-02")
        val tue = LocalDate.parse("2026-03-03")
        val wed = LocalDate.parse("2026-03-04")
        val sun = LocalDate.parse("2026-03-08")

        // 无调休：周一有课，周二/周三(非本周)/周日无课
        val baseMap = CourseCardFormatter.computeDatesHaveCourses(
            schedule = schedule,
            coursesWithNodes = courses,
            swaps = emptyList(),
            dates = listOf(mon, tue, wed, sun),
            getDayCourses = getDayCourses,
        )
        assertTrue(baseMap[mon] == true)
        assertFalse(baseMap[tue] == true)
        assertFalse(baseMap[wed] == true)
        assertFalse(baseMap[sun] == true)

        // 调休：周一放假停课 + 周日按周一课表补课
        val swaps = listOf(
            ScheduleSwapEntity(
                id = 1L,
                scheduleId = 1L,
                targetDate = mon.toString(),
                swapType = SwapType.DAY_OFF,
                reason = "校庆放假",
            ),
            ScheduleSwapEntity(
                id = 2L,
                scheduleId = 1L,
                targetDate = sun.toString(),
                swapType = SwapType.REPLACE_WITH_DATE,
                sourceDate = mon.toString(),
                reason = "调休补周一课",
            ),
        )
        val swappedMap = CourseCardFormatter.computeDatesHaveCourses(
            schedule = schedule,
            coursesWithNodes = courses,
            swaps = swaps,
            dates = listOf(mon, tue, wed, sun),
            getDayCourses = getDayCourses,
        )
        assertFalse(swappedMap[mon] == true)
        assertTrue(swappedMap[sun] == true)
    }
}
