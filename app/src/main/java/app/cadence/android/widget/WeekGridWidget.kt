package app.cadence.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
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
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.usecase.WeekDayColumn
import app.cadence.android.domain.util.WeekRangeFormatter

/**
 * 4×4 / 5×5 整周课表网格小组件：
 * - 顶部星期栏以主题色胶囊高亮当天，整列叠加极淡主题底色；
 * - 左侧 18dp 窄列仅显示节次号，右侧各列按 `startNode` + `step` 精准定位莫兰迪色块与 `+N` 冲突角标。
 */
class WeekGridWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val config = WidgetInstanceConfig.fromPreferences(prefs)
        val palette = WidgetThemeResolver.resolve(context, config)
        val source = WidgetDataLoader.loadForConfig(context, config)
        val mapper = WidgetDataLoader.entryPoint(context).widgetDataMapper()
        val projection = source.schedule?.let { schedule ->
            mapper.projectWeek(
                schedule = schedule,
                courses = source.courses,
                swaps = source.swaps,
                config = config,
            )
        }

        provideContent {
            WeekGridContent(
                context = context,
                palette = palette,
                config = config,
                projection = projection,
            )
        }
    }
}

class WeekGridWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekGridWidget()
}

@Composable
private fun WeekGridContent(
    context: Context,
    palette: ResolvedWidgetPalette,
    config: WidgetInstanceConfig,
    projection: WidgetWeekProjection?,
) {
    val size = LocalSize.current
    val fontDelta = config.fontSizeDelta
    val openSchedule = WidgetDeepLinks.openScheduleAction(context, projection?.scheduleId ?: -1L)

    WidgetCardShell(
        palette = palette,
        contentPadding = 8.dp,
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (projection == null) {
                Box(
                    modifier = GlanceModifier.fillMaxSize().clickable(openSchedule),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "点击创建课表",
                        style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 13.sp),
                    )
                }
                return@Column
            }

            val renderMaxPeriod = projection.renderMaxPeriod
            val timeColumnWidth = 22.dp
            // 留出 60dp 安全余量（内边距 16dp + 表头 32dp + 分割线及字体余量 12dp），按像素取整消除裁切与累计误差
            val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
            val availableGridHeight = (size.height - 60.dp).coerceAtLeast(96.dp)
            val slotPx = ((availableGridHeight.value * density) / renderMaxPeriod).toInt()
                .coerceAtLeast((9f * density).toInt())
            val slotHeight: Dp = (slotPx / density).dp

            // 顶部星期栏（左上角 Wxx 宽度与左侧节次列完全一致，列宽与下方课程列保持相同 horizontal padding）
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .clickable(openSchedule),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .width(timeColumnWidth)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "W${projection.weekNumber}",
                        style = TextStyle(
                            color = ColorProvider(palette.accent),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
                projection.grid.columns.forEach { col ->
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .padding(horizontal = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = GlanceModifier
                                .cornerRadius(6.dp)
                                .background(
                                    ColorProvider(
                                        if (col.isToday) palette.accent else palette.background.copy(alpha = 0f),
                                    ),
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = WeekRangeFormatter.dayOfWeekShortLabel(col.dayOfWeek),
                                style = TextStyle(
                                    color = ColorProvider(if (col.isToday) palette.onAccent else palette.textSecondary),
                                    fontSize = 9.sp,
                                    fontWeight = if (col.isToday) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                            Text(
                                text = col.date.dayOfMonth.toString(),
                                style = TextStyle(
                                    color = ColorProvider(
                                        if (col.isToday) {
                                            palette.onAccent.copy(alpha = 0.92f)
                                        } else {
                                            palette.textSecondary.copy(alpha = 0.78f)
                                        },
                                    ),
                                    fontSize = 7.5.sp,
                                    fontWeight = if (col.isToday) FontWeight.Bold else FontWeight.Normal,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(GlanceModifier.height(3.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(ColorProvider(palette.divider)),
            ) {}
            Spacer(GlanceModifier.height(3.dp))

            // 网格主体
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
            ) {
                // 左侧节次序号列（与顶部 Wxx 宽度严格一致，且按 8 个分块突破 Glance 单 Column 上限 10 个子视图的限制）
                Column(modifier = GlanceModifier.width(timeColumnWidth).fillMaxHeight()) {
                    (1..renderMaxPeriod).chunked(8).forEach { nodeChunk ->
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            nodeChunk.forEach { node ->
                                Box(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .height(slotHeight),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = node.toString(),
                                        style = TextStyle(
                                            color = ColorProvider(palette.textSecondary),
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // 右侧星期列
                projection.grid.columns.forEach { column ->
                    WeekGridDayColumn(
                        context = context,
                        scheduleId = projection.scheduleId,
                        column = column,
                        renderMaxPeriod = renderMaxPeriod,
                        slotHeight = slotHeight,
                        palette = palette,
                        fontDelta = fontDelta,
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .cornerRadius(6.dp)
                            .background(
                                ColorProvider(
                                    if (column.isToday) palette.todayColumnBg else palette.background.copy(alpha = 0f),
                                ),
                            )
                            .padding(horizontal = 1.dp),
                    )
                }
            }
        }
    }
}

private sealed interface DayGridSlotEntry {
    data class EmptyGap(val slots: Int) : DayGridSlotEntry
    data class CourseBlock(val group: CourseConflictGroup, val span: Int) : DayGridSlotEntry
}

@Composable
private fun WeekGridDayColumn(
    context: Context,
    scheduleId: Long,
    column: WeekDayColumn,
    renderMaxPeriod: Int,
    slotHeight: Dp,
    palette: ResolvedWidgetPalette,
    fontDelta: Int,
    modifier: GlanceModifier,
) {
    // 仅渲染有效非重叠顺序槽位（按 startNode 升序铺排，空隙用 Spacer 撑开，并按 8 个分块避开 Glance 10 子视图上限）
    val orderedGroups = column.conflictGroups
        .filter { it.primary.startNode in 1..renderMaxPeriod }
        .sortedBy { it.primary.startNode }

    val slotEntries = buildList {
        var cursorNode = 1
        for (group in orderedGroups) {
            val primary = group.primary
            if (primary.endNode < cursorNode) continue
            val start = primary.startNode.coerceAtLeast(cursorNode)
            val end = primary.endNode.coerceIn(start, renderMaxPeriod)
            if (start > renderMaxPeriod) break

            if (start > cursorNode) {
                add(DayGridSlotEntry.EmptyGap(start - cursorNode))
            }
            val span = (end - start + 1).coerceAtLeast(1)
            add(DayGridSlotEntry.CourseBlock(group, span))
            cursorNode = end + 1
        }
    }

    Column(modifier = modifier) {
        slotEntries.chunked(8).forEach { chunk ->
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                chunk.forEach { entry ->
                    when (entry) {
                        is DayGridSlotEntry.EmptyGap -> {
                            Spacer(GlanceModifier.height(slotHeight * entry.slots))
                        }
                        is DayGridSlotEntry.CourseBlock -> {
                            val group = entry.group
                            val primary = group.primary
                            val span = entry.span
                            val blockColors = WidgetThemeResolver.resolveGridCourseColors(
                                colorHex = primary.course.colorHex,
                                palette = palette,
                                isCurrentWeek = primary.isCurrentWeek,
                            )
                            val clickAction = WidgetDeepLinks.openCourseAction(
                                context = context,
                                scheduleId = scheduleId,
                                courseId = primary.course.id,
                                nodeId = primary.node.id,
                            )

                            // 外层容器严格占满 slotHeight * span，垂直间隙内置于 padding(vertical = 1.dp)，彻底消除累计偏移
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(slotHeight * span)
                                    .padding(vertical = 1.dp),
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .fillMaxSize()
                                        .cornerRadius(6.dp)
                                        .background(ColorProvider(blockColors.cardBackground))
                                        .clickable(clickAction)
                                        .padding(horizontal = 2.5.dp, vertical = 1.5.dp),
                                ) {
                                    Column(modifier = GlanceModifier.fillMaxSize()) {
                                        Text(
                                            text = primary.course.name,
                                            style = TextStyle(
                                                color = ColorProvider(blockColors.titleColor),
                                                fontSize = (10 + fontDelta).coerceIn(8, 12).sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            maxLines = if (span <= 1) 1 else 2,
                                        )
                                        if (span >= 2 && primary.node.room.isNotBlank()) {
                                            Text(
                                                text = "@${primary.node.room}",
                                                style = TextStyle(
                                                    color = ColorProvider(blockColors.subtitleColor),
                                                    fontSize = (8 + fontDelta).coerceIn(7, 10).sp,
                                                ),
                                                maxLines = 1,
                                            )
                                        }
                                    }

                                    // 冲突角标（仅真正同周冲突）
                                    if (group.hasConflict && primary.isCurrentWeek) {
                                        Box(
                                            modifier = GlanceModifier.fillMaxSize(),
                                            contentAlignment = Alignment.TopEnd,
                                        ) {
                                            Box(
                                                modifier = GlanceModifier
                                                    .cornerRadius(99.dp)
                                                    .background(ColorProvider(palette.accent))
                                                    .padding(horizontal = 3.dp, vertical = 0.dp),
                                            ) {
                                                Text(
                                                    text = "+${group.conflictCount}",
                                                    style = TextStyle(
                                                        color = ColorProvider(palette.onAccent),
                                                        fontSize = 7.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }

                                    // 非本周课程角标：仅 span >= 2 展示微型 `非` 角标；单节仅靠柔和半透明底色与淡字区分，避免硬灰框与挤压窄列课名
                                    if (!primary.isCurrentWeek && span >= 2) {
                                        Box(
                                            modifier = GlanceModifier.fillMaxSize(),
                                            contentAlignment = Alignment.BottomEnd,
                                        ) {
                                            Box(
                                                modifier = GlanceModifier
                                                    .cornerRadius(4.dp)
                                                    .background(ColorProvider(palette.divider))
                                                    .padding(horizontal = 2.5.dp, vertical = 0.dp),
                                            ) {
                                                Text(
                                                    text = "非",
                                                    style = TextStyle(
                                                        color = ColorProvider(palette.textSecondary),
                                                        fontSize = 6.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
