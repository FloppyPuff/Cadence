package app.cadence.android.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveUpdateFormatterTest {

    @Test
    fun `pre-class and in-class copy eliminate redundant status prefixes and format capsule clearly`() {
        val preCopy = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = "数据结构与算法",
            room = "东校区第一教学楼A217(多媒体)",
            teacher = "张教授",
            startTimeText = "08:00",
            endTimeText = "09:40",
            phase = LiveUpdatePhase.PRE_CLASS,
        )
        assertEquals("数据结构与算法", preCopy.title)
        assertEquals("08:00上课 · 东校区第一教学楼A217(多媒体)", preCopy.secondLine)
        assertEquals("08:00–09:40 · 张教授", preCopy.thirdLine)
        assertEquals("一教A217", preCopy.capsuleText)

        val inCopy = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = "数据结构与算法",
            room = "北2A217",
            teacher = "张教授",
            startTimeText = "08:00",
            endTimeText = "09:40",
            phase = LiveUpdatePhase.IN_CLASS,
        )
        assertEquals("09:40 下课", inCopy.secondLine)
        assertEquals("北2A217 · 张教授", inCopy.thirdLine)
        assertEquals("09:40", inCopy.capsuleText)
    }

    @Test
    fun `missing room or teacher never produces dangling middle dots`() {
        // 网课：无教室、无教师
        val onlinePre = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = "形势与政策",
            room = "   ",
            teacher = "",
            startTimeText = "19:00",
            endTimeText = "20:40",
            phase = LiveUpdatePhase.PRE_CLASS,
        )
        assertEquals("19:00上课", onlinePre.secondLine)
        assertEquals("19:00–20:40", onlinePre.thirdLine)
        assertEquals("19:00", onlinePre.capsuleText)
        assertFalse(onlinePre.secondLine.contains("·"))
        assertFalse(onlinePre.thirdLine.contains("·"))

        val onlineIn = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = "形势与政策",
            room = "",
            teacher = "  ",
            startTimeText = "19:00",
            endTimeText = "20:40",
            phase = LiveUpdatePhase.IN_CLASS,
        )
        assertEquals("20:40 下课", onlineIn.secondLine)
        assertEquals("", onlineIn.thirdLine)
        assertEquals("20:40", onlineIn.capsuleText)

        // 有教室无教师
        val noTeacherIn = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = "大学体育",
            room = "南操场",
            teacher = "",
            startTimeText = "14:00",
            endTimeText = "15:40",
            phase = LiveUpdatePhase.IN_CLASS,
        )
        assertEquals("南操场", noTeacherIn.thirdLine)
        assertFalse(noTeacherIn.thirdLine.contains("·"))
    }

    @Test
    fun `long course name with whitespace and newlines is normalized cleanly`() {
        val raw = "  习近平新时代中国特色社会主义思想\n概论（卓越工程师班）  "
        val copy = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = raw,
            room = "致远楼B座405室",
            teacher = "王老师",
            startTimeText = "10:00",
            endTimeText = "11:40",
            phase = LiveUpdatePhase.PRE_CLASS,
        )
        assertEquals("习近平新时代中国特色社会主义思想 概论（卓越工程师班）", copy.title)
        assertFalse(copy.title.contains("\n"))
        assertEquals("致远B405", copy.capsuleText)
    }

    @Test
    fun `cleanRoomForCapsule strips campus and verbose prefixes while preserving building and room`() {
        assertEquals("北2A217", LiveUpdateFormatter.cleanRoomForCapsule("北2A217"))
        assertEquals("北2A217", LiveUpdateFormatter.cleanRoomForCapsule("北校区北2A217"))
        assertEquals("一教A217", LiveUpdateFormatter.cleanRoomForCapsule("东校区第一教学楼A217(多媒体)"))
        assertEquals("三教305", LiveUpdateFormatter.cleanRoomForCapsule("南校区第三教学楼305"))
        assertEquals("二实402", LiveUpdateFormatter.cleanRoomForCapsule("西校区第二实验楼402"))
        assertEquals("A301", LiveUpdateFormatter.cleanRoomForCapsule("沙河校区综合教学楼A301"))
        assertEquals("B402", LiveUpdateFormatter.cleanRoomForCapsule("主校区计算机实验楼B402"))
        assertEquals("品学C201", LiveUpdateFormatter.cleanRoomForCapsule("清水河校区品学楼C201"))
        assertEquals("致远B405", LiveUpdateFormatter.cleanRoomForCapsule("致远楼B座405室"))
        assertEquals("逸夫101", LiveUpdateFormatter.cleanRoomForCapsule("逸夫楼报告厅101"))
        assertEquals("", LiveUpdateFormatter.cleanRoomForCapsule("   "))

        val venue = LiveUpdateFormatter.cleanRoomForCapsule("体育馆东侧综合羽毛球场地")
        assertTrue(venue.isNotEmpty())
        assertTrue(LiveUpdateFormatter.displayWidth(venue) <= LiveUpdateFormatter.CAPSULE_MAX_WIDTH)
    }

    @Test
    fun `badge and progress colors follow course theme with phase-aware fallback and dimmed passed state`() {
        // 课程有专属主题色时优先复用
        assertEquals(0xFF10936F.toInt(), LiveUpdateFormatter.resolveBadgeBaseColorInt("#10936F", LiveUpdatePhase.PRE_CLASS))
        assertEquals(0xFF10936F.toInt(), LiveUpdateFormatter.resolveBadgeBaseColorInt("#10936F", LiveUpdatePhase.IN_CLASS))

        // 无独立配色时按状态回退：课前琥珀橙、课中钴蓝
        assertEquals(LiveUpdateFormatter.AMBER_PRE_CLASS_COLOR, LiveUpdateFormatter.resolveBadgeBaseColorInt("", LiveUpdatePhase.PRE_CLASS))
        assertEquals(LiveUpdateFormatter.COBALT_DEFAULT_COLOR, LiveUpdateFormatter.resolveBadgeBaseColorInt("", LiveUpdatePhase.IN_CLASS))
        assertEquals(LiveUpdateFormatter.AMBER_PRE_CLASS_COLOR, LiveUpdateFormatter.resolveBadgeBaseColorInt("invalid", LiveUpdatePhase.PRE_CLASS))

        // 课中态左侧已过课前段压暗为低饱和灰蓝
        assertEquals(
            LiveUpdateFormatter.PASSED_PRE_CLASS_SEGMENT_COLOR,
            LiveUpdateFormatter.resolvePreClassSegmentColorInt(0xFF3B5BFD.toInt(), LiveUpdatePhase.IN_CLASS),
        )
        // 课前态对冷色课程用沉稳琥珀橙，对暖琥珀课程切灰蓝防撞色
        assertEquals(
            LiveUpdateFormatter.AMBER_PRE_CLASS_COLOR,
            LiveUpdateFormatter.resolvePreClassSegmentColorInt(0xFF3B5BFD.toInt(), LiveUpdatePhase.PRE_CLASS),
        )
        assertEquals(
            LiveUpdateFormatter.WARM_COURSE_PRE_CLASS_FALLBACK_COLOR,
            LiveUpdateFormatter.resolvePreClassSegmentColorInt(0xFFC48A2B.toInt(), LiveUpdatePhase.PRE_CLASS),
        )
    }

    @Test
    fun `continuous class splits in-class segment by breaks while keeping total length 100`() {
        val base = 1_700_000_000_000L
        val m = 60_000L
        // 1-2 节: 0..45m 上课, 45..55m 课间, 55..100m 上课
        val twoPeriods = listOf(
            ClassSubSlot(base, base + 45 * m),
            ClassSubSlot(base + 55 * m, base + 100 * m),
        )
        val spec = LiveUpdateFormatter.buildProgressBarSpec(
            phase = LiveUpdatePhase.IN_CLASS,
            nowMs = base + 50 * m,
            classStartMillis = base,
            classEndMillis = base + 100 * m,
            subSlots = twoPeriods,
        )
        assertEquals(100, spec.segments.sumOf { it.length })
        assertEquals(
            listOf(
                ProgressSegmentKind.PRE_CLASS,
                ProgressSegmentKind.IN_CLASS,
                ProgressSegmentKind.BREAK,
                ProgressSegmentKind.IN_CLASS,
            ),
            spec.segments.map { it.kind },
        )
        assertEquals(25, spec.transitionPointPosition)
        assertTrue(spec.progress in 55..70)

        // 单节课程不拆分
        val singleSpec = LiveUpdateFormatter.buildProgressBarSpec(
            phase = LiveUpdatePhase.PRE_CLASS,
            nowMs = base - 10 * m,
            classStartMillis = base,
            classEndMillis = base + 45 * m,
            subSlots = emptyList(),
        )
        assertEquals(100, singleSpec.segments.sumOf { it.length })
        assertEquals(
            listOf(ProgressSegmentKind.PRE_CLASS, ProgressSegmentKind.IN_CLASS),
            singleSpec.segments.map { it.kind },
        )
        assertEquals(12, singleSpec.progress)

        // Intent 编码/解码往返一致
        val encoded = LiveUpdateFormatter.encodeSubSlots(twoPeriods)
        assertEquals(twoPeriods, LiveUpdateFormatter.decodeSubSlots(encoded))
    }
}
