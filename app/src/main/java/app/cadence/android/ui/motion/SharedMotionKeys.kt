package app.cadence.android.ui.motion

import java.time.LocalDate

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

    /**
     * 「今日」页日期页头右上角圆形 `+` 唯一 Key。
     * 必须带完整日期：日 Pager 会预加载相邻页，固定 Key 会被邻页按钮覆盖，导致容器从错误位置起飞。
     */
    fun todayTopbarAdd(date: LocalDate): String = createAction("today_topbar_add:$date")

    /** 「今日」空态卡内 `+ 添加课程` 胶囊唯一 Key（同样必须带完整日期）。 */
    fun todayEmptyAdd(date: LocalDate): String = createAction("today_empty_add:$date")

    /** 判断一次编辑页转场是否来自「今日」空态新增（保存成功后该空态会消失，返回需走安全兜底）。 */
    fun isTodayEmptyAdd(key: String?): Boolean =
        key?.startsWith(TODAY_EMPTY_ADD_PREFIX) == true

    private const val TODAY_EMPTY_ADD_PREFIX = "create:today_empty_add:"
}
