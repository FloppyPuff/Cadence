package app.cadence.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.cadence.android.domain.util.WeekRangeFormatter
import kotlin.math.roundToInt

/**
 * 2×2 聚焦卡小组件：实时展示「进行中（附进度条与剩余分钟）」或「下一节即将上课」。
 */
class FocusNextWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val config = WidgetInstanceConfig.fromPreferences(prefs)
        val palette = WidgetThemeResolver.resolve(context, config)
        val source = WidgetDataLoader.loadForConfig(context, config)
        val mapper = WidgetDataLoader.entryPoint(context).widgetDataMapper()
        val projection = source.schedule?.let { schedule ->
            mapper.projectFocus(
                schedule = schedule,
                courses = source.courses,
                swaps = source.swaps,
                timeSlots = source.timeSlots,
                config = config,
            )
        }

        provideContent {
            FocusNextContent(
                context = context,
                palette = palette,
                config = config,
                projection = projection,
            )
        }
    }
}

class FocusNextWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FocusNextWidget()
}

@Composable
private fun FocusNextContent(
    context: Context,
    palette: ResolvedWidgetPalette,
    config: WidgetInstanceConfig,
    projection: WidgetFocusProjection?,
) {
    val fontDelta = config.fontSizeDelta
    val rootClick = if (projection?.focusedCourse != null) {
        WidgetDeepLinks.openCourseAction(
            context = context,
            scheduleId = projection.scheduleId,
            courseId = projection.focusedCourse.courseId,
            nodeId = projection.focusedCourse.nodeId,
        )
    } else {
        WidgetDeepLinks.openScheduleAction(context, projection?.scheduleId ?: -1L)
    }

    WidgetCardShell(
        palette = palette,
        contentPadding = 12.dp,
        rootClick = rootClick,
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (projection == null) {
                Box(
                    modifier = GlanceModifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "点击创建课表",
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (13 + fontDelta).sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
                return@Column
            }

            val course = projection.focusedCourse
            val nextUpcoming = projection.nextUpcomingSummary

            // 顶部状态胶囊 + 周次
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val (showDot, dotColor, statusText, chipBg, chipFg) = when (projection.state) {
                    FocusWidgetState.IN_PROGRESS -> {
                        val rem = course?.remainingMinutes ?: 0L
                        FocusChipStyle(true, palette.success, "进行中 · 剩${rem}m", palette.successSoft, palette.success)
                    }
                    FocusWidgetState.UPCOMING -> {
                        val until = course?.minutesUntilStart ?: 0L
                        val label = if (until >= 60L) "${until / 60}h${until % 60}m后" else "${until}m后上课"
                        FocusChipStyle(true, palette.accent, label, palette.accentSoft, palette.accent)
                    }
                    FocusWidgetState.TODAY_FINISHED -> {
                        if (projection.hasTomorrowClasses) {
                            FocusChipStyle(true, palette.accent, "明日预告", palette.accentSoft, palette.accent)
                        } else {
                            FocusChipStyle(false, palette.success, "✓ 今日已完", palette.successSoft, palette.success)
                        }
                    }
                    FocusWidgetState.TODAY_EMPTY -> FocusChipStyle(
                        true,
                        palette.textSecondary,
                        "今日无排课",
                        palette.pillBackground,
                        palette.textSecondary,
                    )
                    FocusWidgetState.DAY_OFF -> FocusChipStyle(
                        true,
                        palette.swapAccent,
                        "放假调休",
                        palette.swapSoft,
                        palette.swapAccent,
                    )
                    FocusWidgetState.NOT_STARTED -> FocusChipStyle(
                        true,
                        palette.accent,
                        "未开学",
                        palette.accentSoft,
                        palette.accent,
                    )
                    FocusWidgetState.ENDED -> FocusChipStyle(
                        true,
                        palette.textSecondary,
                        "已结课",
                        palette.pillBackground,
                        palette.textSecondary,
                    )
                }

                Row(
                    modifier = GlanceModifier
                        .cornerRadius(99.dp)
                        .background(ColorProvider(chipBg))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showDot) {
                        Box(
                            modifier = GlanceModifier
                                .size(5.dp)
                                .cornerRadius(99.dp)
                                .background(ColorProvider(dotColor)),
                        ) {}
                        Spacer(GlanceModifier.width(4.dp))
                    }
                    Text(
                        text = statusText,
                        style = TextStyle(
                            color = ColorProvider(chipFg),
                            fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }

                Spacer(GlanceModifier.defaultWeight())

                Text(
                    text = if (projection.isSwapped) "${projection.weekBadge} 调" else projection.weekBadge,
                    style = TextStyle(
                        color = ColorProvider(if (projection.isSwapped) palette.swapAccent else palette.textSecondary),
                        fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }

            Spacer(GlanceModifier.defaultWeight())

            if (course != null) {
                val courseStyle = WidgetThemeResolver.resolveListCourseColors(
                    colorHex = course.colorHex,
                    palette = palette,
                    isInProgress = projection.state == FocusWidgetState.IN_PROGRESS,
                    isFinished = false,
                )
                FocusHeroCourseRow(
                    barColor = courseStyle.barColor,
                    courseName = course.name,
                    room = course.room,
                    palette = palette,
                    fontDelta = fontDelta,
                )

                Spacer(GlanceModifier.defaultWeight())

                // 底部时间 + 节次 + 进行中进度条
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val leftFooter = if (projection.state == FocusWidgetState.TODAY_FINISHED) {
                        val weekday = WeekRangeFormatter.dayOfWeekFullLabel(projection.focusDate.dayOfWeek.value)
                        "下节 · $weekday ${course.startTimeText}"
                    } else {
                        "${course.startTimeText}-${course.endTimeText}"
                    }
                    Text(
                        text = leftFooter,
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (10.5f + fontDelta).coerceAtLeast(9f).sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        text = course.nodeRangeText,
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                        ),
                        maxLines = 1,
                    )
                }

                if (projection.state == FocusWidgetState.IN_PROGRESS) {
                    Spacer(GlanceModifier.height(6.dp))
                    WidgetProgressBar(
                        progress = course.progressFraction,
                        trackColor = palette.pillBackground,
                        fillColor = palette.success,
                    )
                }
            } else {
                // 非今日进行中/即将上课态：优先用大字展示下一节课名称，避免顶部胶囊与主标题语义重复
                val heroNext = nextUpcoming?.takeIf {
                    projection.state != FocusWidgetState.NOT_STARTED &&
                        projection.state != FocusWidgetState.ENDED
                }

                if (heroNext != null) {
                    val heroColors = WidgetThemeResolver.resolveListCourseColors(
                        colorHex = heroNext.colorHex,
                        palette = palette,
                        isInProgress = false,
                        isFinished = false,
                    )
                    FocusHeroCourseRow(
                        barColor = heroColors.barColor,
                        courseName = heroNext.courseName,
                        room = heroNext.room,
                        palette = palette,
                        fontDelta = fontDelta,
                    )
                } else {
                    val mainMsg = when (projection.state) {
                        FocusWidgetState.NOT_STARTED -> "距第 1 周 ${projection.daysUntilStart} 天"
                        FocusWidgetState.ENDED -> "本学期课程已完"
                        FocusWidgetState.DAY_OFF -> projection.swapReason?.takeIf { it != "放假调休" } ?: "今日休息"
                        else -> "近期暂无后续课程"
                    }
                    Text(
                        text = mainMsg,
                        style = TextStyle(
                            color = ColorProvider(palette.textPrimary),
                            fontSize = (15 + fontDelta).sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 2,
                    )
                }

                Spacer(GlanceModifier.defaultWeight())

                val footerText = when {
                    projection.state == FocusWidgetState.ENDED -> "点击切换或新建课表"
                    nextUpcoming != null -> {
                        val weekday = WeekRangeFormatter.dayOfWeekFullLabel(nextUpcoming.date.dayOfWeek.value)
                        "下节 · $weekday ${nextUpcoming.startTimeText}"
                    }
                    else -> "点击查看完整课表"
                }
                Text(
                    text = footerText,
                    style = TextStyle(
                        color = ColorProvider(palette.textSecondary),
                        fontSize = (10.5f + fontDelta).coerceAtLeast(9f).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FocusHeroCourseRow(
    barColor: androidx.compose.ui.graphics.Color,
    courseName: String,
    room: String,
    palette: ResolvedWidgetPalette,
    fontDelta: Int,
) {
    val visualUnits = courseName.sumOf { ch ->
        if (ch.code <= 0x7F) 0.55 else 1.0
    }
    val singleLineThreshold = when {
        fontDelta > 0 -> 6.8
        fontDelta < 0 -> 8.2
        else -> 7.5
    }
    val isLikelyTwoLines = visualUnits > singleLineThreshold
    val barHeight = when {
        isLikelyTwoLines && room.isNotBlank() -> 52.dp
        isLikelyTwoLines -> 38.dp
        room.isNotBlank() -> 34.dp
        else -> 22.dp
    }

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(barHeight)
                .cornerRadius(2.dp)
                .background(ColorProvider(barColor)),
        ) {}
        Spacer(GlanceModifier.width(7.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = courseName,
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = (14.5f + fontDelta).coerceAtLeast(12f).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
            )
            if (room.isNotBlank()) {
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = "@$room",
                    style = TextStyle(
                        color = ColorProvider(palette.accent),
                        fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WidgetProgressBar(
    progress: Float,
    trackColor: androidx.compose.ui.graphics.Color,
    fillColor: androidx.compose.ui.graphics.Color,
) {
    val filledSteps = (progress.coerceIn(0.05f, 1f) * 20f).roundToInt().coerceIn(1, 20)
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(4.dp)
            .cornerRadius(99.dp)
            .background(ColorProvider(trackColor)),
    ) {
        // 用离散 20 格等宽片段构造无 Canvas 的高兼容 Glance 进度条
        for (step in 0 until 20) {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .background(ColorProvider(if (step < filledSteps) fillColor else trackColor)),
            ) {}
        }
    }
}

private data class FocusChipStyle(
    val showDot: Boolean,
    val dot: androidx.compose.ui.graphics.Color,
    val label: String,
    val bg: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
)
