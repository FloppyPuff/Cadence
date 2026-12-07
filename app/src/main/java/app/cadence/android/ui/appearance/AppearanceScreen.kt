package app.cadence.android.ui.appearance

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.data.local.db.entity.ScheduleAppearance
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.CourseGridCard
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenSliderRow
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenThemeMode
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AppearanceScreen(
    schedule: ScheduleTableEntity,
    themeMode: LinenThemeMode,
    useDynamicColor: Boolean,
    onBack: () -> Unit,
    onUpdateSchedule: (ScheduleTableEntity) -> Unit,
    onThemeModeChange: (LinenThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onToast: (String, Boolean) -> Unit,
) {
    BackHandler(onBack = onBack)

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val topHairline = colors.hairline.copy(alpha = 0.72f)

    // 滑块使用本地即时状态实现 120Hz 实时预览，松手时统一持久化
    var bgPath by remember(schedule.id, schedule.appearance.backgroundUri) {
        mutableStateOf(schedule.appearance.backgroundUri)
    }
    var blurRadius by remember(schedule.id, schedule.appearance.backgroundBlurRadius) {
        mutableFloatStateOf(schedule.appearance.backgroundBlurRadius)
    }
    var dimAlpha by remember(schedule.id, schedule.appearance.backgroundDimAlpha) {
        mutableFloatStateOf(schedule.appearance.backgroundDimAlpha)
    }
    var nodeHeightDp by remember(schedule.id, schedule.appearance.nodeHeightDp) {
        mutableIntStateOf(schedule.appearance.nodeHeightDp)
    }
    var cardCornerDp by remember(schedule.id, schedule.appearance.cardCornerRadiusDp) {
        mutableIntStateOf(schedule.appearance.cardCornerRadiusDp)
    }
    var cardAlpha by remember(schedule.id, schedule.appearance.cardAlpha) {
        mutableFloatStateOf(schedule.appearance.cardAlpha)
    }
    var fontSizeSp by remember(schedule.id, schedule.appearance.fontSizeSp) {
        mutableIntStateOf(schedule.appearance.fontSizeSp)
    }
    var showGridLines by remember(schedule.id, schedule.appearance.showGridLines) {
        mutableStateOf(schedule.appearance.showGridLines)
    }
    var showTeacher by remember(schedule.id, schedule.appearance.showTeacherOnCard) {
        mutableStateOf(schedule.appearance.showTeacherOnCard)
    }
    var showWeekend by remember(schedule.id, schedule.showWeekend) {
        mutableStateOf(schedule.showWeekend)
    }
    var showNonCurrent by remember(schedule.id, schedule.showNonCurrentWeekCourses) {
        mutableStateOf(schedule.showNonCurrentWeekCourses)
    }

    fun persistCurrent(
        newBgPath: String? = bgPath,
        newBlur: Float = blurRadius,
        newDim: Float = dimAlpha,
        newNodeHeight: Int = nodeHeightDp,
        newCorner: Int = cardCornerDp,
        newCardAlpha: Float = cardAlpha,
        newFontSize: Int = fontSizeSp,
        newGridLines: Boolean = showGridLines,
        newShowTeacher: Boolean = showTeacher,
        newShowWeekend: Boolean = showWeekend,
        newShowNonCurrent: Boolean = showNonCurrent,
    ) {
        onUpdateSchedule(
            schedule.copy(
                showWeekend = newShowWeekend,
                showNonCurrentWeekCourses = newShowNonCurrent,
                appearance = ScheduleAppearance(
                    backgroundUri = newBgPath,
                    backgroundBlurRadius = newBlur.coerceIn(0f, 25f),
                    backgroundDimAlpha = newDim.coerceIn(0f, 0.8f),
                    nodeHeightDp = newNodeHeight.coerceIn(42, 84),
                    cardCornerRadiusDp = newCorner.coerceIn(4, 16),
                    cardAlpha = newCardAlpha.coerceIn(0.3f, 1.0f),
                    fontSizeSp = newFontSize.coerceIn(10, 15),
                    showGridLines = newGridLines,
                    showTeacherOnCard = newShowTeacher,
                ),
            ),
        )
    }

    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var reCroppingExisting by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            reCroppingExisting = false
            pendingCropUri = uri
        }
    }

    if (pendingCropUri != null || (reCroppingExisting && !bgPath.isNullOrBlank())) {
        BackgroundCropScreen(
            sourceUri = pendingCropUri,
            existingFilePath = if (reCroppingExisting) bgPath else null,
            scheduleId = schedule.id,
            previousPath = bgPath,
            dimAlpha = dimAlpha,
            cardCornerDp = cardCornerDp,
            cardAlpha = cardAlpha,
            fontSizeSp = fontSizeSp,
            showGridLines = showGridLines,
            showTeacher = showTeacher,
            onCancel = {
                pendingCropUri = null
                reCroppingExisting = false
            },
            onCroppedSaved = { savedPath ->
                pendingCropUri = null
                reCroppingExisting = false
                bgPath = savedPath
                persistCurrent(newBgPath = savedPath)
                onToast("已应用裁切后的课表背景", false)
            },
            onError = { msg -> onToast(msg, true) },
        )
        return
    }

    val themeModes = remember { listOf(LinenThemeMode.SYSTEM, LinenThemeMode.LIGHT, LinenThemeMode.DARK) }
    val themeLabels = remember { listOf("跟随系统", "浅色", "深色") }
    val selectedThemeIndex = themeModes.indexOf(themeMode).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        // 顶部纯色栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(4f)
                .drawBehind {
                    drawRect(colors.paper)
                    val lineH = 0.5.dp.toPx()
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "外观与主题",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead,
                    maxLines = 1,
                )
                Text(
                    text = schedule.name,
                    color = colors.secondary,
                    style = LinenCobaltTypography.rowSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LinenPill(
                text = "恢复默认",
                tone = LinenPillTone.NEUTRAL,
                onClick = {
                    haptics.click()
                    val oldBg = bgPath
                    val defaults = ScheduleAppearance()
                    bgPath = null
                    blurRadius = defaults.backgroundBlurRadius
                    dimAlpha = defaults.backgroundDimAlpha
                    nodeHeightDp = defaults.nodeHeightDp
                    cardCornerDp = defaults.cardCornerRadiusDp
                    cardAlpha = defaults.cardAlpha
                    fontSizeSp = defaults.fontSizeSp
                    showGridLines = defaults.showGridLines
                    showTeacher = defaults.showTeacherOnCard
                    showWeekend = true
                    showNonCurrent = true
                    persistCurrent(
                        newBgPath = null,
                        newBlur = defaults.backgroundBlurRadius,
                        newDim = defaults.backgroundDimAlpha,
                        newNodeHeight = defaults.nodeHeightDp,
                        newCorner = defaults.cardCornerRadiusDp,
                        newCardAlpha = defaults.cardAlpha,
                        newFontSize = defaults.fontSizeSp,
                        newGridLines = defaults.showGridLines,
                        newShowTeacher = defaults.showTeacherOnCard,
                        newShowWeekend = true,
                        newShowNonCurrent = true,
                    )
                    scope.launch { ScheduleBackgroundStore.deleteBackgroundFile(oldBg) }
                    onToast("已恢复默认课表外观", false)
                },
            )
        }

        // 顶部静态缩略预览卡（固定在滚动区上方，边调滑块边看实效！）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.paper)
                .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 12.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppearanceLivePreviewCard(
                bgPath = bgPath,
                blurRadius = blurRadius,
                dimAlpha = dimAlpha,
                nodeHeightDp = nodeHeightDp,
                cardCornerDp = cardCornerDp,
                cardAlpha = cardAlpha,
                fontSizeSp = fontSizeSp,
                showGridLines = showGridLines,
                showTeacher = showTeacher,
                showNonCurrent = showNonCurrent,
                showWeekend = showWeekend,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
            )
        }

        // 下方滚动配置项 + 顶部 16dp 纵向渐隐遮罩（消除吸顶预览区底部的生硬一刀切裁剪感）
        val stickyFadeBrush = remember(colors.paper) {
            Brush.verticalGradient(
                colors = listOf(colors.paper, colors.paper.copy(alpha = 0f)),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .linenEdgeArrivalHaptics(scrollState)
                    .verticalScroll(scrollState)
                    .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 12.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    // 区块 1：主题与配色（置顶方便配合实时预览切换深浅色）
                    LinenRuledSectionHead(title = "主题与配色")
                    LinenGroupedCard {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            LinenSegmentedPillRow(
                                options = themeLabels,
                                selectedIndex = selectedThemeIndex,
                                onSelect = { idx -> onThemeModeChange(themeModes[idx]) },
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            LinenInsetDivider()
                            LinenSwitchRow(
                                icon = CadenceLineIcons.Palette,
                                label = "跟随壁纸取色",
                                checked = useDynamicColor,
                                onCheckedChange = onDynamicColorChange,
                            )
                        }
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 区块 2：背景壁纸
                    LinenRuledSectionHead(title = "背景壁纸")
                    LinenGroupedCard {
                        LinenListRow(
                            icon = CadenceLineIcons.Image,
                            label = if (bgPath != null) "更换背景图片" else "选择背景图片",
                            trailingText = if (bgPath != null) "已设置" else "未设置",
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        if (bgPath != null) {
                            LinenInsetDivider()
                            LinenListRow(
                                icon = CadenceLineIcons.Crop,
                                label = "调整裁切区域",
                                onClick = {
                                    pendingCropUri = null
                                    reCroppingExisting = true
                                },
                            )
                            LinenInsetDivider()
                            LinenListRow(
                                icon = CadenceLineIcons.Trash,
                                label = "移除背景图片",
                                showChevron = false,
                                onClick = {
                                    val old = bgPath
                                    bgPath = null
                                    persistCurrent(newBgPath = null)
                                    scope.launch { ScheduleBackgroundStore.deleteBackgroundFile(old) }
                                    haptics.confirm()
                                    onToast("已移除自定义背景", false)
                                },
                            )
                            LinenInsetDivider()
                            LinenSliderRow(
                                label = "背景模糊度",
                                valueText = "${blurRadius.roundToInt()}",
                                value = blurRadius,
                                valueRange = 0f..25f,
                                hapticBucketCount = 25,
                                onValueChange = { blurRadius = it },
                                onValueChangeFinished = { persistCurrent(newBlur = blurRadius) },
                            )
                            LinenInsetDivider()
                            LinenSliderRow(
                                label = "背景压暗",
                                valueText = "${(dimAlpha * 100).roundToInt()}%",
                                value = dimAlpha,
                                valueRange = 0f..0.8f,
                                hapticBucketCount = 16,
                                onValueChange = { dimAlpha = it },
                                onValueChangeFinished = { persistCurrent(newDim = dimAlpha) },
                            )
                        }
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 区块 3：网格与卡片
                    LinenRuledSectionHead(title = "网格与卡片")
                    LinenGroupedCard {
                        LinenSliderRow(
                            label = "单节行高",
                            valueText = "$nodeHeightDp dp",
                            value = nodeHeightDp.toFloat(),
                            valueRange = 42f..84f,
                            hapticBucketCount = 21,
                            onValueChange = { nodeHeightDp = it.roundToInt() },
                            onValueChangeFinished = { persistCurrent(newNodeHeight = nodeHeightDp) },
                        )
                        LinenInsetDivider()
                        LinenSliderRow(
                            label = "卡片圆角",
                            valueText = "$cardCornerDp dp",
                            value = cardCornerDp.toFloat(),
                            valueRange = 4f..16f,
                            hapticBucketCount = 12,
                            onValueChange = { cardCornerDp = it.roundToInt() },
                            onValueChangeFinished = { persistCurrent(newCorner = cardCornerDp) },
                        )
                        LinenInsetDivider()
                        LinenSliderRow(
                            label = "卡片不透明度",
                            valueText = "${(cardAlpha * 100).roundToInt()}%",
                            value = cardAlpha,
                            valueRange = 0.30f..1.0f,
                            hapticBucketCount = 14,
                            onValueChange = { cardAlpha = it },
                            onValueChangeFinished = { persistCurrent(newCardAlpha = cardAlpha) },
                        )
                        LinenInsetDivider()
                        LinenSliderRow(
                            label = "文字大小",
                            valueText = "$fontSizeSp sp",
                            value = fontSizeSp.toFloat(),
                            valueRange = 10f..15f,
                            hapticBucketCount = 5,
                            onValueChange = { fontSizeSp = it.roundToInt() },
                            onValueChangeFinished = { persistCurrent(newFontSize = fontSizeSp) },
                        )
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 区块 4：显示选项
                    LinenRuledSectionHead(title = "显示选项")
                    LinenGroupedCard {
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Weekend,
                            label = "显示周末",
                            checked = showWeekend,
                            onCheckedChange = {
                                showWeekend = it
                                persistCurrent(newShowWeekend = it)
                            },
                        )
                        LinenInsetDivider()
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Eye,
                            label = "显示非本周课程",
                            checked = showNonCurrent,
                            onCheckedChange = {
                                showNonCurrent = it
                                persistCurrent(newShowNonCurrent = it)
                            },
                        )
                        LinenInsetDivider()
                        LinenSwitchRow(
                            icon = CadenceLineIcons.GridLines,
                            label = "显示网格线",
                            checked = showGridLines,
                            onCheckedChange = {
                                showGridLines = it
                                persistCurrent(newGridLines = it)
                            },
                        )
                        LinenInsetDivider()
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Person,
                            label = "卡片显示教师",
                            checked = showTeacher,
                            onCheckedChange = {
                                showTeacher = it
                                persistCurrent(newShowTeacher = it)
                            },
                        )
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(36.dp))
            }

            // 吸顶预览容器下方 16dp 纵向渐隐过渡遮罩（深浅色自动跟随 colors.paper）
            Spacer(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(16.dp)
                    .background(stickyFadeBrush),
            )
        }
    }
}

@Composable
private fun AppearanceLivePreviewCard(
    bgPath: String?,
    blurRadius: Float,
    dimAlpha: Float,
    nodeHeightDp: Int,
    cardCornerDp: Int,
    cardAlpha: Float,
    fontSizeSp: Int,
    showGridLines: Boolean,
    showTeacher: Boolean,
    showNonCurrent: Boolean,
    showWeekend: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val previewShadow = Modifier.dropShadow(
        shape = LinenCobaltRadius.CardShape,
        shadow = Shadow(
            radius = 12.dp,
            color = if (colors.isDark) Color.Black else Color(0xFF0F1115),
            offset = DpOffset(0.dp, 4.dp),
            alpha = if (colors.isDark) 0.28f else 0.08f,
        ),
    )

    val gridLineColor = colors.hairline.copy(alpha = if (colors.isDark) 0.45f else 0.72f)
    // 外框固定 158.dp 视口并底部留出 12.dp 呼吸间距，避免预览底部的「操作系统A」紧贴边框底线
    val fixedPreviewViewportHeight = 158.dp
    val scaledRowHeight = (nodeHeightDp * 0.78f).coerceIn(32f, 68f).dp
    val cornerDp = cardCornerDp.coerceIn(4, 16).dp

    Box(
        modifier = modifier
            .then(previewShadow)
            .clip(LinenCobaltRadius.CardShape)
            .background(colors.card)
            .border(0.75.dp, colors.hairline, LinenCobaltRadius.CardShape),
    ) {
        // 底层静态背景图预览
        ScheduleBackgroundLayer(
            backgroundPath = bgPath,
            blurRadius = blurRadius,
            dimAlpha = dimAlpha,
            modifier = Modifier.matchParentSize(),
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            // 预览微表头
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.paper.copy(alpha = if (bgPath != null) 0.86f else 1f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "实时预览",
                    color = colors.secondary,
                    style = LinenCobaltTypography.caption,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (showWeekend) "7 天视图" else "5 天视图",
                    color = colors.cobalt,
                    style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            // 预览 3 列固定视口微网格（复用统一 CourseGridCard，底部预留 12dp 内边距）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(fixedPreviewViewportHeight)
                    .padding(bottom = 12.dp)
                    .clipToBounds(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .height(scaledRowHeight * 3)
                        .drawBehind {
                            if (showGridLines) {
                                val stroke = 0.5.dp.toPx()
                                val rowH = scaledRowHeight.toPx().coerceAtLeast(16.dp.toPx())
                                val colW = size.width / 3f
                                var y = rowH
                                while (y < size.height) {
                                    drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), stroke)
                                    y += rowH
                                }
                                for (c in 1..2) {
                                    drawLine(gridLineColor, Offset(c * colW, 0f), Offset(c * colW, size.height), stroke)
                                }
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // 第 1 列：1-2 节课程
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        CourseGridCard(
                            title = "计算机网络A",
                            room = "北3A203",
                            teacher = "蒋巍巍",
                            colorHex = "#4E6AF0",
                            isCurrentWeek = true,
                            cardCornerRadius = cornerDp,
                            cardAlpha = cardAlpha,
                            fontSizeSp = fontSizeSp,
                            showTeacher = showTeacher,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((scaledRowHeight * 2 - 4.dp).coerceAtLeast(40.dp)),
                        )
                    }

                    // 第 2 列：空 1 节 + 2-3 节课程
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Spacer(Modifier.height(scaledRowHeight))
                        CourseGridCard(
                            title = "操作系统A",
                            room = "北3C403",
                            teacher = "彭春",
                            colorHex = "#0EA5A4",
                            isCurrentWeek = true,
                            cardCornerRadius = cornerDp,
                            cardAlpha = cardAlpha,
                            fontSizeSp = fontSizeSp,
                            showTeacher = showTeacher,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((scaledRowHeight * 2 - 4.dp).coerceAtLeast(40.dp)),
                        )
                    }

                    // 第 3 列：非本周虚线半透课程预览（不再拼接 [非本周] 前缀）
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (showNonCurrent) {
                            CourseGridCard(
                                title = "数字图像",
                                room = "北3A302",
                                teacher = "王健庆",
                                colorHex = "#6B788E",
                                isCurrentWeek = false,
                                cardCornerRadius = cornerDp,
                                cardAlpha = cardAlpha,
                                fontSizeSp = fontSizeSp,
                                showTeacher = showTeacher,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((scaledRowHeight * 2 - 4.dp).coerceAtLeast(40.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}
