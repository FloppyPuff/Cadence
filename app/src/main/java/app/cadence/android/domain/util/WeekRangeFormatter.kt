package app.cadence.android.domain.util

/**
 * 将离散周次列表智能压缩为易读文案：
 * - `[12]` -> `"第12周"`
 * - `[1,2,3,4]` -> `"1-4周"`
 * - `[1,3,5,7]` -> `"1-7周(单)"`
 * - `[2,4,6,8]` -> `"2-8周(双)"`
 * - `[1,2,4,5,6]` -> `"1-2, 4-6周"`
 */
object WeekRangeFormatter {

    fun format(weeks: List<Int>): String {
        val sorted = weeks.asSequence().filter { it > 0 }.distinct().sorted().toList()
        if (sorted.isEmpty()) return "未选周次"
        if (sorted.size == 1) return "第${sorted.first()}周"

        // 整体为纯单周或纯双周且连续步长=2
        if (sorted.size >= 2 && isUniformStepTwo(sorted)) {
            val parity = if (sorted.first() % 2 == 1) "单" else "双"
            return "${sorted.first()}-${sorted.last()}周($parity)"
        }

        val segments = mutableListOf<String>()
        var rangeStart = sorted.first()
        var rangeEnd = rangeStart

        for (i in 1 until sorted.size) {
            val w = sorted[i]
            if (w == rangeEnd + 1) {
                rangeEnd = w
            } else {
                segments.add(formatSegment(rangeStart, rangeEnd))
                rangeStart = w
                rangeEnd = w
            }
        }
        segments.add(formatSegment(rangeStart, rangeEnd))
        return segments.joinToString(", ") + "周"
    }

    private fun isUniformStepTwo(sorted: List<Int>): Boolean {
        for (i in 1 until sorted.size) {
            if (sorted[i] - sorted[i - 1] != 2) return false
        }
        return true
    }

    private fun formatSegment(start: Int, end: Int): String =
        if (start == end) "$start" else "$start-$end"

    fun dayOfWeekShortLabel(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "一"
        2 -> "二"
        3 -> "三"
        4 -> "四"
        5 -> "五"
        6 -> "六"
        7 -> "日"
        else -> ""
    }

    fun dayOfWeekFullLabel(dayOfWeek: Int): String = "周${dayOfWeekShortLabel(dayOfWeek)}"
}
