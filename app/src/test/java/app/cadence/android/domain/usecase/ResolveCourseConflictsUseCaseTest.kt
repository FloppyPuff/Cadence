package app.cadence.android.domain.usecase

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.domain.model.DayCourseItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolveCourseConflictsUseCaseTest {

    private val useCase = ResolveCourseConflictsUseCase()

    private fun slot(
        nodeId: Long,
        name: String,
        startNode: Int,
        step: Int,
        isCurrentWeek: Boolean,
        courseId: Long = nodeId,
        weeks: List<Int> = listOf(12),
    ): DayCourseItem = DayCourseItem(
        course = CourseEntity(id = courseId, scheduleId = 1L, name = name, colorHex = "#4E6AF0"),
        node = CourseTimeNodeEntity(
            id = nodeId,
            courseId = courseId,
            dayOfWeek = 1,
            startNode = startNode,
            step = step,
            weeks = weeks,
        ),
        isCurrentWeek = isCurrentWeek,
    )

    @Test
    fun `adjacent non-overlapping courses stay in separate groups`() {
        val groups = useCase(
            listOf(
                slot(1L, "高数", startNode = 1, step = 2, isCurrentWeek = true),
                slot(2L, "英语", startNode = 3, step = 2, isCurrentWeek = true),
            ),
        )

        assertEquals(2, groups.size)
        assertFalse(groups[0].hasConflict)
        assertFalse(groups[1].hasConflict)
    }

    @Test
    fun `non-current week courses overlapping current week are hidden and never bridge distinct current week slots`() {
        // Real-world Week 12 Monday scenario (数字图像处理基础 6 time nodes):
        // Active in Week 12: 6-7 & 8-9; Inactive in Week 12: 6-7, 6-8 (bridge!), 8-8, 9-10
        val groups = useCase(
            listOf(
                slot(1L, "数字图像处理基础", startNode = 6, step = 2, isCurrentWeek = true, courseId = 100L),
                slot(2L, "数字图像处理基础", startNode = 8, step = 2, isCurrentWeek = true, courseId = 100L),
                slot(3L, "数字图像处理基础", startNode = 6, step = 2, isCurrentWeek = false, courseId = 100L),
                slot(4L, "数字图像处理基础", startNode = 6, step = 3, isCurrentWeek = false, courseId = 100L),
                slot(5L, "数字图像处理基础", startNode = 8, step = 1, isCurrentWeek = false, courseId = 100L),
                slot(6L, "数字图像处理基础", startNode = 9, step = 2, isCurrentWeek = false, courseId = 100L),
            ),
        )

        // Must render exactly 2 clean independent active cards (6-7 and 8-9) with ZERO false conflicts!
        assertEquals(2, groups.size)
        assertEquals(6, groups[0].primary.startNode)
        assertEquals(7, groups[0].primary.endNode)
        assertFalse(groups[0].hasConflict)

        assertEquals(8, groups[1].primary.startNode)
        assertEquals(9, groups[1].primary.endNode)
        assertFalse(groups[1].hasConflict)
    }

    @Test
    fun `non-current week course in free slot remains visible while overlapping one is suppressed`() {
        val groups = useCase(
            listOf(
                slot(1L, "本周课", startNode = 1, step = 2, isCurrentWeek = true),
                slot(2L, "被遮挡非本周", startNode = 1, step = 2, isCurrentWeek = false),
                slot(3L, "空档非本周", startNode = 6, step = 2, isCurrentWeek = false),
            ),
        )

        assertEquals(2, groups.size)
        assertEquals("本周课", groups[0].primary.course.name)
        assertFalse(groups[0].hasConflict)
        assertEquals("空档非本周", groups[1].primary.course.name)
        assertFalse(groups[1].primary.isCurrentWeek)
    }

    @Test
    fun `genuine same-week overlapping chain merges into one conflict group sorted by startNode then nodeId`() {
        val groups = useCase(
            listOf(
                slot(30L, "课C", startNode = 3, step = 2, isCurrentWeek = true), // 3..4
                slot(20L, "课B", startNode = 2, step = 2, isCurrentWeek = true), // 2..3
                slot(10L, "课A-晚id", startNode = 1, step = 2, isCurrentWeek = true), // 1..2
                slot(5L, "课A-早id", startNode = 1, step = 2, isCurrentWeek = true), // 1..2
                slot(40L, "下午课", startNode = 5, step = 2, isCurrentWeek = true), // 5..6
            ),
        )

        assertEquals(2, groups.size)
        val morning = groups[0]
        assertTrue(morning.hasConflict)
        assertEquals(3, morning.conflictCount)
        assertEquals(listOf(5L, 10L, 20L, 30L), morning.allItems.map { it.node.id })
        assertEquals(5L, morning.primary.node.id)
        assertEquals(1, morning.spanStartNode)
        assertEquals(4, morning.spanEndNode)

        val afternoon = groups[1]
        assertEquals(0, afternoon.conflictCount)
        assertEquals(40L, afternoon.primary.node.id)
    }

    @Test
    fun `past-ended non-current courses are filtered out and never conflict with upcoming courses`() {
        // Real-world Week 13 Wednesday 11-12 scenario:
        // 文献检索 (4-8周, ended) & 形势与政策B (V) (14-16周, upcoming)
        val groups = useCase(
            dayItems = listOf(
                slot(
                    nodeId = 1L,
                    name = "文献检索",
                    startNode = 11,
                    step = 2,
                    isCurrentWeek = false,
                    weeks = (4..8).toList(),
                ),
                slot(
                    nodeId = 2L,
                    name = "形势与政策B (V)",
                    startNode = 11,
                    step = 2,
                    isCurrentWeek = false,
                    weeks = (14..16).toList(),
                ),
                // Week 13 Monday 6-7 scenario: 数字图像处理基础 (1-12周, ended)
                slot(
                    nodeId = 3L,
                    name = "数字图像处理基础",
                    startNode = 6,
                    step = 2,
                    isCurrentWeek = false,
                    weeks = (1..12).toList(),
                ),
            ),
            currentWeek = 13,
        )

        assertEquals(1, groups.size)
        assertEquals("形势与政策B (V)", groups[0].primary.course.name)
        assertFalse(groups[0].hasConflict)
        assertEquals(0, groups[0].conflictCount)
    }

    @Test
    fun `disjoint upcoming non-current courses pick nearest upcoming week without false conflict`() {
        // Viewing Week 2 before both 文献检索 (4-8周) and 形势与政策B (14-16周)
        val groups = useCase(
            dayItems = listOf(
                slot(
                    nodeId = 10L,
                    name = "形势与政策B (V)",
                    startNode = 11,
                    step = 2,
                    isCurrentWeek = false,
                    weeks = (14..16).toList(),
                ),
                slot(
                    nodeId = 20L,
                    name = "文献检索",
                    startNode = 11,
                    step = 2,
                    isCurrentWeek = false,
                    weeks = (4..8).toList(),
                ),
            ),
            currentWeek = 2,
        )

        assertEquals(1, groups.size)
        assertEquals("文献检索", groups[0].primary.course.name)
        assertFalse(groups[0].hasConflict)
    }

    @Test
    fun `upcoming non-current courses sharing a future week still report genuine conflict`() {
        val groups = useCase(
            dayItems = listOf(
                slot(
                    nodeId = 1L,
                    name = "形势与政策A",
                    startNode = 11,
                    step = 2,
                    isCurrentWeek = false,
                    weeks = listOf(14, 15, 16),
                ),
                slot(
                    nodeId = 2L,
                    name = "选修研讨",
                    startNode = 11,
                    step = 2,
                    isCurrentWeek = false,
                    weeks = listOf(15),
                ),
            ),
            currentWeek = 13,
        )

        assertEquals(1, groups.size)
        assertTrue(groups[0].hasConflict)
        assertEquals(1, groups[0].conflictCount)
        assertEquals("形势与政策A", groups[0].primary.course.name)
    }
}
