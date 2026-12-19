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
                        fontSize = (12.5f + fontDelta).coerceAtLeast(11f).sp,
                        fontWeight = FontWeight.Bold,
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

/** 顶栏：左侧纯文字日期（始终锚定今天），右侧仅「进行中」保留强调色胶囊。 */
@Composable
private fun FocusHeadRow(
    projection: WidgetFocusProjection,
    palette: WidgetPalettePair,
    fontDelta: Int,
    compact: Boolean,
) {
    val status = focusStatusLabel(projection.state, projection.hasTomorrowClasses)
    val headHeight = if (compact) 20.dp else 22.dp
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(headHeight)
            .padding(start = 4.dp, end = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = projection.todayDate.dayOfMonth.toString(),
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = (13f + fontDelta).coerceAtLeast(11f).sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.width(3.5.dp))
            Text(
                text = "周${WeekRangeFormatter.dayOfWeekShortLabel(projection.todayDate.dayOfWeek.value)}",
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.defaultWeight())
        if (status.isNotBlank()) {
            FocusStatusBadge(
                state = projection.state,
                label = status,
                palette = palette,
                fontDelta = fontDelta,
                compact = compact,
            )
        }
    }
}

@Composable
private fun FocusStatusBadge(
    state: FocusWidgetState,
    label: String,
    palette: WidgetPalettePair,
    fontDelta: Int,
    compact: Boolean,
) {
    val fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp
    if (state == FocusWidgetState.IN_PROGRESS) {
        val badgeHeight = if (compact) 19.dp else 20.dp
        val accentBg: ColorProvider = palette.color { p ->
            p.accent.copy(alpha = if (p.isDark) 0.22f else 0.14f)
        }
        Row(
            modifier = GlanceModifier
                .height(badgeHeight)
                .cornerRadius(10.dp)
                .background(accentBg)
                .padding(horizontal = 6.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .width(4.5.dp)
                    .height(4.5.dp)
                    .cornerRadius(2.25.dp)
                    .background(palette.accent),
            ) {}
            Spacer(GlanceModifier.width(3.5.dp))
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
    } else if (state == FocusWidgetState.UPCOMING) {
        Text(
            text = label,
            modifier = GlanceModifier.padding(end = 3.dp),
            style = TextStyle(
                color = palette.textPrimary,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    } else {
        Text(
            text = label,
            modifier = GlanceModifier.padding(end = 3.dp),
            style = TextStyle(
                color = palette.textSecondary,
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

/** 三段式 Hero 卡：顶行时间/节次，中部课名 1–2 行，底部底对齐教室行；无教师行与重复类型微标。 */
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
        maxUnits = if (compact) 14 else 26,
    )
    val perSidePadding = if (compact) 13.dp else 17.dp
    val contentWidthDp = (LocalSize.current.width - perSidePadding - perSidePadding)
        .value
        .coerceAtLeast(60f)
    val nameSize = heroTitleFontSize(
        normalizedName = normalizedName,
        hasRoom = hasRoom,
        availableWidthDp = contentWidthDp,
        fontDelta = fontDelta,
        compact = compact,
    )
    val nameMaxLines = if (compact) 1 else 2
    val contentPadding = if (compact) 7.dp else 9.dp
    val nodeColor: ColorProvider = palette.color { it.textSecondary.copy(alpha = 0.86f) }

    Box(
        modifier = modifier
            .cornerRadius(FocusInnerCardRadius)
            .background(innerCardBg),
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(if (compact) 12.dp else 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLab) {
                    Box(
                        modifier = GlanceModifier
                            .width(4.5.dp)
                            .height(4.5.dp)
                            .cornerRadius(2.25.dp)
                            .background(labAccent),
                    ) {}
                    Spacer(GlanceModifier.width(4.dp))
                }
                Text(
                    text = "${course.startTimeText}–${course.endTimeText}",
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = course.nodeRangeText,
                    style = TextStyle(
                        color = nodeColor,
                        fontSize = (9f + fontDelta).coerceAtLeast(8f).sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }

            Spacer(GlanceModifier.height(if (compact) 3.dp else 5.dp))

            Text(
                text = displayName,
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = nameSize.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = nameMaxLines,
            )

            Spacer(GlanceModifier.defaultWeight())

            if (hasRoom) {
                FocusV2RoomRow(
                    split = split,
                    palette = palette,
                    isLab = isLab,
                    isNext = false,
                    labAccent = labAccent,
                    labSoft = labSoft,
                    capsuleBg = capsuleBg,
                    fontDelta = fontDelta,
                    compact = compact,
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
 * 空态卡内部的三段式分支：
 * - 有下节预告：与 Hero 同骨架（色条/星期/开始时间 + 节次 → 课名 → 教室）；
 * - 未开学：大号天数 + 「距开学」；
 * - 放假：主标题直写节日名，仅调休时补副标；
 * - 已结课 / 近期无课：单一结果文案。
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
    val contentPadding = if (compact) 7.dp else 9.dp

    Box(
        modifier = modifier
            .cornerRadius(FocusInnerCardRadius)
            .background(innerCardBg),
    ) {
        if (next != null) {
            FocusNextUpcomingCard(
                next = next,
                palette = palette,
                labAccent = labAccent,
                labSoft = labSoft,
                capsuleBg = capsuleBg,
                fontDelta = fontDelta,
                compact = compact,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(contentPadding),
            )
        } else {
            val fallbackModifier = GlanceModifier
                .fillMaxSize()
                .padding(contentPadding)
            when (projection.state) {
                FocusWidgetState.NOT_STARTED -> {
                    FocusFallbackNumber(
                        days = projection.daysUntilStart,
                        palette = palette,
                        fontDelta = fontDelta,
                        modifier = fallbackModifier,
                    )
                }
                else -> {
                    val dayOffCopy = if (projection.state == FocusWidgetState.DAY_OFF) {
                        resolveDayOffFallbackCopy(projection.swapReason)
                    } else {
                        null
                    }
                    val title = when (projection.state) {
                        FocusWidgetState.DAY_OFF -> dayOffCopy?.title ?: "今日休息"
                        FocusWidgetState.ENDED -> "本学期已结课"
                        else -> "近期无课"
                    }
                    FocusFallbackText(
                        title = title,
                        subtitle = if (projection.state == FocusWidgetState.DAY_OFF) dayOffCopy?.subtitle else null,
                        palette = palette,
                        fontDelta = fontDelta,
                        modifier = fallbackModifier,
                    )
                }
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
private fun FocusNextUpcomingCard(
    next: NextUpcomingSummary,
    palette: WidgetPalettePair,
    labAccent: ColorProvider,
    labSoft: ColorProvider,
    capsuleBg: ColorProvider,
    fontDelta: Int,
    compact: Boolean,
    modifier: GlanceModifier,
) {
    val normalizedName = formatCjkLatinSpacing(next.courseName)
    val displayName = truncateByVisualWidth(
        text = normalizedName,
        maxUnits = if (compact) 14 else 26,
    )
    val perSidePadding = if (compact) 13.dp else 17.dp
    val contentWidthDp = (LocalSize.current.width - perSidePadding - perSidePadding)
        .value
        .coerceAtLeast(60f)
    val nameSize = nextUpcomingTitleFontSize(
        normalizedName = normalizedName,
        availableWidthDp = contentWidthDp,
        fontDelta = fontDelta,
        compact = compact,
    )
    val nameMaxLines = if (compact) 1 else 2
    val isLab = next.isLab
    val nextCourseColors = WidgetThemeResolver.resolveListCourseColors(
        colorHex = next.colorHex,
        palette = palette,
        isInProgress = false,
        isFinished = false,
    )
    val nodeText = next.nodeRangeText.ifBlank { sectionRangeToNodeText(next.sectionRange) }
    val nodeColor: ColorProvider = palette.color { it.textSecondary.copy(alpha = 0.86f) }

    Column(modifier = modifier) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(if (compact) 12.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .width(3.dp)
                    .height(if (compact) 10.dp else 10.5.dp)
                    .cornerRadius(2.dp)
                    .background(nextCourseColors.barColor),
            ) {}
            if (isLab) {
                Spacer(GlanceModifier.width(4.dp))
                Box(
                    modifier = GlanceModifier
                        .width(4.5.dp)
                        .height(4.5.dp)
                        .cornerRadius(2.25.dp)
                        .background(labAccent),
                ) {}
            }
            Spacer(GlanceModifier.width(4.dp))
            Text(
                text = next.dayLabel,
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.width(4.dp))
            Text(
                text = next.startTimeText,
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = (9.5f + fontDelta).coerceAtLeast(8.5f).sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.defaultWeight())
            if (nodeText.isNotBlank()) {
                Text(
                    text = nodeText,
                    style = TextStyle(
                        color = nodeColor,
                        fontSize = (9f + fontDelta).coerceAtLeast(8f).sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(GlanceModifier.height(if (compact) 3.dp else 5.dp))

        Text(
            text = displayName,
            style = TextStyle(
                color = palette.textPrimary,
                fontSize = nameSize.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = nameMaxLines,
        )

        Spacer(GlanceModifier.defaultWeight())

        val trimmedRoom = next.room.trim()
        if (trimmedRoom.isNotBlank()) {
            FocusV2RoomRow(
                split = splitRoom(trimmedRoom),
                palette = palette,
                isLab = isLab,
                isNext = true,
                labAccent = labAccent,
                labSoft = labSoft,
                capsuleBg = capsuleBg,
                fontDelta = fontDelta,
                compact = compact,
            )
        }
    }
}

/** 统一 Hero / 预告教室行：底对齐、无胶囊外壳，长楼栋名完整保留并按前缀宽度自动收字号。 */
@Composable
private fun FocusV2RoomRow(
    split: Pair<String, String>,
    palette: WidgetPalettePair,
    isLab: Boolean,
    isNext: Boolean,
    labAccent: ColorProvider,
    labSoft: ColorProvider,
    capsuleBg: ColorProvider,
    fontDelta: Int,
    compact: Boolean,
) {
    val prefix = truncateByVisualWidth(split.first, 6)
    val mainRaw = split.second
    val mainDisplay = truncateByVisualWidth(mainRaw, 13)
    val prefixUnits = visualWidthUnits(prefix)
    val mainUnits = mainRaw.length
    val baseSize = if (isNext) {
        if (prefixUnits >= 5) {
            if (mainUnits <= 5) 14f else 12.5f
        } else {
            when {
                mainUnits <= 5 -> 17f
                mainUnits <= 7 -> 15f
                mainUnits <= 9 -> 13.5f
                else -> 12f
            }
        }
    } else {
        if (prefixUnits >= 5) {
            if (mainUnits <= 5) 16.5f else 14f
        } else {
            when {
                mainUnits <= 5 -> 21.5f
                mainUnits <= 7 -> 18f
                mainUnits <= 9 -> 15f
                else -> 13f
            }
        }
    }
    val roomSize = (baseSize + fontDelta)
        .let { if (compact) it.coerceAtMost(if (isNext) 15f else 17f) else it }
        .coerceAtLeast(11f)

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (prefix.isNotEmpty()) {
            val prefixBg = if (isLab) labSoft else capsuleBg
            val prefixColor = if (isLab) labAccent else palette.textSecondary
            Box(
                modifier = GlanceModifier
                    .padding(end = if (isNext) 4.dp else 4.5.dp)
                    .padding(bottom = if (isNext) 1.5.dp else 2.dp),
            ) {
                Text(
                    text = prefix,
                    modifier = GlanceModifier
                        .cornerRadius(4.dp)
                        .background(prefixBg)
                        .padding(
                            horizontal = if (isNext) 3.5.dp else 4.dp,
                            vertical = 1.5.dp,
                        ),
                    style = TextStyle(
                        color = prefixColor,
                        fontSize = ((if (isNext) 8.5f else 9f) + fontDelta).coerceAtLeast(8f).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
        Text(
            text = mainDisplay,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = if (isNext) {
                    palette.color { it.textPrimary.copy(alpha = 0.90f) }
                } else {
                    palette.textPrimary
                },
                fontSize = roomSize.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun FocusFallbackText(
    title: String,
    subtitle: String?,
    palette: WidgetPalettePair,
    fontDelta: Int,
    modifier: GlanceModifier,
) {
    Column(modifier = modifier) {
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = title,
            style = TextStyle(
                color = palette.textPrimary,
                fontSize = (15f + fontDelta).coerceAtLeast(12f).sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 2,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = subtitle,
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = (10.5f + fontDelta).coerceAtLeast(9f).sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 2,
            )
        }
        Spacer(GlanceModifier.defaultWeight())
    }
}

@Composable
private fun FocusFallbackNumber(
    days: Int,
    palette: WidgetPalettePair,
    fontDelta: Int,
    modifier: GlanceModifier,
) {
    Column(modifier = modifier) {
        Spacer(GlanceModifier.defaultWeight())
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = days.coerceAtLeast(0).toString(),
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = (27f + fontDelta).coerceAtLeast(22f).sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.width(3.dp))
            Text(
                text = "天",
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = (12f + fontDelta).coerceAtLeast(10f).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = "距开学",
            style = TextStyle(
                color = palette.textSecondary,
                fontSize = (10.5f + fontDelta).coerceAtLeast(9f).sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        Spacer(GlanceModifier.defaultWeight())
    }
}

internal fun focusStatusLabel(
    state: FocusWidgetState,
    hasTomorrowClasses: Boolean,
): String = when (state) {
    FocusWidgetState.IN_PROGRESS -> "进行中"
    FocusWidgetState.UPCOMING -> "下一节"
    // 精简版：自动切明日时显式提示「明日首节」；已结课顶栏留空避免与内卡文案重复。
    FocusWidgetState.TODAY_FINISHED -> if (hasTomorrowClasses) "明日首节" else "已上完"
    FocusWidgetState.TODAY_EMPTY -> "今日无课"
    FocusWidgetState.DAY_OFF -> "放假"
    FocusWidgetState.NOT_STARTED -> "未开学"
    FocusWidgetState.ENDED -> ""
}

internal data class DayOffFallbackCopy(
    val title: String,
    val subtitle: String?,
)

/**
 * 放假空态文案精简：主标题直接使用节日/事件名（取 `·` 等分隔符前的主段并去掉「放假 / 停课 / 调休」尾缀），
 * 仅当调休原因包含「调休」时补副标「调休」；空原因保留克制的「今日休息」。
 */
internal fun resolveDayOffFallbackCopy(swapReason: String?): DayOffFallbackCopy {
    val raw = swapReason?.trim().orEmpty()
    if (raw.isEmpty()) return DayOffFallbackCopy(title = "今日休息", subtitle = null)
    val separators = charArrayOf('·', '•', '|', '/', '，', ',', '；', ';', '：', ':', '—', '-', '（', '(')
    val primary = raw.split(*separators)
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() }
        ?: raw
    var title = primary
    val suffixes = listOf("法定节假日", "放假停课", "节假日", "调休", "放假", "停课", "休息")
    for (suffix in suffixes) {
        if (title.length > suffix.length && title.endsWith(suffix)) {
            title = title.removeSuffix(suffix).trim()
            break
        }
    }
    if (title.isBlank()) title = "今日休息"
    return DayOffFallbackCopy(
        title = title,
        subtitle = if (raw.contains("调休")) "调休" else null,
    )
}

internal fun sectionRangeToNodeText(sectionRange: String): String {
    val trimmed = sectionRange.trim()
    if (trimmed.isEmpty()) return ""
    val normalized = trimmed.split('-').joinToString("-") { part ->
        part.trim().trimStart('0').ifEmpty { "0" }
    }
    return "${normalized}节"
}

private const val FOCUS_TITLE_WIDTH_SAFETY = 0.985f
private const val FOCUS_SINGLE_LINE_MAX_UNITS = 14
private const val FOCUS_TITLE_MAX_ENLARGED_SP = 21f

/**
 * 短课名（≤ 7 个全角字宽）在单行可容纳范围内利用纵向留白自动放大：
 * 4–5 字可到 21sp，6 字约 17.5sp，7 字自动回落到 15sp 避免末字换行；
 * 长课名维持原两行安全字号（14.5 / 13.5sp）。fontDelta 永不超过实测宽度上限。
 */
internal fun nextUpcomingTitleFontSize(
    normalizedName: String,
    availableWidthDp: Float,
    fontDelta: Int,
    compact: Boolean,
): Float {
    val units = visualWidthUnits(normalizedName)
    val safeWidth = (availableWidthDp * FOCUS_TITLE_WIDTH_SAFETY).coerceAtLeast(40f)
    if (units in 1..FOCUS_SINGLE_LINE_MAX_UNITS) {
        val widthCap = safeWidth * 2f / units
        val widthCapHalf = (widthCap * 2f).toInt() / 2f
        if (widthCapHalf >= 12f) {
            val base = minOf(FOCUS_TITLE_MAX_ENLARGED_SP, widthCapHalf)
            return (base + fontDelta)
                .coerceAtMost(widthCapHalf)
                .let { if (compact) it.coerceAtMost(14f) else it }
                .coerceAtLeast(11f)
        }
    }
    val base = if (normalizedName.length <= 10) 14.5f else 13.5f
    return (base + fontDelta)
        .let { if (compact) it.coerceAtMost(14f) else it }
        .coerceAtLeast(11f)
}

internal fun heroTitleFontSize(
    normalizedName: String,
    hasRoom: Boolean,
    availableWidthDp: Float,
    fontDelta: Int,
    compact: Boolean,
): Float {
    val len = normalizedName.length
    val units = visualWidthUnits(normalizedName)
    val safeWidth = (availableWidthDp * FOCUS_TITLE_WIDTH_SAFETY).coerceAtLeast(40f)
    if (units in 1..FOCUS_SINGLE_LINE_MAX_UNITS) {
        val widthCap = safeWidth * 2f / units
        val widthCapHalf = (widthCap * 2f).toInt() / 2f
        if (widthCapHalf >= 12f) {
            val base = minOf(FOCUS_TITLE_MAX_ENLARGED_SP, widthCapHalf)
            return (base + fontDelta)
                .coerceAtMost(widthCapHalf)
                .let { if (compact) it.coerceAtMost(14f) else it }
                .coerceAtLeast(11f)
        }
    }
    val base = when {
        !hasRoom -> if (len <= 8) 16.5f else 15.5f
        len <= 6 -> 16f
        len <= 8 -> 15f
        len <= 11 -> 14f
        else -> 13f
    }
    return (base + fontDelta)
        .let { if (compact) it.coerceAtMost(14f) else it }
        .coerceAtLeast(11f)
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
