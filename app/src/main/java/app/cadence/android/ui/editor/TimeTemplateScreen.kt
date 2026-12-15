package app.cadence.android.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import app.cadence.android.ui.motion.LocalContainerHandlesBack
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.data.local.db.DefaultScheduleSeeder
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateWithSlots
import app.cadence.android.domain.util.TimeSlotHelper
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenCardActionButton
import app.cadence.android.ui.components.LinenCardActionTone
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenModalDialog
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenTopBarPrimaryButton
import app.cadence.android.ui.components.LinenTopBarTonalButton
import app.cadence.android.ui.components.LinenWheelTimePickerDialog
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.PredictiveBackVelocityTracker
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private data class TemplateEditorSeed(
    val templateId: Long = 0L,
    val initialName: String,
    val initialSlots: List<TimeSlotEntity>,
)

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
    var editorSeed by remember { mutableStateOf<TemplateEditorSeed?>(null) }
    var renderedSeed by remember { mutableStateOf<TemplateEditorSeed?>(null) }
    var pendingDelete by remember { mutableStateOf<TimeTableTemplateEntity?>(null) }
    val backProgress = remember { Animatable(0f) }
    val pushProgress = remember { Animatable(0f) }
    val pendingExitVelocity = remember { mutableFloatStateOf(0f) }
    val predictiveVelocityTracker = remember { PredictiveBackVelocityTracker() }
    // 页面底色不透明度与前景内容透明度分离：底色首帧即不透明，避免透出底层列表文字
    val pageAlpha = remember { Animatable(0f) }
    val editorAlpha = remember { Animatable(0f) }
    val backScope = rememberCoroutineScope()
    val speed = rememberEffectiveMotionSpeed()
    val density = LocalDensity.current
    val enterOffsetPx = with(density) { 28.dp.roundToPx() }
    val listShiftPx = with(density) { 12.dp.toPx() }
    val motionEnabled = CadenceMotion.isMotionEnabled(speed)
    val interactiveSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.Interactive, speed)
    val surfaceSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.Surface, speed)
    val exitSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.ContainerExit, speed)
    val pushEnterSpec = if (motionEnabled) surfaceSpring else tween<Float>(0)
    val pushExitSpec = if (motionEnabled) exitSpring else tween<Float>(0)
    val editorFadeInMs = CadenceMotion.effectsEnterMs(speed, baseMs = 110)
    val editorPageFadeOutMs = CadenceMotion.effectsExitMs(speed, baseMs = 220)
    val editorShape = remember { RoundedCornerShape(20.dp) }
    val overlayInteraction = remember { MutableInteractionSource() }
    val handledByContainer = LocalContainerHandlesBack.current
    val currentSeed = editorSeed
    if (currentSeed != null) {
        PredictiveBackHandler { backEvents ->
            predictiveVelocityTracker.reset()
            pendingExitVelocity.floatValue = 0f
            try {
                backEvents.collect { event ->
                    // 侧滑实时驱动编辑页右移、底层列表同步回正；不额外淡出编辑页，避免透出叠字
                    val clamped = event.progress.coerceIn(0f, 1f)
                    predictiveVelocityTracker.record(clamped)
                    backProgress.snapTo(clamped)
                }
                // 确认退出：pushProgress 目标为 1f -> 0f，directionSign = -1f 传入负向初速
                pendingExitVelocity.floatValue = predictiveVelocityTracker.computeReleaseVelocity(directionSign = -1f)
                editorSeed = null
            } catch (_: CancellationException) {
                predictiveVelocityTracker.reset()
                pendingExitVelocity.floatValue = 0f
                backScope.launch {
                    backProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = interactiveSpring,
                    )
                }
            }
        }
    } else if (!handledByContainer) {
        BackHandler(onBack = onBack)
    }
    LaunchedEffect(currentSeed) {
        if (currentSeed != null) {
            renderedSeed = currentSeed
            predictiveVelocityTracker.reset()
            pendingExitVelocity.floatValue = 0f
            backProgress.snapTo(0f)
            pageAlpha.snapTo(1f)
            if (pushProgress.value < 0.99f) editorAlpha.snapTo(0.25f)
            // Opaque Shared-Axis Push：页面底色首帧即不透明，前景内容 110ms 拉满；
            // 编辑页与列表同步微推，全程无黑窗、无底层文字透出。
            coroutineScope {
                launch { pushProgress.animateTo(1f, pushEnterSpec) }
                launch {
                    editorAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = editorFadeInMs,
                            easing = CadenceMotion.EffectsEnterEasing,
                        ),
                    )
                }
            }
        } else if (renderedSeed != null) {
            val exitVelocity = if (motionEnabled) pendingExitVelocity.floatValue else 0f
            coroutineScope {
                launch {
                    pushProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = pushExitSpec,
                        initialVelocity = exitVelocity,
                    )
                }
                launch {
                    pageAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = editorPageFadeOutMs,
                            easing = CadenceMotion.EffectsExitEasing,
                        ),
                    )
                    // 页面底色淡至 0 即卸载编辑页，避免不可见容器继续拦截列表点击
                    if (editorSeed == null) renderedSeed = null
                }
            }
            if (editorSeed == null) {
                pendingExitVelocity.floatValue = 0f
                editorAlpha.snapTo(0f)
                pageAlpha.snapTo(0f)
                pushProgress.snapTo(0f)
            }
        }
    }

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scrollState = rememberScrollState()
    val topHairline = colors.hairline
    val usageByTemplate = remember(allSchedules) {
        allSchedules.groupingBy { it.timeTableTemplateId }.eachCount()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (renderedSeed != null) {
                        Modifier.graphicsLayer {
                            val visual = pushProgress.value * (1f - backProgress.value)
                            alpha = 1f - 0.18f * visual
                            translationX = -listShiftPx * visual
                        }
                    } else {
                        Modifier
                    },
                ),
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
                    text = "作息时间",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead,
                    modifier = Modifier.weight(1f),
                )
                LinenTopBarTonalButton(
                    text = "新建",
                    leadingIcon = CadenceLineIcons.Plus,
                    onClick = {
                        editorSeed = TemplateEditorSeed(
                            templateId = 0L,
                            initialName = "夏令时作息",
                            initialSlots = DefaultScheduleSeeder.buildDefaultTimeSlots(0L),
                        )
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
                                        LinenStatusBadge(text = "当前课表使用", isSuccess = true)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "共 ${sorted.size} 节 · $firstStart – $lastEnd · 已绑定 $boundCount 个课表",
                                    color = colors.secondary,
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
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!isBoundActive && activeSchedule != null) {
                                        LinenCardActionButton(
                                            label = "应用到当前课表",
                                            tone = LinenCardActionTone.ACCENT,
                                            onClick = { onBindTemplateToActiveSchedule(item.template.id) },
                                        )
                                    }
                                    LinenCardActionButton(
                                        icon = CadenceLineIcons.Copy,
                                        label = "复制",
                                        tone = LinenCardActionTone.NEUTRAL,
                                        onClick = {
                                            editorSeed = TemplateEditorSeed(
                                                templateId = 0L,
                                                initialName = "${item.template.name} (副本)",
                                                initialSlots = sorted.map { it.copy(id = 0L, templateId = 0L) },
                                            )
                                        },
                                    )
                                    LinenCardActionButton(
                                        icon = CadenceLineIcons.Edit,
                                        label = "编辑",
                                        tone = LinenCardActionTone.NEUTRAL,
                                        onClick = {
                                            editorSeed = TemplateEditorSeed(
                                                templateId = item.template.id,
                                                initialName = item.template.name,
                                                initialSlots = sorted,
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
                    Text(
                        text = "支持自定义多套作息模板并绑定至不同课表。",
                        color = colors.tertiary,
                        style = LinenCobaltTypography.caption,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(32.dp))
            }
        }

        // 系统手势条底部纯净遮罩：置顶于列表之上，确保多套作息卡片或滚近底边时手势条区域完全由画布色封底
        TimeTemplateBottomSafeScrim(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(2f),
        )
        }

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
        ) {
            if (toDelete != null) {
                Text(
                    text = "确认要永久删除这套作息时间模板吗？",
                    color = colors.secondary,
                    style = LinenCobaltTypography.body,
                )
            }
        }

        val seed = renderedSeed
        if (seed != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val visual = pushProgress.value * (1f - backProgress.value)
                        translationX = (1f - visual) * enterOffsetPx
                        alpha = pageAlpha.value
                        val p = backProgress.value
                        val s = 1f - 0.04f * p
                        scaleX = s
                        scaleY = s
                        shape = editorShape
                        clip = p > 0.001f
                    }
                    // 编辑页显式铺不透明页面底色：首帧即遮住列表文字，杜绝深色模式黑/透底空窗
                    .background(colors.paper)
                    .clickable(
                        interactionSource = overlayInteraction,
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = editorAlpha.value },
                ) {
                    TimeTemplateEditorView(
                        seed = seed,
                        onBack = { editorSeed = null },
                        onValidationError = onValidationError,
                        onSave = { entity, slots ->
                            onSaveTemplate(entity, slots)
                            editorSeed = null
                        },
                    )
                }
            }
        }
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
private fun TimeTemplateEditorView(
    seed: TemplateEditorSeed,
    onBack: () -> Unit,
    onValidationError: (String) -> Unit,
    onSave: (TimeTableTemplateEntity, List<TimeSlotEntity>) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scrollState = rememberScrollState()
    val topHairline = colors.hairline

    var name by remember(seed) { mutableStateOf(seed.initialName) }
    var activePick by remember { mutableStateOf<ActiveSlotTimePick?>(null) }
    val drafts = remember(seed) {
        mutableStateListOf<TimeSlotDraft>().apply {
            val base = seed.initialSlots.sortedBy { it.nodeIndex }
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
                    templateId = seed.templateId,
                    nodeIndex = idx + 1,
                    startTime = TimeSlotHelper.formatTime(start),
                    endTime = TimeSlotHelper.formatTime(end),
                ),
            )
        }
        haptics.confirm()
        onSave(
            TimeTableTemplateEntity(id = seed.templateId, name = trimmedName),
            normalizedSlots,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                text = if (seed.templateId == 0L) "新建作息模板" else "编辑作息模板",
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
                LinenGroupedCard {
                    Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                        LinenFormCaption(text = "模板名称 *")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .background(colors.well, LinenCobaltRadius.FieldShape)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (name.isEmpty()) {
                                Text(
                                    text = "如：冬令时 / 夏令时",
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
                }

                Spacer(Modifier.height(20.dp))

                LinenRuledSectionHead(
                    title = "每日节次时间（点击时间滚轮调节）",
                    countText = "共 ${drafts.size} 节",
                )

                LinenGroupedCard {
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
                        if (idx < drafts.lastIndex) {
                            LinenInsetDivider()
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                        templateId = seed.templateId,
                                        nodeIndex = i + 1,
                                        startTime = d.startTime,
                                        endTime = d.endTime,
                                    )
                                }
                                val next = TimeSlotHelper.suggestNextSlot(existingEntities, seed.templateId)
                                drafts.add(TimeSlotDraft(next.nodeIndex, next.startTime, next.endTime))
                            }
                        },
                        modifier = Modifier.weight(0.56f),
                    )
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(36.dp))
        }
        }

        // 编辑态长列表同样覆盖系统手势条底部，杜绝第 12 节卡片/胶囊圆弧在手势条下方露头
        TimeTemplateBottomSafeScrim(modifier = Modifier.align(Alignment.BottomCenter))

        // 双滚轮时间选择弹窗
        val pick = activePick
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
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .height(38.dp)
            .linenPressScale(interaction, pressedScale = 0.96f)
            .background(colors.well, LinenCobaltRadius.FieldShape)
            .then(
                if (!isValid) {
                    Modifier.border(0.75.dp, colors.danger, LinenCobaltRadius.FieldShape)
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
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

@Composable
private fun TimeTemplateBottomSafeScrim(
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val fadeBrush = remember(colors.paper) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to colors.paper.copy(alpha = 0f),
                1.0f to colors.paper,
            ),
        )
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(fadeBrush),
        )
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.paper)
                .navigationBarsPadding(),
        )
    }
}

