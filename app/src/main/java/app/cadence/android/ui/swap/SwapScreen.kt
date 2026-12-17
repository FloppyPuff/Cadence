package app.cadence.android.ui.swap

import androidx.activity.compose.BackHandler
import app.cadence.android.ui.motion.LocalContainerHandlesBack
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
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.SwapType
import app.cadence.android.domain.usecase.CalculateCurrentWeekUseCase
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenDatePickerDialog
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenModalBottomSheet
import app.cadence.android.ui.components.LinenModalDialog
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenPrimaryButtonStyle
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenTopBarTonalButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.components.linenSheetDepth
import app.cadence.android.ui.components.rememberLinenSheetDepthState
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import java.time.LocalDate

@Composable
fun SwapScreen(
    schedule: ScheduleTableEntity,
    swaps: List<ScheduleSwapEntity>,
    calculateCurrentWeek: CalculateCurrentWeekUseCase,
    onBack: () -> Unit,
    onSaveSwap: (ScheduleSwapEntity) -> Unit,
    onDeleteSwap: (Long) -> Unit,
    onValidationError: (String) -> Unit,
    onDismissToast: () -> Unit,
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
    val startDate = remember(schedule.startDate) {
        runCatching { LocalDate.parse(schedule.startDate) }.getOrDefault(LocalDate.now())
    }

    var showCreateSheet by remember { mutableStateOf(false) }
    var sheetSession by remember { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<ScheduleSwapEntity?>(null) }
    val sheetDepth = rememberLinenSheetDepthState()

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
                title = "调休与放假",
                onBack = onBack,
                subtitle = schedule.name,
                showDivider = showTopDivider,
                actions = {
                    // 与「课表管理」「作息时间」一致：无论是否有记录都保留稳定入口，形成肌肉记忆
                    LinenTopBarTonalButton(
                        text = "新建",
                        leadingIcon = CadenceLineIcons.Plus,
                        onClick = {
                            onDismissToast()
                            sheetSession++
                            showCreateSheet = true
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
                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    LinenRuledSectionHead(
                        title = "已生效调休记录",
                        countText = "${swaps.size} 条",
                    )

                    if (swaps.isEmpty()) {
                        LinenGroupedCard(clipContent = false) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = CadenceLineIcons.CalendarClock,
                                    contentDescription = null,
                                    tint = colors.secondary,
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "暂无调休或放假记录",
                                    color = colors.ink,
                                    style = LinenCobaltTypography.cardTitle,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(16.dp))
                                LinenPrimaryButton(
                                    text = "添加第一条调休",
                                    leadingIcon = CadenceLineIcons.CalendarClock,
                                    style = LinenPrimaryButtonStyle.PILL,
                                    onClick = {
                        onDismissToast()
                        sheetSession++
                        showCreateSheet = true
                    },
                                )
                            }
                        }
                    } else {
                        LinenGroupedCard(clipContent = false) {
                            Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                            swaps.forEachIndexed { idx, swap ->
                                SwapListRow(
                                    swap = swap,
                                    startDate = startDate,
                                    calculateCurrentWeek = calculateCurrentWeek,
                                    onRequestDelete = {
                                        haptics.reject()
                                        pendingDelete = swap
                                    },
                                )
                            }
                            Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                        }
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(32.dp))
            }
        }

        }

        SwapEditorBottomSheet(
            visible = showCreateSheet,
            sessionId = sheetSession,
            scheduleId = schedule.id,
            startDate = startDate,
            calculateCurrentWeek = calculateCurrentWeek,
            onDismiss = { showCreateSheet = false },
            onDismissFinished = { },
            onValidationError = onValidationError,
            onSave = { entity ->
                onSaveSwap(entity)
                showCreateSheet = false
            },
            depthState = sheetDepth,
        )

        val toDelete = pendingDelete
        LinenModalDialog(
            visible = toDelete != null,
            onDismissRequest = { pendingDelete = null },
            title = "移除调休记录",
            dismissButton = {
                LinenSecondaryButton(
                    text = "取消",
                    onClick = {
                        haptics.click()
                        pendingDelete = null
                    },
                )
            },
            confirmButton = {
                LinenSecondaryButton(
                    text = "确认移除",
                    isDanger = true,
                    onClick = {
                        val item = toDelete ?: return@LinenSecondaryButton
                        haptics.confirm()
                        pendingDelete = null
                        onDeleteSwap(item.id)
                    },
                )
            },
        ) {
            if (toDelete != null) {
                Text(
                    text = toDelete.targetDate,
                    color = colors.secondary,
                    style = LinenCobaltTypography.body,
                )
            }
        }
    }
}

@Composable
private fun SwapListRow(
    swap: ScheduleSwapEntity,
    startDate: LocalDate,
    calculateCurrentWeek: CalculateCurrentWeekUseCase,
    onRequestDelete: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val targetDate = remember(swap.targetDate) { runCatching { LocalDate.parse(swap.targetDate) }.getOrNull() }
    val sourceDate = remember(swap.sourceDate) { swap.sourceDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
    val targetMeta = remember(targetDate, startDate) {
        targetDate?.let { formatDateWithWeek(startDate, it, calculateCurrentWeek) } ?: swap.targetDate
    }
    val detailText = when (swap.swapType) {
        SwapType.DAY_OFF -> "当天放假停课"
        SwapType.REPLACE_WITH_DATE -> {
            val srcText = sourceDate?.let { formatDateWithWeek(startDate, it, calculateCurrentWeek) }
                ?: (swap.sourceDate ?: "--")
            "按 $srcText 课表上课"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = LinenCobaltSpacing.multiLineRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LinenPill(
            text = if (swap.swapType == SwapType.DAY_OFF) "休" else "调",
            tone = if (swap.swapType == SwapType.DAY_OFF) LinenPillTone.DANGER else LinenPillTone.COBALT,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = targetMeta,
                color = colors.ink,
                style = LinenCobaltTypography.rowLabel.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = detailText,
                color = colors.secondary,
                style = LinenCobaltTypography.rowSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (swap.reason.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "备注：${swap.reason}",
                    color = colors.tertiary,
                    style = LinenCobaltTypography.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        JellyInteractive(
            spec = JellyTouchSpec.CardAction,
            shape = CircleShape,
            luminousOverlayColor = Color.Transparent,
            luminousRimColor = Color.Transparent,
            onClick = onRequestDelete,
            modifier = Modifier.size(34.dp),
            surfaceModifier = Modifier
                .background(colors.dangerSoft, CircleShape)
                .border(LinenCobaltStroke.control, colors.dangerBorder, CircleShape),
            contentPadding = PaddingValues(0.dp),
            hapticOnPress = false,
            hapticOnClick = false,
        ) {
            Icon(
                imageVector = CadenceLineIcons.Trash,
                contentDescription = "删除调休",
                tint = colors.danger,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwapEditorBottomSheet(
    visible: Boolean,
    sessionId: Int,
    scheduleId: Long,
    startDate: LocalDate,
    calculateCurrentWeek: CalculateCurrentWeekUseCase,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onValidationError: (String) -> Unit,
    onSave: (ScheduleSwapEntity) -> Unit,
    depthState: app.cadence.android.ui.components.LinenSheetDepthState,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val today = remember(sessionId) { LocalDate.now() }

    var typeIndex by remember(sessionId) { mutableIntStateOf(0) } // 0=DAY_OFF, 1=REPLACE_WITH_DATE
    var targetDate by remember(sessionId) { mutableStateOf(today) }
    var sourceDate by remember(sessionId) { mutableStateOf(today.minusDays(1)) }
    var reason by remember(sessionId) { mutableStateOf("") }
    var pickingField by remember(sessionId) { mutableStateOf<String?>(null) } // "target" | "source"

    val reasonPresets = remember { listOf("国庆放假", "五一调休", "清明放假", "端午放假", "运动会停课") }

    LinenModalBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
        depthState = depthState,
        containerColor = if (colors.isDark) colors.paper else colors.card,
    ) {
        Text(
            text = "添加临时调休 / 放假",
            color = colors.ink,
            style = LinenCobaltTypography.sectionHead,
        )
        Spacer(Modifier.height(14.dp))

        LinenSegmentedPillRow(
            options = listOf("放假停课", "调休换课"),
            selectedIndex = typeIndex,
            onSelect = { typeIndex = it },
        )

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (colors.isDark) {
                        Modifier
                            .background(colors.card, LinenCobaltRadius.CardShape)
                            .padding(LinenCobaltSpacing.cardPadding)
                    } else {
                        Modifier
                    },
                ),
        ) {
            LinenFormCaption(text = if (typeIndex == 0) "放假日期" else "受影响的目标日期")
            DateFieldRow(
                text = formatDateWithWeek(startDate, targetDate, calculateCurrentWeek),
                onClick = {
                    haptics.click()
                    pickingField = "target"
                },
            )

            if (typeIndex == 1) {
                Spacer(Modifier.height(14.dp))
                LinenFormCaption(text = "借用哪一天的课程安排")
                DateFieldRow(
                    text = formatDateWithWeek(startDate, sourceDate, calculateCurrentWeek),
                    onClick = {
                        haptics.click()
                        pickingField = "source"
                    },
                )
            }

            Spacer(Modifier.height(14.dp))
            LinenFormCaption(text = "原因备注")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .background(colors.fieldFill, LinenCobaltRadius.FieldShape)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (reason.isEmpty()) {
                    Text(
                        text = "选填",
                        color = colors.tertiary,
                        style = LinenCobaltTypography.body,
                    )
                }
                BasicTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    singleLine = true,
                    textStyle = LinenCobaltTypography.body.copy(color = colors.ink),
                    cursorBrush = SolidColor(colors.cobalt),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                reasonPresets.forEach { preset ->
                    val selected = reason == preset
                    LinenPill(
                        text = preset,
                        tone = if (selected) LinenPillTone.COBALT else LinenPillTone.NEUTRAL,
                        containerColor = if (selected) {
                            colors.cardActionAccentBg
                        } else {
                            colors.cardActionNeutralBg
                        },
                        borderColor = Color.Transparent,
                        contentColor = if (selected) colors.cardActionAccentFg else colors.secondary,
                        onClick = {
                            haptics.tick()
                            reason = preset
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        LinenPrimaryButton(
            text = "保存调休规则",
            style = LinenPrimaryButtonStyle.WIDE,
            onClick = {
                if (typeIndex == 1 && sourceDate == targetDate) {
                    haptics.reject()
                    onValidationError("目标日期与借用来源日期不能相同")
                    return@LinenPrimaryButton
                }
                val swapType = if (typeIndex == 0) SwapType.DAY_OFF else SwapType.REPLACE_WITH_DATE
                haptics.confirm()
                onSave(
                    ScheduleSwapEntity(
                        scheduleId = scheduleId,
                        targetDate = targetDate.toString(),
                        swapType = swapType,
                        sourceDate = if (swapType == SwapType.REPLACE_WITH_DATE) sourceDate.toString() else null,
                        reason = reason.trim(),
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    val pickerDate = if (pickingField == "source") sourceDate else targetDate
    val pickerTitle = when {
        pickingField == "source" -> "选择借用课程的日期"
        typeIndex == 0 -> "选择放假日期"
        else -> "选择受影响的目标日期"
    }
    LinenDatePickerDialog(
        visible = pickingField != null,
        title = pickerTitle,
        initialDate = pickerDate,
        onDismiss = { pickingField = null },
        onConfirm = { picked ->
            when (pickingField) {
                "target" -> targetDate = picked
                "source" -> sourceDate = picked
            }
            pickingField = null
        },
    )
}

@Composable
private fun DateFieldRow(
    text: String,
    onClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(colors.fieldFill, LinenCobaltRadius.FieldShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = CadenceLineIcons.CalendarGrid,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = colors.ink,
            style = LinenCobaltTypography.mono,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "选择",
            color = colors.cobalt,
            style = LinenCobaltTypography.rowSub.copy(fontWeight = FontWeight.SemiBold),
        )
    }
}

private fun formatDateWithWeek(
    startDate: LocalDate,
    date: LocalDate,
    calculateCurrentWeek: CalculateCurrentWeekUseCase,
): String {
    val (week, dayOfWeek) = calculateCurrentWeek.weekAndDayForDate(startDate, date)
    val weekPart = if (week > 0) "第 $week 周" else "未开学"
    return "$date · $weekPart ${WeekRangeFormatter.dayOfWeekFullLabel(dayOfWeek)}"
}
