package app.cadence.android.ui.importexport

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.data.parser.ParseConfidence
import app.cadence.android.data.parser.ParsedCourseItem
import app.cadence.android.data.parser.PdfParseResult
import app.cadence.android.data.parser.WeeksExpressionParser
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenModalBottomSheet
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.CadenceGlassPreset
import app.cadence.android.ui.components.LinenGlassScaffold
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.cadenceGlassSurface
import app.cadence.android.ui.components.LinenStaggeredItem
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenStatusBadgeTone
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion

@Composable
fun PdfImportReviewScreen(
    parseResult: PdfParseResult,
    activeScheduleName: String,
    onBack: () -> Unit,
    onImportToCurrent: (items: List<ParsedCourseItem>, mergeSameName: Boolean) -> Unit,
    onImportAsNew: (items: List<ParsedCourseItem>, newScheduleName: String, mergeSameName: Boolean) -> Unit,
    onValidationError: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val topHairline = colors.hairline.copy(alpha = 0.72f)
    val listState = rememberLazyListState()
    val topDividerThresholdPx = with(LocalDensity.current) { 6.dp.toPx() }
    val showTopDivider by remember(listState, topDividerThresholdPx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
                listState.firstVisibleItemScrollOffset > topDividerThresholdPx
        }
    }
    val showBottomDivider by remember(listState) {
        derivedStateOf { listState.canScrollForward }
    }
    val bottomDividerAlpha by animateFloatAsState(
        targetValue = if (showBottomDivider) 1f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else if (showBottomDivider) {
            tween(durationMillis = 160)
        } else {
            tween(durationMillis = 110)
        },
        label = "pdfBottomDividerAlpha",
    )

    val editableItems = remember(parseResult) {
        mutableStateListOf<ParsedCourseItem>().apply { addAll(parseResult.items) }
    }
    var mergeSameName by remember { mutableStateOf(true) }
    var newScheduleName by remember(parseResult) {
        mutableStateOf(parseResult.suggestedScheduleName ?: "PDF 导入课表")
    }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var quickEditVisible by remember { mutableStateOf(false) }
    var quickEditSession by remember { mutableIntStateOf(0) }
    var quickEditItem by remember { mutableStateOf<ParsedCourseItem?>(null) }

    val uniqueCourseCount = remember(editableItems.toList(), mergeSameName) {
        if (mergeSameName) editableItems.map { it.name.trim() }.distinct().size else editableItems.size
    }
    val warningCount = remember(editableItems.toList()) {
        editableItems.count { it.confidence == ParseConfidence.NEEDS_REVIEW }
    }

    fun validateBeforeImport(): Boolean {
        if (editableItems.isEmpty()) {
            haptics.reject()
            onValidationError("没有可导入的课程")
            return false
        }
        val missingWeeks = editableItems.indexOfFirst { it.weeks.isEmpty() }
        if (missingWeeks >= 0) {
            haptics.reject()
            onValidationError("「${editableItems[missingWeeks].name}」缺少周次，请先补充")
            return false
        }
        return true
    }

    LinenGlassScaffold(
        scrollInvalidationProvider = {
            (listState.firstVisibleItemIndex shl 14) xor listState.firstVisibleItemScrollOffset
        },
        topBar = {
            LinenSecondaryTopBar(
                title = "核对课程",
                onBack = onBack,
                subtitle = "${editableItems.size} 条 · $uniqueCourseCount 门课",
                showDivider = showTopDivider,
                actions = {
                    if (warningCount > 0) {
                        LinenPill(text = "$warningCount 项待核对", tone = LinenPillTone.DANGER)
                    } else if (editableItems.isNotEmpty()) {
                        LinenStatusBadge(
                            text = "识别正常",
                            tone = LinenStatusBadgeTone.SUCCESS,
                        )
                    }
                },
            )
        },
        bottomBar = {
            // 底部毛玻璃导入操作栏
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .cadenceGlassSurface(
                        shape = androidx.compose.ui.graphics.RectangleShape,
                        preset = CadenceGlassPreset.BOTTOM_BAR,
                        tintColor = colors.card,
                    )
                    .drawBehind {
                        if (bottomDividerAlpha > 0.005f) {
                            drawRect(
                                color = topHairline.copy(alpha = topHairline.alpha * bottomDividerAlpha),
                                topLeft = Offset.Zero,
                                size = Size(size.width, 0.75.dp.toPx()),
                            )
                        }
                    }
                    .navigationBarsPadding()
                    .padding(horizontal = LinenCobaltSpacing.margin, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinenSecondaryButton(
                        text = "导入到当前课表",
                        onClick = {
                            if (validateBeforeImport()) {
                                onImportToCurrent(editableItems.toList(), mergeSameName)
                            }
                        },
                        modifier = Modifier.weight(0.46f),
                    )
                    LinenPrimaryButton(
                        text = "导入为新课表",
                        onClick = {
                            if (validateBeforeImport()) {
                                onImportAsNew(
                                    editableItems.toList(),
                                    newScheduleName.trim().ifBlank { "PDF 导入课表" },
                                    mergeSameName,
                                )
                            }
                        },
                        modifier = Modifier.weight(0.54f),
                    )
                }
                Text(
                    text = "当前课表：$activeScheduleName",
                    color = colors.tertiary,
                    style = LinenCobaltTypography.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        overlays = {
            ParsedItemQuickEditSheet(
                visible = quickEditVisible,
                sessionId = quickEditSession,
                item = quickEditItem,
                onDismiss = { quickEditVisible = false },
                onDismissFinished = {
                    editingIndex = null
                    quickEditItem = null
                },
                onSave = { updated ->
                    val editIdx = editingIndex
                    if (editIdx != null && editIdx in editableItems.indices) {
                        editableItems[editIdx] = updated
                    }
                    quickEditVisible = false
                },
            )
        },
    ) { topBarHeight, bottomBarHeight ->
        // 解析结果滚动列表
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = topBarHeight, bottom = bottomBarHeight),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = LinenCobaltSpacing.margin),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header_controls") {
                Spacer(Modifier.height(14.dp))
                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    LinenGroupedCard {
                        Column(
                            modifier = Modifier.padding(
                                start = LinenCobaltSpacing.cardPadding,
                                end = LinenCobaltSpacing.cardPadding,
                                top = LinenCobaltSpacing.cardPadding,
                            ),
                        ) {
                            LinenFormCaption(text = "新课表名称")
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .background(colors.well, LinenCobaltRadius.FieldShape)
                                    .border(0.75.dp, colors.hairline, LinenCobaltRadius.FieldShape)
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                BasicTextField(
                                    value = newScheduleName,
                                    onValueChange = { newScheduleName = it },
                                    singleLine = true,
                                    textStyle = LinenCobaltTypography.body.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.cobalt),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                        LinenSwitchRow(
                            icon = Icons.AutoMirrored.Rounded.MergeType,
                            label = "合并同名课程",
                            checked = mergeSameName,
                            onCheckedChange = { mergeSameName = it },
                        )
                    }

                    if (parseResult.unscheduledNotes.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.cobaltSoft, LinenCobaltRadius.FieldShape)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "其他课程（${parseResult.unscheduledNotes.size} 门，无固定时间）：",
                                    color = colors.cobalt,
                                    style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                                )
                                parseResult.unscheduledNotes.forEach { note ->
                                    Text(
                                        text = "• $note",
                                        color = colors.text,
                                        style = LinenCobaltTypography.caption,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    LinenRuledSectionHead(
                        title = "课程列表",
                        countText = "${editableItems.size} 条",
                    )
                }
            }

            if (editableItems.isEmpty()) {
                item(key = "empty") {
                    LinenGroupedCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "未识别到课程",
                                color = colors.ink,
                                style = LinenCobaltTypography.cardTitle,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "暂不支持扫描版 PDF",
                                color = colors.secondary,
                                style = LinenCobaltTypography.rowSub,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = editableItems,
                    key = { _, item -> item.localId },
                ) { index, item ->
                    LinenStaggeredItem(visible = true, index = index.coerceAtMost(10)) {
                        ParsedCourseReviewCard(
                            item = item,
                            onEdit = {
                                haptics.click()
                                editingIndex = index
                                quickEditItem = item
                                quickEditSession++
                                quickEditVisible = true
                            },
                            onRemove = {
                                haptics.click()
                                editableItems.removeAt(index)
                            },
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun ParsedCourseReviewCard(
    item: ParsedCourseItem,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val hasWarn = item.confidence == ParseConfidence.NEEDS_REVIEW
    val nodeStr = if (item.startNode == item.endNode) {
        "第${item.startNode}节"
    } else {
        "${item.startNode}-${item.endNode}节"
    }

    LinenGroupedCard(clipContent = false) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.name,
                    color = colors.ink,
                    style = LinenCobaltTypography.cardTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (hasWarn) {
                    LinenPill(text = "待核对", tone = LinenPillTone.DANGER)
                } else {
                    LinenStatusBadge(text = "通过", tone = LinenStatusBadgeTone.SUCCESS)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LinenPill(
                    text = "${WeekRangeFormatter.dayOfWeekFullLabel(item.dayOfWeek)} $nodeStr",
                    tone = LinenPillTone.COBALT,
                )
                LinenPill(
                    text = WeekRangeFormatter.format(item.weeks),
                    tone = if (item.weeks.isEmpty()) LinenPillTone.DANGER else LinenPillTone.NEUTRAL,
                )
                if (item.natureTag.isNotEmpty() && item.natureTag != "理论") {
                    LinenPill(text = item.natureTag, tone = LinenPillTone.NEUTRAL)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = listOfNotNull(
                    item.room.takeIf { it.isNotBlank() }?.let { "教室：$it" },
                    item.teacher.takeIf { it.isNotBlank() }?.let { "教师：$it" },
                ).joinToString("  ·  ").ifEmpty { "未识别教室和教师" },
                color = colors.secondary,
                style = LinenCobaltTypography.rowSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasWarn) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.dangerSoft, LinenCobaltRadius.FieldShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = item.warnings.joinToString("、"),
                        color = colors.danger,
                        style = LinenCobaltTypography.caption,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReviewRowAction(icon = Icons.Rounded.Edit, label = "编辑", onClick = onEdit)
                Spacer(Modifier.width(8.dp))
                ReviewRowAction(icon = Icons.Rounded.DeleteOutline, label = "删除", isDanger = true, onClick = onRemove)
            }
        }
    }
}

@Composable
private fun ReviewRowAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    isDanger: Boolean = false,
) {
    val colors = LocalLinenColors.current
    val bg = if (isDanger) colors.dangerSoft else colors.well
    val fg = if (isDanger) colors.danger else colors.text

    JellyInteractive(
        spec = JellyTouchSpec.CardAction,
        shape = CircleShape,
        luminousOverlayColor = Color.Transparent,
        luminousRimColor = Color.Transparent,
        onClick = onClick,
        surfaceModifier = Modifier.background(bg, CircleShape),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
        hapticOnPress = false,
        hapticOnClick = false,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                color = fg,
                style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ParsedItemQuickEditSheet(
    visible: Boolean,
    sessionId: Int,
    item: ParsedCourseItem?,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onSave: (ParsedCourseItem) -> Unit,
) {
    val current = item ?: return
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current

    var name by remember(sessionId) { mutableStateOf(current.name) }
    var dayOfWeek by remember(sessionId) { mutableIntStateOf(current.dayOfWeek) }
    var startNodeText by remember(sessionId) { mutableStateOf(current.startNode.toString()) }
    var endNodeText by remember(sessionId) { mutableStateOf(current.endNode.toString()) }
    var weeksExpr by remember(sessionId) { mutableStateOf(WeekRangeFormatter.format(current.weeks)) }
    var room by remember(sessionId) { mutableStateOf(current.room) }
    var teacher by remember(sessionId) { mutableStateOf(current.teacher) }

    val previewWeeks = remember(weeksExpr) { WeeksExpressionParser.parse(weeksExpr) }

    LinenModalBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        Text(
            text = "编辑课程",
            color = colors.ink,
            style = LinenCobaltTypography.sectionHead,
        )
        Spacer(Modifier.height(14.dp))

        LinenFormCaption(text = "课程名称")
        SheetFieldInput(value = name, onValueChange = { name = it })

        Spacer(Modifier.height(12.dp))
        LinenFormCaption(text = "星期")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (d in 1..7) {
                val sel = dayOfWeek == d
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .linenPressScale(interaction, pressedScale = 0.92f)
                        .background(if (sel) colors.cobaltFill else colors.card, LinenCobaltRadius.FieldShape)
                        .border(0.75.dp, if (sel) colors.cobaltFill else colors.hairline, LinenCobaltRadius.FieldShape)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.RadioButton,
                        ) {
                            haptics.tick()
                            dayOfWeek = d
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = WeekRangeFormatter.dayOfWeekShortLabel(d),
                        color = if (sel) colors.onCobalt else colors.ink,
                        fontFamily = LinenUiFont,
                        fontSize = 13.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                LinenFormCaption(text = "起始节次")
                SheetFieldInput(value = startNodeText, onValueChange = { startNodeText = it }, placeholder = "1")
            }
            Column(modifier = Modifier.weight(1f)) {
                LinenFormCaption(text = "结束节次")
                SheetFieldInput(value = endNodeText, onValueChange = { endNodeText = it }, placeholder = "2")
            }
        }

        Spacer(Modifier.height(12.dp))
        LinenFormCaption(text = "周次")
        SheetFieldInput(value = weeksExpr, onValueChange = { weeksExpr = it }, placeholder = "1-16周")
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (previewWeeks.isEmpty()) "周次格式无法识别" else "${WeekRangeFormatter.format(previewWeeks)}（共 ${previewWeeks.size} 周）",
            color = if (previewWeeks.isEmpty()) colors.danger else colors.cobalt,
            style = LinenCobaltTypography.caption,
        )

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                LinenFormCaption(text = "教室")
                SheetFieldInput(value = room, onValueChange = { room = it })
            }
            Column(modifier = Modifier.weight(1f)) {
                LinenFormCaption(text = "教师")
                SheetFieldInput(value = teacher, onValueChange = { teacher = it })
            }
        }

        Spacer(Modifier.height(18.dp))
        LinenPrimaryButton(
            text = "保存",
            style = app.cadence.android.ui.components.LinenPrimaryButtonStyle.WIDE,
            onClick = {
                val start = (startNodeText.trim().toIntOrNull() ?: current.startNode).coerceIn(1, 16)
                val end = (endNodeText.trim().toIntOrNull() ?: current.endNode).coerceIn(start, 16)
                val parsedW = WeeksExpressionParser.parse(weeksExpr)
                val newWarnings = buildList {
                    if (name.isBlank()) add("缺少课程名")
                    if (parsedW.isEmpty()) add("缺少周次")
                    if (room.isBlank()) add("缺少教室")
                }
                haptics.confirm()
                onSave(
                    current.copy(
                        name = name.trim().ifBlank { "未命名课程" },
                        dayOfWeek = dayOfWeek,
                        startNode = start,
                        endNode = end,
                        weeks = parsedW,
                        room = room.trim(),
                        teacher = teacher.trim(),
                        warnings = newWarnings,
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SheetFieldInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String? = null,
) {
    val colors = LocalLinenColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(colors.card, LinenCobaltRadius.FieldShape)
            .border(0.75.dp, colors.hairline, LinenCobaltRadius.FieldShape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty() && !placeholder.isNullOrEmpty()) {
            Text(text = placeholder, color = colors.tertiary, style = LinenCobaltTypography.body)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = LinenCobaltTypography.body.copy(color = colors.ink, fontSize = 14.sp),
            cursorBrush = SolidColor(colors.cobalt),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
