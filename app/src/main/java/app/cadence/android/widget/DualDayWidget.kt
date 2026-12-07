package app.cadence.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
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
import app.cadence.android.domain.util.WeekRangeFormatter

/**
 * 4×2 今明双列卡小组件：左列今日、右列明日，根据实际高度自适应条数，超出汇总为 `+N 节更多`。
 */
class DualDayWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val config = WidgetInstanceConfig.fromPreferences(prefs)
        val palette = WidgetThemeResolver.resolve(context, config)
        val source = WidgetDataLoader.loadForConfig(context, config)
        val mapper = WidgetDataLoader.entryPoint(context).widgetDataMapper()
        val projection = source.schedule?.let { schedule ->
            mapper.projectDualDay(
                schedule = schedule,
                courses = source.courses,
                swaps = source.swaps,
                timeSlots = source.timeSlots,
                config = config,
            )
        }

        provideContent {
            DualDayContent(
                context = context,
                palette = palette,
                config = config,
                projection = projection,
            )
        }
    }
}

class DualDayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DualDayWidget()
}

@Composable
private fun DualDayContent(
    context: Context,
    palette: ResolvedWidgetPalette,
    config: WidgetInstanceConfig,
    projection: WidgetDualDayProjection?,
) {
    val size = LocalSize.current
    val maxRowsPerCol = when {
        size.height >= 210.dp -> 5
        size.height >= 165.dp -> 4
        else -> 3
    }
    val fontDelta = config.fontSizeDelta
    val openSchedule = WidgetDeepLinks.openScheduleAction(context, projection?.scheduleId ?: -1L)

    WidgetCardShell(
        palette = palette,
        contentPadding = 12.dp,
    ) {
        if (projection == null) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openSchedule),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "点击创建课表",
                    style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 13.sp),
                )
            }
        } else {
            Row(modifier = GlanceModifier.fillMaxSize()) {
                DualDayColumn(
                    context = context,
                    prefix = "今日",
                    dayProj = projection.today,
                    palette = palette,
                    maxVisible = maxRowsPerCol,
                    fontDelta = fontDelta,
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                )
                Spacer(GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .width(0.75.dp)
                        .fillMaxHeight()
                        .background(ColorProvider(palette.divider)),
                ) {}
                Spacer(GlanceModifier.width(8.dp))
                DualDayColumn(
                    context = context,
                    prefix = "明日",
                    dayProj = projection.tomorrow,
                    palette = palette,
                    maxVisible = maxRowsPerCol,
                    fontDelta = fontDelta,
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun DualDayColumn(
    context: Context,
    prefix: String,
    dayProj: WidgetDayProjection,
    palette: ResolvedWidgetPalette,
    maxVisible: Int,
    fontDelta: Int,
    modifier: ModifierAlias = GlanceModifier,
) {
    val openSchedule = WidgetDeepLinks.openScheduleAction(context, dayProj.scheduleId)
    val weekday = WeekRangeFormatter.dayOfWeekFullLabel(dayProj.targetDate.dayOfWeek.value)
    val todayHasActiveOrUpcoming = dayProj.visibleCourses.any {
        it.status == WidgetCourseStatus.IN_PROGRESS || it.status == WidgetCourseStatus.UPCOMING
    }
    val titleColor = when {
        prefix == "今日" && !dayProj.isDayOff && todayHasActiveOrUpcoming -> palette.accent
        prefix == "今日" -> palette.textSecondary
        else -> palette.textPrimary
    }

    Column(modifier = modifier) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(openSchedule)
                .padding(bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$prefix · $weekday",
                style = TextStyle(
                    color = ColorProvider(titleColor),
                    fontSize = (11.5f + fontDelta).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                text = if (dayProj.isDayOff) "休" else "${dayProj.totalCount}节",
                style = TextStyle(
                    color = ColorProvider(if (dayProj.isDayOff) palette.swapAccent else palette.textSecondary),
                    fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(ColorProvider(palette.divider)),
        ) {}
        Spacer(GlanceModifier.height(5.dp))

        if (dayProj.visibleCourses.isEmpty()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openSchedule),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (dayProj.isTodayFinishedHidden) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "✓ ",
                            style = TextStyle(
                                color = ColorProvider(palette.success),
                                fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = "今日课程已完",
                            style = TextStyle(
                                color = ColorProvider(palette.textSecondary),
                                fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        text = "已完成 ${dayProj.totalCount} 节",
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary.copy(alpha = 0.85f)),
                            fontSize = (9.5f + fontDelta).coerceAtLeast(8f).sp,
                        ),
                        maxLines = 1,
                    )
                } else {
                    val mainTitle = when {
                        dayProj.isDayOff -> dayProj.swapReason ?: "放假休息"
                        prefix == "明日" -> "明日无排课"
                        else -> "今日无排课"
                    }
                    Text(
                        text = mainTitle,
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                    dayProj.nextUpcomingSummary?.let { next ->
                        Spacer(GlanceModifier.height(4.dp))
                        val weekdayLabel = WeekRangeFormatter.dayOfWeekFullLabel(next.date.dayOfWeek.value)
                        Text(
                            text = "下节：$weekdayLabel ${next.startTimeText}",
                            style = TextStyle(
                                color = ColorProvider(palette.textSecondary.copy(alpha = 0.85f)),
                                fontSize = (9.5f + fontDelta).coerceAtLeast(8f).sp,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        } else {
            val overflow = (dayProj.visibleCourses.size - maxVisible).coerceAtLeast(0)
            val displayed = if (overflow > 0) {
                dayProj.visibleCourses.take((maxVisible - 1).coerceAtLeast(1))
            } else {
                dayProj.visibleCourses
            }

            displayed.forEach { item ->
                val isInProgress = item.status == WidgetCourseStatus.IN_PROGRESS
                val isFinished = item.status == WidgetCourseStatus.FINISHED
                val c = WidgetThemeResolver.resolveListCourseColors(item.colorHex, palette, isInProgress, isFinished)

                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(8.dp)
                        .background(ColorProvider(c.cardBackground))
                        .clickable(WidgetDeepLinks.openCourseAction(context, dayProj.scheduleId, item.courseId, item.nodeId))
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .width(2.5.dp)
                            .height(22.dp)
                            .cornerRadius(2.dp)
                            .background(ColorProvider(c.barColor)),
                    ) {}
                    Spacer(GlanceModifier.width(5.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "${item.startTimeText} ${item.name}",
                            style = TextStyle(
                                color = ColorProvider(c.titleColor),
                                fontSize = (10.5f + fontDelta).coerceAtLeast(8.5f).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                        if (item.room.isNotBlank()) {
                            Text(
                                text = "@${item.room}",
                                style = TextStyle(
                                    color = ColorProvider(c.subtitleColor),
                                    fontSize = (9.5f + fontDelta).coerceAtLeast(8f).sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(GlanceModifier.height(4.dp))
            }

            if (overflow > 0) {
                val hiddenCount = dayProj.visibleCourses.size - displayed.size
                Text(
                    text = "+$hiddenCount 节更多",
                    style = TextStyle(
                        color = ColorProvider(palette.accent),
                        fontSize = (10 + fontDelta).coerceAtLeast(8).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.clickable(openSchedule),
                )
            }
        }
    }
}

private typealias ModifierAlias = GlanceModifier
