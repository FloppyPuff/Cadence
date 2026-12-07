package app.cadence.android.data.parser

/**
 * PDF 单页中由 PDFBox 提取出的坐标级文本块。
 */
data class PdfTextToken(
    val pageIndex: Int,
    val text: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val centerX: Float get() = x + width / 2f
}

data class PdfPageData(
    val pageIndex: Int,
    val pageWidth: Float,
    val pageHeight: Float,
    val tokens: List<PdfTextToken>,
)

enum class ParseConfidence {
    HIGH,
    NEEDS_REVIEW,
}

data class ParsedCourseItem(
    val localId: Int,
    val name: String,
    val dayOfWeek: Int,
    val startNode: Int,
    val endNode: Int,
    val weeks: List<Int>,
    val room: String,
    val teacher: String,
    val natureTag: String = "",
    val note: String = "",
    val warnings: List<String> = emptyList(),
) {
    val confidence: ParseConfidence
        get() = if (warnings.isEmpty()) ParseConfidence.HIGH else ParseConfidence.NEEDS_REVIEW
}

data class PdfParseResult(
    val suggestedScheduleName: String?,
    val maxDetectedNode: Int,
    val maxDetectedWeek: Int,
    val items: List<ParsedCourseItem>,
    val unscheduledNotes: List<String>,
)

/**
 * 纯 Kotlin 离线 PDF 课表启发式布局与语义解析引擎（策略链架构）。
 *
 * 核心能力：
 * 1. 自动识别第 1 页 7 列星期 X 边界并跨页继承（完美支持正方多页无重复表头续表）；
 * 2. 自动隔离底部「其他课程」与图例/打印时间行；
 * 3. 策略 A（正方/通用结构化锚点）：按 `(start-end节)` 切分同格堆叠多时段，支持单节 `(6-6节)`、
 *    折行清洗、`/场地:`、`/教师:` 键值提取与跨页尾部残片过滤；
 * 4. 策略 B（通用无结构兜底）：若 PDF 非正方格式，按同列 Y 坐标聚块 + 正则提取周次/教室。
 */
object ScheduleTextParser {

    private val weekdayPatterns: List<Pair<Int, Regex>> = listOf(
        1 to Regex("^(星期一|周一|Mon\\.?)$", RegexOption.IGNORE_CASE),
        2 to Regex("^(星期二|周二|Tue\\.?)$", RegexOption.IGNORE_CASE),
        3 to Regex("^(星期三|周三|Wed\\.?)$", RegexOption.IGNORE_CASE),
        4 to Regex("^(星期四|周四|Thu\\.?)$", RegexOption.IGNORE_CASE),
        5 to Regex("^(星期五|周五|Fri\\.?)$", RegexOption.IGNORE_CASE),
        6 to Regex("^(星期六|周六|Sat\\.?)$", RegexOption.IGNORE_CASE),
        7 to Regex("^(星期日|星期天|周日|周天|Sun\\.?)$", RegexOption.IGNORE_CASE),
    )

    private val semesterTitleRegex = Regex("""(\d{4}\s*[-–]\s*\d{4}\s*学年第\s*[12一二]\s*学期)""")
    private val nodeAnchorRegex = Regex("""[\(（\[]\s*(\d{1,2})\s*[-~至]\s*(\d{1,2})\s*节\s*[\)）\]]""")
    private val pureNodeNumberRegex = Regex("""^(\d{1,2})$""")
    private val natureSuffixMap = mapOf(
        '○' to "实验",
        '●' to "实践",
        '◇' to "上机",
        '*' to "理论",
        '★' to "必修",
        '△' to "见习",
    )

    fun parsePages(pages: List<PdfPageData>): PdfParseResult {
        if (pages.isEmpty()) {
            return PdfParseResult(null, 12, 20, emptyList(), emptyList())
        }

        val suggestedTitle = detectSemesterTitle(pages.first())
        val unscheduledNotes = mutableListOf<String>()

        // 1. 从第 1 页锁定 7 列 X 边界并跨页继承
        val columnBounds = detectSevenColumnBounds(pages.first())
        val page1HeaderBottomY = detectHeaderBottomY(pages.first())

        // 2. 按星期列（1..7）跨页聚合文本流
        val columnTokens = Array(8) { mutableListOf<PdfTextToken>() }

        for (page in pages) {
            val footerTopY = detectFooterStartY(page, unscheduledNotes)
            val headerBottomY = if (page.pageIndex == 0) page1HeaderBottomY else 0f

            for (token in page.tokens) {
                val t = token.text.trim()
                if (t.isEmpty()) continue
                if (token.y < headerBottomY) continue
                if (footerTopY != null && token.y >= footerTopY) continue
                if (isNoiseLine(t)) continue

                val dayIndex = findDayColumn(token.centerX, columnBounds)
                if (dayIndex in 1..7) {
                    columnTokens[dayIndex].add(token)
                }
            }
        }

        // 3. 对每一列执行结构化锚点解析（优先策略 A，缺失时自动降级策略 B）
        val parsedItems = mutableListOf<ParsedCourseItem>()
        var nextLocalId = 1

        for (day in 1..7) {
            val sorted = columnTokens[day].sortedWith(
                compareBy<PdfTextToken> { it.pageIndex }
                    .thenBy { (it.y / 4f).toInt() }
                    .thenBy { it.x },
            )
            if (sorted.isEmpty()) continue

            val stitchedText = stitchTokensIntoText(sorted)
            val structured = parseColumnByNodeAnchor(
                dayOfWeek = day,
                stitchedText = stitchedText,
                startId = nextLocalId,
            )
            if (structured.isNotEmpty()) {
                parsedItems.addAll(structured)
                nextLocalId += structured.size
            } else {
                val fallback = parseColumnGenericFallback(
                    dayOfWeek = day,
                    tokens = sorted,
                    startId = nextLocalId,
                )
                parsedItems.addAll(fallback)
                nextLocalId += fallback.size
            }
        }

        val maxNode = parsedItems.maxOfOrNull { it.endNode }?.coerceIn(12, 16) ?: 12
        val maxWeek = parsedItems.flatMap { it.weeks }.maxOrNull()?.coerceIn(16, 30) ?: 20

        return PdfParseResult(
            suggestedScheduleName = suggestedTitle,
            maxDetectedNode = maxNode,
            maxDetectedWeek = maxWeek,
            items = parsedItems.sortedWith(
                compareBy<ParsedCourseItem> { it.dayOfWeek }
                    .thenBy { it.startNode }
                    .thenBy { it.localId },
            ),
            unscheduledNotes = unscheduledNotes.distinct(),
        )
    }

    private fun detectSemesterTitle(firstPage: PdfPageData): String? {
        val topText = firstPage.tokens
            .filter { it.y < firstPage.pageHeight * 0.14f }
            .sortedBy { it.x }
            .joinToString("") { it.text.trim() }
        return semesterTitleRegex.find(topText)?.groupValues?.getOrNull(1)?.replace(" ", "")
    }

    private fun detectHeaderBottomY(firstPage: PdfPageData): Float {
        val headerTokens = firstPage.tokens.filter { token ->
            token.y < firstPage.pageHeight * 0.22f &&
                weekdayPatterns.any { (_, regex) -> regex.matches(token.text.trim()) }
        }
        if (headerTokens.isNotEmpty()) {
            return headerTokens.maxOf { it.y + it.height } + 2f
        }
        // 若表头字符缺失，取标题行下方（顶部 11% 左右）作为安全起点
        val titleMaxY = firstPage.tokens
            .filter { it.y < firstPage.pageHeight * 0.12f }
            .maxOfOrNull { it.y + it.height }
        return (titleMaxY ?: (firstPage.pageHeight * 0.08f)) + 2f
    }

    private fun detectFooterStartY(
        page: PdfPageData,
        unscheduledSink: MutableList<String>,
    ): Float? {
        var earliestY: Float? = null
        val sortedByLine = page.tokens
            .groupBy { (it.y / 6f).toInt() }
            .toSortedMap()

        for ((_, lineTokens) in sortedByLine) {
            val lineText = lineTokens.sortedBy { it.x }.joinToString("") { it.text.trim() }
            val lineY = lineTokens.minOf { it.y }

            if (lineText.contains("其他课程")) {
                earliestY = minOf(earliestY ?: lineY, lineY - 2f)
                val body = lineText.substringAfter("其他课程").trimStart(':', '：', ' ')
                body.split(';', '；')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { unscheduledSink.add(it) }
            } else if (lineText.contains("打印时间") || (lineText.contains("实验") && lineText.contains("理论"))) {
                earliestY = minOf(earliestY ?: lineY, lineY - 2f)
            }
        }
        return earliestY
    }

    /**
     * 确定 7 列（周一..周日）的 X 区间 `Pair(minX, maxX)`。
     * 优先匹配表头星期文本；若表头不足 5 列，则基于左侧节次轴右边界自动 7 等分。
     */
    internal fun detectSevenColumnBounds(firstPage: PdfPageData): List<Pair<Float, Float>> {
        val matchedHeaders = mutableMapOf<Int, Float>()
        for (token in firstPage.tokens) {
            if (token.y > firstPage.pageHeight * 0.22f) continue
            val t = token.text.trim()
            for ((day, regex) in weekdayPatterns) {
                if (regex.matches(t) && day !in matchedHeaders) {
                    matchedHeaders[day] = token.centerX
                }
            }
        }

        if (matchedHeaders.size >= 5) {
            val sortedDays = matchedHeaders.entries.sortedBy { it.key }
            // 线性拟合计算统一列宽，补全可能缺失的某天表头
            val firstEntry = sortedDays.first()
            val lastEntry = sortedDays.last()
            val daySpan = (lastEntry.key - firstEntry.key).coerceAtLeast(1)
            val colWidth = (lastEntry.value - firstEntry.value) / daySpan.toFloat()
            val mondayCenter = firstEntry.value - (firstEntry.key - 1) * colWidth
            return (0 until 7).map { i ->
                val center = mondayCenter + i * colWidth
                (center - colWidth / 2f) to (center + colWidth / 2f)
            }
        }

        // 兜底策略：定位左侧节次号（1..13）所在右边界，将剩余宽度 7 等分
        val leftNodeTokens = firstPage.tokens.filter { token ->
            token.x < firstPage.pageWidth * 0.18f &&
                pureNodeNumberRegex.matches(token.text.trim()) &&
                (token.text.trim().toIntOrNull() in 1..14)
        }
        val gridLeft = if (leftNodeTokens.isNotEmpty()) {
            leftNodeTokens.maxOf { it.x + it.width } + 6f
        } else {
            firstPage.pageWidth * 0.115f
        }
        val gridRight = (firstPage.tokens.maxOfOrNull { it.x + it.width } ?: (firstPage.pageWidth * 0.97f))
            .coerceAtLeast(firstPage.pageWidth * 0.92f)
            .coerceAtMost(firstPage.pageWidth * 0.99f)
        val colW = ((gridRight - gridLeft) / 7f).coerceAtLeast(1f)

        return (0 until 7).map { i ->
            (gridLeft + i * colW) to (gridLeft + (i + 1) * colW)
        }
    }

    private fun findDayColumn(centerX: Float, bounds: List<Pair<Float, Float>>): Int {
        bounds.forEachIndexed { idx, (lo, hi) ->
            if (centerX >= lo && centerX < hi) return idx + 1
        }
        if (bounds.isNotEmpty() && centerX >= bounds.last().first) return 7
        return -1
    }

    private fun isNoiseLine(text: String): Boolean {
        return text.startsWith("打印时间") ||
            text == "上午" || text == "下午" || text == "晚上" || text == "节次" || text == "时间"
    }

    /**
     * 将同一列的有序文本块拼接成便于正则锚点识别的紧凑字符串：
     * - 同行碎片无缝拼接（解决 `王\n健庆`、`北\n3A201`、`校\n区:` 强制折行）；
     * - 仅在 Y 间距明显跳段（新课程块起始）时插入换行符，保留课程名边界！
     */
    internal fun stitchTokensIntoText(tokens: List<PdfTextToken>): String {
        val sb = StringBuilder()
        var prev: PdfTextToken? = null
        for (tok in tokens) {
            val clean = tok.text
                .replace('\uFFFD', '-')
                .replace('\u00AD', '-')
                .trim()
            if (clean.isEmpty()) continue

            if (prev != null) {
                val pageChanged = tok.pageIndex != prev.pageIndex
                val yGap = tok.y - (prev.y + prev.height)
                if (pageChanged || yGap > (prev.height.coerceAtLeast(8f) * 1.15f)) {
                    sb.append('\n')
                } else if (tok.y - prev.y > prev.height.coerceAtLeast(6f) * 0.55f) {
                    // 普通换行：若上一行以选课备注结束，或当前行以 `(节次)` 开头，保留换行作边界
                    val prevStr = sb.toString()
                    if (prevStr.endsWith("选课备注:") || prevStr.endsWith("选课备注：") ||
                        clean.startsWith("(") || clean.startsWith("（")
                    ) {
                        sb.append('\n')
                    }
                }
            }
            sb.append(clean)
            prev = tok
        }
        return sb.toString()
    }

    /**
     * 策略 A：基于 `(start-end节)` 强锚点解析正方/结构化课表列文本流。
     */
    internal fun parseColumnByNodeAnchor(
        dayOfWeek: Int,
        stitchedText: String,
        startId: Int,
    ): List<ParsedCourseItem> {
        val matches = nodeAnchorRegex.findAll(stitchedText).toList()
        if (matches.isEmpty()) return emptyList()

        val items = mutableListOf<ParsedCourseItem>()
        var currentId = startId

        for (i in matches.indices) {
            val match = matches[i]
            val startNode = match.groupValues[1].toIntOrNull() ?: continue
            val endNode = match.groupValues[2].toIntOrNull()?.coerceAtLeast(startNode) ?: startNode

            // 1. 提取课程名（当前锚点之前、上一条尾部之后）
            val prevEnd = if (i == 0) 0 else matches[i - 1].range.last + 1
            val prefixRaw = stitchedText.substring(prevEnd, match.range.first)
            val (courseName, natureTag) = extractCourseNameAndNature(prefixRaw)

            // 2. 提取当前锚点之后的详情体（截至下一门课程名开始之前）
            val nextAnchorStart = if (i + 1 < matches.size) matches[i + 1].range.first else stitchedText.length
            val rawTail = stitchedText.substring(match.range.last + 1, nextAnchorStart)
            val detailBody = trimNextCourseTitleFromTail(rawTail, hasNext = i + 1 < matches.size)

            // 3. 切分周次与 `/键:值` 字段
            val slashParts = detailBody.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            val weeksRaw = slashParts.firstOrNull().orEmpty()
            val weeks = WeeksExpressionParser.parse(weeksRaw)

            var room = ""
            var teacher = ""
            var extraNote = ""

            for (part in slashParts.drop(1)) {
                val normalizedPart = part.replace('：', ':')
                when {
                    normalizedPart.startsWith("场地:") -> room = cleanFieldValue(normalizedPart.removePrefix("场地:"))
                    normalizedPart.startsWith("教室:") -> room = cleanFieldValue(normalizedPart.removePrefix("教室:"))
                    normalizedPart.startsWith("地点:") -> room = cleanFieldValue(normalizedPart.removePrefix("地点:"))
                    normalizedPart.startsWith("教师:") -> teacher = cleanFieldValue(normalizedPart.removePrefix("教师:"))
                    normalizedPart.startsWith("老师:") -> teacher = cleanFieldValue(normalizedPart.removePrefix("老师:"))
                    normalizedPart.startsWith("选课备注:") -> {
                        val v = cleanFieldValue(normalizedPart.removePrefix("选课备注:"))
                        if (v.isNotEmpty() && v != "无") extraNote = v
                    }
                }
            }

            val finalNote = listOfNotNull(
                natureTag.takeIf { it.isNotEmpty() && it != "理论" },
                extraNote.takeIf { it.isNotEmpty() },
            ).joinToString(" · ")

            val warnings = buildList {
                if (courseName.isBlank()) add("缺少课程名")
                if (weeks.isEmpty()) add("未能识别上课周次")
                if (room.isBlank()) add("缺少上课地点")
            }

            items.add(
                ParsedCourseItem(
                    localId = currentId++,
                    name = courseName.ifBlank { "未命名课程" },
                    dayOfWeek = dayOfWeek,
                    startNode = startNode.coerceIn(1, 16),
                    endNode = endNode.coerceIn(startNode.coerceIn(1, 16), 16),
                    weeks = weeks,
                    room = room,
                    teacher = teacher,
                    natureTag = natureTag,
                    note = finalNote,
                    warnings = warnings,
                ),
            )
        }
        return items
    }

    private fun extractCourseNameAndNature(prefixRaw: String): Pair<String, String> {
        // 如果前面带有上一条的 `选课备注:` 尾部，只截取其后的部分作为本门课名称
        val afterNote = when {
            prefixRaw.contains("选课备注:") -> prefixRaw.substringAfterLast("选课备注:")
            prefixRaw.contains("选课备注：") -> prefixRaw.substringAfterLast("选课备注：")
            else -> prefixRaw
        }
        val candidateLine = afterNote
            .split('\n')
            .map { it.trim() }
            .lastOrNull { line ->
                line.isNotEmpty() &&
                    !line.startsWith("教学班") &&
                    !line.startsWith("校区") &&
                    !line.contains("级1班") &&
                    !line.contains("级2班") &&
                    !line.startsWith(":")
            }
            .orEmpty()

        val cleaned = candidateLine.trim()
        if (cleaned.isEmpty()) return "" to ""

        val lastChar = cleaned.last()
        val nature = natureSuffixMap[lastChar].orEmpty()
        val pureName = if (nature.isNotEmpty()) {
            cleaned.dropLast(1).trim()
        } else {
            cleaned
        }
        return pureName to nature
    }

    private fun trimNextCourseTitleFromTail(rawTail: String, hasNext: Boolean): String {
        if (!hasNext) return rawTail
        val noteIdx = maxOf(rawTail.indexOf("选课备注:"), rawTail.indexOf("选课备注："))
        if (noteIdx >= 0) {
            // 选课备注后紧跟的换行之后就是下一门课的标题
            val afterMarker = rawTail.indexOf('\n', startIndex = noteIdx)
            if (afterMarker > noteIdx) {
                return rawTail.substring(0, afterMarker)
            }
        }
        val lines = rawTail.split('\n')
        return if (lines.size > 1) {
            lines.dropLast(1).joinToString("\n")
        } else {
            rawTail
        }
    }

    private fun cleanFieldValue(raw: String): String {
        return raw.replace("\n", "").trim().trimEnd('/', ';', '；')
    }

    /**
     * 策略 B：针对非正方通用 PDF 课表的兜底解析。
     */
    private fun parseColumnGenericFallback(
        dayOfWeek: Int,
        tokens: List<PdfTextToken>,
        startId: Int,
    ): List<ParsedCourseItem> {
        val text = stitchTokensIntoText(tokens)
        val blocks = text.split("\n\n").map { it.trim() }.filter { it.length >= 2 }
        if (blocks.isEmpty()) return emptyList()

        val roomRegex = Regex("""([^\s/]{2,14}(?:楼|室|馆|厅|教|网课)[^\s/]{0,6}|[A-Za-z北南东西]\d[A-Za-z]?\d{2,3})""")
        val weekFragmentRegex = Regex("""(第?\d{1,2}(?:\s*[-~]\s*\d{1,2})?\s*周(?:\s*[\(（][单双][\)）])?(?:\s*[,，]\s*第?\d{1,2}(?:\s*[-~]\s*\d{1,2})?\s*周(?:\s*[\(（][单双][\)）])?)*)""")

        var id = startId
        return blocks.mapNotNull { block ->
            val lines = block.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            val name = lines.firstOrNull() ?: return@mapNotNull null
            val weekRaw = weekFragmentRegex.find(block)?.groupValues?.getOrNull(1).orEmpty()
            val weeks = WeeksExpressionParser.parse(weekRaw)
            val room = roomRegex.find(block)?.value.orEmpty()
            if (weeks.isEmpty() && room.isEmpty()) return@mapNotNull null

            val warnings = buildList {
                if (weeks.isEmpty()) add("未能识别周次，请手动核对")
                add("节次由启发式推断，请确认")
            }
            ParsedCourseItem(
                localId = id++,
                name = name.take(24),
                dayOfWeek = dayOfWeek,
                startNode = 1,
                endNode = 2,
                weeks = weeks,
                room = room,
                teacher = "",
                warnings = warnings,
            )
        }
    }
}
