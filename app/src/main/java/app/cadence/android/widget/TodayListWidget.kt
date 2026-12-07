package app.cadence.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.cadence.android.domain.model.TermPhase
import app.cadence.android.domain.util.WeekRangeFormatter
import java.time.LocalDate

/**
 * 4×2 / 4×3 主力今日日程列表小组件：支持顶栏 `⇄` 原地切换今日/明日（不跳出桌面）。
 */
class TodayListWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val config = WidgetInstanceConfig.fromPreferences(prefs)
        val palette = WidgetThemeResolver.resolve(context, config)
        val source = WidgetDataLoader.loadForConfig(context, config)
        val mapper = WidgetDataLoader.entryPoint(context).widgetDataMapper()
        val projection = source.schedule?.let { schedule ->
            mapper.projectDay(
                schedule = schedule,
                courses = source.courses,
                swaps = source.swaps,
                timeSlots = source.timeSlots,
                config = config,
            )
        }

        provideContent {
            TodayListContent(
                context = context,
                palette = palette,
                config = config,
                projection = projection,
            )
        }
    }
}

class TodayListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayListWidget()
}

private val PARAM_SHOWING_TOMORROW = ActionParameters.Key<Boolean>("showing_tomorrow")

/**
 * 顶栏 `⇄` 原地切换今日/明日 ActionCallback（写入当前 glanceId 的 Preferences 并就地刷新）。
 */
class ToggleDayOffsetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val currentOffset = prefs[WidgetPrefsKeys.VIEW_DAY_OFFSET] ?: 0
            val showingTomorrow = parameters[PARAM_SHOWING_TOMORROW] ?: (currentOffset == 1)
            prefs.toMutablePreferences().apply {
                if (showingTomorrow) {
                    this[WidgetPrefsKeys.VIEW_DAY_OFFSET] = 0
                    this[WidgetPrefsKeys.SUPPRESS_AUTO_TOMORROW_DATE] = LocalDate.now().toString()
                } else {
                    this[WidgetPrefsKeys.VIEW_DAY_OFFSET] = 1
                    this.remove(WidgetPrefsKeys.SUPPRESS_AUTO_TOMORROW_DATE)
                }
            }
        }
        TodayListWidget().update(context, glanceId)
    }
}

@Composable
private fun TodayListContent(
    context: Context,
    palette: ResolvedWidgetPalette,
    config: WidgetInstanceConfig,
    projection: WidgetDayProjection?,
) {
    val fontDelta = config.fontSizeDelta
    val openSchedule = WidgetDeepLinks.openScheduleAction(context, projection?.scheduleId ?: -1L)

    WidgetCardShell(
        palette = palette,
        contentPadding = 12.dp,
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (projection == null) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(openSchedule),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "点击创建第一个课表",
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (13 + fontDelta).sp,
                        ),
                    )
                }
                return@Column
            }

            // 顶部固定 Header（参照 WakeUp 紧凑排版：自动/手动明日态醒目展示「明日周X · M月d日」与高亮课数）
            val date = projection.targetDate
            val dayLabel = WeekRangeFormatter.dayOfWeekFullLabel(date.dayOfWeek.value)
            val monthDayText = "${date.monthValue}月${date.dayOfMonth}日"

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(openSchedule),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (projection.isTomorrow) {
                        Text(
                            text = "明日$dayLabel",
                            style = TextStyle(
                                color = ColorProvider(
                                    if (projection.autoSwitchedToTomorrow) palette.accent else palette.textPrimary,
                                ),
                                fontSize = (12 + fontDelta).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = " · $monthDayText",
                            style = TextStyle(
                                color = ColorProvider(palette.textPrimary),
                                fontSize = (12 + fontDelta).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    } else {
                        Text(
                            text = "$dayLabel · $monthDayText",
                            style = TextStyle(
                                color = ColorProvider(palette.textPrimary),
                                fontSize = (12 + fontDelta).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = "第${projection.weekNumber}周",
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                        ),
                        maxLines = 1,
                    )
                    projection.swapBadgeText?.let { badge ->
                        Spacer(GlanceModifier.width(5.dp))
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(5.dp)
                                .background(ColorProvider(palette.swapSoft))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = badge,
                                style = TextStyle(
                                    color = ColorProvider(palette.swapAccent),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }

                // 课程数文本（明日自动预览且有课时高亮课数，直观传达「共有 N 节」）
                val highlightCount = projection.autoSwitchedToTomorrow && projection.totalCount > 0
                Text(
                    text = if (highlightCount) "共${projection.totalCount}节" else "${projection.totalCount}节",
                    style = TextStyle(
                        color = ColorProvider(if (highlightCount) palette.accent else palette.textSecondary),
                        fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                        fontWeight = if (highlightCount) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                )

                Spacer(GlanceModifier.width(6.dp))

                // 原地切换今日/明日按钮（以实际投影态 projection.isTomorrow 为准）
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(99.dp)
                        .background(ColorProvider(palette.accentSoft))
                        .clickable(
                            actionRunCallback<ToggleDayOffsetAction>(
                                actionParametersOf(PARAM_SHOWING_TOMORROW to projection.isTomorrow),
                            ),
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (projection.isTomorrow) "⇄ 今日" else "⇄ 明日",
                        style = TextStyle(
                            color = ColorProvider(palette.accent),
                            fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
            }

            // 分割线
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ColorProvider(palette.divider)),
            ) {}
            Spacer(GlanceModifier.height(7.dp))

            // 课程列表或空态
            if (projection.visibleCourses.isEmpty()) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(openSchedule),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val emptyMain = when {
                        projection.isDayOff -> projection.swapReason ?: "今日放假调休"
                        projection.termPhase == TermPhase.NOT_STARTED -> "未开学 · 距第 1 周 ${projection.daysUntilStart} 天"
                        projection.termPhase == TermPhase.ENDED -> "本学期已结课"
                        projection.isTodayFinishedHidden -> "✓ 今日课程已完"
                        projection.isTomorrow -> "明日无排课"
                        else -> "今日无排课"
                    }
                    Text(
                        text = emptyMain,
                        style = TextStyle(
                            color = ColorProvider(
                                if (projection.isTodayFinishedHidden) palette.success else palette.textPrimary,
                            ),
                            fontSize = (13 + fontDelta).sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    if (projection.isTodayFinishedHidden) {
                        Spacer(GlanceModifier.height(4.dp))
                        Text(
                            text = "已完成 ${projection.totalCount} 节",
                            style = TextStyle(
                                color = ColorProvider(palette.textSecondary),
                                fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                            ),
                            maxLines = 1,
                        )
                    } else {
                        projection.nextUpcomingSummary?.let { next ->
                            Spacer(GlanceModifier.height(4.dp))
                            Text(
                                text = "下节课：${next.dayLabel} ${next.startTimeText} ${next.courseName}",
                                style = TextStyle(
                                    color = ColorProvider(palette.textSecondary),
                                    fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(projection.visibleCourses, itemId = { it.nodeId }) { item ->
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            TodayCourseRow(
                                context = context,
                                scheduleId = projection.scheduleId,
                                item = item,
                                palette = palette,
                                fontDelta = fontDelta,
                            )
                            Spacer(GlanceModifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayCourseRow(
    context: Context,
    scheduleId: Long,
    item: WidgetCourseRowModel,
    palette: ResolvedWidgetPalette,
    fontDelta: Int,
) {
    val isInProgress = item.status == WidgetCourseStatus.IN_PROGRESS
    val isFinished = item.status == WidgetCourseStatus.FINISHED
    val rowColors = WidgetThemeResolver.resolveListCourseColors(
        colorHex = item.colorHex,
        palette = palette,
        isInProgress = isInProgress,
        isFinished = isFinished,
    )

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(10.dp)
            .background(ColorProvider(rowColors.cardBackground))
            .clickable(WidgetDeepLinks.openCourseAction(context, scheduleId, item.courseId, item.nodeId))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧 3dp 课程色竖条
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(28.dp)
                .cornerRadius(2.dp)
                .background(ColorProvider(rowColors.barColor)),
        ) {}
        Spacer(GlanceModifier.width(8.dp))

        // 起止时间双行（绝不截断）
        Column(modifier = GlanceModifier.width(38.dp)) {
            Text(
                text = item.startTimeText,
                style = TextStyle(
                    color = ColorProvider(rowColors.titleColor),
                    fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = item.endTimeText,
                style = TextStyle(
                    color = ColorProvider(rowColors.subtitleColor),
                    fontSize = (9.5f + fontDelta).coerceAtLeast(8f).sp,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.width(6.dp))

        // 中部：课程名 + 节次/进行中胶囊
        Column(modifier = GlanceModifier.defaultWeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = TextStyle(
                        color = ColorProvider(rowColors.titleColor),
                        fontSize = (12.5f + fontDelta).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                if (isInProgress) {
                    Spacer(GlanceModifier.width(4.dp))
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(4.dp)
                            .background(ColorProvider(palette.success))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "进行中",
                            style = TextStyle(
                                color = ColorProvider(palette.onAccent),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
            val metaLine = if (item.teacher.isNotBlank()) {
                "${item.nodeRangeText} · ${item.teacher}"
            } else {
                item.nodeRangeText
            }
            Text(
                text = metaLine,
                style = TextStyle(
                    color = ColorProvider(rowColors.subtitleColor),
                    fontSize = (10 + fontDelta).coerceAtLeast(8).sp,
                ),
                maxLines = 1,
            )
        }

        // 右侧地点
        if (item.room.isNotBlank()) {
            Spacer(GlanceModifier.width(6.dp))
            Text(
                text = "@${item.room}",
                style = TextStyle(
                    color = ColorProvider(rowColors.subtitleColor),
                    fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}
