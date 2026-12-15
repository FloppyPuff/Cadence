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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateWithSlots
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenCardActionButton
import app.cadence.android.ui.components.LinenCardActionTone
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenModalBottomSheet
import app.cadence.android.ui.components.LinenModalDialog
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenPrimaryButtonStyle
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.LinenTopBarTonalButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.components.linenSheetDepth
import app.cadence.android.ui.components.rememberLinenSheetDepthState
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickScheduleSwitchSheet(
    visible: Boolean,
    schedules: List<ScheduleTableEntity>,
    activeScheduleId: Long?,
    onSelectSchedule: (Long) -> Unit,
    onOpenFullManager: () -> Unit,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current

    LinenModalBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        Text(
            text = "切换课表",
            color = colors.ink,
            style = LinenCobaltTypography.sectionHead,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "共 ${schedules.size} 个本地课表，点按即可切换",
            color = colors.secondary,
            style = LinenCobaltTypography.rowSub,
        )
        Spacer(Modifier.height(14.dp))

        LinenGroupedCard {
            schedules.forEachIndexed { idx, schedule ->
                val isActive = schedule.id == activeScheduleId
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.RadioButton,
                        ) {
                            haptics.tick()
                            onSelectSchedule(schedule.id)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(LinenCobaltSpacing.iconSlot),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isActive) CadenceLineIcons.Check else CadenceLineIcons.CalendarGrid,
                            contentDescription = null,
                            tint = if (isActive) colors.cobalt else colors.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(LinenCobaltSpacing.iconTextGap))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = schedule.name,
                            color = if (isActive) colors.cobalt else colors.ink,
                            style = LinenCobaltTypography.rowLabel.copy(
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "开学 ${schedule.startDate} · ${schedule.totalWeeks} 周 · ${schedule.maxNodesPerDay} 节",
                            color = colors.secondary,
                            style = LinenCobaltTypography.rowSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isActive) {
                        LinenPill(text = "当前", tone = LinenPillTone.SUCCESS)
                    }
                }
                if (idx < schedules.lastIndex) {
                    LinenInsetDivider()
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        LinenPrimaryButton(
            text = "管理与新建课表",
            style = LinenPrimaryButtonStyle.WIDE,
            onClick = {
                onDismiss()
                onOpenFullManager()
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun ScheduleManagerScreen(
    schedules: List<ScheduleTableEntity>,
    activeScheduleId: Long?,
    templates: List<TimeTableTemplateWithSlots>,
    onBack: () -> Unit,
    onSelectSchedule: (Long) -> Unit,
    onSaveSchedule: (ScheduleTableEntity, Boolean) -> Unit,
    onDeleteSchedule: (ScheduleTableEntity) -> Unit,
    onValidationError: (String) -> Unit,
    onDismissToast: () -> Unit,
) {
    if (!LocalContainerHandlesBack.current) {
        BackHandler(onBack = onBack)
    }

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scrollState = rememberScrollState()
    val templateNames = remember(templates) { templates.associate { it.template.id to it.template.name } }

    var editingSchedule by remember { mutableStateOf<ScheduleTableEntity?>(null) }
    var sheetVisible by remember { mutableStateOf(false) }
    var editorSession by remember { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<ScheduleTableEntity?>(null) }
    val sheetDepth = rememberLinenSheetDepthState()

    val topHairline = colors.hairline

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .linenSheetDepth(sheetDepth),
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部纯色栏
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
                    text = "课表管理",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead,
                    modifier = Modifier.weight(1f),
                )
                LinenTopBarTonalButton(
                    text = "新建",
                    leadingIcon = CadenceLineIcons.Plus,
                    onClick = {
                        onDismissToast()
                        editingSchedule = null
                        editorSession++
                        sheetVisible = true
                    },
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
                Column(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LinenRuledSectionHead(
                        title = "全部课表",
                        countText = "${schedules.size} 个",
                    )

                    schedules.forEach { schedule ->
                        val isActive = schedule.id == activeScheduleId
                        val boundTemplateName = templateNames[schedule.timeTableTemplateId] ?: "默认作息"
                        LinenGroupedCard(clipContent = false) {
                            Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = schedule.name,
                                        color = colors.ink,
                                        style = LinenCobaltTypography.cardTitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isActive) {
                                        Spacer(Modifier.width(8.dp))
                                        LinenStatusBadge(text = "当前使用", isSuccess = true)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "开学 ${schedule.startDate} · 共 ${schedule.totalWeeks} 周 · 每日 ${schedule.maxNodesPerDay} 节",
                                    color = colors.secondary,
                                    style = LinenCobaltTypography.rowSub,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "$boundTemplateName · ${if (schedule.firstDayOfWeek == 7) "周日" else "周一"}为周首日",
                                    color = colors.tertiary,
                                    style = LinenCobaltTypography.rowSub,
                                )
                                Spacer(Modifier.height(12.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(LinenCobaltStroke.hairline)
                                        .background(colors.cardDivider),
                                )
                                Spacer(Modifier.height(11.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (!isActive) {
                                        LinenCardActionButton(
                                            label = "设为当前",
                                            tone = LinenCardActionTone.ACCENT,
                                            onClick = { onSelectSchedule(schedule.id) },
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    LinenCardActionButton(
                                        icon = CadenceLineIcons.Edit,
                                        label = "编辑",
                                        tone = LinenCardActionTone.NEUTRAL,
                                        onClick = {
                                            onDismissToast()
                                            editingSchedule = schedule
                                            editorSession++
                                            sheetVisible = true
                                        },
                                    )
                                    LinenCardActionButton(
                                        icon = CadenceLineIcons.Trash,
                                        label = "删除",
                                        tone = LinenCardActionTone.DANGER,
                                        hapticOnClick = false,
                                        onClick = {
                                            if (schedules.size <= 1) {
                                                haptics.reject()
                                                onValidationError("至少需要保留一个课表")
                                            } else {
                                                haptics.reject()
                                                pendingDelete = schedule
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "支持创建多套课表，方便不同学期快速切换。",
                        color = colors.tertiary,
                        style = LinenCobaltTypography.caption,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(32.dp))
            }
        }

        }

        ScheduleEditorBottomSheet(
            visible = sheetVisible,
            existing = editingSchedule,
            sessionId = editorSession,
            templates = templates,
            onDismiss = { sheetVisible = false },
            onDismissFinished = {
                editingSchedule = null
            },
            onValidationError = onValidationError,
            onSave = { entity, switchToIt ->
                onSaveSchedule(entity, switchToIt)
                sheetVisible = false
            },
            depthState = sheetDepth,
        )

        val toDelete = pendingDelete
        LinenModalDialog(
            visible = toDelete != null,
            onDismissRequest = { pendingDelete = null },
            title = if (toDelete != null) "删除「${toDelete.name}」" else "",
            dismissButton = {
                LinenSecondaryButton(
                    text = "取消",
                    onClick = { pendingDelete = null },
                )
            },
            confirmButton = {
                LinenSecondaryButton(
                    text = "确认删除",
                    isDanger = true,
                    hapticOnClick = false,
                    onClick = {
                        val item = toDelete ?: return@LinenSecondaryButton
                        haptics.confirm()
                        pendingDelete = null
                        onDeleteSchedule(item)
                    },
                )
            },
        ) {
            if (toDelete != null) {
                Text(
                    text = "删除课表将级联移除其包含的所有课程、上课时段与调休记录，且不可撤销。",
                    color = colors.secondary,
                    style = LinenCobaltTypography.body,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEditorBottomSheet(
    visible: Boolean,
    existing: ScheduleTableEntity?,
    sessionId: Int,
    templates: List<TimeTableTemplateWithSlots>,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onValidationError: (String) -> Unit,
    onSave: (ScheduleTableEntity, Boolean) -> Unit,
    depthState: app.cadence.android.ui.components.LinenSheetDepthState,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val isEditing = existing != null
    val defaultTemplateId = existing?.timeTableTemplateId
        ?: templates.firstOrNull()?.template?.id
        ?: 1L
    val defaultMonday = remember {
        LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    var name by remember(sessionId, existing?.id) { mutableStateOf(existing?.name ?: "") }
    var startDate by remember(sessionId, existing?.id) {
        mutableStateOf(
            existing?.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: defaultMonday,
        )
    }
    var totalWeeks by remember(sessionId, existing?.id) { mutableIntStateOf(existing?.totalWeeks ?: 20) }
    var maxNodes by remember(sessionId, existing?.id) { mutableIntStateOf(existing?.maxNodesPerDay ?: 12) }
    var selectedTemplateId by remember(sessionId, existing?.id) { mutableLongStateOf(defaultTemplateId) }
    var firstDayOfWeek by remember(sessionId, existing?.id) { mutableIntStateOf(existing?.firstDayOfWeek ?: 1) }
    var showWeekend by remember(sessionId, existing?.id) { mutableStateOf(existing?.showWeekend ?: true) }
    var showNonCurrent by remember(sessionId, existing?.id) {
        mutableStateOf(existing?.showNonCurrentWeekCourses ?: true)
    }
    var showDatePicker by remember(sessionId, existing?.id) { mutableStateOf(false) }

    LinenModalBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
        depthState = depthState,
    ) {
        Text(
            text = if (isEditing) "编辑课表" else "新建课表",
            color = colors.ink,
            style = LinenCobaltTypography.sectionHead,
        )
        Spacer(Modifier.height(14.dp))

        val sheetFieldBg = colors.fieldFill

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 基本信息卡片（无框纯白卡片承托无框浅灰输入框，与新建课程页完全统一）
            LinenGroupedCard {
                Column(
                    modifier = Modifier.padding(LinenCobaltSpacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 课表名称
                    Column {
                        LinenFormCaption(text = "课表名称 *")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .background(sheetFieldBg, LinenCobaltRadius.FieldShape)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (name.isEmpty()) {
                                Text(
                                    text = "例如：2026秋季学期",
                                    color = colors.tertiary,
                                    style = LinenCobaltTypography.body,
                                )
                            }
                            BasicTextField(
                                value = name,
                                onValueChange = { name = it },
                                singleLine = true,
                                textStyle = LinenCobaltTypography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.cobalt),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // 开学第一周周一日期
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LinenFormCaption(text = "开学第一周周一", modifier = Modifier.weight(1f))
                            if (startDate.dayOfWeek != DayOfWeek.MONDAY) {
                                LinenPill(
                                    text = "对齐周一",
                                    tone = LinenPillTone.COBALT,
                                    onClick = {
                                        haptics.tick()
                                        startDate = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                    },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .background(sheetFieldBg, LinenCobaltRadius.FieldShape)
                                .clickable(role = Role.Button) {
                                    haptics.click()
                                    showDatePicker = true
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DateRange,
                                contentDescription = null,
                                tint = colors.cobalt,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${startDate} · ${WeekRangeFormatter.dayOfWeekFullLabel(startDate.dayOfWeek.value)}",
                                color = colors.ink,
                                style = LinenCobaltTypography.mono,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "选择日期",
                                color = colors.cobalt,
                                style = LinenCobaltTypography.rowSub.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }

                    // 总周数与每日节数
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CompactNumberStepper(
                            title = "总周数",
                            valueText = "$totalWeeks 周",
                            canDec = totalWeeks > 1,
                            canInc = totalWeeks < 30,
                            onDec = {
                                haptics.tick()
                                totalWeeks = (totalWeeks - 1).coerceAtLeast(1)
                            },
                            onInc = {
                                haptics.tick()
                                totalWeeks = (totalWeeks + 1).coerceAtMost(30)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        CompactNumberStepper(
                            title = "每日节数",
                            valueText = "$maxNodes 节",
                            canDec = maxNodes > 6,
                            canInc = maxNodes < 16,
                            onDec = {
                                haptics.tick()
                                maxNodes = (maxNodes - 1).coerceAtLeast(6)
                            },
                            onInc = {
                                haptics.tick()
                                maxNodes = (maxNodes + 1).coerceAtMost(16)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 绑定作息时间模板
            if (templates.isNotEmpty()) {
                Column {
                    LinenFormCaption(text = "绑定作息时间模板")
                    LinenGroupedCard {
                        templates.forEachIndexed { idx, tpl ->
                            val selected = tpl.template.id == selectedTemplateId
                            val firstStart = tpl.sortedSlots.firstOrNull()?.startTime ?: "--:--"
                            val lastEnd = tpl.sortedSlots.lastOrNull()?.endTime ?: "--:--"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.RadioButton) {
                                        haptics.tick()
                                        selectedTemplateId = tpl.template.id
                                        if (tpl.slots.isNotEmpty()) {
                                            maxNodes = tpl.slots.size.coerceIn(6, 16)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tpl.template.name,
                                        color = if (selected) colors.cobalt else colors.ink,
                                        style = LinenCobaltTypography.rowLabel.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                    )
                                    Text(
                                        text = "${tpl.slots.size} 节 · $firstStart–$lastEnd",
                                        color = colors.secondary,
                                        style = LinenCobaltTypography.rowSub,
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.cobalt,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (idx < templates.lastIndex) {
                                LinenInsetDivider()
                            }
                        }
                    }
                }
            }

            // 一周首日与显示开关
            Column {
                LinenFormCaption(text = "周视图首日")
                LinenSegmentedPillRow(
                    options = listOf("周一为首日", "周日为首日"),
                    selectedIndex = if (firstDayOfWeek == 7) 1 else 0,
                    onSelect = { idx -> firstDayOfWeek = if (idx == 1) 7 else 1 },
                )
            }

            LinenGroupedCard {
                LinenSwitchRow(
                    icon = CadenceLineIcons.Weekend,
                    label = "显示周末",
                    checked = showWeekend,
                    onCheckedChange = { showWeekend = it },
                )
                LinenInsetDivider()
                LinenSwitchRow(
                    icon = CadenceLineIcons.Eye,
                    label = "显示非本周课程",
                    checked = showNonCurrent,
                    onCheckedChange = { showNonCurrent = it },
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        LinenPrimaryButton(
            text = if (isEditing) "保存修改" else "创建并切换至该课表",
            style = LinenPrimaryButtonStyle.WIDE,
            onClick = {
                val trimmed = name.trim()
                if (trimmed.isEmpty()) {
                    haptics.reject()
                    onValidationError("请输入课表名称")
                    return@LinenPrimaryButton
                }
                val alignedMonday = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val updated = (existing ?: ScheduleTableEntity(
                    name = trimmed,
                    startDate = alignedMonday.toString(),
                    timeTableTemplateId = selectedTemplateId,
                )).copy(
                    name = trimmed,
                    startDate = alignedMonday.toString(),
                    totalWeeks = totalWeeks,
                    maxNodesPerDay = maxNodes,
                    timeTableTemplateId = selectedTemplateId,
                    firstDayOfWeek = firstDayOfWeek,
                    showWeekend = showWeekend,
                    showNonCurrentWeekCourses = showNonCurrent,
                    appearance = (existing?.appearance ?: app.cadence.android.data.local.db.entity.ScheduleAppearance()).copy(
                        showSaturday = showWeekend,
                        showSunday = showWeekend,
                    ),
                )
                haptics.confirm()
                onSave(updated, !isEditing)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (showDatePicker) {
        val initialMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            startDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("确定", color = colors.cobalt)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消", color = colors.secondary)
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun CompactNumberStepper(
    title: String,
    valueText: String,
    canDec: Boolean,
    canInc: Boolean,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val fieldBg = colors.fieldFill
    val btnBg = colors.stepperBtnBg
    Column(modifier = modifier) {
        LinenFormCaption(text = title)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(fieldBg, LinenCobaltRadius.FieldShape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(if (canDec) btnBg else Color.Transparent, CircleShape)
                    .clickable(enabled = canDec, role = Role.Button, onClick = onDec),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CadenceLineIcons.Minus,
                    contentDescription = "减少",
                    tint = if (canDec) colors.ink else colors.tertiary,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = valueText,
                color = colors.ink,
                fontFamily = DisplayFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                style = LinenCobaltTypography.countPill,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(if (canInc) btnBg else Color.Transparent, CircleShape)
                    .clickable(enabled = canInc, role = Role.Button, onClick = onInc),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CadenceLineIcons.Plus,
                    contentDescription = "增加",
                    tint = if (canInc) colors.ink else colors.tertiary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

