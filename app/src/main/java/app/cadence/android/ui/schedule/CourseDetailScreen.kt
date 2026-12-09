package app.cadence.android.ui.schedule

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenPrimaryButtonStyle
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.ContainerMotionTokens
import app.cadence.android.ui.motion.LocalContainerFlightProgress
import app.cadence.android.ui.motion.LocalContainerHandlesBack
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LocalLinenColors

/**
 * 同窗口全屏课程详情页（承接课表 7 列窄卡片 & 今日时间轴卡片的原位共享容器展开与 2D 预测性返回）：
 * - 完整保留冲突课程分段切换、课程标题与本周/非本周标签、分组信息卡及删除/编辑操作；
 * - 实时监听 [allCourses]，在双层栈进入编辑页保存返回后即刻刷新最新内容；
 * - 若原课程被删除或经编辑修改了星期/节次导致原槽位漂移，主动触发 [onAnchorInvalidated] 安全降级为原位微缩淡出。
 */
@Composable
fun CourseDetailScreen(
    initialGroup: CourseConflictGroup,
    allCourses: List<CourseWithNodes>,
    timeSlots: List<TimeSlotEntity>,
    onBack: () -> Unit,
    onEditCourse: (Long) -> Unit,
    onRequestDelete: (DayCourseItem) -> Unit,
    onAnchorInvalidated: () -> Unit,
) {
    if (!LocalContainerHandlesBack.current) {
        BackHandler(onBack = onBack)
    }

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scrollState = rememberScrollState()
    // 容器变形进度读取器：底部操作栏独立进退（迟到入场 / 抢跑离场），绘制期读取零重组
    val containerFlight = LocalContainerFlightProgress.current

    // 实时同步最新课程与时段数据（从编辑页保存返回详情页时零延迟更新）
    val liveItems = remember(initialGroup, allCourses) {
        val byCourseId = allCourses.associateBy { it.course.id }
        initialGroup.allItems.mapNotNull { orig ->
            val liveCourse = byCourseId[orig.course.id] ?: return@mapNotNull null
            val liveNode = liveCourse.nodes.firstOrNull { it.id == orig.node.id }
                ?: liveCourse.nodes.firstOrNull {
                    it.dayOfWeek == orig.node.dayOfWeek && it.startNode == orig.node.startNode
                }
                ?: return@mapNotNull null
            orig.copy(course = liveCourse.course, node = liveNode)
        }
    }

    // 校验原锚点槽位（主卡片的 courseId + dayOfWeek + startNode）是否依然存在，失效则通知容器降级
    val primaryOrig = initialGroup.primary
    val anchorStillExists = remember(primaryOrig, allCourses) {
        val liveCourse = allCourses.firstOrNull { it.course.id == primaryOrig.course.id }
        liveCourse?.nodes?.any { node ->
            node.dayOfWeek == primaryOrig.node.dayOfWeek && node.startNode == primaryOrig.node.startNode
        } == true
    }
    LaunchedEffect(anchorStillExists) {
        if (!anchorStillExists) {
            onAnchorInvalidated()
        }
    }

    val displayItems = if (liveItems.isNotEmpty()) liveItems else initialGroup.allItems
    var selectedIdx by remember(initialGroup) { mutableIntStateOf(0) }
    val safeIndex = selectedIdx.coerceIn(0, (displayItems.size - 1).coerceAtLeast(0))
    val activeItem = displayItems[safeIndex]

    val visualStyle = remember(activeItem.course.colorHex, activeItem.isCurrentWeek, colors.isDark) {
        if (activeItem.isCurrentWeek) {
            LinenCoursePalette.resolveCardStyle(activeItem.course.colorHex, colors.isDark)
        } else {
            LinenCoursePalette.resolveNonCurrentWeekStyle(colors)
        }
    }

    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }
    val startClock = slotMap[activeItem.startNode]?.startTime
    val endClock = slotMap[activeItem.endNode]?.endTime
    val nodeRangeText = if (activeItem.startNode == activeItem.endNode) {
        "第 ${activeItem.startNode} 节"
    } else {
        "第 ${activeItem.startNode}-${activeItem.endNode} 节"
    }
    val timeDetailText = buildString {
        append(WeekRangeFormatter.dayOfWeekFullLabel(activeItem.node.dayOfWeek))
        append(" · ")
        append(nodeRangeText)
        if (startClock != null && endClock != null) {
            append(" ($startClock–$endClock)")
        }
    }

    // 柔和的课程主题色顶部微氛围渐变（浅色 9% / 深色 15% 过渡至纯纸色）
    val atmosphereBrush = remember(visualStyle.accentBar, colors.paper, colors.isDark) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to visualStyle.accentBar.copy(alpha = if (colors.isDark) 0.15f else 0.09f),
                0.55f to visualStyle.accentBar.copy(alpha = if (colors.isDark) 0.04f else 0.025f),
                1.0f to Color.Transparent,
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        // 顶部柔和主题色氛围层
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(atmosphereBrush),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // 统一极简顶栏（返回圆钮 + 标题 + 本周/非本周状态胶囊）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = LinenCobaltSpacing.margin, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinenBackButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "课程详情",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead,
                    modifier = Modifier.weight(1f),
                )
                LinenPill(
                    text = if (activeItem.isCurrentWeek) "本周" else "非本周",
                    tone = if (activeItem.isCurrentWeek) LinenPillTone.COBALT else LinenPillTone.NEUTRAL,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .linenEdgeArrivalHaptics(scrollState)
                    .verticalScroll(scrollState)
                    .padding(horizontal = LinenCobaltSpacing.margin, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    // 冲突课程分段切换器
                    if (displayItems.size > 1) {
                        val isSameCourseMultiSlot = remember(displayItems) {
                            displayItems.map { it.course.id }.distinct().size == 1
                        }
                        Text(
                            text = if (isSameCourseMultiSlot) {
                                "该课程在此位置有 ${displayItems.size} 个不同周次安排"
                            } else {
                                "该时段有 ${displayItems.size} 门冲突课程"
                            },
                            color = colors.secondary,
                            style = LinenCobaltTypography.caption,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        val tabLabels = remember(displayItems, isSameCourseMultiSlot) {
                            if (isSameCourseMultiSlot) {
                                displayItems.map { item ->
                                    WeekRangeFormatter.format(item.node.weeks).take(8)
                                }
                            } else {
                                displayItems.mapIndexed { idx, item ->
                                    val shortName = item.course.name.take(5)
                                    if (displayItems.size <= 3) shortName else "${idx + 1}.$shortName"
                                }
                            }
                        }
                        LinenSegmentedPillRow(
                            options = tabLabels,
                            selectedIndex = safeIndex,
                            onSelect = { selectedIdx = it },
                        )
                        Spacer(Modifier.height(18.dp))
                    }

                    // 课程主题色竖条 + 标题区
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(26.dp)
                                .background(visualStyle.accentBar, CircleShape),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = activeItem.course.name,
                            color = colors.ink,
                            style = LinenCobaltTypography.largeTitle.copy(
                                fontSize = 24.sp,
                                lineHeight = 30.sp,
                            ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // 课程核心信息分组卡片（统一 1.75dp 线性图标 + 30dp 圆角托槽）
                    LinenGroupedCard {
                        DetailInfoRow(
                            icon = CadenceLineIcons.Clock,
                            label = "时间",
                            value = timeDetailText,
                        )
                        LinenInsetDivider()
                        DetailInfoRow(
                            icon = CadenceLineIcons.CalendarGrid,
                            label = "周次",
                            value = WeekRangeFormatter.format(activeItem.node.weeks),
                        )
                        if (activeItem.node.room.isNotBlank()) {
                            LinenInsetDivider()
                            DetailInfoRow(
                                icon = CadenceLineIcons.LocationPin,
                                label = "教室",
                                value = activeItem.node.room,
                            )
                        }
                        if (activeItem.node.teacher.isNotBlank()) {
                            LinenInsetDivider()
                            DetailInfoRow(
                                icon = CadenceLineIcons.Person,
                                label = "教师",
                                value = CourseCardFormatter.formatTeachers(activeItem.node.teacher),
                            )
                        }
                        activeItem.course.credit?.let { credit ->
                            LinenInsetDivider()
                            DetailInfoRow(
                                icon = Icons.Outlined.School,
                                label = "学分",
                                value = if (credit % 1f == 0f) "${credit.toInt()} 学分" else "$credit 学分",
                            )
                        }
                        if (activeItem.course.note.isNotBlank()) {
                            LinenInsetDivider()
                            DetailInfoRow(
                                icon = CadenceLineIcons.Note,
                                label = "备注",
                                value = activeItem.course.note,
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    // 极简无脏阴影全圆角胶囊操作区（删除 + 编辑课程，零繁琐动线）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val footerProgress = if (containerFlight == null) {
                                    // 无容器转场 / OFF 档直达：恒定完整显示
                                    1f
                                } else {
                                    ContainerMotionTokens.computeFooterProgress(
                                        progress = containerFlight.progress(),
                                        predictiveProgress = containerFlight.predictiveProgress(),
                                        isPredictiveCommitClosing = containerFlight.isPredictiveCommitClosing(),
                                    )
                                }
                                alpha = footerProgress
                                translationY = (1f - footerProgress) * 12.dp.toPx()
                            },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 危险胶囊按钮（纯净极浅樱粉底、无边无影、全圆角 44dp）
                        JellyInteractive(
                            spec = JellyTouchSpec.WideButton,
                            shape = CircleShape,
                            luminousOverlayColor = colors.surfaceLuminousOverlay,
                            luminousRimColor = colors.surfaceLuminousRim,
                            onClick = {
                                haptics.reject()
                                onRequestDelete(activeItem)
                            },
                            modifier = Modifier
                                .weight(0.38f)
                                .defaultMinSize(minHeight = 44.dp),
                            surfaceModifier = Modifier
                                .clip(CircleShape)
                                .background(colors.dangerBtnBg),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            hapticOnPress = true,
                            hapticOnClick = false,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = CadenceLineIcons.Trash,
                                    contentDescription = null,
                                    tint = colors.dangerBtnFg,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "删除",
                                    color = colors.dangerBtnFg,
                                    style = LinenCobaltTypography.action.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }

                        // 主色胶囊按钮（44dp 全圆角胶囊，直接推入双层编辑页）
                        LinenPrimaryButton(
                            text = "编辑课程",
                            leadingIcon = CadenceLineIcons.Edit,
                            style = LinenPrimaryButtonStyle.PILL,
                            onClick = { onEditCourse(activeItem.course.id) },
                            modifier = Modifier.weight(0.62f),
                        )
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(36.dp))
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val colors = LocalLinenColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(LinenCobaltSpacing.iconSlot)
                .background(colors.well, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(17.5.dp),
            )
        }
        Spacer(Modifier.width(LinenCobaltSpacing.iconTextGap))
        Text(
            text = label,
            color = colors.secondary,
            style = LinenCobaltTypography.rowSub,
            modifier = Modifier.width(42.dp),
        )
        Text(
            text = value,
            color = colors.ink,
            style = LinenCobaltTypography.body,
            modifier = Modifier.weight(1f),
        )
    }
}
