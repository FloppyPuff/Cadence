package app.cadence.android.ui.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.linenBentoCardSurface
import app.cadence.android.ui.components.linenObsidianSheenSurface
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.motionAnchor
import app.cadence.android.ui.motion.motionPressScale
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

private val TodaySmallShape = ContinuousRoundedCornerShape(12.dp)

/**
 * 方案 B「时空折叠」主体：
 * - 已结束课程折叠为单行回顾条；
 * - 当前/下节课程膨胀为高对比 Hero 焦点卡（进行中显示进度条与剩余分钟）；
 * - 剩余课程落在真实贯通的时间轴轨上；
 * - 全天完结后切换「今日结案卡 + 明日首节预告」。
 */
@Composable
internal fun TodayChronosBody(
    pageDate: LocalDate,
    dayRelation: TodayDayRelation,
    uiCourses: List<TodayCourseUi>,
    nowTime: LocalTime,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    tomorrowDate: LocalDate,
    tomorrowCourses: List<TodayCourseUi>,
    onOpenCourseDetail: (CourseConflictGroup, String) -> Unit,
    onRequestCourseMenu: (CourseConflictGroup, String, String) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val isToday = dayRelation == TodayDayRelation.TODAY
    val resolvedPhases = remember(uiCourses, dayRelation, nowTime) {
        uiCourses.map { it.phaseFor(if (isToday) nowTime else null, dayRelation) }
    }
    val doneCourses = uiCourses.filterIndexed { index, _ ->
        resolvedPhases[index] == TodayCoursePhase.DONE
    }
    val ongoingCourse = uiCourses.firstOrNull { course ->
        isToday && course.phaseFor(nowTime, TodayDayRelation.TODAY) == TodayCoursePhase.ONGOING
    }
    val upcomingCourses = uiCourses.filterIndexed { index, _ ->
        resolvedPhases[index] == TodayCoursePhase.UPCOMING
    }
    val allDone = uiCourses.isNotEmpty() && doneCourses.size == uiCourses.size
    val totalPeriods = remember(uiCourses) { uiCourses.sumOf { it.periods } }

    val openDetail: (TodayCourseUi) -> Unit = remember(onOpenCourseDetail, sourceTag, haptics) {
        { course ->
            haptics.click()
            onOpenCourseDetail(
                CourseConflictGroup(
                    primary = course.item,
                    allItems = listOf(course.item),
                    spanStartNode = course.startNode,
                    spanEndNode = course.endNode,
                ),
                sourceTag,
            )
        }
    }
    val requestMenu: (TodayCourseUi) -> Unit = remember(onRequestCourseMenu, sourceTag) {
        { course ->
            onRequestCourseMenu(
                CourseConflictGroup(
                    primary = course.item,
                    allItems = listOf(course.item),
                    spanStartNode = course.startNode,
                    spanEndNode = course.endNode,
                ),
                sourceTag,
                course.anchorKey(sourceTag),
            )
        }
    }

    if (allDone) {
        TodayChronosAllDone(
            pageDate = pageDate,
            isToday = isToday,
            courses = uiCourses,
            totalPeriods = totalPeriods,
            sourceTag = sourceTag,
            viewportClipProvider = viewportClipProvider,
            tomorrowDate = tomorrowDate,
            tomorrowCourses = tomorrowCourses,
            onOpenCourseDetail = onOpenCourseDetail,
            onRequestMenu = requestMenu,
            onJumpToDate = onJumpToDate,
        )
        return
    }

    val heroCourse = ongoingCourse ?: upcomingCourses.firstOrNull()
    val heroIsOngoing = ongoingCourse != null
    val remainingCourses = if (heroIsOngoing) upcomingCourses else upcomingCourses.drop(1)

    if (doneCourses.isNotEmpty()) {
        TodayChronosPastCollapsed(
            pageDate = pageDate,
            doneCourses = doneCourses,
            sourceTag = sourceTag,
            viewportClipProvider = viewportClipProvider,
            reducedMotion = reducedMotion,
            onOpenDetail = openDetail,
            onRequestMenu = requestMenu,
        )
        Spacer(Modifier.height(14.dp))
    }

    if (heroCourse != null) {
        TodayChronosHero(
            course = heroCourse,
            isOngoing = heroIsOngoing,
            isToday = isToday,
            nowTime = nowTime,
            sourceTag = sourceTag,
            viewportClipProvider = viewportClipProvider,
            onClick = { openDetail(heroCourse) },
            onLongClick = { requestMenu(heroCourse) },
        )
    }

    if (remainingCourses.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (isToday) "稍后课程" else "其余时段",
            color = colors.secondary,
            style = LinenCobaltTypography.rowSub.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(start = 2.dp, bottom = 10.dp),
        )
        TodayChronosRail(
            courses = remainingCourses,
            sourceTag = sourceTag,
            viewportClipProvider = viewportClipProvider,
            onOpenDetail = openDetail,
            onRequestMenu = requestMenu,
        )
    }
}

@Composable
private fun TodayChronosPastCollapsed(
    pageDate: LocalDate,
    doneCourses: List<TodayCourseUi>,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    reducedMotion: Boolean,
    onOpenDetail: (TodayCourseUi) -> Unit,
    onRequestMenu: (TodayCourseUi) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = reducedMotion
    var expanded by remember(pageDate) { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.angleSpec(CadenceMotion.Spatial.Surface, effectiveSpeed)
        },
        label = "chronosPastChevron",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .linenBentoCardSurface(
                shape = TodayCourseShape,
                elevation = 12.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .linenPressScale(interaction, pressedScale = 0.99f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                ) {
                    haptics.tick()
                    expanded = !expanded
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(colors.well, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CadenceLineIcons.Check,
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.size(11.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "已完成 ${doneCourses.size} 个时段",
                color = colors.secondary,
                style = LinenCobaltTypography.rowSub.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = CadenceLineIcons.ChevronDown,
                contentDescription = if (expanded) "收起已完成课程" else "展开已完成课程",
                tint = colors.tertiary,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (motionOff) {
                EnterTransition.None
            } else {
                expandVertically(
                    CadenceMotion.spatialSpecIntSize(CadenceMotion.Spatial.Surface, effectiveSpeed),
                ) + fadeIn(
                    CadenceMotion.Effects.enterSpec(
                        preset = effectiveSpeed,
                        spatial = CadenceMotion.Spatial.Surface,
                        ratio = 0.40f,
                        delayMillis = 50,
                    ),
                )
            },
            exit = if (motionOff) {
                ExitTransition.None
            } else {
                shrinkVertically(
                    CadenceMotion.spatialSpecIntSize(CadenceMotion.Spatial.ContainerExit, effectiveSpeed),
                ) + fadeOut(
                    CadenceMotion.Effects.exitSpec(
                        preset = effectiveSpeed,
                        spatial = CadenceMotion.Spatial.ContainerExit,
                        ratio = 0.35f,
                    ),
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
            ) {
                doneCourses.forEach { course ->
                    val rowInteraction = remember(course.courseId, course.startNode) {
                        MutableInteractionSource()
                    }
                    val anchorKey = course.anchorKey(sourceTag)
                    val isMenuFocused = LocalActiveContextMenuAnchorKey.current == anchorKey
                    val courseAccent = remember(course.item.course.colorHex, colors.isDark) {
                        LinenCoursePalette.resolveCardStyle(
                            colorHex = course.item.course.colorHex,
                            isDark = colors.isDark,
                            cardAlpha = 1f,
                        ).accentBar
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .motionAnchor(
                                key = anchorKey,
                                cornerRadiusDp = LinenCobaltRadius.card.value,
                                surfaceColor = colors.card,
                                accentColor = Color.Transparent,
                                viewportClipProvider = viewportClipProvider,
                                respectBottomOccludingBar = true,
                            )
                            .motionPressScale(suppressPressed = isMenuFocused)
                            .combinedClickable(
                                interactionSource = rowInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = { onOpenDetail(course) },
                                onLongClick = { onRequestMenu(course) },
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(courseAccent, CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = course.timeRangeText ?: "--:--",
                            color = colors.secondary,
                            style = LinenCobaltTypography.monoSmall.copy(fontSize = 11.5.sp),
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = course.name,
                            color = colors.ink,
                            style = LinenCobaltTypography.rowSub.copy(fontSize = 13.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (course.room.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = course.room,
                                color = colors.secondary,
                                style = LinenCobaltTypography.caption,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayChronosHero(
    course: TodayCourseUi,
    isOngoing: Boolean,
    isToday: Boolean,
    nowTime: LocalTime,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val anchorKey = course.anchorKey(sourceTag)
    val isMenuFocused = LocalActiveContextMenuAnchorKey.current == anchorKey
    // 浅色保持曜石黑高反差核心锚点；暗色改为低眩光高一阶深炭灰 + 课程主题色微光与细描边
    val isDark = colors.isDark
    val bg = if (!isDark) colors.obsidian else colors.elevatedIslandTop
    val fg = if (!isDark) Color.White else colors.ink
    val mutedFg = if (!isDark) Color.White.copy(alpha = 0.75f) else colors.secondary
    val timeFg = if (!isDark) Color.White.copy(alpha = 0.86f) else colors.secondary
    val footerFg = if (!isDark) Color.White.copy(alpha = 0.70f) else colors.secondary
    val statusPillBg = if (!isDark) fg.copy(alpha = 0.16f) else colors.card
    val roomPillBg = if (!isDark) fg.copy(alpha = 0.18f) else colors.card
    val progressTrackBg = if (!isDark) fg.copy(alpha = 0.20f) else colors.card
    val footerDividerColor = if (!isDark) fg.copy(alpha = 0.16f) else colors.borderControl
    val courseAccent = remember(course.item.course.colorHex, isDark) {
        LinenCoursePalette.resolveCardStyle(
            colorHex = course.item.course.colorHex,
            isDark = isDark,
            cardAlpha = 1f,
        ).accentBar
    }
    val badgeText = when {
        isOngoing -> "进行中 · 剩 ${course.minutesUntilEnd(nowTime)} 分钟"
        !isToday -> "当日首节"
        else -> "下一节 · ${formatTodayCountdown(course.minutesUntilStart(nowTime))}后"
    }
    val progress = if (isOngoing) course.progress(nowTime) else 0f
    val surfaceModifier = if (!isDark) {
        Modifier.linenObsidianSheenSurface(
            shape = TodayHeroShape,
            backgroundColor = bg,
            elevation = 14.dp,
        )
    } else {
        Modifier
            .clip(TodayHeroShape)
            .drawBehind {
                // 零描边炭灰底 + 约 3.5% 极轻顶部柔光；左侧 4dp 课程色竖条与课程卡/详情页语言闭环
                drawRect(color = colors.elevatedIslandTop)
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.White.copy(alpha = 0.035f),
                            0.65f to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height,
                    ),
                )
                val barWidth = 4.dp.toPx()
                val barLeft = 10.dp.toPx()
                val barTop = 18.dp.toPx()
                val barBottom = (size.height - 18.dp.toPx()).coerceAtLeast(barTop)
                if (barBottom > barTop) {
                    drawRoundRect(
                        color = courseAccent,
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barWidth, barBottom - barTop),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .motionAnchor(
                key = anchorKey,
                cornerRadiusDp = 26f,
                surfaceColor = bg,
                accentColor = Color.Transparent,
                viewportClipProvider = viewportClipProvider,
                respectBottomOccludingBar = true,
            )
            .motionPressScale(suppressPressed = isMenuFocused)
            .then(surfaceModifier)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(
                start = if (isDark) 24.dp else 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = 20.dp,
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusPillBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .background(courseAccent, CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = badgeText,
                    color = fg,
                    style = LinenCobaltTypography.caption.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = course.sectionShort,
                color = mutedFg,
                style = LinenCobaltTypography.monoSmall.copy(fontSize = 11.sp),
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = course.name,
            color = fg,
            style = LinenCobaltTypography.sectionHead.copy(
                fontSize = 21.sp,
                lineHeight = 28.sp,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .clip(TodaySmallShape)
                    .background(roomPillBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = CadenceLineIcons.LocationPin,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = course.room.ifBlank { "地点待定" },
                    color = fg,
                    style = LinenCobaltTypography.action.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = course.timeRangeText ?: "--:--",
                color = timeFg,
                style = LinenCobaltTypography.monoSmall.copy(fontSize = 12.sp),
                maxLines = 1,
            )
        }

        if (isOngoing) {
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(progressTrackBg)
                    .drawBehind {
                        val fillW = (size.width * progress.coerceIn(0f, 1f)).coerceAtLeast(0f)
                        if (fillW > 0.5f) {
                            val r = size.height / 2f
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        courseAccent.copy(alpha = 0.36f),
                                        courseAccent,
                                    ),
                                    startX = 0f,
                                    endX = fillW,
                                ),
                                topLeft = Offset.Zero,
                                size = Size(fillW, size.height),
                                cornerRadius = CornerRadius(r, r),
                            )
                            val capW = 3.dp.toPx().coerceAtMost(fillW)
                            drawRoundRect(
                                color = courseAccent,
                                topLeft = Offset((fillW - capW).coerceAtLeast(0f), 0f),
                                size = Size(capW, size.height),
                                cornerRadius = CornerRadius(r, r),
                            )
                        }
                    },
            )
            Spacer(Modifier.height(6.dp))
            Row {
                Text(
                    text = "已进行 ${(progress * 100f).roundToInt()}%",
                    color = mutedFg,
                    style = LinenCobaltTypography.monoSmall.copy(fontSize = 10.sp),
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = course.teacher.ifBlank { "—" },
                    color = mutedFg,
                    style = LinenCobaltTypography.caption.copy(fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.65.dp)
                    .background(footerDividerColor),
            )
            Spacer(Modifier.height(10.dp))
            Row {
                Text(
                    text = "授课教师：${course.teacher.ifBlank { "—" }}",
                    color = footerFg,
                    style = LinenCobaltTypography.caption.copy(fontSize = 11.sp),
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (course.isLab) "实验课" else "理论课",
                    color = footerFg,
                    style = LinenCobaltTypography.caption.copy(fontSize = 11.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TodayChronosRail(
    courses: List<TodayCourseUi>,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    onOpenDetail: (TodayCourseUi) -> Unit,
    onRequestMenu: (TodayCourseUi) -> Unit,
) {
    val colors = LocalLinenColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        courses.forEachIndexed { index, course ->
            val isLast = index == courses.lastIndex
            val courseAccent = remember(course.item.course.colorHex, colors.isDark) {
                LinenCoursePalette.resolveCardStyle(
                    colorHex = course.item.course.colorHex,
                    isDark = colors.isDark,
                    cardAlpha = 1f,
                ).accentBar
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (!isLast) {
                            val x = 12.dp.toPx()
                            val spacingPx = 12.dp.toPx()
                            val nodeCenterY = 24.dp.toPx()
                            // 逐项连接至下一节点中心，最后一项不画线，彻底消除轴尾悬空线
                            drawLine(
                                color = colors.borderControl,
                                start = Offset(x, nodeCenterY),
                                end = Offset(x, size.height + spacingPx + nodeCenterY),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .width(24.dp)
                        .height(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(colors.paper, CircleShape)
                            .border(1.5.dp, courseAccent, CircleShape),
                    )
                }
                TodayChronosRailCard(
                    course = course,
                    sourceTag = sourceTag,
                    viewportClipProvider = viewportClipProvider,
                    onOpenDetail = onOpenDetail,
                    onLongClick = { onRequestMenu(course) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TodayChronosRailCard(
    course: TodayCourseUi,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    onOpenDetail: (TodayCourseUi) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val anchorKey = course.anchorKey(sourceTag)
    val isMenuFocused = LocalActiveContextMenuAnchorKey.current == anchorKey
    Column(
        modifier = modifier
            .motionAnchor(
                key = anchorKey,
                cornerRadiusDp = 20f,
                surfaceColor = colors.card,
                accentColor = Color.Transparent,
                viewportClipProvider = viewportClipProvider,
                respectBottomOccludingBar = true,
            )
            .motionPressScale(suppressPressed = isMenuFocused)
            .linenBentoCardSurface(
                shape = TodayCourseShape,
                elevation = 12.dp,
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = { onOpenDetail(course) },
                onLongClick = onLongClick,
            )
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = course.name,
                color = colors.ink,
                style = LinenCobaltTypography.cardTitle.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = course.timeRangeText ?: "--:--",
                color = colors.tertiary,
                style = LinenCobaltTypography.monoSmall.copy(fontSize = 10.5.sp),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = listOfNotNull(
                    course.room.takeIf { it.isNotBlank() },
                    course.teacher.takeIf { it.isNotBlank() },
                ).joinToString(" · ").ifBlank { "地点与教师待补充" },
                color = colors.secondary,
                style = LinenCobaltTypography.rowSub.copy(fontSize = 11.5.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = course.sectionLabel,
                color = colors.tertiary,
                style = LinenCobaltTypography.monoSmall.copy(fontSize = 10.5.sp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TodayChronosAllDone(
    pageDate: LocalDate,
    isToday: Boolean,
    courses: List<TodayCourseUi>,
    totalPeriods: Int,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    tomorrowDate: LocalDate,
    tomorrowCourses: List<TodayCourseUi>,
    onOpenCourseDetail: (CourseConflictGroup, String) -> Unit,
    onRequestMenu: (TodayCourseUi) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val motionOff = reducedMotion
    var reviewExpanded by remember(pageDate) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (reviewExpanded) 180f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.angleSpec(CadenceMotion.Spatial.Surface, effectiveSpeed)
        },
        label = "chronosReviewChevron",
    )
    val reviewInteraction = remember { MutableInteractionSource() }
    val openDetail: (TodayCourseUi) -> Unit = remember(onOpenCourseDetail, sourceTag, haptics) {
        { course ->
            haptics.click()
            onOpenCourseDetail(
                CourseConflictGroup(
                    primary = course.item,
                    allItems = listOf(course.item),
                    spanStartNode = course.startNode,
                    spanEndNode = course.endNode,
                ),
                sourceTag,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .linenBentoCardSurface(
                shape = TodayBentoShape,
                elevation = 14.dp,
            )
            .padding(20.dp),
    ) {
        Text(
            text = if (isToday) {
                "今日 ${courses.size} 个时段已全部完成"
            } else {
                "当日 ${courses.size} 个时段已全部完成"
            },
            color = colors.ink,
            style = LinenCobaltTypography.sectionHead.copy(fontSize = 20.sp, lineHeight = 27.sp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "累计 $totalPeriods 课时",
            color = colors.secondary,
            style = LinenCobaltTypography.rowSub,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .linenPressScale(reviewInteraction, pressedScale = 0.99f)
                .clip(TodaySmallShape)
                .clickable(
                    interactionSource = reviewInteraction,
                    indication = null,
                    role = Role.Button,
                ) {
                    haptics.tick()
                    reviewExpanded = !reviewExpanded
                }
                .background(colors.well, TodaySmallShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (reviewExpanded) "收起课程回顾" else "展开课程回顾",
                color = colors.ink,
                style = LinenCobaltTypography.rowSub,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = CadenceLineIcons.ChevronDown,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }
        AnimatedVisibility(
            visible = reviewExpanded,
            enter = if (motionOff) {
                EnterTransition.None
            } else {
                expandVertically(
                    CadenceMotion.spatialSpecIntSize(CadenceMotion.Spatial.Surface, effectiveSpeed),
                ) + fadeIn(
                    CadenceMotion.Effects.enterSpec(
                        preset = effectiveSpeed,
                        spatial = CadenceMotion.Spatial.Surface,
                        ratio = 0.40f,
                        delayMillis = 50,
                    ),
                )
            },
            exit = if (motionOff) {
                ExitTransition.None
            } else {
                shrinkVertically(
                    CadenceMotion.spatialSpecIntSize(CadenceMotion.Spatial.ContainerExit, effectiveSpeed),
                ) + fadeOut(
                    CadenceMotion.Effects.exitSpec(
                        preset = effectiveSpeed,
                        spatial = CadenceMotion.Spatial.ContainerExit,
                        ratio = 0.35f,
                    ),
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
            ) {
                courses.forEach { course ->
                    val rowInteraction = remember(course.courseId, course.startNode) {
                        MutableInteractionSource()
                    }
                    val anchorKey = course.anchorKey(sourceTag)
                    val isMenuFocused = LocalActiveContextMenuAnchorKey.current == anchorKey
                    val courseAccent = remember(course.item.course.colorHex, colors.isDark) {
                        LinenCoursePalette.resolveCardStyle(
                            colorHex = course.item.course.colorHex,
                            isDark = colors.isDark,
                            cardAlpha = 1f,
                        ).accentBar
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .motionAnchor(
                                key = anchorKey,
                                cornerRadiusDp = LinenCobaltRadius.card.value,
                                surfaceColor = colors.card,
                                accentColor = Color.Transparent,
                                viewportClipProvider = viewportClipProvider,
                                respectBottomOccludingBar = true,
                            )
                            .motionPressScale(suppressPressed = isMenuFocused)
                            .combinedClickable(
                                interactionSource = rowInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = { openDetail(course) },
                                onLongClick = { onRequestMenu(course) },
                            )
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(courseAccent, CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = course.timeRangeText ?: "--:--",
                            color = colors.secondary,
                            style = LinenCobaltTypography.monoSmall.copy(fontSize = 11.5.sp),
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = course.name,
                            color = colors.ink,
                            style = LinenCobaltTypography.rowSub.copy(fontSize = 13.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (course.room.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = course.room,
                                color = colors.secondary,
                                style = LinenCobaltTypography.caption,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    if (isToday && tomorrowCourses.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        TodayNextClassPreviewSection(
            label = "明日预告",
            date = tomorrowDate,
            firstCourse = tomorrowCourses.first(),
            courseCount = tomorrowCourses.size,
            onJumpToDate = onJumpToDate,
        )
    }
}
