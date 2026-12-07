package app.cadence.android.data.parser

/**
 * 通用高校课表周次表达式解析器。
 *
 * 兼容真实课表全部语法：
 * - 连续周：`1-17周`、`1~16周`、`[1-16周]`
 * - 单双周：`1-3周(单)`、`12-14周(双)`、`3-9周（单）`、`1-16(双)`
 * - 离散单周：`第12周`、`第4周`、`2周`
 * - 逗号/顿号混合拼接：`1-2周,4-8周`、`2周,7-11周`、`1-3周(单),4-6周`
 */
object WeeksExpressionParser {

    private val rangeRegex = Regex(
        """第?(\d{1,2})\s*[-~至–—]\s*(\d{1,2})\s*周?\s*(?:\(\s*([单双])\s*\))?""",
    )
    private val singleRegex = Regex("""第?(\d{1,2})\s*周?""")

    fun parse(rawExpression: String, maxWeekBound: Int = 30): List<Int> {
        if (rawExpression.isBlank()) return emptyList()
        val normalized = rawExpression
            .replace('（', '(')
            .replace('）', ')')
            .replace('，', ',')
            .replace('、', ',')
            .replace(';', ',')
            .replace('；', ',')
            .replace("[", "")
            .replace("]", "")
            .trim()

        val result = sortedSetOf<Int>()
        val segments = normalized.split(',').map { it.trim() }.filter { it.isNotEmpty() }

        for (seg in segments) {
            val rangeMatch = rangeRegex.find(seg)
            if (rangeMatch != null) {
                val start = rangeMatch.groupValues[1].toIntOrNull() ?: continue
                val end = rangeMatch.groupValues[2].toIntOrNull() ?: continue
                val parity = rangeMatch.groupValues[3]
                val lo = minOf(start, end).coerceAtLeast(1)
                val hi = maxOf(start, end).coerceAtMost(maxWeekBound)
                for (w in lo..hi) {
                    val matchesParity = when (parity) {
                        "单" -> w % 2 == 1
                        "双" -> w % 2 == 0
                        else -> true
                    }
                    if (matchesParity) result.add(w)
                }
                continue
            }

            val singleMatch = singleRegex.find(seg)
            if (singleMatch != null) {
                val week = singleMatch.groupValues[1].toIntOrNull() ?: continue
                if (week in 1..maxWeekBound) {
                    result.add(week)
                }
            }
        }
        return result.toList()
    }
}
