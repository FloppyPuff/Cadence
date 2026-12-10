package app.cadence.android.domain.util

/**
 * 课程备注与实验课语义的统一清洗：
 * - 旧版 PDF 解析会把 `○/●/◇/...` 的课程性质（实验/实践/上机/见习/必修）拼进 note，
 *   导致所有课程的备注都显示「实验」。真实备注应只保留 `选课备注`；
 * - 实验课以「课名末尾带『实验』」为准（与用户课表命名约定一致），不再依赖 note。
 *
 * 该清洗同时用于 UI 展示、编辑器回填、ICS 导出与既有数据库迁移后的兜底。
 */
object CourseNoteFormatter {

    private val LEGACY_NATURE_TAGS = listOf("实验", "实践", "上机", "见习", "必修")

    /** 课名以「实验」结尾即视为实验课（如「计算机网络实验」「操作系统实验」）。 */
    fun isLabCourseName(name: String): Boolean = name.trim().endsWith("实验")

    /**
     * 拆分旧版解析写入备注的性质前缀：
     * `"实验 · 需带电脑"` -> `("实验", "需带电脑")`；`"实验"` -> `("实验", "")`；
     * 普通备注原样返回 `("", raw)`。
     */
    fun splitLegacyNatureTag(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        for (tag in LEGACY_NATURE_TAGS) {
            if (trimmed == tag) return tag to ""
            val prefix = "$tag · "
            if (trimmed.startsWith(prefix)) {
                return tag to trimmed.removePrefix(prefix).trim()
            }
        }
        return "" to trimmed
    }

    /** 只返回真实备注（剥掉旧版性质前缀后）。 */
    fun cleanNote(raw: String): String = splitLegacyNatureTag(raw).second
}
