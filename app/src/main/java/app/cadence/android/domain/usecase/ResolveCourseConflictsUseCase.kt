package app.cadence.android.domain.usecase

import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import javax.inject.Inject

/**
 * 同一天内的课程排布与冲突分组算法（两层隔离策略，对标 WakeUp 体验）：
 *
 * 1. **第一层（本周有课）**：仅在本周有课之间做节次区间 `[startNode, endNode]` 重叠合并；
 *    互不重叠的本周课程（例如同一门课在第 12 周周一的 6-7 节与 8-9 节）保持独立卡片展示，
 *    绝不会被非本周课程“桥接”合并。
 * 2. **第二层（非本周课程）**：凡与任意本周有课区间存在交集的非本周节点直接让位隐藏
 *    （不给本周课制造虚假 `+N` 冲突角标）；仅在当天完全没有本周课占用的空闲节次区间内，
 *    才对剩余非本周课程做区间分组与灰化降噪展示。
 */
class ResolveCourseConflictsUseCase @Inject constructor() {

    operator fun invoke(dayItems: List<DayCourseItem>): List<CourseConflictGroup> {
        if (dayItems.isEmpty()) return emptyList()

        val currentWeekItems = dayItems.filter { it.isCurrentWeek }
        val nonCurrentItems = dayItems.filter { !it.isCurrentWeek }

        // 第一层：仅对本周有课执行冲突分组
        val currentGroups = groupByIntervalOverlap(currentWeekItems)

        // 第二层：过滤掉被任意本周课程遮挡的非本周课程，仅保留纯空闲槽位中的非本周课程
        val visibleNonCurrent = nonCurrentItems.filter { candidate ->
            currentWeekItems.none { active -> intervalsOverlap(candidate, active) }
        }
        val nonCurrentGroups = groupByIntervalOverlap(visibleNonCurrent)

        return (currentGroups + nonCurrentGroups).sortedWith(
            compareBy<CourseConflictGroup> { it.spanStartNode }
                .thenByDescending { it.primary.isCurrentWeek }
                .thenBy { it.primary.node.id },
        )
    }

    private fun intervalsOverlap(a: DayCourseItem, b: DayCourseItem): Boolean =
        a.startNode <= b.endNode && b.startNode <= a.endNode

    private fun groupByIntervalOverlap(items: List<DayCourseItem>): List<CourseConflictGroup> {
        if (items.isEmpty()) return emptyList()

        val orderedByTime = items.sortedWith(
            compareBy<DayCourseItem> { it.startNode }
                .thenBy { it.endNode }
                .thenBy { it.node.id },
        )

        val buckets = mutableListOf<MutableList<DayCourseItem>>()
        var currentBucket = mutableListOf(orderedByTime.first())
        var currentMaxEnd = orderedByTime.first().endNode

        for (index in 1 until orderedByTime.size) {
            val item = orderedByTime[index]
            if (item.startNode <= currentMaxEnd) {
                currentBucket.add(item)
                if (item.endNode > currentMaxEnd) {
                    currentMaxEnd = item.endNode
                }
            } else {
                buckets.add(currentBucket)
                currentBucket = mutableListOf(item)
                currentMaxEnd = item.endNode
            }
        }
        buckets.add(currentBucket)

        val priorityComparator = compareByDescending<DayCourseItem> { it.isCurrentWeek }
            .thenBy { it.startNode }
            .thenBy { it.node.id }

        return buckets.map { bucket ->
            val sortedBucket = bucket.sortedWith(priorityComparator)
            CourseConflictGroup(
                primary = sortedBucket.first(),
                allItems = sortedBucket,
                spanStartNode = bucket.minOf { it.startNode },
                spanEndNode = bucket.maxOf { it.endNode },
            )
        }
    }
}
