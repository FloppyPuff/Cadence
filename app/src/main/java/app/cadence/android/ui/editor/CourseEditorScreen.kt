package app.cadence.android.ui.editor

import androidx.activity.compose.BackHandler
import app.cadence.android.ui.motion.LocalContainerHandlesBack
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.util.CourseNoteFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenTopBarPrimaryButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors

data class CourseEditorTarget(
    val editingCourse: CourseWithNodes? = null,
    val prefillDayOfWeek: Int? = null,
    val prefillStartNode: Int? = null,
    val prefillStep: Int? = null,
)

private data class TimeNodeDraft(
    val localKey: Int,
    val dayOfWeek: Int,
    val startNode: Int,
    val endNode: Int,
    val weeks: Set<Int>,
    val room: String,
    val teacher: String,
)

@Composable
fun CourseEditorScreen(
    schedule: ScheduleTableEntity,
    timeSlots: List<TimeSlotEntity>,
    existingCourseCount: Int,
    target: CourseEditorTarget,
    onBack: () -> Unit,
    onValidationError: (String) -> Unit,
    onSaveCourse: (CourseEntity, List<CourseTimeNodeEntity>) -> Unit,
) {
    if (!LocalContainerHandlesBack.current) {
        BackHandler(onBack = onBack)
    }

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scrollState = rememberScrollState()
    val totalWeeks = schedule.totalWeeks.coerceAtLeast(1)
    val maxNodes = schedule.maxNodesPerDay.coerceAtLeast(1)
    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }

    val existing = target.editingCourse
    val isEditing = existing != null

    var name by remember(existing?.course?.id) { mutableStateOf(existing?.course?.name ?: "") }
    var colorHex by remember(existing?.course?.id) {
        mutableStateOf(
            existing?.course?.colorHex ?: LinenCoursePalette.pickNextColorHex(existingCourseCount),
        )
    }
    var customHexInput by remember(existing?.course?.id) { mutableStateOf(colorHex) }
    var creditText by remember(existing?.course?.id) {
        mutableStateOf(
            existing?.course?.credit?.let { c ->
                if (c % 1f == 0f) c.toInt().toString() else c.toString()
            } ?: "",
        )
    }
    var note by remember(existing?.course?.id) {
        mutableStateOf(CourseNoteFormatter.cleanNote(existing?.course?.note ?: ""))
    }

    var nextDraftKey by remember { mutableIntStateOf(100) }
    val drafts = remember(existing?.course?.id, target.prefillDayOfWeek, target.prefillStartNode, target.prefillStep) {
        mutableStateListOf<TimeNodeDraft>().apply {
            if (existing != null && existing.nodes.isNotEmpty()) {
                existing.nodes.forEachIndexed { idx, node ->
                    val start = node.startNode.coerceIn(1, maxNodes)
                    val end = (start + node.step.coerceAtLeast(1) - 1).coerceIn(start, maxNodes)
                    add(
                        TimeNodeDraft(
                            localKey = idx + 1,
                            dayOfWeek = node.dayOfWeek.coerceIn(1, 7),
                            startNode = start,
                            endNode = end,
                            weeks = node.weeks.filter { it in 1..totalWeeks }.toSet(),
                            room = node.room,
                            teacher = node.teacher,
                        ),
                    )
                }
            } else {
                val initDay = (target.prefillDayOfWeek ?: 1).coerceIn(1, 7)
                val initStart = (target.prefillStartNode ?: 1).coerceIn(1, maxNodes)
                val initStep = (target.prefillStep ?: 2).coerceAtLeast(1)
                val initEnd = (initStart + initStep - 1).coerceIn(initStart, maxNodes)
                val defaultWeeks = (1..totalWeeks.coerceAtMost(16)).toSet()
                add(
                    TimeNodeDraft(
                        localKey = 1,
                        dayOfWeek = initDay,
                        startNode = initStart,
                        endNode = initEnd,
                        weeks = defaultWeeks,
                        room = "",
                        teacher = "",
                    ),
                )
            }
        }
    }

    val topHairline = colors.hairline

    fun attemptSave() {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            haptics.reject()
            onValidationError("请输入课程名称")
            return
        }
        if (drafts.isEmpty()) {
            haptics.reject()
            onValidationError("请至少保留一个上课时段")
            return
        }
        val emptyWeeksIdx = drafts.indexOfFirst { it.weeks.isEmpty() }
        if (emptyWeeksIdx >= 0) {
            haptics.reject()
            onValidationError("时段 ${emptyWeeksIdx + 1} 尚未选择上课周次")
            return
        }
        val parsedCredit = creditText.trim().takeIf { it.isNotEmpty() }?.toFloatOrNull()
        if (creditText.trim().isNotEmpty() && parsedCredit == null) {
            haptics.reject()
            onValidationError("学分格式不正确，请输入数字")
            return
        }
        val normalizedHex = normalizeHexOrFallback(colorHex)
        val courseEntity = CourseEntity(
            id = existing?.course?.id ?: 0L,
            scheduleId = schedule.id,
            name = trimmedName,
            colorHex = normalizedHex,
            credit = parsedCredit,
            note = note.trim(),
        )
        val nodeEntities = drafts.map { d ->
            CourseTimeNodeEntity(
                courseId = courseEntity.id,
                dayOfWeek = d.dayOfWeek.coerceIn(1, 7),
                startNode = d.startNode.coerceIn(1, maxNodes),
                step = (d.endNode - d.startNode + 1).coerceAtLeast(1),
                weeks = d.weeks.sorted(),
                room = d.room.trim(),
                teacher = d.teacher.trim(),
            )
        }
        haptics.confirm()
        onSaveCourse(courseEntity, nodeEntities)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .imePadding(),
    ) {
        // 顶部操作栏（.drawBehind 置于 .statusBarsPadding() 之前）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(4f)
                .drawBehind {
                    drawRect(colors.paper)
                    val lineH = LinenCobaltStroke.hairline.toPx()
                    drawRect(
                        color = topHairline,
                        topLeft = Offset(0f, size.height - lineH),
                        size = Size(size.width, lineH),
                    )
                }
                .statusBarsPadding()
                .padding(horizontal = LinenCobaltSpacing.margin, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinenBackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (isEditing) "编辑课程" else "新建课程",
                color = colors.ink,
                style = LinenCobaltTypography.sectionHead,
                modifier = Modifier.weight(1f),
            )
            LinenTopBarPrimaryButton(
                text = "保存",
                onClick = { attemptSave() },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .linenEdgeArrivalHaptics(scrollState)
                .verticalScroll(scrollState)
                .padding(horizontal = LinenCobaltSpacing.margin, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                // 区块 1：课程基本信息
                LinenRuledSectionHead(title = "课程信息")
                LinenGroupedCard {
                    Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                        LinenFormCaption(text = "课程名称 *")
                        LinenTextInput(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "例如：高等数学、计算机网络",
                        )

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(0.36f)) {
                                LinenFormCaption(text = "学分（可选）")
                                LinenTextInput(
                                    value = creditText,
                                    onValueChange = { creditText = it },
                                    placeholder = "3.0",
                                    keyboardType = KeyboardType.Decimal,
                                    mono = true,
                                )
                            }
                            Column(modifier = Modifier.weight(0.64f)) {
                                LinenFormCaption(text = "备注（可选）")
                                LinenTextInput(
                                    value = note,
                                    onValueChange = { note = it },
                                    placeholder = "考核方式、实验要求等",
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        LinenFormCaption(text = "低饱和矿物色板")
                        CourseColorPalettePicker(
                            selectedHex = colorHex,
                            customHexInput = customHexInput,
                            onSelectHex = { hex ->
                                haptics.tick()
                                colorHex = hex
                                customHexInput = hex
                            },
                            onCustomHexChange = { raw ->
                                customHexInput = raw
                                if (isValidHexColor(raw)) {
                                    colorHex = normalizeHexOrFallback(raw)
                                }
                            },
                        )
                    }
                }

                Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                // 区块 2：上课时段列表
                LinenRuledSectionHead(
                    title = "上课时段",
                    countText = "${drafts.size} 个时段",
                )

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    drafts.forEachIndexed { index, draft ->
                        TimeNodeEditorCard(
                            index = index,
                            canRemove = drafts.size > 1,
                            draft = draft,
                            totalWeeks = totalWeeks,
                            maxNodes = maxNodes,
                            slotMap = slotMap,
                            onChange = { updated -> drafts[index] = updated },
                            onRemove = {
                                haptics.click()
                                drafts.removeAt(index)
                            },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                LinenSecondaryButton(
                    text = "+ 添加上课时段",
                    onClick = {
                        haptics.click()
                        val last = drafts.lastOrNull()
                        val key = nextDraftKey++
                        drafts.add(
                            TimeNodeDraft(
                                localKey = key,
                                dayOfWeek = ((last?.dayOfWeek ?: 0) % 7) + 1,
                                startNode = last?.startNode ?: 1,
                                endNode = last?.endNode ?: 2.coerceAtMost(maxNodes),
                                weeks = last?.weeks ?: (1..totalWeeks.coerceAtMost(16)).toSet(),
                                room = last?.room ?: "",
                                teacher = last?.teacher ?: "",
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.navigationBarsPadding().height(36.dp))
        }
    }
}

@Composable
private fun CourseColorPalettePicker(
    selectedHex: String,
    customHexInput: String,
    onSelectHex: (String) -> Unit,
    onCustomHexChange: (String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val rows = remember { LinenCoursePalette.presetHexColors.chunked(6) }
    val previewStyle = LinenCoursePalette.resolveCardStyle(selectedHex, colors.isDark)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowHexes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                rowHexes.forEach { hex ->
                    val selected = hex.equals(selectedHex, ignoreCase = true)
                    val swatchColor = LinenCoursePalette.parseHexColorOrDefault(hex)
                    val interaction = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .linenPressScale(interaction, pressedScale = 0.88f)
                            .then(
                                if (selected) {
                                    Modifier
                                        .border(2.dp, colors.cobalt, CircleShape)
                                        .padding(3.dp)
                                } else {
                                    Modifier.padding(2.dp)
                                }
                            )
                            .background(swatchColor, CircleShape)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.RadioButton,
                            ) { onSelectHex(hex) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                // 矿物色块本身不随 App 主题反转，对勾固定用白色，避免深色模式变黑后对比度不足
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        // 自定义 HEX 输入 + 实时 Linen 卡片质感预览
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.weight(0.45f)) {
                LinenTextInput(
                    value = customHexInput,
                    onValueChange = onCustomHexChange,
                    placeholder = "#3B6FD4",
                    mono = true,
                )
            }
            Row(
                modifier = Modifier
                    .weight(0.55f)
                    .height(42.dp)
                    .background(previewStyle.container, LinenCobaltRadius.FieldShape)
                    .border(1.dp, previewStyle.border, LinenCobaltRadius.FieldShape)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 18.dp)
                        .background(previewStyle.accentBar, CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "卡片预览效果",
                    color = previewStyle.titleColor,
                    style = LinenCobaltTypography.rowSub.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TimeNodeEditorCard(
    index: Int,
    canRemove: Boolean,
    draft: TimeNodeDraft,
    totalWeeks: Int,
    maxNodes: Int,
    slotMap: Map<Int, TimeSlotEntity>,
    onChange: (TimeNodeDraft) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val startClock = slotMap[draft.startNode]?.startTime
    val endClock = slotMap[draft.endNode]?.endTime
    val summaryClock = if (startClock != null && endClock != null) " ($startClock–$endClock)" else ""

    LinenGroupedCard {
        Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "时段 ${index + 1}",
                    color = colors.ink,
                    style = LinenCobaltTypography.cardTitle,
                )
                Spacer(Modifier.width(8.dp))
                LinenPill(
                    text = "${WeekRangeFormatter.dayOfWeekFullLabel(draft.dayOfWeek)} ${draft.startNode}-${draft.endNode}节",
                    tone = LinenPillTone.COBALT,
                )
                Spacer(Modifier.weight(1f))
                if (canRemove) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(colors.dangerSoft, CircleShape)
                            .clickable(role = Role.Button, onClick = onRemove),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "删除该时段",
                            tint = colors.danger,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 星期选择器
            LinenFormCaption(text = "上课星期")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (day in 1..7) {
                    val selected = draft.dayOfWeek == day
                    val interaction = remember { MutableInteractionSource() }
                    val dayBg = when {
                        selected && !colors.isDark -> colors.obsidian
                        selected -> colors.invertedBg
                        else -> colors.cardActionNeutralBg
                    }
                    val dayFg = when {
                        selected -> colors.invertedInk
                        else -> colors.text
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .linenPressScale(interaction, pressedScale = 0.92f)
                            .background(
                                color = dayBg,
                                shape = LinenCobaltRadius.FieldShape,
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.RadioButton,
                            ) {
                                if (!selected) {
                                    haptics.tick()
                                    onChange(draft.copy(dayOfWeek = day))
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = WeekRangeFormatter.dayOfWeekShortLabel(day),
                            color = dayFg,
                            fontFamily = LinenUiFont,
                            fontSize = 13.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 起止节次步进选择器
            LinenFormCaption(text = "起止节次$summaryClock")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NodeStepper(
                    label = "开始",
                    value = draft.startNode,
                    min = 1,
                    max = maxNodes,
                    onValueChange = { newStart ->
                        haptics.tick()
                        onChange(
                            draft.copy(
                                startNode = newStart,
                                endNode = draft.endNode.coerceAtLeast(newStart),
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                NodeStepper(
                    label = "结束",
                    value = draft.endNode,
                    min = draft.startNode,
                    max = maxNodes,
                    onValueChange = { newEnd ->
                        haptics.tick()
                        onChange(draft.copy(endNode = newEnd))
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(14.dp))

            // 教室与教师
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    LinenFormCaption(text = "上课地点")
                    LinenTextInput(
                        value = draft.room,
                        onValueChange = { onChange(draft.copy(room = it)) },
                        placeholder = "如 北3A203",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    LinenFormCaption(text = "授课教师")
                    LinenTextInput(
                        value = draft.teacher,
                        onValueChange = { onChange(draft.copy(teacher = it)) },
                        placeholder = "如 张教授",
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            LinenInsetDivider()
            Spacer(Modifier.height(12.dp))

            // 离散周次网格选择器
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "上课周次",
                    color = colors.secondary,
                    style = LinenCobaltTypography.caption,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = WeekRangeFormatter.format(draft.weeks.toList()),
                    color = colors.cobalt,
                    style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(8.dp))

            // 快捷周次预设胶囊
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                QuickWeekChip("全选", Modifier.weight(1f)) {
                    haptics.tick()
                    onChange(draft.copy(weeks = (1..totalWeeks).toSet()))
                }
                QuickWeekChip("单周", Modifier.weight(1f)) {
                    haptics.tick()
                    onChange(draft.copy(weeks = (1..totalWeeks step 2).toSet()))
                }
                QuickWeekChip("双周", Modifier.weight(1f)) {
                    haptics.tick()
                    onChange(draft.copy(weeks = (2..totalWeeks step 2).toSet()))
                }
                QuickWeekChip("清空", Modifier.weight(1f)) {
                    haptics.tick()
                    onChange(draft.copy(weeks = emptySet()))
                }
            }

            Spacer(Modifier.height(10.dp))

            // 1..totalWeeks 离散周次勾选网格（5 列）
            val weekRows = remember(totalWeeks) { (1..totalWeeks).toList().chunked(5) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weekRows.forEach { rowWeeks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowWeeks.forEach { w ->
                            val selected = w in draft.weeks
                            val interaction = remember { MutableInteractionSource() }
                            val weekShape = RoundedCornerShape(9.dp)
                            val selectedFill = colors.cardActionAccentBg
                            val unselectedFill = colors.cardActionNeutralBg
                            val selectedText = colors.cardActionAccentFg
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .linenPressScale(interaction, pressedScale = 0.92f)
                                    .background(
                                        color = if (selected) selectedFill else unselectedFill,
                                        shape = weekShape,
                                    )
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 0.75.dp,
                                                color = colors.lavenderPeak.copy(alpha = if (colors.isDark) 0.28f else 0.18f),
                                                shape = weekShape,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                        role = Role.Checkbox,
                                    ) {
                                        haptics.tick()
                                        val next = if (selected) draft.weeks - w else draft.weeks + w
                                        onChange(draft.copy(weeks = next))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = w.toString(),
                                    color = if (selected) selectedText else colors.text,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    style = LinenCobaltTypography.countPill,
                                )
                            }
                        }
                        repeat(5 - rowWeeks.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NodeStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    Row(
        modifier = modifier
            .height(42.dp)
            .background(colors.well, LinenCobaltRadius.FieldShape)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperIconBtn(
            icon = Icons.Rounded.Remove,
            enabled = value > min,
            onClick = { onValueChange((value - 1).coerceAtLeast(min)) },
        )
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "$label 第 $value 节",
                color = colors.ink,
                fontFamily = DisplayFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                style = LinenCobaltTypography.countPill,
                maxLines = 1,
            )
        }
        StepperIconBtn(
            icon = Icons.Rounded.Add,
            enabled = value < max,
            onClick = { onValueChange((value + 1).coerceAtMost(max)) },
        )
    }
}

@Composable
private fun StepperIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val enabledCircleBg = colors.stepperBtnBg
    Box(
        modifier = Modifier
            .size(30.dp)
            .background(if (enabled) enabledCircleBg else Color.Transparent, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) colors.ink else colors.tertiary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun QuickWeekChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(30.dp)
            .linenPressScale(interaction, pressedScale = 0.94f)
            .background(colors.cobaltSoft, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = colors.cobalt,
            fontFamily = LinenUiFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun LinenTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    mono: Boolean = false,
) {
    val colors = LocalLinenColors.current
    val textStyle = if (mono) {
        LinenCobaltTypography.mono.copy(color = colors.ink)
    } else {
        LinenCobaltTypography.body.copy(color = colors.ink, fontSize = 14.5.sp)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(colors.well, LinenCobaltRadius.FieldShape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = colors.tertiary,
                style = textStyle.copy(color = colors.tertiary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.cobalt),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun isValidHexColor(raw: String): Boolean {
    val clean = raw.trim().removePrefix("#")
    return (clean.length == 6 || clean.length == 8) && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
}

private fun normalizeHexOrFallback(raw: String): String {
    val clean = raw.trim().removePrefix("#").uppercase()
    return if (isValidHexColor(clean)) "#$clean" else LinenCoursePalette.presetHexColors.first()
}
