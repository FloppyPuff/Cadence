package app.cadence.android.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.cadence.android.data.local.db.DefaultScheduleSeeder
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateWithSlots
import app.cadence.android.domain.util.TimeSlotHelper
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenCardActionButton
import app.cadence.android.ui.components.LinenCardActionTone
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenModalBottomSheet
import app.cadence.android.ui.components.LinenModalDialog
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenPrimaryButtonStyle
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.LinenSheetDepthState
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenStatusBadgeTone
import app.cadence.android.ui.components.LinenTopBarTonalButton
import app.cadence.android.ui.components.LinenWheelTimePickerDialog
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.components.linenSheetDepth
import app.cadence.android.ui.components.rememberLinenSheetDepthState
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.LocalContainerHandlesBack
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors

private data class TemplateEditorSeed(
    val templateId: Long = 0L,
    val initialName: String,
    val initialSlots: List<TimeSlotEntity>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeTemplateScreen(
    templates: List<TimeTableTemplateWithSlots>,
    allSchedules: List<ScheduleTableEntity>,
    activeSchedule: ScheduleTableEntity?,
    onBack: () -> Unit,
    onBindTemplateToActiveSchedule: (Long) -> Unit,
    onSaveTemplate: (TimeTableTemplateEntity, List<TimeSlotEntity>) -> Unit,
    onDeleteTemplate: (TimeTableTemplateEntity) -> Unit,
    onValidationError: (String) -> Unit,
) {
    if (!LocalContainerHandlesBack.current) {
        BackHandler(onBack = onBack)
    }

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scrollState = rememberScrollState()
    val topDividerThresholdPx = with(LocalDensity.current) { 6.dp.toPx() }
    val showTopDivider by remember(scrollState, topDividerThresholdPx) {
        derivedStateOf { scrollState.value > topDividerThresholdPx }
    }
    val usageByTemplate = remember(allSchedules) {
        allSchedules.groupingBy { it.timeTableTemplateId }.eachCount()
    }
    var editingSeed by remember { mutableStateOf<TemplateEditorSeed?>(null) }
    var sheetVisible by remember { mutableStateOf(false) }
    var editorSession by remember { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<TimeTableTemplateEntity?>(null) }
    val sheetDepth = rememberLinenSheetDepthState()

    fun openTemplateEditor(seed: TemplateEditorSeed) {
        editingSeed = seed
        editorSession++
        sheetVisible = true
    }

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
                LinenSecondaryTopBar(
                    title = "作息时间",
                    onBack = onBack,
                    showDivider = showTopDivider,
                    actions = {
                        LinenTopBarTonalButton(
                            text = "新建",
                            leadingIcon = CadenceLineIcons.Plus,
                            onClick = {
                                openTemplateEditor(
                                    TemplateEditorSeed(
                                        templateId = 0L,
                                        initialName = "夏令时作息",
                                        initialSlots = DefaultScheduleSeeder.buildDefaultTimeSlots(0L),
                                    ),
                                )
                            },
                        )
                    },
                )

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
                            title = "作息模板列表",
                            countText = "${templates.size} 套",
                        )

                        templates.forEach { item ->
                            val isBoundActive = activeSchedule?.timeTableTemplateId == item.template.id
                            val boundCount = usageByTemplate[item.template.id] ?: 0
                            val sorted = item.sortedSlots
                            val firstStart = sorted.firstOrNull()?.startTime ?: "--:--"
                            val lastEnd = sorted.lastOrNull()?.endTime ?: "--:--"

                            LinenGroupedCard(clipContent = false) {
                                Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = item.template.name,
                                            color = colors.ink,
                                            style = LinenCobaltTypography.cardTitle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isBoundActive) {
                                            Spacer(Modifier.width(8.dp))
                                            LinenStatusBadge(
                                                text = "当前使用",
                                                tone = LinenStatusBadgeTone.ACTIVE,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "共 ${sorted.size} 节 · $firstStart – $lastEnd",
                                        color = colors.secondary,
                                        style = LinenCobaltTypography.rowSub,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (boundCount > 0) "已绑定 $boundCount 个课表" else "未绑定课表",
                                        color = colors.tertiary,
                                        style = LinenCobaltTypography.rowSub,
                                    )
                                    Spacer(Modifier.height(LinenCobaltSpacing.cardActionGap))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (!isBoundActive && activeSchedule != null) {
                                            LinenCardActionButton(
                                                label = "设为当前",
                                                tone = LinenCardActionTone.ACCENT,
                                                onClick = { onBindTemplateToActiveSchedule(item.template.id) },
                                            )
                                        }
                                        LinenCardActionButton(
                                            icon = CadenceLineIcons.Copy,
                                            label = "复制",
                                            tone = LinenCardActionTone.NEUTRAL,
                                            onClick = {
                                                openTemplateEditor(
                                                    TemplateEditorSeed(
                                                        templateId = 0L,
                                                        initialName = "${item.template.name} (副本)",
                                                        initialSlots = sorted.map { it.copy(id = 0L, templateId = 0L) },
                                                    ),
                                                )
                                            },
                                        )
                                        LinenCardActionButton(
                                            icon = CadenceLineIcons.Edit,
                                            label = "编辑",
                                            tone = LinenCardActionTone.NEUTRAL,
                                            onClick = {
                                                openTemplateEditor(
                                                    TemplateEditorSeed(
                                                        templateId = item.template.id,
                                                        initialName = item.template.name,
                                                        initialSlots = sorted,
                                                    ),
                                                )
                                            },
                                        )
                                        LinenCardActionButton(
                                            icon = CadenceLineIcons.Trash,
                                            label = "删除",
                                            tone = LinenCardActionTone.DANGER,
                                            hapticOnClick = false,
                                            onClick = {
                                                when {
                                                    templates.size <= 1 -> {
                                                        haptics.reject()
                                                        onValidationError("至少需要保留一套作息模板")
                                                    }
                                                    boundCount > 0 -> {
                                                        haptics.reject()
                                                        onValidationError("有 $boundCount 个课表正在使用该模板，请先切换课表作息后再删除")
                                                    }
                                                    else -> {
                                                        haptics.reject()
                                                        pendingDelete = item.template
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(32.dp))
                }
            }
        }

        TemplateEditorBottomSheet(
            visible = sheetVisible,
            seed = editingSeed,
            sessionId = editorSession,
            onDismiss = { sheetVisible = false },
            onDismissFinished = { editingSeed = null },
            onValidationError = onValidationError,
            onSave = { entity, slots ->
                onSaveTemplate(entity, slots)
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
                        val tpl = toDelete ?: return@LinenSecondaryButton
                        haptics.confirm()
                        pendingDelete = null
                        onDeleteTemplate(tpl)
                    },
                )
            },
        ) { }
    }
}

private data class TimeSlotDraft(
    val nodeIndex: Int,
    val startTime: String,
    val endTime: String,
)

private data class ActiveSlotTimePick(
    val slotIndex: Int,
    val isStart: Boolean,
    val initialHour: Int,
    val initialMinute: Int,
)

@Composable
private fun TemplateEditorBottomSheet(
    visible: Boolean,
    seed: TemplateEditorSeed?,
    sessionId: Int,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onValidationError: (String) -> Unit,
    onSave: (TimeTableTemplateEntity, List<TimeSlotEntity>) -> Unit,
    depthState: LinenSheetDepthState,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scrollState = rememberScrollState()
    val templateId = seed?.templateId ?: 0L
    val isEditing = templateId != 0L
    var name by remember(sessionId, templateId) { mutableStateOf(seed?.initialName.orEmpty()) }
    var activePick by remember(sessionId, templateId) { mutableStateOf<ActiveSlotTimePick?>(null) }
    val drafts = remember(sessionId, templateId) {
        mutableStateListOf<TimeSlotDraft>().apply {
            val base = seed?.initialSlots.orEmpty().sortedBy { it.nodeIndex }
            if (base.isEmpty()) {
                add(TimeSlotDraft(1, "08:00", "08:45"))
            } else {
                base.forEachIndexed { idx, slot ->
                    add(TimeSlotDraft(idx + 1, slot.startTime, slot.endTime))
                }
            }
        }
    }

    fun attemptSave() {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            haptics.reject()
            onValidationError("请输入作息模板名称")
            return
        }
        val normalizedSlots = mutableListOf<TimeSlotEntity>()
        drafts.forEachIndexed { idx, d ->
            val start = TimeSlotHelper.parseTimeOrNull(d.startTime)
            val end = TimeSlotHelper.parseTimeOrNull(d.endTime)
            if (start == null || end == null || !end.isAfter(start)) {
                haptics.reject()
                onValidationError("第 ${idx + 1} 节时间格式有误或结束时间早于开始时间（应为 HH:mm）")
                return
            }
            normalizedSlots.add(
                TimeSlotEntity(
                    templateId = templateId,
                    nodeIndex = idx + 1,
                    startTime = TimeSlotHelper.formatTime(start),
                    endTime = TimeSlotHelper.formatTime(end),
                ),
            )
        }
        haptics.confirm()
        onSave(
            TimeTableTemplateEntity(id = templateId, name = trimmedName),
            normalizedSlots,
        )
    }

    LinenModalBottomSheet(
        visible = visible,
        onDismissRequest = {
            activePick = null
            onDismiss()
        },
        onDismissFinished = onDismissFinished,
        depthState = depthState,
    ) {
        Text(
            text = if (isEditing) "编辑作息模板" else "新建作息模板",
            color = colors.ink,
            style = LinenCobaltTypography.sectionHead,
        )
        Spacer(Modifier.height(14.dp))

        val sheetFieldBg = colors.fieldFill

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 基本信息卡片（无框纯白卡片承托无框浅灰输入框，与编辑课表底部抽屉完全统一）
            LinenGroupedCard {
                Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                    LinenFormCaption(text = "模板名称 *")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .background(sheetFieldBg, LinenCobaltRadius.FieldShape)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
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
            }

            Column {
                LinenFormCaption(text = "每日节次时间 · 共 ${drafts.size} 节")
                LinenGroupedCard(clipContent = false) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                    drafts.forEachIndexed { idx, slot ->
                        val isValid = TimeSlotHelper.isValidSlotRange(slot.startTime, slot.endTime)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 40.dp, height = 30.dp)
                                    .background(
                                        if (isValid) colors.cobaltSoft else colors.dangerSoft,
                                        CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = if (isValid) colors.cobalt else colors.danger,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = LinenCobaltTypography.countPill,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            TimeSlotPickerPill(
                                label = "开始",
                                timeText = slot.startTime,
                                isValid = isValid,
                                onClick = {
                                    haptics.click()
                                    val parsed = TimeSlotHelper.parseTimeOrNull(slot.startTime)
                                    activePick = ActiveSlotTimePick(
                                        slotIndex = idx,
                                        isStart = true,
                                        initialHour = parsed?.hour ?: 8,
                                        initialMinute = parsed?.minute ?: 0,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "–",
                                color = colors.tertiary,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                            TimeSlotPickerPill(
                                label = "结束",
                                timeText = slot.endTime,
                                isValid = isValid,
                                onClick = {
                                    haptics.click()
                                    val parsed = TimeSlotHelper.parseTimeOrNull(slot.endTime)
                                    activePick = ActiveSlotTimePick(
                                        slotIndex = idx,
                                        isStart = false,
                                        initialHour = parsed?.hour ?: 8,
                                        initialMinute = parsed?.minute ?: 45,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (drafts.size > 1) {
                    LinenSecondaryButton(
                        text = "移除第 ${drafts.size} 节",
                        isDanger = true,
                        onClick = {
                            haptics.click()
                            drafts.removeAt(drafts.lastIndex)
                        },
                        modifier = Modifier.weight(0.44f),
                    )
                }
                LinenSecondaryButton(
                    text = "+ 添加第 ${drafts.size + 1} 节",
                    onClick = {
                        if (drafts.size >= 16) {
                            haptics.reject()
                            onValidationError("最多支持 16 节作息时间")
                        } else {
                            haptics.click()
                            val existingEntities = drafts.mapIndexed { i, d ->
                                TimeSlotEntity(
                                    templateId = templateId,
                                    nodeIndex = i + 1,
                                    startTime = d.startTime,
                                    endTime = d.endTime,
                                )
                            }
                            val next = TimeSlotHelper.suggestNextSlot(existingEntities, templateId)
                            drafts.add(TimeSlotDraft(next.nodeIndex, next.startTime, next.endTime))
                        }
                    },
                    modifier = Modifier.weight(0.56f),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        LinenPrimaryButton(
            text = if (isEditing) "保存修改" else "创建作息模板",
            style = LinenPrimaryButtonStyle.WIDE,
            onClick = { attemptSave() },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    val pick = activePick
    tplWheel@ run {
        if (seed == null) return@run
        LinenWheelTimePickerDialog(
            visible = pick != null,
            title = if (pick != null) {
                "第 ${pick.slotIndex + 1} 节 · ${if (pick.isStart) "开始时间" else "结束时间"}"
            } else {
                ""
            },
            initialHour = pick?.initialHour ?: 8,
            initialMinute = pick?.initialMinute ?: 0,
            onDismiss = { activePick = null },
            onConfirm = { hour, minute ->
                val currentPick = pick ?: return@LinenWheelTimePickerDialog
                val formatted = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
                val idx = currentPick.slotIndex
                if (idx in drafts.indices) {
                    val slot = drafts[idx]
                    if (currentPick.isStart) {
                        val updatedEnd = if (!TimeSlotHelper.isValidSlotRange(formatted, slot.endTime)) {
                            TimeSlotHelper.shiftTimeMinutes(formatted, 45L)
                        } else {
                            slot.endTime
                        }
                        drafts[idx] = slot.copy(startTime = formatted, endTime = updatedEnd)
                    } else {
                        if (!TimeSlotHelper.isValidSlotRange(slot.startTime, formatted)) {
                            haptics.reject()
                            onValidationError("结束时间必须晚于开始时间（${slot.startTime}）")
                            return@LinenWheelTimePickerDialog
                        }
                        drafts[idx] = slot.copy(endTime = formatted)
                    }
                }
                activePick = null
            },
        )
    }
}

@Composable
private fun TimeSlotPickerPill(
    label: String,
    timeText: String,
    isValid: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val shape = LinenCobaltRadius.FieldShape
    JellyInteractive(
        spec = JellyTouchSpec.CardAction,
        shape = shape,
        luminousOverlayColor = Color.Transparent,
        luminousRimColor = Color.Transparent,
        onClick = onClick,
        modifier = modifier.height(38.dp),
        surfaceModifier = Modifier
            .background(colors.fieldFill, shape)
            .then(
                if (!isValid) {
                    Modifier.border(0.75.dp, colors.danger, shape)
                } else {
                    Modifier
                },
            ),
        contentPadding = PaddingValues(horizontal = 10.dp),
        hapticOnPress = false,
        hapticOnClick = false,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                color = colors.tertiary,
                style = LinenCobaltTypography.caption,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = timeText,
                color = colors.ink,
                fontFamily = DisplayFontFamily,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                style = LinenCobaltTypography.countPill,
                textAlign = TextAlign.Center,
            )
        }
    }
}
