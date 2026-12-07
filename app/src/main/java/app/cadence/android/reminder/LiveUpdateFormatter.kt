package app.cadence.android.reminder

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 单个小节的起止时间戳（用于连堂课在蓝色上课进度段中按课间拆分）。
 */
data class ClassSubSlot(
    val startMillis: Long,
    val endMillis: Long,
)

data class LiveUpdateCopy(
    val title: String,
    val secondLine: String,
    val thirdLine: String,
    val capsuleText: String,
)

enum class ProgressSegmentKind {
    PRE_CLASS,
    IN_CLASS,
    BREAK,
}

data class ProgressSegmentSpec(
    val length: Int,
    val kind: ProgressSegmentKind,
)

data class ProgressBarSpec(
    val segments: List<ProgressSegmentSpec>,
    val transitionPointPosition: Int,
    val progress: Int,
)

/**
 * 流体云实况通知纯函数格式化与视觉令牌工具：
 * - 零 Android Framework 依赖，便于全量 JVM 单元测试；
 * - 覆盖展开态/胶囊态文案、空字段防悬空圆点、教室名智能清洗、色板回退与连堂进度分段。
 */
object LiveUpdateFormatter {

    const val CAPSULE_MAX_WIDTH = 8
    const val PRE_CLASS_SEGMENT_LENGTH = 25
    const val IN_CLASS_SEGMENT_TOTAL_LENGTH = 75

    /** 调深后的琥珀橙：保证白色铃铛游标在课前橙色段上有清晰边缘对比度 */
    const val AMBER_PRE_CLASS_COLOR: Int = 0xFFD97706.toInt()

    /** 默认品牌钴蓝（无独立课程色时的课中态回退色） */
    const val COBALT_DEFAULT_COLOR: Int = 0xFF3B5BFD.toInt()

    /** 课中态左侧已过课前段的压暗低饱和灰蓝（半透明），突出当前上课段 */
    const val PASSED_PRE_CLASS_SEGMENT_COLOR: Int = 0x598A97AB.toInt()

    /** 当课程自身为暖橙/琥珀色系时的课前段防撞色 */
    const val WARM_COURSE_PRE_CLASS_FALLBACK_COLOR: Int = 0xFF64748B.toInt()

    /** 连堂课中课间休息细段的极低饱和过渡色 */
    const val BREAK_SEGMENT_COLOR: Int = 0x4D94A3B8.toInt()

    /** 课前态中间过渡节点颜色（低对比半透明，不抢白色铃铛视线） */
    const val POINT_PRE_CLASS_COLOR: Int = 0x55FFFFFF.toInt()

    /** 课中态已越过节点的静默灰蓝色 */
    const val POINT_PASSED_COLOR: Int = 0x4D94A3B8.toInt()

    private val BRACKET_NOTE_REGEX = Regex("""[（(\[【][^）)\]】]*[）)\]】]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val CAMPUS_PREFIX_REGEX = Regex("""^[\u4e00-\u9fa5A-Za-z0-9]{0,6}?校区[-·\s/]*""")
    private val DEPT_PREFIX_REGEX = Regex("""^[\u4e00-\u9fa5]{2,8}(?:学院|学部|教学中心|实验中心|中心)[-·\s/]*""")
    private val NUMBERED_TEACHING_BLDG_REGEX = Regex("""第([一二三四五六七八九十\d]+)教学楼""")
    private val NUMBERED_LAB_BLDG_REGEX = Regex("""第([一二三四五六七八九十\d]+)实验楼""")
    private val NUMBERED_TRAIN_BLDG_REGEX = Regex("""第([一二三四五六七八九十\d]+)实训楼""")
    private val NUMBERED_COMPLEX_BLDG_REGEX = Regex("""第([一二三四五六七八九十\d]+)综合楼""")
    private val DIRECTION_TEACHING_BLDG_REGEX = Regex("""([东南西北中])(?:区|侧)?教学楼""")
    private val DIRECTION_LAB_BLDG_REGEX = Regex("""([东南西北中])(?:区|侧)?实验楼""")
    private val GENERIC_BLDG_PREFIX_REGEX = Regex(
        """(?:综合教学楼|基础教学楼|公共教学楼|专业教学楼|实验教学中心|实验教学楼|教学实验楼|教学主楼|教学楼|实验楼|实训楼|综合楼|教研楼|办公楼|科技楼|信息楼|主楼)[-·\s/]*(?=[A-Za-z0-9东南西北中甲乙丙丁])""",
    )
    private val TRAILING_ROOM_CODE_REGEX = Regex(
        """([东南西北中教实综甲乙丙丁]?\d?[A-Za-z]{1,2}[-]?\d{2,4}[A-Za-z]?|[A-Za-z]\d{2,4}[A-Za-z]?|\d{3,4}[A-Za-z]?)$""",
    )

    /** 规范化课程名：去换行与多余空白，避免超长或脏字符撑乱通知标题。 */
    fun sanitizeCourseName(rawName: String): String {
        return rawName.trim().replace(WHITESPACE_REGEX, " ")
    }

    /** 过滤空白项后再用分隔符拼接，杜绝缺失教室/教师时出现悬空圆点。 */
    fun joinNonBlank(separator: String, vararg parts: String?): String {
        return parts.asSequence()
            .mapNotNull { it?.trim()?.replace(WHITESPACE_REGEX, " ") }
            .filter { it.isNotEmpty() }
            .joinToString(separator)
    }

    /** 显示宽度估算：CJK 宽字符记 2，其余字符记 1。 */
    fun displayWidth(text: String): Int {
        var width = 0
        for (ch in text) {
            width += if (ch.code > 0x2E80) 2 else 1
        }
        return width
    }

    /** 按显示宽度上限安全截断字符串。 */
    fun truncateToDisplayWidth(text: String, maxWidth: Int = CAPSULE_MAX_WIDTH): String {
        if (maxWidth <= 0 || text.isEmpty()) return ""
        val sb = StringBuilder()
        var current = 0
        for (ch in text) {
            val w = if (ch.code > 0x2E80) 2 else 1
            if (current + w > maxWidth) break
            sb.append(ch)
            current += w
        }
        return sb.toString()
    }

    /**
     * 胶囊态教室短名智能清洗：
     * 1. 剥离括号备注、校区前缀、学院前缀；
     * 2. 缩写「第N教学楼/实验楼」为「N教/N实」；
     * 3. 若仍超长，剥离通用楼宇长后缀（教学楼/实验楼/楼/座/室等）；
     * 4. 兜底提取楼栋缩写+门牌号，最终按视觉宽度上限截断。
     */
    fun cleanRoomForCapsule(rawRoom: String, maxWidth: Int = CAPSULE_MAX_WIDTH): String {
        var text = rawRoom
            .replace(BRACKET_NOTE_REGEX, "")
            .trim()
            .replace(WHITESPACE_REGEX, "")
        if (text.isEmpty()) return ""

        // 1. 剥离校区与学院前缀
        text = CAMPUS_PREFIX_REGEX.replaceFirst(text, "").trimStart('-', '·', '/', ' ')
        text = DEPT_PREFIX_REGEX.replaceFirst(text, "").trimStart('-', '·', '/', ' ')
        if (text.isEmpty()) return ""
        if (displayWidth(text) <= maxWidth) return text

        // 2. 缩写编号类教学楼 / 实验楼（如 "第一教学楼305" -> "一教305"）
        text = NUMBERED_TEACHING_BLDG_REGEX.replace(text, "$1教")
        text = NUMBERED_LAB_BLDG_REGEX.replace(text, "$1实")
        text = NUMBERED_TRAIN_BLDG_REGEX.replace(text, "$1训")
        text = NUMBERED_COMPLEX_BLDG_REGEX.replace(text, "$1综")
        text = DIRECTION_TEACHING_BLDG_REGEX.replace(text, "$1教")
        text = DIRECTION_LAB_BLDG_REGEX.replace(text, "$1实")
        if (displayWidth(text) <= maxWidth) return text

        // 3. 剥离长通用楼宇前缀（保留后续楼栋缩写与门牌号）
        val strippedGeneric = GENERIC_BLDG_PREFIX_REGEX.replace(text, "")
        if (strippedGeneric.isNotEmpty()) {
            text = strippedGeneric
            if (displayWidth(text) <= maxWidth) return text
        }

        // 4. 去掉楼/座/室/教室/报告厅等冗余结构词（如 "品学楼C201" -> "品学C201"、"逸夫楼报告厅101" -> "逸夫101"）
        val compact = text
            .replace("多媒体教室", "")
            .replace("智慧教室", "")
            .replace("阶梯教室", "")
            .replace("报告厅", "")
            .replace("教室", "")
            .replace("楼", "")
            .replace("座", "")
            .replace("室", "")
            .replace("馆", "")
        if (compact.isNotEmpty()) {
            text = compact
            if (displayWidth(text) <= maxWidth) return text
        }

        // 5. 提取尾部核心「楼栋缩写 + 门牌号」
        val tailMatch = TRAILING_ROOM_CODE_REGEX.find(text)?.value
        if (!tailMatch.isNullOrEmpty() && displayWidth(tailMatch) <= maxWidth) {
            return tailMatch
        }

        // 6. 最终按显示宽度安全截断
        return truncateToDisplayWidth(text, maxWidth)
    }

    /**
     * 构建零轮询静态时间点文案与胶囊短文案：
     * - PRE_CLASS：第二行 `{开始时间}上课 · {教室}`，第三行 `{开始时间}–{结束时间} · {教师}`，胶囊 `{精简教室名}`
     * - IN_CLASS：第二行 `{下课时间} 下课`，第三行 `{教室} · {教师}`，胶囊 `{下课时间}下`
     */
    fun buildLiveUpdateCopy(
        courseName: String,
        room: String,
        teacher: String,
        startTimeText: String,
        endTimeText: String,
        phase: LiveUpdatePhase,
    ): LiveUpdateCopy {
        val cleanTitle = sanitizeCourseName(courseName)
        val cleanRoom = room.trim().replace(WHITESPACE_REGEX, " ")
        val cleanTeacher = teacher.trim().replace(WHITESPACE_REGEX, " ")
        val start = startTimeText.trim()
        val end = endTimeText.trim()
        val capsuleRoom = cleanRoomForCapsule(cleanRoom)

        val secondLine = when (phase) {
            LiveUpdatePhase.PRE_CLASS -> {
                val startPhrase = start.takeIf { it.isNotEmpty() }?.let { "${it}上课" }
                joinNonBlank(" · ", startPhrase, cleanRoom).ifEmpty { "即将上课" }
            }

            LiveUpdatePhase.IN_CLASS -> {
                if (end.isNotEmpty()) "$end 下课" else "上课中"
            }
        }

        val thirdLine = when (phase) {
            LiveUpdatePhase.PRE_CLASS -> {
                val timeWindow = when {
                    start.isNotEmpty() && end.isNotEmpty() -> "$start–$end"
                    start.isNotEmpty() -> start
                    end.isNotEmpty() -> end
                    else -> ""
                }
                joinNonBlank(" · ", timeWindow, cleanTeacher)
            }

            LiveUpdatePhase.IN_CLASS -> {
                joinNonBlank(" · ", cleanRoom, cleanTeacher)
            }
        }

        val capsuleText = when (phase) {
            LiveUpdatePhase.PRE_CLASS -> when {
                capsuleRoom.isNotEmpty() -> capsuleRoom
                start.isNotEmpty() -> start
                else -> "即将上课"
            }

            LiveUpdatePhase.IN_CLASS -> when {
                end.isNotEmpty() -> end
                capsuleRoom.isNotEmpty() -> capsuleRoom
                else -> "上课中"
            }
        }

        return LiveUpdateCopy(
            title = cleanTitle,
            secondLine = secondLine,
            thirdLine = thirdLine,
            capsuleText = capsuleText,
        )
    }

    /**
     * 解析课程 HEX 配色（支持 #RRGGBB 与 #AARRGGBB）；空白或非法时返回 null。
     */
    fun parseHexColorOrNull(colorHex: String?): Int? {
        val cleaned = colorHex?.trim()?.removePrefix("#").orEmpty()
        if (cleaned.isEmpty()) return null
        return runCatching {
            when (cleaned.length) {
                6 -> (0xFF000000L or cleaned.toLong(16)).toInt()
                8 -> cleaned.toLong(16).toInt()
                else -> null
            }
        }.getOrNull()
    }

    /**
     * 左侧节次图标背景主色：
     * - 优先复用课程在课表中的专属主题色；
     * - 若课程无独立配色，课前态回退暖琥珀橙，课中态回退钴蓝。
     */
    fun resolveBadgeBaseColorInt(colorHex: String?, phase: LiveUpdatePhase): Int {
        return parseHexColorOrNull(colorHex) ?: when (phase) {
            LiveUpdatePhase.PRE_CLASS -> AMBER_PRE_CLASS_COLOR
            LiveUpdatePhase.IN_CLASS -> COBALT_DEFAULT_COLOR
        }
    }

    /**
     * 计算课前段颜色：
     * - 课中态：左侧已过阶段统一压暗为低饱和半透明灰蓝，让右侧上课段成为唯一焦点；
     * - 课前态：默认沉稳琥珀橙；若课程主色本身偏暖橙/琥珀（色相 18°..68° 且饱和度 > 0.25），切换为灰蓝防撞色。
     */
    fun resolvePreClassSegmentColorInt(courseAccentColor: Int, phase: LiveUpdatePhase): Int {
        if (phase == LiveUpdatePhase.IN_CLASS) {
            return PASSED_PRE_CLASS_SEGMENT_COLOR
        }
        val (hue, saturation) = rgbToHueSaturation(courseAccentColor)
        val isWarmAmberCourse = hue in 18f..68f && saturation > 0.25f
        return if (isWarmAmberCourse) WARM_COURSE_PRE_CLASS_FALLBACK_COLOR else AMBER_PRE_CLASS_COLOR
    }

    /** 纯 Kotlin RGB → (Hue 0..360, Saturation 0..1)，避免依赖 android.graphics.Color。 */
    internal fun rgbToHueSaturation(argb: Int): Pair<Float, Float> {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val saturation = if (maxC == 0f) 0f else delta / maxC
        val hue = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return hue to saturation
    }

    /**
     * 计算分段进度条配置：
     * - 左侧 25 长度固定为课前准备段；
     * - 右侧 75 长度在连堂课且具备多节 [subSlots] 时按真实时长拆分为「单节上课段 + 课间休息细段」；
     * - 保证所有分段长度严格 > 0 且总和恒等于 100。
     */
    fun buildProgressBarSpec(
        phase: LiveUpdatePhase,
        nowMs: Long,
        classStartMillis: Long,
        classEndMillis: Long,
        subSlots: List<ClassSubSlot> = emptyList(),
    ): ProgressBarSpec {
        val progress = when (phase) {
            LiveUpdatePhase.PRE_CLASS -> 12
            LiveUpdatePhase.IN_CLASS -> {
                val totalClassMs = (classEndMillis - classStartMillis).coerceAtLeast(60_000L)
                val elapsedMs = (nowMs - classStartMillis).coerceAtLeast(0L)
                val ratio = (elapsedMs.toFloat() / totalClassMs.toFloat()).coerceIn(0f, 1f)
                (PRE_CLASS_SEGMENT_LENGTH + (ratio * IN_CLASS_SEGMENT_TOTAL_LENGTH).toInt()).coerceIn(30, 96)
            }
        }

        val inClassSegments = buildInClassSegments(
            classStartMillis = classStartMillis,
            classEndMillis = classEndMillis,
            subSlots = subSlots,
        )

        return ProgressBarSpec(
            segments = listOf(ProgressSegmentSpec(PRE_CLASS_SEGMENT_LENGTH, ProgressSegmentKind.PRE_CLASS)) + inClassSegments,
            transitionPointPosition = PRE_CLASS_SEGMENT_LENGTH,
            progress = progress,
        )
    }

    private fun buildInClassSegments(
        classStartMillis: Long,
        classEndMillis: Long,
        subSlots: List<ClassSubSlot>,
    ): List<ProgressSegmentSpec> {
        val totalMs = classEndMillis - classStartMillis
        if (totalMs <= 0L || subSlots.size < 2) {
            return listOf(ProgressSegmentSpec(IN_CLASS_SEGMENT_TOTAL_LENGTH, ProgressSegmentKind.IN_CLASS))
        }

        val normalized = subSlots
            .map {
                ClassSubSlot(
                    startMillis = it.startMillis.coerceIn(classStartMillis, classEndMillis),
                    endMillis = it.endMillis.coerceIn(classStartMillis, classEndMillis),
                )
            }
            .filter { it.endMillis > it.startMillis }
            .sortedBy { it.startMillis }

        if (normalized.size < 2) {
            return listOf(ProgressSegmentSpec(IN_CLASS_SEGMENT_TOTAL_LENGTH, ProgressSegmentKind.IN_CLASS))
        }

        val rawPieces = mutableListOf<Pair<Long, ProgressSegmentKind>>()
        for (i in normalized.indices) {
            val slot = normalized[i]
            val prevEnd = if (i == 0) slot.startMillis else normalized[i - 1].endMillis
            if (i > 0 && slot.startMillis > prevEnd) {
                rawPieces.add((slot.startMillis - prevEnd) to ProgressSegmentKind.BREAK)
            }
            val effectiveStart = if (i > 0) max(slot.startMillis, prevEnd) else slot.startMillis
            if (slot.endMillis > effectiveStart) {
                rawPieces.add((slot.endMillis - effectiveStart) to ProgressSegmentKind.IN_CLASS)
            }
        }

        val rawTotal = rawPieces.sumOf { it.first }
        if (rawTotal <= 0L || rawPieces.size < 2) {
            return listOf(ProgressSegmentSpec(IN_CLASS_SEGMENT_TOTAL_LENGTH, ProgressSegmentKind.IN_CLASS))
        }

        val lengths = rawPieces.map { (duration, kind) ->
            val scaled = (duration.toDouble() / rawTotal.toDouble() * IN_CLASS_SEGMENT_TOTAL_LENGTH).roundToInt()
            val minLen = if (kind == ProgressSegmentKind.BREAK) 2 else 4
            max(scaled, minLen)
        }.toMutableList()

        // 校准舍入误差，确保右侧总长严格等于 IN_CLASS_SEGMENT_TOTAL_LENGTH (75)
        var diff = IN_CLASS_SEGMENT_TOTAL_LENGTH - lengths.sum()
        while (diff != 0) {
            val targetIdx = if (diff > 0) {
                lengths.indices
                    .filter { rawPieces[it].second == ProgressSegmentKind.IN_CLASS }
                    .maxByOrNull { lengths[it] } ?: 0
            } else {
                lengths.indices
                    .filter {
                        val minLen = if (rawPieces[it].second == ProgressSegmentKind.BREAK) 2 else 4
                        lengths[it] > minLen
                    }
                    .maxByOrNull { lengths[it] } ?: break
            }
            val step = if (diff > 0) 1 else -1
            lengths[targetIdx] += step
            diff -= step
        }

        // 若极端情况下仍有偏差（例如单节数量过多），直接降级为整段 75 避免总长失配
        if (abs(lengths.sum() - IN_CLASS_SEGMENT_TOTAL_LENGTH) != 0) {
            return listOf(ProgressSegmentSpec(IN_CLASS_SEGMENT_TOTAL_LENGTH, ProgressSegmentKind.IN_CLASS))
        }

        return rawPieces.mapIndexed { idx, (_, kind) ->
            ProgressSegmentSpec(length = lengths[idx], kind = kind)
        }
    }

    /** 序列化单节时段列表供 Intent Extra 零拷贝透传（格式：start1:end1,start2:end2）。 */
    fun encodeSubSlots(subSlots: List<ClassSubSlot>): String {
        return subSlots.joinToString(",") { "${it.startMillis}:${it.endMillis}" }
    }

    fun decodeSubSlots(encoded: String?): List<ClassSubSlot> {
        if (encoded.isNullOrBlank()) return emptyList()
        return encoded.split(",").mapNotNull { token ->
            val parts = token.split(":")
            if (parts.size != 2) return@mapNotNull null
            val start = parts[0].toLongOrNull() ?: return@mapNotNull null
            val end = parts[1].toLongOrNull() ?: return@mapNotNull null
            if (end > start) ClassSubSlot(start, end) else null
        }
    }
}
