package app.cadence.android.ui.motion

/**
 * 全局防冲突共享容器 Key 工厂：
 * 严禁硬编码或仅用 `courseId` 做 Key（同一门课在一周或不同页面内可能出现多次），
 * 所有可展开源槽位统一通过此工厂生成确定性唯一标识。
 */
object SharedMotionKeys {

    /**
     * 课表 7 列网格卡片 / 今日时间轴课程卡片唯一 Key。
     * @param source 来源场景（如 `"week"` / `"today"`）
     */
    fun courseCard(
        source: String,
        courseId: Long,
        dayOfWeek: Int,
        startSection: Int,
    ): String = "course:$source:$courseId:$dayOfWeek:$startSection"

    /** 设置主页面各入口行唯一 Key */
    fun settingItem(route: String): String = "setting:$route"

    /** 新建入口按钮唯一 Key（供顶栏 `+` / `+ 新建` / 空白格加号槽位扩展接入） */
    fun createAction(scene: String): String = "create:$scene"
}
