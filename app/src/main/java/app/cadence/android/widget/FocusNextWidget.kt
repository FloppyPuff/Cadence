package app.cadence.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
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

private const val HERO_NAME_COMPACT_MAX_UNITS = 14
private const val HERO_NAME_REGULAR_MAX_UNITS = 24
private const val EMPTY_COURSE_NAME_MAX_UNITS = 24
private const val ROOM_PREFIX_MAX_UNITS = 6
private const val ROOM_MAIN_MAX_UNITS = 13
private const val TEACHER_NAME_MAX_UNITS = 12
private const val EMPTY_ROOM_SECTION_MAX_VISUAL_WIDTH = 10
private val FocusInnerCardRadius = 15.dp
private val WhitespaceRegex = Regex("\\s+")

/**
 * 2×2 静态 Hero 小组件（外托盘 + 同心圆角内卡片双层层次）：
 * - 外托盘由 WidgetCardShell 提供 20dp 圆角与 0.8dp 描边，浅色非玻璃态叠加极淡暖灰压暗层；
 * - 顶栏漂浮在托盘上（日期胶囊 + 状态胶囊），下方 15dp 圆角内卡片承托 Hero / 空态内容以适配桌面系统
 *   偏大的外部圆角裁切，内卡片叠加 0.8dp 细描边（浅 / 深 / 玻璃三套 drawable）；
 * - 只展示「进行中 / 下一节 / 明日首节」一节课，不提供手动翻页；
 * - 零倒计时、零实时进度条：仍只依赖现有课程边界刷新（结束 +5s）与 12h WorkManager 兜底。
 */
class FocusNextWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val config = WidgetInstanceConfig.fromPreferences(prefs)
        val source = WidgetDataLoader.loadForConfig(context, config)
        val palette = WidgetThemeResolver.resolvePair(context, config, source.appColorScheme)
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
    palette: WidgetPalettePair,
    config: WidgetInstanceConfig,
    projection: WidgetFocusProjection?,
) {
    val fontDelta = config.fontSizeDelta
    val compact = LocalSize.current.height < 120.dp
    val rootClick = if (projection?.focusedCourse != null) {
        WidgetDeepLinks.openCourseAction(
            context = context,
            scheduleId = projection.scheduleId,
            courseId = projection.focusedCourse.courseId,
            nodeId = projection.focusedCourse.nodeId,
            date = projection.focusDate,
        )
    } else {
        WidgetDeepLinks.openScheduleAction(context, projection?.scheduleId ?: -1L)
    }

    // 玻璃态与 WidgetThemeResolver 保持一致：外层背景 alpha < 0.90f 时启用玻璃描边与半透明内卡
    val isGlass = config.backgroundAlpha < 0.90f
    val innerCardBg: ColorProvider = if (isGlass) {
        palette.color { p ->
            val base = if (p.isDark) Color(0xFF24242A) else Color(0xFFFFFFFF)
            base.copy(alpha = (config.backgroundAlpha * 0.65f).coerceIn(0.22f, 0.72f))
        }
    } else {
        palette.color { p -> if (p.isDark) Color(0xFF24242A) else Color(0xFFFFFFFF) }
    }
    val innerCardEdgeRes = palette.innerCardEdgeDrawableRes
    // 仅浅色非玻璃态压暗托盘，让纯白内卡片浮起；日夜双色票自动切换
    val trayTint: ColorProvider? = if (!isGlass) {
        palette.color { p ->
            if (!p.isDark) Color(0xFF18181B).copy(alpha = 0.035f) else Color.Transparent
        }
    } else {
        null
    }

    WidgetCardShell(
        palette = palette,
        contentPadding = if (compact) 6.dp else 8.dp,
        rootClick = rootClick,
        trayTint = trayTint,
    ) {
        if (projection == null) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "点击创建课表",
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = (13 + fontDelta).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
            return@WidgetCardShell
        }

        val labAccent: ColorProvider = palette.color { p ->
            if (p.isDark) Color(0xFF6EAE96) else Color(0xFF467463)
        }
        val labSoft: ColorProvider = palette.color { p ->
            if (p.isDark) Color(0xFF6EAE96).copy(alpha = 0.18f) else Color(0xFF467463).copy(alpha = 0.12f)
        }
        val capsuleBg: ColorProvider = palette.color { p ->
            if (p.isDark) Color(0xFF2F2F37) else Color(0xFFEFEFEA)
        }

        Column(modifier = GlanceModifier.fillMaxSize()) {
            FocusHeadRow(
                projection = projection,
                palette = palette,
                innerCardBg = innerCardBg,
                fontDelta = fontDelta,
                compact = compact,
            )
            Spacer(GlanceModifier.height(if (compact) 4.dp else 6.dp))

            val course = projection.focusedCourse
            if (course != null) {
                FocusHeroCard(
                    course = course,
                    palette = palette,
                    innerCardBg = innerCardBg,
                    innerCardEdgeRes = innerCardEdgeRes,
                    labAccent = labAccent,
                    labSoft = labSoft,
                    capsuleBg = capsuleBg,
                    fontDelta = fontDelta,
                    compact = compact,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                )
            } else {
                FocusEmptyCard(
                    projection = projection,
                    palette = palette,
                    innerCardBg = innerCardBg,
                    innerCardEdgeRes = innerCardEdgeRes,
                    labAccent = labAccent,
                    labSoft = labSoft,
                    capsuleBg = capsuleBg,
                    fontDelta = fontDelta,
                    compact = compact,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                )
            }
        }
    }
}

/** 顶栏：左侧悬浮日期胶囊 + 右侧按状态分权重的状态标签。 */
@Composable
private fun FocusHeadRow(
    projection: WidgetFocusProjection,
    palette: WidgetPalettePair,
    innerCardBg: ColorProvider,
    fontDelta: Int,
    compact: Boolean,
) {
    val pillHeight = if (compact) 20.dp else 22.dp
    val status = focusStatusLabel(projection)
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier
                .height(pillHeight)
                .cornerRadius(10.dp)
                .background(innerCardBg)
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = projection.focusDate.dayOfMonth.toString(),
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = (12f + fontDelta).coerceAtLeast(10.5f).sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.width(4.dp))
            Text(
                text = "周${WeekRangeFormatter.dayOfWeekShortLabel(projection.focusDate.dayOfWeek.value)}",
                modifier = GlanceModifier.padding(top = 1.dp),
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.defaultWeight())
        FocusStatusBadge(
            state = projection.state,
            label = status,
            palette = palette,
            innerCardBg = innerCardBg,
            fontDelta = fontDelta,
            compact = compact,
        )
    }
}

@Composable
private fun FocusStatusBadge(
    state: FocusWidgetState,
    label: String,
    palette: WidgetPalettePair,
    innerCardBg: ColorProvider,
    fontDelta: Int,
    compact: Boolean,
) {
    val pillHeight = if (compact) 20.dp else 22.dp
    val fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp
    when (state) {
        FocusWidgetState.IN_PROGRESS -> {
            val accentBg: ColorProvider = palette.color { p ->
                p.accent.copy(alpha = if (p.isDark) 0.22f else 0.14f)
            }
            Row(
                modifier = GlanceModifier
                    .height(pillHeight)
                    .cornerRadius(10.dp)
                    .background(accentBg)
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "●",
                    style = TextStyle(
                        color = palette.accent,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.width(3.dp))
                Text(
                    text = label,
                    style = TextStyle(
                        color = palette.accent,
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
        FocusWidgetState.UPCOMING -> {
            Row(
                modifier = GlanceModifier
                    .height(pillHeight)
                    .cornerRadius(10.dp)
                    .background(innerCardBg)
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = TextStyle(
                        color = palette.color { it.textPrimary.copy(alpha = 0.85f) },
                        fontSize = fontSize,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
        else -> {
            Box(
                modifier = GlanceModifier
                    .height(pillHeight)
                    .padding(end = 6.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = label,
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = fontSize,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

/** 同心圆角内卡片 Hero：顶部时间/类型 + 课名，底部教室 + 教师/节次，高度由权重撑满。 */
@Composable
private fun FocusHeroCard(
    course: WidgetCourseRowModel,
    palette: WidgetPalettePair,
    innerCardBg: ColorProvider,
    innerCardEdgeRes: Int,
    labAccent: ColorProvider,
    labSoft: ColorProvider,
    capsuleBg: ColorProvider,
    fontDelta: Int,
    compact: Boolean,
    modifier: GlanceModifier,
) {
    val isLab = isLabCourse(course.name)
    val normalizedName = formatCjkLatinSpacing(course.name)
    val room = course.room.trim()
    val hasRoom = room.isNotBlank()
    val split = splitRoom(room)
    val displayName = truncateByVisualWidth(
        text = normalizedName,
        maxUnits = if (compact) HERO_NAME_COMPACT_MAX_UNITS else HERO_NAME_REGULAR_MAX_UNITS,
    )
    val baseNameSize = when {
        !hasRoom -> 16.5f
        normalizedName.length <= 7 -> 15.5f
        normalizedName.length <= 10 -> 14f
        normalizedName.length <= 13 -> 13f
        else -> 12f
    }
    val nameSize = (baseNameSize + fontDelta)
        .let { if (compact) it.coerceAtMost(13.5f) else it }
        .coerceAtLeast(11f)
    val nameMaxLines = if (compact) 1 else 2
    val teacherFontSize = (9.5f + fontDelta).coerceAtLeast(8.5f)

    val roomMain = split.second
    val roomBaseSize = when {
        roomMain.length <= 5 -> 22f
        roomMain.length <= 7 -> 18.5f
        roomMain.length <= 9 -> 15.5f
        else -> 13.5f
    }
    val roomSize = (roomBaseSize + fontDelta)
        .let { if (compact) it.coerceAtMost(18f) else it }
        .coerceAtLeast(13f)
    val displayRoomMain = truncateByVisualWidth(roomMain, ROOM_MAIN_MAX_UNITS)
    val contentPaddingH = if (compact) 9.dp else 10.dp
    val contentPaddingV = if (compact) 6.dp else 8.dp

    Box(
        modifier = modifier
            .cornerRadius(FocusInnerCardRadius)
            .background(innerCardBg),
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = contentPaddingH, vertical = contentPaddingV),
        ) {
            // 顶部块：时间眉标 + 类型微标
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${course.startTimeText}–${course.endTimeText}",
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = (10 + fontDelta).coerceAtLeast(9).sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.defaultWeight())
                FocusTypeBadge(
                    isLab = isLab,
                    palette = palette,
                    labAccent = labAccent,
                    labSoft = labSoft,
                    fontDelta = fontDelta,
                )
            }

            Spacer(GlanceModifier.height(if (compact) 2.dp else 3.dp))

            Text(
                text = displayName,
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = nameSize.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = nameMaxLines,
            )

            // 中间单一弹性区
            Spacer(GlanceModifier.defaultWeight())

            // 底部块：楼栋前缀微标 + 大号教室号（额外顶部留白防两行长课名贴脸）
            if (hasRoom) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(top = if (compact) 2.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (split.first.isNotEmpty()) {
                        Row(
                            modifier = GlanceModifier
                                .cornerRadius(4.dp)
                                .background(capsuleBg)
                                .padding(horizontal = 4.dp, vertical = 1.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = truncateByVisualWidth(split.first, ROOM_PREFIX_MAX_UNITS),
                                style = TextStyle(
                                    color = palette.textSecondary,
                                    fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                        Spacer(GlanceModifier.width(5.dp))
                    }
                    Text(
                        text = displayRoomMain,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = palette.textPrimary,
                            fontSize = roomSize.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
                Spacer(GlanceModifier.height(if (compact) 3.dp else 5.dp))
            }

            // 底部元信息：教师 + 节次
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (course.teacher.isNotBlank()) {
                    Text(
                        text = truncateByVisualWidth(course.teacher.trim(), TEACHER_NAME_MAX_UNITS),
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = palette.textSecondary,
                            fontSize = teacherFontSize.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        maxLines = 1,
                    )
                } else {
                    Spacer(GlanceModifier.defaultWeight())
                }
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    text = course.nodeRangeText,
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Normal,
                    ),
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(innerCardEdgeRes)),
        ) {}
    }
}

/**
 * 「今日已完 / 今日无课 / 放假 / 未开学 / 已结课」空态（同心圆角内卡片）：
 * 有下节预告时展示「下节时间 + 实验微标 / 课名 / 底部教室胶囊」；
 * 无后续课程时退化为状态 fallback 文案。
 */
@Composable
private fun FocusEmptyCard(
    projection: WidgetFocusProjection,
    palette: WidgetPalettePair,
    innerCardBg: ColorProvider,
    innerCardEdgeRes: Int,
    labAccent: ColorProvider,
    labSoft: ColorProvider,
    capsuleBg: ColorProvider,
    fontDelta: Int,
    compact: Boolean,
    modifier: GlanceModifier,
) {
    val next = projection.nextUpcomingSummary
    val fallbackTitle = when (projection.state) {
        FocusWidgetState.DAY_OFF -> "今日休息"
        FocusWidgetState.NOT_STARTED -> "距第 1 周 ${projection.daysUntilStart} 天"
        FocusWidgetState.ENDED -> "本学期已结课"
        else -> "近期无课"
    }
    val fallbackSubtitle = if (projection.state == FocusWidgetState.DAY_OFF) {
        projection.swapReason?.takeIf { it.isNotBlank() }
    } else {
        null
    }
    val widgetWidth = LocalSize.current.width
    // 2×2 桌面格在 ColorOS 上约 135–150dp 宽：高度未必触发 compact，但横向必须按窄卡处理，
    // 否则底行双胶囊会顶出内卡片右边界造成右侧灰底被裁切。
    val narrow = compact || widgetWidth < 170.dp
    val contentPaddingH = if (narrow) 9.dp else 11.dp
    val contentPaddingV = if (compact) 7.dp else if (narrow) 8.dp else 10.dp

    Box(
        modifier = modifier
            .cornerRadius(FocusInnerCardRadius)
            .background(innerCardBg),
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = contentPaddingH, vertical = contentPaddingV),
        ) {
            if (next != null) {
                val displayName = truncateByVisualWidth(
                    text = formatCjkLatinSpacing(next.courseName),
                    maxUnits = EMPTY_COURSE_NAME_MAX_UNITS,
                )
                val trimmedRoom = next.room.trim()
                val splitRoomParts = splitRoom(trimmedRoom)
                val displayRoomPrefix = truncateByVisualWidth(
                    splitRoomParts.first,
                    if (narrow) 4 else ROOM_PREFIX_MAX_UNITS,
                )
                val roomMainLength = splitRoomParts.second.length
                val displayRoomMain = truncateByVisualWidth(
                    splitRoomParts.second,
                    if (narrow) 6 else ROOM_MAIN_MAX_UNITS,
                )
                val trimmedTeacher = next.teacher.trim()
                // 2×2 窄宽度下只放下开始时间，避免「下节 · 明天」被时间范围挤成省略号；
                // 用户横向拉宽到 200dp 以上再展示完整起止时间。
                val showTimeRange = !compact &&
                    widgetWidth >= 200.dp &&
                    next.endTimeText.isNotBlank()
                val timeRangeText = if (showTimeRange) {
                    "${next.startTimeText}–${next.endTimeText}"
                } else {
                    next.startTimeText
                }
                val nextCourseColors = WidgetThemeResolver.resolveListCourseColors(
                    colorHex = next.colorHex,
                    palette = palette,
                    isInProgress = false,
                    isFinished = false,
                )
                val titleUnits = visualWidthUnits(displayName)
                val titleBaseSize = when {
                    titleUnits <= 12 -> if (compact) 15f else 17f
                    titleUnits <= 16 -> if (compact) 14f else 15.5f
                    else -> if (compact) 12.5f else 14f
                }
                val titleFontSize = (titleBaseSize + fontDelta)
                    .let { if (compact) it.coerceAtMost(15f) else it }
                    .coerceAtLeast(12f)

                // 顶行：课程色标 + 下节日期 + 实验微标，右侧右对齐显示起止时间
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .width(3.dp)
                            .height(if (compact) 12.dp else 14.dp)
                            .cornerRadius(2.dp)
                            .background(nextCourseColors.barColor),
                    ) {}
                    Spacer(GlanceModifier.width(5.dp))
                    Text(
                        text = "下节 · ${next.dayLabel}",
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = palette.textSecondary,
                            fontSize = (10.5f + fontDelta).coerceAtLeast(9f).sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                    if (next.isLab) {
                        Spacer(GlanceModifier.width(4.dp))
                        FocusTypeBadge(
                            isLab = true,
                            palette = palette,
                            labAccent = labAccent,
                            labSoft = labSoft,
                            fontDelta = fontDelta,
                        )
                    }
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = timeRangeText,
                        style = TextStyle(
                            color = palette.textSecondary,
                            fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }

                Spacer(GlanceModifier.height(if (compact) 3.dp else 5.dp))

                // 中部主标题：按课名长度自适应放大，充分利用 2×2 横向留白
                Text(
                    text = displayName,
                    style = TextStyle(
                        color = palette.textPrimary,
                        fontSize = titleFontSize.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = if (compact) 1 else 2,
                )

                if (!compact && trimmedTeacher.isNotBlank()) {
                    Spacer(GlanceModifier.height(2.dp))
                    Text(
                        text = truncateByVisualWidth(trimmedTeacher, 18),
                        style = TextStyle(
                            color = palette.textSecondary,
                            fontSize = (10f + fontDelta).coerceAtLeast(9f).sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }

                Spacer(GlanceModifier.defaultWeight())

                // 底行：教室胶囊吃满剩余宽度（右侧固定节次胶囊 + 4dp 间距），保证右侧圆角完整落在内卡片内。
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val showSection = next.sectionRange.isNotBlank() &&
                        visualWidthUnits(trimmedRoom) <= EMPTY_ROOM_SECTION_MAX_VISUAL_WIDTH
                    if (trimmedRoom.isNotBlank()) {
                        val roomBaseSize = when {
                            roomMainLength <= 5 -> if (narrow) 13f else 14.5f
                            roomMainLength <= 8 -> if (narrow) 11.5f else 13f
                            else -> if (narrow) 10f else 11.5f
                        }
                        val roomFontSize = (roomBaseSize + fontDelta)
                            .let { if (narrow) it.coerceAtMost(13.5f) else it }
                            .coerceAtLeast(9.5f)
                        Row(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .cornerRadius(10.dp)
                                .background(if (next.isLab) labSoft else capsuleBg)
                                .padding(
                                    horizontal = if (narrow) 6.dp else 9.dp,
                                    vertical = if (narrow) 4.dp else 5.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (displayRoomPrefix.isNotEmpty()) {
                                Text(
                                    text = displayRoomPrefix,
                                    style = TextStyle(
                                        color = if (next.isLab) labAccent else palette.textSecondary,
                                        fontSize = ((if (narrow) 9f else 9.5f) + fontDelta)
                                            .coerceAtLeast(8.5f).sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    maxLines = 1,
                                )
                                Spacer(GlanceModifier.width(if (narrow) 2.dp else 3.dp))
                            }
                            Text(
                                text = displayRoomMain,
                                style = TextStyle(
                                    color = if (next.isLab) labAccent else palette.textPrimary,
                                    fontSize = roomFontSize.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                    } else {
                        Spacer(GlanceModifier.defaultWeight())
                    }
                    if (showSection) {
                        Spacer(GlanceModifier.width(4.dp))
                        Row(
                            modifier = GlanceModifier
                                .cornerRadius(8.dp)
                                .background(capsuleBg)
                                .padding(
                                    horizontal = if (narrow) 5.dp else 7.dp,
                                    vertical = if (narrow) 4.dp else 5.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = next.sectionRange,
                                style = TextStyle(
                                    color = palette.textSecondary,
                                    fontSize = ((if (narrow) 8.5f else 9.5f) + fontDelta)
                                        .coerceAtLeast(8f).sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else {
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = fallbackTitle,
                    style = TextStyle(
                        color = palette.textPrimary,
                        fontSize = (15 + fontDelta).coerceAtLeast(12).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 2,
                )
                if (fallbackSubtitle != null) {
                    Spacer(GlanceModifier.height(3.dp))
                    Text(
                        text = fallbackSubtitle,
                        style = TextStyle(
                            color = palette.textSecondary,
                            fontSize = (11 + fontDelta).coerceAtLeast(9).sp,
                        ),
                        maxLines = 2,
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
            }
        }
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(innerCardEdgeRes)),
        ) {}
    }
}

@Composable
private fun FocusTypeBadge(
    isLab: Boolean,
    palette: WidgetPalettePair,
    labAccent: ColorProvider,
    labSoft: ColorProvider,
    fontDelta: Int,
) {
    Row(
        modifier = GlanceModifier
            .cornerRadius(4.dp)
            .background(if (isLab) labSoft else palette.pillBackground)
            .padding(horizontal = 4.5.dp, vertical = 1.dp),
    ) {
        Text(
            text = if (isLab) "实验" else "理论",
            style = TextStyle(
                color = if (isLab) {
                    labAccent
                } else {
                    palette.color { it.textSecondary.copy(alpha = 0.85f) }
                },
                fontSize = (8.5f + fontDelta).coerceAtLeast(8f).sp,
                fontWeight = if (isLab) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

private fun focusStatusLabel(projection: WidgetFocusProjection): String = when (projection.state) {
    FocusWidgetState.IN_PROGRESS -> "进行中"
    FocusWidgetState.UPCOMING -> "下一节"
    FocusWidgetState.TODAY_FINISHED -> if (projection.hasTomorrowClasses) "明日课程" else "已上完"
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

/**
 * 在中文字符与拉丁字母/数字/左括号 `(` 之间自动补半角空格，已存在空格不重复插入，并规范化多余空白。
 * 例：`"形势与政策B(V)"` → `"形势与政策 B(V)"`；`"高等数学(理)"` → `"高等数学 (理)"`。
 */
internal fun formatCjkLatinSpacing(text: String): String {
    val normalized = text
        .replace('\u3000', ' ')
        .replace(WhitespaceRegex, " ")
        .trim()
    if (normalized.isEmpty()) return ""
    val builder = StringBuilder(normalized.length + 4)
    var previous = '\u0000'
    for (ch in normalized) {
        if (ch == ' ') {
            if (builder.isNotEmpty() && builder.last() != ' ') {
                builder.append(' ')
            }
            previous = ' '
            continue
        }
        if (builder.isNotEmpty() && previous != ' ' && needsCjkLatinSpace(previous, ch)) {
            builder.append(' ')
        }
        builder.append(ch)
        previous = ch
    }
    return builder.toString()
}

private fun needsCjkLatinSpace(previous: Char, current: Char): Boolean =
    (isCjkIdeograph(previous) && isLatinDigitOrOpenParen(current)) ||
        (isLatinOrDigit(previous) && isCjkIdeograph(current))

private fun isCjkIdeograph(ch: Char): Boolean {
    val code = ch.code
    return code in 0x3400..0x4DBF ||
        code in 0x4E00..0x9FFF ||
        code in 0xF900..0xFAFF
}

private fun isLatinOrDigit(ch: Char): Boolean =
    ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9'

private fun isLatinDigitOrOpenParen(ch: Char): Boolean = isLatinOrDigit(ch) || ch == '('

/**
 * 按视觉宽度截断并追加 `…`：CJK/全角字符计 2，ASCII 及其他字符计 1。
 * 总视觉宽度不超过 [maxUnits]，为避免 Glance 1.1.1 无 ellipsize 参数导致硬裁切。
 */
internal fun truncateByVisualWidth(text: String, maxUnits: Int): String {
    if (text.isEmpty()) return text
    val safeMax = maxUnits.coerceAtLeast(0)
    if (visualWidthUnits(text) <= safeMax) return text
    if (safeMax <= 1) return "…"
    val budget = safeMax - 1 // 预留给省略号
    val builder = StringBuilder()
    var used = 0
    for (ch in text) {
        val width = visualCharWidth(ch)
        if (used + width > budget) break
        builder.append(ch)
        used += width
    }
    return builder.toString().trimEnd() + "…"
}

internal fun visualWidthUnits(text: String): Int {
    var total = 0
    for (ch in text) {
        total += visualCharWidth(ch)
    }
    return total
}

private fun visualCharWidth(ch: Char): Int {
    val code = ch.code
    val isWide = code in 0x1100..0x115F ||
        code in 0x2E80..0x303E ||
        code in 0x3041..0x33FF ||
        code in 0x3400..0x4DBF ||
        code in 0x4E00..0x9FFF ||
        code in 0xA000..0xA4CF ||
        code in 0xAC00..0xD7A3 ||
        code in 0xF900..0xFAFF ||
        code in 0xFE10..0xFE19 ||
        code in 0xFE30..0xFE6F ||
        code in 0xFF00..0xFF60 ||
        code in 0xFFE0..0xFFE6
    return if (isWide) 2 else 1
}
