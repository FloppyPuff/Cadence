package app.cadence.android.ui.schedule

/**
 * 「今日」页可选版式（设置 → 显示与组件 → 今日页样式）：
 * - [CHRONOS]（方案 B）：焦点驱动流，当前/下节课膨胀为 Hero 卡，已完成课程收折，全天结束后切结案态；
 * - [BENTO]（方案 C）：晨昏 Bento 仪表盘，顶部节奏光谱 + 实验课区分 + 课时体量指示。
 *
 * 持久化键为枚举名，新增方案时只能追加，禁止重命名既有枚举值。
 */
enum class TodayLayoutStyle(
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    CHRONOS(
        label = "时空折叠",
        shortLabel = "B · 时空折叠",
        description = "焦点课程卡 · 已完成收折 · 晚间结案与明日预告",
    ),
    BENTO(
        label = "晨昏 Bento",
        shortLabel = "C · 晨昏 Bento",
        description = "全天节奏光谱 · 实验课区分 · 晨昏微光氛围",
    ),
    ;

    companion object {
        val Default: TodayLayoutStyle = CHRONOS

        fun fromStorage(raw: String?): TodayLayoutStyle =
            raw?.let { value -> entries.firstOrNull { it.name == value } } ?: Default
    }
}
