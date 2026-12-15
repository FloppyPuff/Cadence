package app.cadence.android.ui.schedule

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.domain.util.CourseNoteFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenFullDivider
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenPrimaryButtonTone
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.ContainerMotionTokens
import app.cadence.android.ui.motion.LocalContainerFlightProgress
import app.cadence.android.ui.motion.LocalContainerHandlesBack
import app.cadence.android.ui.motion.motionPressScale
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion

/**
 * 同窗口全屏课程详情页（承接课表 7 列窄卡片 & 今日时间轴卡片的原位共享容器展开与 2D 预测性返回）：
 * - 版式收口为「极简顶栏 + Hero 标题与状态胶囊 + 58/42 时间/教室信息卡 + 底部常驻操作区」；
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
) {
    if (!LocalContainerHandlesBack.current) {
        BackHandler(onBack = onBack)
    }

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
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
    val weeksText = WeekRangeFormatter.format(activeItem.node.weeks)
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

    // 顶栏底线仅在内容离开顶部后淡入（6dp 阈值 + 绘制期读值，滚动过程零重组）
    val density = LocalDensity.current
    val hairlineThresholdPx = with(density) { 6.dp.roundToPx() }
    val scrolledPastTop by remember(scrollState, hairlineThresholdPx) {
        derivedStateOf { scrollState.value > hairlineThresholdPx }
    }
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val topHairlineAlphaState = animateFloatAsState(
        targetValue = if (scrolledPastTop) 1f else 0f,
        animationSpec = if (scrolledPastTop) {
            CadenceMotion.Effects.enterTween(effectiveSpeed, baseMs = 160)
        } else {
            CadenceMotion.Effects.exitTween(effectiveSpeed, baseMs = 110)
        },
        label = "courseDetailTopHairline",
    )
    val topHairline = colors.hairline

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 极简顶栏：返回键 + 页面标题，右侧留白平衡；顶栏底色始终为纯 paper，滚动后淡入底部细线
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(4f)
                    .drawBehind {
                        drawRect(colors.paper)
                        val lineAlpha = topHairlineAlphaState.value
                        if (lineAlpha > 0.01f) {
                            val lineH = LinenCobaltStroke.hairline.toPx()
                            drawRect(
                                color = topHairline.copy(alpha = topHairline.alpha * lineAlpha),
                                topLeft = Offset(0f, size.height - lineH),
                                size = Size(size.width, lineH),
                            )
                        }
                    }
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinenBackButton(onClick = onBack)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "课程详情",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                    ),
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                // 与返回键等宽留白：标题保持左对齐，右侧刻意留空
                Spacer(Modifier.size(42.dp))
            }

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
                        .fillMaxWidth(),
                ) {
                    // 冲突课程分段切换器（仅同一时段存在多门课 / 多周次安排时出现）
                    if (displayItems.size > 1) {
                        val isSameCourseMultiSlot = remember(displayItems) {
                            displayItems.map { it.course.id }.distinct().size == 1
                        }
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .padding(top = 16.dp),
                        ) {
                            Text(
                                text = if (isSameCourseMultiSlot) {
                                    "该课程在此位置有 ${displayItems.size} 个不同周次安排"
                                } else {
                                    "该时段有 ${displayItems.size} 门冲突课程"
                                },
                                color = colors.secondary,
                                style = LinenCobaltTypography.caption,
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
                        }
                    }

                    // Hero：主题色竖条 + 课程名 + 低饱和状态/短备注微胶囊
                    CourseDetailHero(
                        title = activeItem.course.name,
                        isCurrentWeek = activeItem.isCurrentWeek,
                        shortNote = shortNote,
                    )

                    // 核心信息卡：左 58% 时间 / 右 42% 教室（轻触复制），下接周次、教师、学分与备注行
                    CourseInfoCard(
                        timeMainText = timeMainText,
                        timeDetailText = timeDetailText,
                        roomText = roomText,
                        weeksText = weeksText,
                        teacherText = teacherText,
                        creditText = creditText,
                        noteText = actualNote,
                        onCopyRoom = onCopyRoom,
                    )
                }
            }

            // 底部常驻操作区：主 CTA（编辑课程）+ 无框文字删除；独立进退与容器变形同步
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
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 12.dp, bottom = 10.dp)
                            .graphicsLayer {
                                val footerProgress = if (containerFlight == null) {
                                    1f
                                } else {
                                    ContainerMotionTokens.computeFooterProgress(
                                        progress = containerFlight.progress(),
                                        predictiveProgress = containerFlight.predictiveProgress(),
                                        isPredictiveCommitClosing = containerFlight.isPredictiveCommitClosing(),
                                        isClosing = containerFlight.isClosing(),
                                    )
                                }
                                alpha = footerProgress
                                translationY = (1f - footerProgress) * 10.dp.toPx()
                            },
                    ) {
                        LinenPrimaryButton(
                            text = "编辑课程",
                            leadingIcon = CadenceLineIcons.Edit,
                            tone = LinenPrimaryButtonTone.INK,
                            onClick = { onEditCourse(activeItem.course.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        DeleteCourseCapsuleButton(
                            onClick = { onRequestDelete(activeItem) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/** Hero 标题区：4×22dp 主题色竖条 + 24sp 课程名 + 16dp 缩进的状态/短备注微胶囊。 */
@Composable
private fun CourseDetailHero(
    title: String,
    isCurrentWeek: Boolean,
    shortNote: String?,
) {
    val colors = LocalLinenColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .padding(top = 20.dp, bottom = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(22.dp)
                    .background(colors.lavenderPeak, CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                color = colors.ink,
                style = LinenCobaltTypography.largeTitle.copy(
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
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
            WeekStatusPill(isCurrentWeek = isCurrentWeek)
            if (shortNote != null) {
                MicroTagPill(text = shortNote)
            }
        }
    }
}

/** 低饱和无描边状态胶囊：本周有课（主题色）/ 非本周（中性灰）。 */
@Composable
private fun WeekStatusPill(isCurrentWeek: Boolean) {
    val colors = LocalLinenColors.current
    val bg = if (isCurrentWeek) colors.cobaltSoft else colors.well
    val fg = if (isCurrentWeek) colors.cobalt else colors.secondary
    val dotColor = if (isCurrentWeek) colors.lavenderPeak else colors.secondary
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dotColor, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (isCurrentWeek) "本周有课" else "非本周",
            color = fg,
            style = LinenCobaltTypography.caption.copy(fontSize = 12.sp, lineHeight = 16.sp),
            maxLines = 1,
        )
    }
}

/** 短备注微胶囊（备注 ≤ 6 字时展示，避免与备注行重复占宽）。 */
@Composable
private fun MicroTagPill(text: String) {
    val colors = LocalLinenColors.current
    Text(
        text = text,
        color = colors.secondary,
        style = LinenCobaltTypography.caption.copy(fontSize = 12.sp, lineHeight = 16.sp),
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.well)
            .padding(horizontal = 10.dp, vertical = 3.5.dp),
    )
}

/**
 * 核心信息卡：上区为 58% 时间 / 42% 教室的等比双栏 Bento（中缝 0.65dp 竖细线），
 * 下区为周次、教师、学分与备注的右对齐信息行（左右 20dp 内缩分割线）。
 */
@Composable
private fun CourseInfoCard(
    timeMainText: String,
    timeDetailText: String?,
    roomText: String,
    weeksText: String,
    teacherText: String?,
    creditText: String?,
    noteText: String,
    onCopyRoom: (String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val copyInteraction = remember { MutableInteractionSource() }
    val canCopyRoom = roomText.isNotBlank()

    LinenGroupedCard(modifier = Modifier.padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .drawBehind {
                    val dividerX = size.width * 0.58f
                    val insetY = 20.dp.toPx()
                    val lineW = LinenCobaltStroke.hairline.toPx()
                    drawRect(
                        color = colors.cardDivider,
                        topLeft = Offset(dividerX, insetY),
                        size = Size(lineW, (size.height - insetY * 2f).coerceAtLeast(0f)),
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .padding(start = 20.dp, end = 14.dp, top = 20.dp, bottom = 20.dp),
            ) {
                DetailLabel(icon = CadenceLineIcons.Clock, text = "上课时间")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = timeMainText,
                    color = colors.ink,
                    style = LinenCobaltTypography.cardTitle.copy(fontSize = 16.sp, lineHeight = 22.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (timeDetailText != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = timeDetailText,
                        color = colors.cobalt,
                        style = LinenCobaltTypography.countPill.copy(fontSize = 14.sp, lineHeight = 20.sp),
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .then(
                        if (canCopyRoom) {
                            Modifier
                                .linenPressScale(copyInteraction, pressedScale = 0.985f)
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
                    .padding(start = 16.dp, end = 20.dp, top = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                DetailLabel(icon = CadenceLineIcons.LocationPin, text = "上课教室")
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (canCopyRoom) roomText else "未填写",
                        color = if (canCopyRoom) colors.ink else colors.tertiary,
                        style = LinenCobaltTypography.sectionHead.copy(
                            fontSize = 19.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (canCopyRoom) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "轻触复制",
                            color = colors.tertiary,
                            style = LinenCobaltTypography.caption.copy(fontSize = 11.sp, lineHeight = 14.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        LinenFullDivider(modifier = Modifier.padding(horizontal = 20.dp))

        DetailInfoRow(
            icon = CadenceLineIcons.CalendarGrid,
            label = "周次",
            value = weeksText,
        )
        if (teacherText != null) {
            LinenFullDivider(modifier = Modifier.padding(horizontal = 20.dp))
            DetailInfoRow(
                icon = CadenceLineIcons.Person,
                label = "教师",
                value = teacherText,
            )
        }
        if (creditText != null) {
            LinenFullDivider(modifier = Modifier.padding(horizontal = 20.dp))
            DetailInfoRow(
                icon = CadenceLineIcons.School,
                label = "学分",
                value = creditText,
            )
        }
        if (noteText.isNotBlank()) {
            LinenFullDivider(modifier = Modifier.padding(horizontal = 20.dp))
            DetailInfoRow(
                icon = CadenceLineIcons.Note,
                label = "备注",
                value = noteText,
                multiline = true,
            )
        }
    }
}

/** 小号说明标签：14dp 线性图标 + 6dp 间距 + 12sp 弱化文字。 */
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
            color = colors.tertiary,
            style = LinenCobaltTypography.caption.copy(fontSize = 12.sp, lineHeight = 16.sp),
            maxLines = 1,
        )
    }
}

/** 右对齐信息行；[multiline] 用于备注，标签顶部对齐并允许值换行。 */
@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    multiline: Boolean = false,
) {
    val colors = LocalLinenColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.tertiary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = colors.tertiary,
            style = LinenCobaltTypography.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
            maxLines = 1,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            color = colors.ink,
            style = LinenCobaltTypography.body.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
            textAlign = TextAlign.End,
            maxLines = if (multiline) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 全宽无框柔色危险胶囊（浅色 #FCECEE + #D93848 / 深色 #2E1D25 + #FF7E8A），与全站危险胶囊 100% 同源。 */
@Composable
private fun DeleteCourseCapsuleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val bgColor = colors.dangerSoft
    val fgColor = colors.danger
    Row(
        modifier = modifier
            .height(48.dp)
            .motionPressScale()
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
            ) {
                haptics.reject()
                onClick()
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = CadenceLineIcons.Trash,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "删除课程",
            color = fgColor,
            style = LinenCobaltTypography.action.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}
