package app.cadence.android.ui.schedule

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.domain.util.CourseNoteFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenPrimaryButtonTone
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.linenBentoCardSurface
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.ContainerMotionTokens
import app.cadence.android.ui.motion.LocalContainerFlightProgress
import app.cadence.android.ui.motion.LocalContainerHandlesBack
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LocalLinenColors

/**
 * 同窗口全屏课程详情页（承接课表 7 列窄卡片 & 今日时间轴卡片的原位共享容器展开与 2D 预测性返回）：
 * - 版式收口为「极简顶栏 + Hero 标题与状态胶囊 + 双列时间/教室 Bento 卡 + 周次光谱元数据卡 + 单行底部操作区」；
 * - 课程色经 [LinenCoursePalette] 收敛后用于 Hero 竖条、时间文字、本周胶囊与周次光谱；
 * - 保留冲突课程分段切换、课程标题、周次/教师/学分/备注信息与删除/编辑操作；
 * - 教室支持轻触复制并复用全局 Toast；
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
    onCopyRoom: (String) -> Unit,
    onAnchorInvalidated: () -> Unit,
    totalWeeks: Int = 16,
    currentWeek: Int? = null,
) {
    if (!LocalContainerHandlesBack.current) {
        BackHandler(onBack = onBack)
    }

    val colors = LocalLinenColors.current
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

    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }
    val startClock = slotMap[activeItem.startNode]?.startTime
    val endClock = slotMap[activeItem.endNode]?.endTime
    val nodeRangeText = if (activeItem.startNode == activeItem.endNode) {
        "第 ${activeItem.startNode} 节"
    } else {
        "第 ${activeItem.startNode}–${activeItem.endNode} 节"
    }
    val timeMainText = "${WeekRangeFormatter.dayOfWeekFullLabel(activeItem.node.dayOfWeek)} · $nodeRangeText"
    val timeDetailText = if (startClock != null && endClock != null) {
        "$startClock–$endClock"
    } else {
        null
    }
    val weeksText = remember(activeItem.node.weeks) {
        formatCourseDetailWeeks(activeItem.node.weeks)
    }
    val teacherText = activeItem.node.teacher
        .takeIf { it.isNotBlank() }
        ?.let(CourseCardFormatter::formatTeachers)
    val creditText = activeItem.course.credit?.let { credit ->
        if (credit % 1f == 0f) "${credit.toInt()} 学分" else "$credit 学分"
    }
    // 旧版解析可能把课程性质（实验/实践/上机…）写进备注：展示前统一剥离；
    // 实验课以「课名末尾带实验」判定，非实验课不再出现「实验」备注。
    val actualNote = remember(activeItem.course.note) {
        CourseNoteFormatter.cleanNote(activeItem.course.note)
    }
    val isLabCourse = remember(activeItem.course.name) {
        CourseNoteFormatter.isLabCourseName(activeItem.course.name)
    }
    val shortNote = when {
        isLabCourse -> "实验"
        actualNote.isNotEmpty() && actualNote.length <= 6 -> actualNote
        else -> null
    }
    val roomText = activeItem.node.room.trim()

    // 课程强调色经矿物色盘浅/暗双模收敛，避免直接使用原始 HEX 导致暗色发泥
    val courseStyle = remember(activeItem.course.colorHex, colors.isDark) {
        LinenCoursePalette.resolveCardStyle(
            colorHex = activeItem.course.colorHex,
            isDark = colors.isDark,
            cardAlpha = 1f,
        )
    }
    val accentBarColor = courseStyle.accentBar
    val accentTextColor = remember(accentBarColor, colors.ink, colors.isDark) {
        if (colors.isDark) accentBarColor else lerp(accentBarColor, colors.ink, 0.22f)
    }
    val resolvedTotalWeeks = (
        totalWeeks.takeIf { it > 0 }
            ?: activeItem.node.weeks.maxOrNull()
            ?: 16
        ).coerceAtLeast(1)
    val resolvedCurrentWeek = currentWeek?.takeIf { it in 1..resolvedTotalWeeks }
    val courseWeeks = remember(activeItem.node.weeks, resolvedTotalWeeks) {
        activeItem.node.weeks.asSequence()
            .filter { it in 1..resolvedTotalWeeks }
            .toSet()
    }

    // 顶栏底线仅在内容离开顶部后淡入（6dp 阈值 + 绘制期读值）
    val topDividerThresholdPx = with(LocalDensity.current) { 6.dp.toPx() }
    val showTopDivider by remember(scrollState, topDividerThresholdPx) {
        derivedStateOf { scrollState.value > topDividerThresholdPx }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LinenSecondaryTopBar(
                title = "课程详情",
                onBack = onBack,
                showDivider = showTopDivider,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .linenEdgeArrivalHaptics(scrollState)
                    .verticalScroll(scrollState)
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 14.dp),
                ) {
                    // 冲突课程分段切换器（仅同一时段存在多门课 / 多周次安排时出现）
                    if (displayItems.size > 1) {
                        val isSameCourseMultiSlot = remember(displayItems) {
                            displayItems.map { it.course.id }.distinct().size == 1
                        }
                        val tabLabels = remember(displayItems, isSameCourseMultiSlot) {
                            if (isSameCourseMultiSlot) {
                                displayItems.map { item ->
                                    formatCourseDetailWeeks(item.node.weeks)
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
                        Spacer(Modifier.height(16.dp))
                    }

                    // Hero：主题色竖条 + 课程名 + 低饱和状态/短备注微胶囊
                    CourseDetailHero(
                        title = activeItem.course.name,
                        isCurrentWeek = activeItem.isCurrentWeek,
                        shortNote = shortNote,
                        isLabCourse = isLabCourse,
                        accentBarColor = accentBarColor,
                        accentTextColor = accentTextColor,
                    )

                    Spacer(Modifier.height(24.dp))

                    // 核心信息区 1：双列等高 Bento 卡（左 1.18 时间 / 右 0.82 教室，轻触复制）
                    CourseDualInfoCards(
                        timeMainText = timeMainText,
                        timeDetailText = timeDetailText,
                        roomText = roomText,
                        accentTextColor = accentTextColor,
                        onCopyRoom = onCopyRoom,
                    )

                    Spacer(Modifier.height(12.dp))

                    // 核心信息区 2：单张分组元数据卡（周次 + 周次光谱 + 教师 / 学分 / 备注）
                    CourseMetaCard(
                        weeksText = weeksText,
                        courseWeeks = courseWeeks,
                        totalWeeks = resolvedTotalWeeks,
                        currentWeek = resolvedCurrentWeek,
                        teacherText = teacherText,
                        creditText = creditText,
                        noteText = actualNote,
                        accentColor = accentBarColor,
                        accentTextColor = accentTextColor,
                    )
                }
            }

            // 底部常驻操作区：单行编辑主 CTA + 圆形危险删除按钮；
            // 仅在展开入场做错峰显现，收起/侧滑/提交状态保持 100% 不透明，由宿主 targetContentAlpha 统一淡出
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.paper)
                    .navigationBarsPadding(),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 12.dp, bottom = 10.dp)
                            .graphicsLayer {
                                val footerProgress = if (containerFlight == null) {
                                    1f
                                } else {
                                    val isClosing = containerFlight.isClosing()
                                    val predictive = containerFlight.predictiveProgress()
                                    if (isClosing || predictive > 0.001f) {
                                        // 收起首帧 / 侧滑触发快照录制时底栏必须实色，禁止提前变灰被定格
                                        1f
                                    } else {
                                        ContainerMotionTokens.computeFooterProgress(
                                            progress = containerFlight.progress(),
                                            predictiveProgress = predictive,
                                            isPredictiveCommitClosing = false,
                                            isClosing = false,
                                        )
                                    }
                                }
                                alpha = footerProgress
                                translationY = (1f - footerProgress) * 10.dp.toPx()
                            },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LinenPrimaryButton(
                            text = "编辑课程",
                            leadingIcon = CadenceLineIcons.Edit,
                            tone = LinenPrimaryButtonTone.INK,
                            onClick = { onEditCourse(activeItem.course.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                        )
                        DeleteCourseCircleButton(
                            onClick = { onRequestDelete(activeItem) },
                            modifier = Modifier.size(54.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Hero 标题区：4×24dp 课程强调色竖条 + 24sp 课程名 + 16dp 缩进的状态/短备注微胶囊。 */
@Composable
private fun CourseDetailHero(
    title: String,
    isCurrentWeek: Boolean,
    shortNote: String?,
    isLabCourse: Boolean,
    accentBarColor: Color,
    accentTextColor: Color,
) {
    val colors = LocalLinenColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .padding(vertical = 3.dp)
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentBarColor, CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                color = colors.ink,
                style = LinenCobaltTypography.largeTitle.copy(
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    letterSpacing = (-0.025).sp,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .padding(start = 16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeekStatusPill(
                isCurrentWeek = isCurrentWeek,
                accentBarColor = accentBarColor,
                accentTextColor = accentTextColor,
            )
            if (shortNote != null) {
                MicroTagPill(text = shortNote, isLabCourse = isLabCourse)
            }
        }
    }
}

/** 低饱和无描边状态胶囊：本周有课（课程强调色）/ 本周无课（中性灰）。 */
@Composable
private fun WeekStatusPill(
    isCurrentWeek: Boolean,
    accentBarColor: Color,
    accentTextColor: Color,
) {
    val colors = LocalLinenColors.current
    val bg = if (isCurrentWeek) {
        accentBarColor.copy(alpha = if (colors.isDark) 0.18f else 0.12f)
    } else {
        colors.well
    }
    val fg = if (isCurrentWeek) accentTextColor else colors.secondary
    val dotColor = if (isCurrentWeek) accentBarColor else colors.secondary
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 11.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dotColor, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (isCurrentWeek) "本周有课" else "本周无课",
            color = fg,
            style = LinenCobaltTypography.caption.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
        )
    }
}

/** 短备注微胶囊（备注 ≤ 6 字时展示，实验课使用成功语义色，其余为中性灰）。 */
@Composable
private fun MicroTagPill(
    text: String,
    isLabCourse: Boolean,
) {
    val colors = LocalLinenColors.current
    val bg = if (isLabCourse) {
        colors.success.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
    } else {
        colors.well
    }
    val fg = if (isLabCourse) colors.success else colors.secondary
    Text(
        text = text,
        color = fg,
        style = LinenCobaltTypography.caption.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 11.dp, vertical = 4.dp),
    )
}

/**
 * 核心信息区 1：双列等高 Bento 卡。
 * 左侧 1.18 权重展示上课时间与时钟段，右侧 0.82 权重展示教室与轻触复制提示。
 */
@Composable
private fun CourseDualInfoCards(
    timeMainText: String,
    timeDetailText: String?,
    roomText: String,
    accentTextColor: Color,
    onCopyRoom: (String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val copyInteraction = remember { MutableInteractionSource() }
    val canCopyRoom = roomText.isNotBlank()
    val primaryTextStyle = LinenCobaltTypography.cardTitle.copy(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val secondaryTextLineHeight = 20.sp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1.18f)
                .fillMaxHeight()
                .defaultMinSize(minHeight = 108.dp)
                .linenBentoCardSurface(
                    shape = LinenCobaltRadius.CardShape,
                    elevation = 14.dp,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            DetailLabel(icon = CadenceLineIcons.Clock, text = "上课时间")
            Spacer(Modifier.height(16.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = timeMainText,
                    color = colors.ink,
                    style = primaryTextStyle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (timeDetailText != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = timeDetailText,
                        color = accentTextColor,
                        style = LinenCobaltTypography.countPill.copy(
                            fontSize = 14.sp,
                            lineHeight = secondaryTextLineHeight,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(0.82f)
                .fillMaxHeight()
                .defaultMinSize(minHeight = 108.dp)
                .then(
                    if (canCopyRoom) {
                        Modifier
                            .linenPressScale(copyInteraction, pressedScale = 0.96f)
                            .clickable(
                                interactionSource = copyInteraction,
                                indication = null,
                                role = Role.Button,
                            ) {
                                haptics.tick()
                                onCopyRoom(roomText)
                            }
                    } else {
                        Modifier
                    },
                )
                .linenBentoCardSurface(
                    shape = LinenCobaltRadius.CardShape,
                    elevation = 14.dp,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            DetailLabel(icon = CadenceLineIcons.LocationPin, text = "上课教室")
            Spacer(Modifier.height(16.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (canCopyRoom) roomText else "未填写",
                    color = if (canCopyRoom) colors.ink else colors.tertiary,
                    style = primaryTextStyle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (canCopyRoom) {
                    Spacer(Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.height(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "点击复制",
                            color = colors.tertiary,
                            style = LinenCobaltTypography.rowSub.copy(
                                fontSize = 12.sp,
                                lineHeight = secondaryTextLineHeight,
                            ),
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = CadenceLineIcons.Copy,
                            contentDescription = null,
                            tint = colors.tertiary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 核心信息区 2：单张无横线分组元数据卡（周次光谱 + 其余信息行）。 */
@Composable
private fun CourseMetaCard(
    weeksText: String,
    courseWeeks: Set<Int>,
    totalWeeks: Int,
    currentWeek: Int?,
    teacherText: String?,
    creditText: String?,
    noteText: String,
    accentColor: Color,
    accentTextColor: Color,
) {
    val hasExtraRows = teacherText != null || creditText != null || noteText.isNotBlank()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .linenBentoCardSurface(
                shape = LinenCobaltRadius.CardShape,
                elevation = 14.dp,
            )
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = if (hasExtraRows) 18.dp else 16.dp),
        ) {
            DetailInfoRow(
                icon = CadenceLineIcons.CalendarGrid,
                label = "周次",
                value = weeksText,
            )
            Spacer(Modifier.height(13.dp))
            WeekSpectrumBar(
                totalWeeks = totalWeeks,
                courseWeeks = courseWeeks,
                currentWeek = currentWeek,
                accentColor = accentColor,
                accentTextColor = accentTextColor,
            )
        }
        if (hasExtraRows) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (teacherText != null) {
                    DetailInfoRow(
                        icon = CadenceLineIcons.Person,
                        label = "教师",
                        value = teacherText,
                    )
                }
                if (creditText != null) {
                    DetailInfoRow(
                        icon = CadenceLineIcons.School,
                        label = "学分",
                        value = creditText,
                    )
                }
                if (noteText.isNotBlank()) {
                    DetailInfoRow(
                        icon = CadenceLineIcons.Note,
                        label = "备注",
                        value = noteText,
                        multiline = true,
                    )
                }
            }
        }
    }
}

/** 轻量周次光谱：按学期总周数动态分段，区分未上课 / 已安排 / 当前周，当前周刻度按胶囊中心动态对位。 */
@Composable
private fun WeekSpectrumBar(
    totalWeeks: Int,
    courseWeeks: Set<Int>,
    currentWeek: Int?,
    accentColor: Color,
    accentTextColor: Color,
) {
    val colors = LocalLinenColors.current
    val safeTotalWeeks = totalWeeks.coerceAtLeast(1)
    val activeWeek = currentWeek?.coerceIn(1, safeTotalWeeks)
    val activeTint = accentColor.copy(alpha = if (colors.isDark) 0.42f else 0.34f)
    val trackColor = colors.borderControl
    val dotSpacing = 3.dp
    val minLabelGap = 8.dp
    val edgeTickColor = colors.secondary.copy(alpha = 0.55f)
    val edgeTickStyle = LinenCobaltTypography.chartLabel.copy(
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    )
    val currentTickStyle = edgeTickStyle.copy(fontWeight = FontWeight.Medium)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 26.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            horizontalArrangement = Arrangement.spacedBy(dotSpacing),
        ) {
            for (week in 1..safeTotalWeeks) {
                val isCurrent = activeWeek == week && week in courseWeeks
                val segColor = when {
                    isCurrent -> accentColor
                    week in courseWeeks -> activeTint
                    else -> trackColor
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(segColor),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                if (safeTotalWeeks > 1 || activeWeek == null) {
                    Text(
                        text = "1",
                        color = edgeTickColor,
                        style = edgeTickStyle,
                        maxLines = 1,
                    )
                }
                if (activeWeek != null) {
                    Text(
                        text = "第 $activeWeek 周",
                        color = accentTextColor.copy(alpha = 0.90f),
                        style = currentTickStyle,
                        maxLines = 1,
                    )
                }
                if (safeTotalWeeks > 1) {
                    Text(
                        text = "$safeTotalWeeks",
                        color = edgeTickColor,
                        style = edgeTickStyle,
                        maxLines = 1,
                    )
                }
            },
        ) { measurables, constraints ->
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
            val placeables = measurables.map { it.measure(Constraints()) }
            val height = placeables.maxOfOrNull { it.height } ?: 0
            layout(width, height) {
                when {
                    safeTotalWeeks <= 1 -> {
                        val only = placeables.firstOrNull() ?: return@layout
                        val x = if (activeWeek != null) {
                            (width - only.width).coerceAtLeast(0) / 2f
                        } else {
                            0f
                        }
                        only.place(
                            x = x.roundToInt(),
                            y = ((height - only.height) / 2f).roundToInt().coerceAtLeast(0),
                        )
                    }
                    activeWeek == null -> {
                        val start = placeables[0]
                        val end = placeables[1]
                        start.place(
                            x = 0,
                            y = ((height - start.height) / 2f).roundToInt().coerceAtLeast(0),
                        )
                        end.place(
                            x = (width - end.width).coerceAtLeast(0),
                            y = ((height - end.height) / 2f).roundToInt().coerceAtLeast(0),
                        )
                    }
                    else -> {
                        val start = placeables[0]
                        val current = placeables[1]
                        val end = placeables[2]
                        val gapPx = dotSpacing.toPx()
                        val minLabelGapPx = minLabelGap.toPx()
                        val dotWidth = (
                            (width - gapPx * (safeTotalWeeks - 1)) / safeTotalWeeks
                            ).coerceAtLeast(0f)
                        val centerX = (activeWeek - 1) * (dotWidth + gapPx) + dotWidth / 2f
                        val currentX = (centerX - current.width / 2f)
                            .roundToInt()
                            .coerceIn(0, (width - current.width).coerceAtLeast(0))
                        val centerY = ((height - current.height) / 2f).roundToInt().coerceAtLeast(0)
                        current.place(x = currentX, y = centerY)
                        val showStart = activeWeek > 3 &&
                            start.width + minLabelGapPx <= currentX.toFloat()
                        val showEnd = activeWeek < safeTotalWeeks - 2 &&
                            currentX + current.width + minLabelGapPx <= width - end.width
                        if (showStart) {
                            start.place(
                                x = 0,
                                y = ((height - start.height) / 2f).roundToInt().coerceAtLeast(0),
                            )
                        }
                        if (showEnd) {
                            end.place(
                                x = (width - end.width).coerceAtLeast(0),
                                y = ((height - end.height) / 2f).roundToInt().coerceAtLeast(0),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 小号说明标签：14dp 线性图标 + 6dp 间距 + 12sp 次要文字。 */
@Composable
private fun DetailLabel(
    icon: ImageVector,
    text: String,
) {
    val colors = LocalLinenColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.tertiary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = colors.secondary,
            style = LinenCobaltTypography.caption.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

/** 元数据行：16dp 线性图标 + 10dp 间距 + 14sp 标签 + 右对齐 15sp 值；[multiline] 用于备注。 */
@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    multiline: Boolean = false,
) {
    val colors = LocalLinenColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.tertiary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = colors.secondary,
            style = LinenCobaltTypography.body.copy(
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
            maxLines = 1,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            color = colors.ink,
            style = LinenCobaltTypography.cardTitle.copy(
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            ),
            textAlign = TextAlign.End,
            maxLines = if (multiline) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * 54dp 圆形危险删除按钮：
 * - 深色模式采用与顶栏返回键一致的中性暗灰表面 + 极细低透明危险色描边，避免与粉红课程胶囊撞色；
 * - 图标在暗色下向橘红偏移，浅色保持正红危险语义；背景统一中性化以突出破坏性图标本身。
 */
@Composable
private fun DeleteCourseCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val dangerActionColor = remember(colors.danger, colors.warning, colors.isDark) {
        if (colors.isDark) lerp(colors.danger, colors.warning, 0.36f) else colors.danger
    }
    val surfaceModifier = if (colors.isDark) {
        Modifier
            .clip(CircleShape)
            .background(
                brush = Brush.verticalGradient(
                    listOf(colors.floatingIslandTop, colors.floatingIslandBottom),
                ),
                shape = CircleShape,
            )
            .border(
                width = 1.dp,
                color = dangerActionColor.copy(alpha = 0.34f),
                shape = CircleShape,
            )
    } else {
        Modifier
            .clip(CircleShape)
            .background(colors.floatingIslandTop)
            .border(
                width = 1.dp,
                color = dangerActionColor.copy(alpha = 0.16f),
                shape = CircleShape,
            )
    }
    JellyInteractive(
        spec = JellyTouchSpec.Circular,
        shape = CircleShape,
        luminousOverlayColor = dangerActionColor.copy(alpha = 0.12f),
        luminousRimColor = dangerActionColor.copy(alpha = 0.18f),
        onClick = {
            haptics.reject()
            onClick()
        },
        modifier = modifier,
        surfaceModifier = surfaceModifier,
        hapticOnPress = false,
        hapticOnClick = false,
    ) {
        Icon(
            imageVector = CadenceLineIcons.Trash,
            contentDescription = "删除课程",
            tint = dangerActionColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * 课程详情专用周次格式（不改动共享 [WeekRangeFormatter] 与其他页面/单测）：
 * - 单周：`第 14 周`
 * - 连续周：`第 9–16 周`
 * - 单/双周：`第 12–14 周 · 双周`
 * - 非连续周：`第 2、7–11 周`
 */
private fun formatCourseDetailWeeks(weeks: List<Int>): String {
    val sorted = weeks.asSequence()
        .filter { it > 0 }
        .distinct()
        .sorted()
        .toList()
    if (sorted.isEmpty()) return "未选周次"
    if (sorted.size == 1) return "第 ${sorted.first()} 周"

    var uniformStepTwo = true
    for (i in 1 until sorted.size) {
        if (sorted[i] - sorted[i - 1] != 2) {
            uniformStepTwo = false
            break
        }
    }
    if (uniformStepTwo) {
        val parity = if (sorted.first() % 2 == 1) "单周" else "双周"
        return "第 ${sorted.first()}–${sorted.last()} 周 · $parity"
    }

    val segments = mutableListOf<String>()
    var rangeStart = sorted.first()
    var rangeEnd = rangeStart
    for (i in 1 until sorted.size) {
        val week = sorted[i]
        if (week == rangeEnd + 1) {
            rangeEnd = week
        } else {
            segments.add(formatCourseDetailWeekSegment(rangeStart, rangeEnd))
            rangeStart = week
            rangeEnd = week
        }
    }
    segments.add(formatCourseDetailWeekSegment(rangeStart, rangeEnd))
    return "第 ${segments.joinToString("、")} 周"
}

private fun formatCourseDetailWeekSegment(start: Int, end: Int): String =
    if (start == end) "$start" else "$start–$end"
