package app.cadence.android.domain.usecase

import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import javax.inject.Inject

/**
 * 同一天内的课程排布与冲突分组算法（三层精修策略，全面对标 WakeUp 课表体验）：
 *
 * 1. **第一层（本周有课）**：仅在本周有课之间做节次区间 `[startNode, endNode]` 重叠合并；
 *    互不重叠的本周课程保持独立卡片展示，绝不会被非本周课程“桥接”合并。
 * 2. **第二层（非本周已结课过滤与本周让位）**：
 *    - 凡与任意本周有课区间存在交集的非本周节点直接让位隐藏（不给本周课制造虚假 `+N` 冲突角标）；
 *    - 当传入 [currentWeek] (> 0) 时，过滤掉所有周次均小于 [currentWeek] 的**已结课**节点
 *      （例如第 13 周不再展示 4–8 周已结束的「文献检索」或 1–12 周已结束的课程）。
 * 3. **第三层（未来非本周周次去伪冲突）**：
 *    - 剩余未来非本周课程按“最近即将开课周次（最小 `week > currentWeek`）”优先排布；
 *    - 若两门非本周课程在同一时段但**周次完全无交集**（例如 4–8 周与 14–16 周、单周与双周），
 *      它们在整学期从未真正冲突，不合并为虚假 `+N` 冲突组，而是由最近开课的课程占格展示，更晚周次课程自动让位；
 *    - 仅当两门未来非本周课程在未来确实共享至少一个相同周次时，才归并为一个真实冲突组。
 */
class ResolveCourseConflictsUseCase @Inject constructor() {

    operator fun invoke(
        dayItems: List<DayCourseItem>,
        currentWeek: Int? = null,
    ): List<CourseConflictGroup> {
        if (dayItems.isEmpty()) return emptyList()

        val currentWeekItems = dayItems.filter { it.isCurrentWeek }
        val nonCurrentItems = dayItems.filter { !it.isCurrentWeek }

        // 第一层：仅对本周有课执行冲突分组
        val currentGroups = groupByIntervalOverlap(currentWeekItems)

        // 第二层：过滤掉被任意本周课程遮挡的、以及在 currentWeek 之前已全部结课的非本周课程
        val visibleNonCurrent = nonCurrentItems.filter { candidate ->
            val notOccluded = currentWeekItems.none { active -> intervalsOverlap(candidate, active) }
            if (!notOccluded) return@filter false
            if (currentWeek != null && currentWeek > 0) {
                candidate.node.weeks.any { it > currentWeek }
            } else {
                true
            }
        }

        // 第三层：对剩余未来非本周课程按最近开课周次优先排布，并仅对真实共享周次的节点标记冲突
        val nonCurrentGroups = groupNonCurrentWithoutFalseConflicts(visibleNonCurrent, currentWeek)

        return (currentGroups + nonCurrentGroups).sortedWith(
            compareBy<CourseConflictGroup> { it.spanStartNode }
                .thenByDescending { it.primary.isCurrentWeek }
                .thenBy { it.primary.node.id },
        )
    }

    private fun intervalsOverlap(a: DayCourseItem, b: DayCourseItem): Boolean =
        a.startNode <= b.endNode && b.startNode <= a.endNode

    private fun intervalRangeOverlaps(
        startA: Int,
        endA: Int,
        startB: Int,
        endB: Int,
    ): Boolean = startA <= endB && startB <= endA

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

    private fun groupNonCurrentWithoutFalseConflicts(
        items: List<DayCourseItem>,
        currentWeek: Int?,
    ): List<CourseConflictGroup> {
        if (items.isEmpty()) return emptyList()

        fun relevantWeeks(item: DayCourseItem): Set<Int> = if (currentWeek != null && currentWeek > 0) {
            item.node.weeks.filter { it > currentWeek }.toSet()
        } else {
            item.node.weeks.toSet()
        }

        fun nextUpcomingWeek(item: DayCourseItem): Int = relevantWeeks(item).minOrNull() ?: Int.MAX_VALUE

        val prioritized = items.sortedWith(
            compareBy<DayCourseItem> { nextUpcomingWeek(it) }
                .thenBy { it.startNode }
                .thenBy { it.endNode }
                .thenBy { it.node.id },
        )

        class Bucket(
            val members: MutableList<DayCourseItem>,
            var minStart: Int,
            var maxEnd: Int,
        )

        val buckets = mutableListOf<Bucket>()
        val weekCache = HashMap<Long, Set<Int>>(prioritized.size)
        for (item in prioritized) {
            weekCache[item.node.id] = relevantWeeks(item)
        }

        fun sharesWeekWithBucket(candidate: DayCourseItem, bucket: Bucket): Boolean {
            val candWeeks = weekCache[candidate.node.id].orEmpty()
            if (candWeeks.isEmpty()) return false
            return bucket.members.any { existing ->
                val existWeeks = weekCache[existing.node.id].orEmpty()
                candWeeks.any { it in existWeeks }
            }
        }

        for (candidate in prioritized) {
            val overlapping = buckets.filter { bucket ->
                intervalRangeOverlaps(candidate.startNode, candidate.endNode, bucket.minStart, bucket.maxEnd)
            }
            if (overlapping.isEmpty()) {
                buckets.add(
                    Bucket(
                        members = mutableListOf(candidate),
                        minStart = candidate.startNode,
                        maxEnd = candidate.endNode,
                    ),
                )
            } else if (overlapping.all { sharesWeekWithBucket(candidate, it) }) {
                // 确实在未来共享相同周次：归并为一个真实未来冲突组
                val primaryBucket = overlapping.first()
                primaryBucket.members.add(candidate)
                primaryBucket.minStart = minOf(primaryBucket.minStart, candidate.startNode)
                primaryBucket.maxEnd = maxOf(primaryBucket.maxEnd, candidate.endNode)
                if (overlapping.size > 1) {
                    for (idx in 1 until overlapping.size) {
                        val extra = overlapping[idx]
                        primaryBucket.members.addAll(extra.members)
                        primaryBucket.minStart = minOf(primaryBucket.minStart, extra.minStart)
                        primaryBucket.maxEnd = maxOf(primaryBucket.maxEnd, extra.maxEnd)
                        buckets.remove(extra)
                    }
                }
            }
            // 若与已占位的高优先级非本周课程周次完全无交集，则自动让位，不制造虚假冲突角标
        }

        val memberComparator = compareBy<DayCourseItem> { nextUpcomingWeek(it) }
            .thenBy { it.startNode }
            .thenBy { it.node.id }

        return buckets.map { bucket ->
            val sortedMembers = bucket.members.sortedWith(memberComparator)
            CourseConflictGroup(
                primary = sortedMembers.first(),
                allItems = sortedMembers,
                spanStartNode = bucket.minStart,
                spanEndNode = bucket.maxEnd,
            )
        }
    }
}
