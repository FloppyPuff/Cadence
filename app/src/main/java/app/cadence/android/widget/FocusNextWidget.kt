package app.cadence.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.cadence.android.domain.util.CourseNoteFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import java.time.Duration

/**
 * 2×2 静态 Hero 小组件（原型 D · 大字号 Hero + 静态光谱，去除手动翻页）：
 * - 只展示「进行中 / 下一节 / 明日首节」一节课，不再提供 ‹ 1/4 › 手动翻页；
 * - 底部光谱按剩余课程的真实时长为比例采样，已完成的课程由投影层剔除；
 * - 零倒计时、零实时进度条：仅依赖现有课程边界刷新（结束 +5s）与 12h WorkManager 兜底，
 *   即使 ColorOS 把刷新压到 15 分钟级，也只会「晚一点换到下一节」，不会显示过期分钟数。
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
        contentPadding = 10.dp,
        rootClick = rootClick,
    ) {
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
            return@WidgetCardShell
        }

        // 原型 D 的纸面层级：shell 内再叠一层更亮的 cell 作为 Hero / 光谱底板
        val cellBg = if (palette.isDark) Color(0xFF24242A) else Color(0xFFFFFFFF)
        val inverseInk = if (palette.isDark) Color(0xFF161619) else Color(0xFFF7F7F5)
        val labAccent = if (palette.isDark) Color(0xFF6EAE96) else Color(0xFF467463)
        val labSoft = labAccent.copy(alpha = if (palette.isDark) 0.18f else 0.12f)

        Column(modifier = GlanceModifier.fillMaxSize()) {
            FocusHeadRow(
                projection = projection,
                palette = palette,
                cellBg = cellBg,
                inverseInk = inverseInk,
                fontDelta = fontDelta,
            )

            val course = projection.focusedCourse
            // 空态按方案二使用 8dp 呼吸间距；有课时保持原 D 的 5dp
            Spacer(GlanceModifier.height(if (course != null) 5.dp else 8.dp))

            if (course != null) {
                FocusHeroCard(
                    course = course,
                    palette = palette,
                    cellBg = cellBg,
                    labAccent = labAccent,
                    labSoft = labSoft,
                    fontDelta = fontDelta,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                )
                Spacer(GlanceModifier.height(5.dp))
                FocusSpectrumBar(
                    courses = projection.spectrumCourses,
                    focusedCourse = course,
                    palette = palette,
                    cellBg = cellBg,
                    labAccent = labAccent,
                    fontDelta = fontDelta,
                )
            } else {
                FocusEmptyCard(
                    projection = projection,
                    palette = palette,
                    cellBg = cellBg,
                    labAccent = labAccent,
                    labSoft = labSoft,
                    fontDelta = fontDelta,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                )
            }
        }
    }
}

/** 顶部 22dp 微页头：日期墨胶囊 + 静态状态胶囊（替代原手动翻页器）。 */
@Composable
private fun FocusHeadRow(
    projection: WidgetFocusProjection,
    palette: ResolvedWidgetPalette,
    cellBg: Color,
    inverseInk: Color,
    fontDelta: Int,
) {
    val status = focusStatusLabel(projection)
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier
                .height(22.dp)
                .cornerRadius(10.dp)
                .background(ColorProvider(palette.textPrimary))
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = projection.focusDate.dayOfMonth.toString(),
                style = TextStyle(
                    color = ColorProvider(inverseInk),
                    fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.width(4.dp))
            Text(
                text = WeekRangeFormatter.dayOfWeekShortLabel(projection.focusDate.dayOfWeek.value),
                style = TextStyle(
                    color = ColorProvider(inverseInk.copy(alpha = 0.72f)),
                    fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }

        Spacer(GlanceModifier.defaultWeight())

        Row(
            modifier = GlanceModifier
                .height(22.dp)
                .cornerRadius(10.dp)
                .background(ColorProvider(cellBg))
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = status,
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

/** 大字号 Hero：时间 + 类型 → 大号教室 → 课名/教师。 */
@Composable
private fun FocusHeroCard(
    course: WidgetCourseRowModel,
    palette: ResolvedWidgetPalette,
    cellBg: Color,
    labAccent: Color,
    labSoft: Color,
    fontDelta: Int,
    modifier: GlanceModifier,
) {
    val isLab = isLabCourse(course.name)
    val room = course.room.trim()
    val hasRoom = room.isNotBlank()
    val split = splitRoom(room)
    val roomSize = when {
        !hasRoom -> 16
        split.second.length <= 5 -> 23
        split.second.length <= 7 -> 19
        else -> 16
    } + fontDelta

    Column(
        modifier = modifier
            .cornerRadius(16.dp)
            .background(ColorProvider(cellBg))
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${course.startTimeText}–${course.endTimeText}",
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.defaultWeight())
            Row(
                modifier = GlanceModifier
                    .cornerRadius(5.dp)
                    .background(ColorProvider(if (isLab) labSoft else palette.pillBackground))
                    .padding(horizontal = 5.dp, vertical = 1.5.dp),
            ) {
                Text(
                    text = if (isLab) "实验" else "理论",
                    style = TextStyle(
                        color = ColorProvider(if (isLab) labAccent else palette.textSecondary),
                        fontSize = (8.5f + fontDelta).coerceAtLeast(8f).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(GlanceModifier.defaultWeight())

        if (hasRoom) {
            Row(verticalAlignment = Alignment.Bottom) {
                if (split.first.isNotEmpty()) {
                    Text(
                        text = split.first,
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Spacer(GlanceModifier.width(2.dp))
                }
                Text(
                    text = split.second,
                    style = TextStyle(
                        color = ColorProvider(palette.textPrimary),
                        fontSize = roomSize.coerceAtLeast(14).sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(GlanceModifier.height(2.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = course.name,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = ColorProvider(palette.textPrimary),
                        fontSize = (11.5f + fontDelta).coerceAtLeast(10f).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                if (course.teacher.isNotBlank()) {
                    Spacer(GlanceModifier.width(5.dp))
                    Text(
                        text = course.teacher,
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
        } else {
            // 无教室时让课名承担 Hero 字号，避免出现空白大标题
            Text(
                text = course.name,
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = (16 + fontDelta).coerceAtLeast(13).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
            )
            Spacer(GlanceModifier.height(2.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (course.teacher.isNotBlank()) {
                    Text(
                        text = course.teacher,
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                        ),
                        maxLines = 1,
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = course.nodeRangeText,
                    style = TextStyle(
                        color = ColorProvider(palette.textSecondary),
                        fontSize = (9 + fontDelta).coerceAtLeast(8).sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 静态剩余课光谱（无指针、无实时进度）：
 * Glance 1.1.1 的 Row 权重只能等分，因此用 8 个等宽采样槽覆盖「首节开始 → 末节结束」，
 * 按中点落在哪门课内着色；已结束课程已在投影层剔除。槽数刻意压在 8，避开 Glance 容器
 * 10 子节点的静默截断上限。
 */
@Composable
private fun FocusSpectrumBar(
    courses: List<WidgetCourseRowModel>,
    focusedCourse: WidgetCourseRowModel,
    palette: ResolvedWidgetPalette,
    cellBg: Color,
    labAccent: Color,
    fontDelta: Int,
) {
    val remaining = courses.sortedBy { it.startTime }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(24.dp)
            .cornerRadius(12.dp)
            .background(ColorProvider(cellBg))
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .height(8.dp)
                .cornerRadius(99.dp)
                .background(ColorProvider(palette.pillBackground)),
        ) {
            if (remaining.isNotEmpty()) {
                val spanStart = remaining.first().startTime
                val spanEnd = remaining.last().endTime
                val totalMinutes = Duration.between(spanStart, spanEnd).toMinutes().coerceAtLeast(1L)
                Row(modifier = GlanceModifier.fillMaxSize()) {
                    for (slot in 0 until SPECTRUM_SLOT_COUNT) {
                        val midOffset = totalMinutes * (2L * slot + 1L) / (2L * SPECTRUM_SLOT_COUNT)
                        val mid = spanStart.plusMinutes(midOffset)
                        val active = remaining.firstOrNull { course ->
                            !mid.isBefore(course.startTime) && !mid.isAfter(course.endTime)
                        }
                        val isFocused = active != null &&
                            active.courseId == focusedCourse.courseId &&
                            active.nodeId == focusedCourse.nodeId
                        val isLab = active != null && isLabCourse(active.name)
                        val color: Color? = when {
                            active == null -> null
                            isLab -> labAccent.copy(alpha = if (isFocused) 1f else 0.32f)
                            else -> palette.textPrimary.copy(alpha = if (isFocused) 1f else 0.22f)
                        }
                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .fillMaxHeight()
                                .let { base ->
                                    if (color != null) {
                                        base
                                            .cornerRadius(99.dp)
                                            .background(ColorProvider(color))
                                    } else {
                                        base
                                    }
                                },
                        ) {}
                    }
                }
            }
        }
        Spacer(GlanceModifier.width(6.dp))
        Text(
            text = "光谱",
            style = TextStyle(
                color = ColorProvider(palette.textSecondary),
                fontSize = (8.5f + fontDelta).coerceAtLeast(8f).sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

/**
 * 「今日已完 / 今日无课」空态（方案二·去灰盒三行解耦）：
 * 主白卡内不再放「今日已完」大标题或内层灰盒，而是直接三行展示下一节：
 * 下节时间 + 实验微标 / 课名（可两行）/ 独立教室胶囊 + 节次。
 * 无后续课程时退化为「近期无课 / 全天自由安排」，保持顶栏与白卡骨架。
 */
@Composable
private fun FocusEmptyCard(
    projection: WidgetFocusProjection,
    palette: ResolvedWidgetPalette,
    cellBg: Color,
    labAccent: Color,
    labSoft: Color,
    fontDelta: Int,
    modifier: GlanceModifier,
) {
    val next = projection.nextUpcomingSummary
    // 方案二：无内层灰盒的三行解耦。常规教室胶囊浅灰、实验课淡松石绿。
    val capsuleBg = if (palette.isDark) Color(0xFF2F2F37) else Color(0xFFEFEFEA)
    val fallbackTitle = when (projection.state) {
        FocusWidgetState.DAY_OFF -> "今日休息"
        FocusWidgetState.NOT_STARTED -> "距第 1 周 ${projection.daysUntilStart} 天"
        FocusWidgetState.ENDED -> "本学期课程已完"
        else -> "近期无课"
    }
    val fallbackSubtitle = when (projection.state) {
        FocusWidgetState.DAY_OFF -> projection.swapReason ?: "放假调休"
        FocusWidgetState.NOT_STARTED -> "开学后自动切换"
        FocusWidgetState.ENDED -> "点击查看完整课表"
        else -> "全天自由安排"
    }

    Column(
        modifier = modifier
            .cornerRadius(18.dp)
            .background(ColorProvider(cellBg))
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        if (next != null) {
            // 第一行：下节绝对时间 + 实验微标
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "下节 · ${next.dayLabel} ${next.startTimeText}",
                    style = TextStyle(
                        color = ColorProvider(palette.textSecondary),
                        fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.defaultWeight())
                if (next.isLab) {
                    Row(
                        modifier = GlanceModifier
                            .cornerRadius(5.dp)
                            .background(ColorProvider(labSoft))
                            .padding(horizontal = 5.5.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = "实验",
                            style = TextStyle(
                                color = ColorProvider(labAccent),
                                fontSize = (9 + fontDelta).coerceAtLeast(8).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(GlanceModifier.defaultWeight())

            // 第二行：课名独占整行，允许自然折两行
            Text(
                text = next.courseName,
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = (15 + fontDelta).coerceAtLeast(12).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
            )

            Spacer(GlanceModifier.defaultWeight())

            // 第三行：独立教室胶囊（绝不让位给节次而截断教室）+ 节次
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (next.room.isNotBlank()) {
                    val roomFontSize = when {
                        next.room.length <= 8 -> 11
                        next.room.length <= 10 -> 10
                        else -> 9
                    }
                    Row(
                        modifier = GlanceModifier
                            .cornerRadius(8.dp)
                            .background(
                                ColorProvider(if (next.isLab) labSoft else capsuleBg),
                            )
                            .padding(horizontal = 8.dp, vertical = 3.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = next.room,
                            style = TextStyle(
                                color = ColorProvider(
                                    if (next.isLab) labAccent else palette.textPrimary,
                                ),
                                fontSize = (roomFontSize + fontDelta).coerceAtLeast(8).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                if (next.sectionRange.isNotBlank() && next.room.length <= 8) {
                    Text(
                        text = next.sectionRange,
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondary),
                            fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                            fontFamily = FontFamily.Monospace,
                        ),
                        maxLines = 1,
                    )
                }
            }
        } else {
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = fallbackTitle,
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = (15 + fontDelta).coerceAtLeast(12).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
            )
            Spacer(GlanceModifier.height(3.dp))
            Text(
                text = fallbackSubtitle,
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                ),
                maxLines = 2,
            )
            Spacer(GlanceModifier.defaultWeight())
        }
    }
}

private const val SPECTRUM_SLOT_COUNT = 8

private fun focusStatusLabel(projection: WidgetFocusProjection): String = when (projection.state) {
    FocusWidgetState.IN_PROGRESS -> "进行中"
    FocusWidgetState.UPCOMING -> "下一节"
    FocusWidgetState.TODAY_FINISHED -> if (projection.hasTomorrowClasses) "明日预告" else "今日已完"
    FocusWidgetState.TODAY_EMPTY -> "今日无课"
    FocusWidgetState.DAY_OFF -> "放假"
    FocusWidgetState.NOT_STARTED -> "未开学"
    FocusWidgetState.ENDED -> "已结课"
}

private fun isLabCourse(name: String): Boolean = CourseNoteFormatter.isLabCourseName(name)

/** 把「北2A204」拆成小号前缀「北」与大号主体「2A204」；前缀过长时整体保留。 */
private fun splitRoom(room: String): Pair<String, String> {
    if (room.isBlank()) return "" to ""
    val firstDigit = room.indexOfFirst { it.isDigit() }
    if (firstDigit <= 0 || firstDigit > 3) return "" to room
    return room.substring(0, firstDigit) to room.substring(firstDigit)
}
