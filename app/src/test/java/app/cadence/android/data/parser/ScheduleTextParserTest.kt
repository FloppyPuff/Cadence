package app.cadence.android.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTextParserTest {

    @Test
    fun `WeeksExpressionParser handles all real-world expressions`() {
        assertEquals((1..17).toList(), WeeksExpressionParser.parse("1-17周"))
        assertEquals(listOf(1, 3, 4, 5, 6), WeeksExpressionParser.parse("1-3周(单),4-6周"))
        assertEquals(listOf(12, 14), WeeksExpressionParser.parse("12-14周(双)"))
        assertEquals(listOf(12), WeeksExpressionParser.parse("第12周"))
        assertEquals(listOf(2, 7, 8, 9, 10, 11), WeeksExpressionParser.parse("2周,7-11周"))
        assertEquals(listOf(3, 5, 7, 9), WeeksExpressionParser.parse("3-9周（单）"))
        assertEquals(listOf(1, 2, 4, 5, 6, 7, 8), WeeksExpressionParser.parse("1-2周,4-8周"))
    }

    @Test
    fun `parses multi-page ZFSoft layout with stacked courses, single period, multi-teacher, and unscheduled footer`() {
        // Synthetic anonymized 2-page timetable mirroring exact ZFSoft multi-page structure
        val pageWidth = 842f
        val pageHeight = 595f
        val leftAxisX = 70f
        val gridLeft = 98f
        val colW = (812f - gridLeft) / 7f

        fun colX(day: Int) = gridLeft + (day - 1) * colW + 8f

        val page1Tokens = listOf(
            // Semester title
            PdfTextToken(0, "2026-2027学年第1学期 学生课表", 40f, 20f, 260f, 14f),
            // Weekday headers
            PdfTextToken(0, "星期一", colX(1), 50f, 40f, 12f),
            PdfTextToken(0, "星期二", colX(2), 50f, 40f, 12f),
            PdfTextToken(0, "星期三", colX(3), 50f, 40f, 12f),
            PdfTextToken(0, "星期四", colX(4), 50f, 40f, 12f),
            PdfTextToken(0, "星期五", colX(5), 50f, 40f, 12f),
            PdfTextToken(0, "星期六", colX(6), 50f, 40f, 12f),
            PdfTextToken(0, "星期日", colX(7), 50f, 40f, 12f),
            // Left axis numbers
            PdfTextToken(0, "1", leftAxisX, 85f, 10f, 10f),
            PdfTextToken(0, "6", leftAxisX, 340f, 10f, 10f),

            // Day 3 (Wednesday) stacked single-node + multi-node + online room
            PdfTextToken(0, "形势与政策B（Ⅴ）*", colX(3), 340f, 70f, 10f),
            PdfTextToken(0, "(6-6节)14-15周/校区:主校区/场地:网课（线上）/教师:金老师/教学班:001/选课备注:", colX(3), 352f, 80f, 10f),
            PdfTextToken(0, "形势与政策B（Ⅴ）*", colX(3), 400f, 70f, 10f),
            PdfTextToken(0, "(6-7节)第4周/校区:主校区/场地:网课（线上）/教师:金老师/教学班:001/选课备注:", colX(3), 412f, 80f, 10f),

            // Day 4 (Thursday) stacked theory + lab in same slot
            PdfTextToken(0, "计算机网络A*", colX(4), 85f, 70f, 10f),
            PdfTextToken(0, "(1-2节)1-2周,4-8周/校区:主校区/场地:北3D302/教师:蒋老师/教学班:网络-001/选课备注:", colX(4), 97f, 80f, 10f),
            PdfTextToken(0, "计算机网络实验○", colX(4), 160f, 70f, 10f),
            PdfTextToken(0, "(1-2节)9-16周/校区:主校区/场地:北2A204/教师:蒋老师/教学班:实验\uFFFD001/选课备注:", colX(4), 172f, 80f, 10f),
        )

        // Page 2 has NO weekday headers, has orphan tail text at top, multi-teacher course, and footer
        val page2Tokens = listOf(
            // Orphan tail text from page 1 overflow in Day 4
            PdfTextToken(1, "计算机2024级1班;计算机2024级2班/选课备注:", colX(4), 24f, 80f, 10f),
            // Day 2 multi-teacher lab
            PdfTextToken(1, "文献检索○", colX(2), 180f, 60f, 10f),
            PdfTextToken(1, "(9-10节)9-13周/校区:主校区/场地:北2A112/教师:易老师,胡老师/教学班:检索-005A/选课备注:", colX(2), 192f, 80f, 10f),
            // Day 6 even weeks
            PdfTextToken(1, "项目综合实践A（Ⅰ）●", colX(6), 120f, 80f, 10f),
            PdfTextToken(1, "(6-9节)12-14周(双)/校区:主校区/场地:北2A408/教师:徐老师/教学班:实践-001/选课备注:", colX(6), 132f, 80f, 10f),
            // Unscheduled footer row
            PdfTextToken(1, "其他课程：第二课堂（社会实践）●钟老师(共16周)/1-16周/无; 思想政治实践●林老师(共16周)/1-16周/无;", 40f, 520f, 500f, 10f),
            PdfTextToken(1, "○: 实验 ●: 实践 *: 理论 打印时间:2026-12-06", 40f, 545f, 300f, 10f),
        )

        val result = ScheduleTextParser.parsePages(
            listOf(
                PdfPageData(0, pageWidth, pageHeight, page1Tokens),
                PdfPageData(1, pageWidth, pageHeight, page2Tokens),
            ),
        )

        assertEquals("2026-2027学年第1学期", result.suggestedScheduleName)
        assertEquals(6, result.items.size)
        assertEquals(2, result.unscheduledNotes.size)

        val wedSingle = result.items.first { it.dayOfWeek == 3 && it.startNode == 6 && it.endNode == 6 }
        assertEquals("形势与政策B（Ⅴ）", wedSingle.name)
        assertEquals(listOf(14, 15), wedSingle.weeks)
        assertEquals("网课（线上）", wedSingle.room)
        assertEquals(ParseConfidence.HIGH, wedSingle.confidence)

        val thuLab = result.items.first { it.name == "计算机网络实验" }
        assertEquals(4, thuLab.dayOfWeek)
        assertEquals("实验", thuLab.natureTag)
        assertEquals((9..16).toList(), thuLab.weeks)

        val tueMultiTeacher = result.items.first { it.name == "文献检索" }
        assertEquals(2, tueMultiTeacher.dayOfWeek)
        assertEquals("易老师,胡老师", tueMultiTeacher.teacher)
        assertEquals(9, tueMultiTeacher.startNode)
        assertEquals(10, tueMultiTeacher.endNode)

        val satPractice = result.items.first { it.name == "项目综合实践A（Ⅰ）" }
        assertEquals(6, satPractice.dayOfWeek)
        assertEquals(listOf(12, 14), satPractice.weeks)
        assertEquals(6, satPractice.startNode)
        assertEquals(9, satPractice.endNode)
        assertEquals("实践", satPractice.natureTag)
        assertFalse("课程性质不得再污染备注", satPractice.note.contains("实践"))
    }
}
