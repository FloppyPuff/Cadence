package app.cadence.android.ui.appearance

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import app.cadence.android.ui.motion.LocalContainerHandlesBack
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleAppearance
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CurrentWeekInfo
import app.cadence.android.domain.usecase.BuildWeekGridUseCase
import app.cadence.android.domain.usecase.WeekGridData
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.CourseGridCard
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenCardActionTone
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenSliderRow
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.LinenTopBarTonalButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.LinenThemeMode
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** 单节行高以持久层默认值（56dp）为 100% 基准：仅改展示，底层 dp 计算与存储保持不变。 */
private val defaultNodeHeightDp: Int = ScheduleAppearance().nodeHeightDp

/** 卡片圆角档位文案：对用户隐藏内部 dp 数值，滑块仍保持连续调节。 */
private fun cornerRadiusLabel(radiusDp: Int): String = when {
    radiusDp <= 6 -> "方正"
    radiusDp <= 9 -> "微圆"
    radiusDp <= 12 -> "柔和"
    else -> "圆润"
}

/** 字号档位文案：对用户隐藏内部 sp 数值，滑块仍保持连续调节。 */
private fun fontSizeLabel(sizeSp: Int): String = when {
    sizeSp <= 10 -> "紧凑"
    sizeSp <= 12 -> "标准"
    sizeSp <= 14 -> "偏大"
    else -> "特大"
}

@Composable
fun AppearanceScreen(
    schedule: ScheduleTableEntity,
    timeSlots: List<TimeSlotEntity>,
    courses: List<CourseWithNodes>,
    swaps: List<ScheduleSwapEntity>,
    currentWeekInfo: CurrentWeekInfo?,
    buildWeekGrid: BuildWeekGridUseCase,
    themeMode: LinenThemeMode,
    colorScheme: LinenColorScheme,
    useDynamicColor: Boolean,
    onBack: () -> Unit,
    onUpdateSchedule: (ScheduleTableEntity) -> Unit,
    onThemeModeChange: (LinenThemeMode) -> Unit,
    onColorSchemeChange: (LinenColorScheme) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onToast: (String, Boolean) -> Unit,
) {
    if (!LocalContainerHandlesBack.current) {
        BackHandler(onBack = onBack)
    }

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val topHairline = colors.hairline

    // 滑块与开关使用本地即时状态实现 120Hz 真实课表实时预览，松手或切换时统一持久化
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
    var nonCurrentAlpha by remember(schedule.id, schedule.appearance.nonCurrentWeekAlpha) {
        mutableFloatStateOf(schedule.appearance.nonCurrentWeekAlpha)
    }
    var fontSizeSp by remember(schedule.id, schedule.appearance.fontSizeSp) {
        mutableIntStateOf(schedule.appearance.fontSizeSp)
    }
    var centerCardText by remember(schedule.id, schedule.appearance.centerCardText) {
        mutableStateOf(schedule.appearance.centerCardText)
    }
    var showSaturday by remember(schedule.id, schedule.effectiveShowSaturday) {
        mutableStateOf(schedule.effectiveShowSaturday)
    }
    var showSunday by remember(schedule.id, schedule.effectiveShowSunday) {
        mutableStateOf(schedule.effectiveShowSunday)
    }
    var showTimeAxisTimes by remember(schedule.id, schedule.appearance.showTimeAxisTimes) {
        mutableStateOf(schedule.appearance.showTimeAxisTimes)
    }
    var showGridLines by remember(schedule.id, schedule.appearance.showGridLines) {
        mutableStateOf(schedule.appearance.showGridLines)
    }
    var showLocation by remember(schedule.id, schedule.appearance.showLocationOnCard) {
        mutableStateOf(schedule.appearance.showLocationOnCard)
    }
    var showTeacher by remember(schedule.id, schedule.appearance.showTeacherOnCard) {
        mutableStateOf(schedule.appearance.showTeacherOnCard)
    }
    var showNote by remember(schedule.id, schedule.appearance.showNoteOnCard) {
        mutableStateOf(schedule.appearance.showNoteOnCard)
    }
    var showNonCurrent by remember(schedule.id, schedule.showNonCurrentWeekCourses) {
        mutableStateOf(schedule.showNonCurrentWeekCourses)
    }

    fun buildLiveSchedule(
        newBgPath: String? = bgPath,
        newBlur: Float = blurRadius,
        newDim: Float = dimAlpha,
        newNodeHeight: Int = nodeHeightDp,
        newCorner: Int = cardCornerDp,
        newCardAlpha: Float = cardAlpha,
        newNonCurrentAlpha: Float = nonCurrentAlpha,
        newFontSize: Int = fontSizeSp,
        newCenterText: Boolean = centerCardText,
        newShowSaturday: Boolean = showSaturday,
        newShowSunday: Boolean = showSunday,
        newShowTimeAxisTimes: Boolean = showTimeAxisTimes,
        newGridLines: Boolean = showGridLines,
        newShowLocation: Boolean = showLocation,
        newShowTeacher: Boolean = showTeacher,
        newShowNote: Boolean = showNote,
        newShowNonCurrent: Boolean = showNonCurrent,
    ): ScheduleTableEntity = schedule.copy(
        showWeekend = newShowSaturday || newShowSunday,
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
            showSaturday = newShowSaturday,
            showSunday = newShowSunday,
            showTimeAxisTimes = newShowTimeAxisTimes,
            centerCardText = newCenterText,
            showLocationOnCard = newShowLocation,
            showNoteOnCard = newShowNote,
            nonCurrentWeekAlpha = newNonCurrentAlpha.coerceIn(0.25f, 0.80f),
        ),
    )

    fun persistCurrent(
        newBgPath: String? = bgPath,
        newBlur: Float = blurRadius,
        newDim: Float = dimAlpha,
        newNodeHeight: Int = nodeHeightDp,
        newCorner: Int = cardCornerDp,
        newCardAlpha: Float = cardAlpha,
        newNonCurrentAlpha: Float = nonCurrentAlpha,
        newFontSize: Int = fontSizeSp,
        newCenterText: Boolean = centerCardText,
        newShowSaturday: Boolean = showSaturday,
        newShowSunday: Boolean = showSunday,
        newShowTimeAxisTimes: Boolean = showTimeAxisTimes,
        newGridLines: Boolean = showGridLines,
        newShowLocation: Boolean = showLocation,
        newShowTeacher: Boolean = showTeacher,
        newShowNote: Boolean = showNote,
        newShowNonCurrent: Boolean = showNonCurrent,
    ) {
        onUpdateSchedule(
            buildLiveSchedule(
                newBgPath = newBgPath,
                newBlur = newBlur,
                newDim = newDim,
                newNodeHeight = newNodeHeight,
                newCorner = newCorner,
                newCardAlpha = newCardAlpha,
                newNonCurrentAlpha = newNonCurrentAlpha,
                newFontSize = newFontSize,
                newCenterText = newCenterText,
                newShowSaturday = newShowSaturday,
                newShowSunday = newShowSunday,
                newShowTimeAxisTimes = newShowTimeAxisTimes,
                newGridLines = newGridLines,
                newShowLocation = newShowLocation,
                newShowTeacher = newShowTeacher,
                newShowNote = newShowNote,
                newShowNonCurrent = newShowNonCurrent,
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
    val alignLabels = remember { listOf("左上对齐", "居中对齐") }

    // 基于当前编辑中的即时状态生成本周真实课表预览数据
    val today = remember { LocalDate.now() }
    val displayWeek = (currentWeekInfo?.displayWeek ?: 1).coerceIn(1, schedule.totalWeeks.coerceAtLeast(1))
    val previewSchedule = buildLiveSchedule()
    val previewWeekGrid = remember(
        previewSchedule.id,
        previewSchedule.startDate,
        previewSchedule.firstDayOfWeek,
        previewSchedule.showNonCurrentWeekCourses,
        previewSchedule.effectiveShowSaturday,
        previewSchedule.effectiveShowSunday,
        courses,
        swaps,
        displayWeek,
        today,
    ) {
        buildWeekGrid(
            schedule = previewSchedule,
            coursesWithNodes = courses,
            swaps = swaps,
            weekNumber = displayWeek,
            today = today,
        )
    }
    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }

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
            LinenTopBarTonalButton(
                text = "恢复默认",
                leadingIcon = null,
                tone = LinenCardActionTone.NEUTRAL,
                hapticOnClick = false,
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
                    nonCurrentAlpha = defaults.nonCurrentWeekAlpha
                    fontSizeSp = defaults.fontSizeSp
                    centerCardText = defaults.centerCardText
                    showSaturday = true
                    showSunday = true
                    showTimeAxisTimes = defaults.showTimeAxisTimes
                    showGridLines = defaults.showGridLines
                    showLocation = defaults.showLocationOnCard
                    showTeacher = defaults.showTeacherOnCard
                    showNote = defaults.showNoteOnCard
                    showNonCurrent = true
                    persistCurrent(
                        newBgPath = null,
                        newBlur = defaults.backgroundBlurRadius,
                        newDim = defaults.backgroundDimAlpha,
                        newNodeHeight = defaults.nodeHeightDp,
                        newCorner = defaults.cardCornerRadiusDp,
                        newCardAlpha = defaults.cardAlpha,
                        newNonCurrentAlpha = defaults.nonCurrentWeekAlpha,
                        newFontSize = defaults.fontSizeSp,
                        newCenterText = defaults.centerCardText,
                        newShowSaturday = true,
                        newShowSunday = true,
                        newShowTimeAxisTimes = defaults.showTimeAxisTimes,
                        newGridLines = defaults.showGridLines,
                        newShowLocation = defaults.showLocationOnCard,
                        newShowTeacher = defaults.showTeacherOnCard,
                        newShowNote = defaults.showNoteOnCard,
                        newShowNonCurrent = true,
                    )
                    scope.launch { ScheduleBackgroundStore.deleteBackgroundFile(oldBg) }
                    onToast("已恢复默认课表外观", false)
                },
            )
        }

        // 顶部吸顶实时预览卡（直接展示当前真实课表，空课表自动退回样板课）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.paper)
                .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 12.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            val maxCourseNode = remember(courses) {
                courses.flatMap { it.nodes }.maxOfOrNull { it.startNode + it.step.coerceAtLeast(1) - 1 } ?: 0
            }
            val effectiveMaxNodes = remember(schedule.maxNodesPerDay, timeSlots.size, maxCourseNode) {
                val raw = schedule.maxNodesPerDay.coerceAtLeast(1)
                if (timeSlots.isNotEmpty()) {
                    minOf(raw, maxOf(timeSlots.size, maxCourseNode).coerceAtLeast(1))
                } else {
                    raw
                }
            }
            AppearanceLivePreviewCard(
                weekGrid = previewWeekGrid,
                slotMap = slotMap,
                maxNodesPerDay = effectiveMaxNodes,
                bgPath = bgPath,
                blurRadius = blurRadius,
                dimAlpha = dimAlpha,
                nodeHeightDp = nodeHeightDp,
                cardCornerDp = cardCornerDp,
                cardAlpha = cardAlpha,
                nonCurrentAlpha = nonCurrentAlpha,
                fontSizeSp = fontSizeSp,
                centerCardText = centerCardText,
                showTimeAxisTimes = showTimeAxisTimes,
                showGridLines = showGridLines,
                showLocation = showLocation,
                showTeacher = showTeacher,
                showNote = showNote,
                showNonCurrent = showNonCurrent,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
            )
        }

        // 下方滚动配置项 + 顶部 6dp 实色延伸衔接 16dp 纵向渐隐遮罩（彻底遮挡滚动穿过的滑块圆弧）
        val stickyFadeBrush = remember(colors.paper) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to colors.paper,
                    0.28f to colors.paper,
                    1.0f to colors.paper.copy(alpha = 0f),
                ),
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
                    .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 16.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    // 区块 1：主题与配色
                    LinenRuledSectionHead(title = "主题与配色")
                    LinenGroupedCard {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            LinenSegmentedPillRow(
                                options = themeLabels,
                                selectedIndex = selectedThemeIndex,
                                onSelect = { idx -> onThemeModeChange(themeModes[idx]) },
                            )
                        }
                        LinenInsetDivider(startIndent = 16.dp)
                        // 配色风格（3 套双主题内置预设，带双色预览圆点）
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "配色风格",
                                    color = colors.secondary,
                                    style = LinenCobaltTypography.rowSub,
                                    modifier = Modifier.weight(1f),
                                )
                                if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    Text(
                                        text = "壁纸已覆盖点缀色",
                                        color = colors.tertiary,
                                        style = LinenCobaltTypography.caption,
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LinenColorScheme.entries.forEach { preset ->
                                    val selected = preset == colorScheme
                                    val itemInteraction = remember(preset) { MutableInteractionSource() }
                                    val canvasDot = if (colors.isDark) preset.darkCanvasPreview else preset.lightCanvasPreview
                                    val accentDot = if (colors.isDark) preset.darkAccentPreview else preset.lightAccentPreview
                                    // 轻微抬升底色 + 柔和纵向渐变描边（深色顶亮、浅色顶深），与上方分段控件语言统一
                                    val itemBg = if (selected) {
                                        lerp(colors.card, colors.cobalt, if (colors.isDark) 0.10f else 0.06f)
                                    } else {
                                        colors.well
                                    }
                                    val selectedBorderBrush = if (colors.isDark) {
                                        Brush.verticalGradient(
                                            0f to Color.White.copy(alpha = 0.45f),
                                            1f to Color.White.copy(alpha = 0.16f),
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            0f to Color.Black.copy(alpha = 0.35f),
                                            1f to Color.Black.copy(alpha = 0.14f),
                                        )
                                    }
                                    val itemBorderBrush: Brush = if (selected) {
                                        selectedBorderBrush
                                    } else {
                                        SolidColor(colors.hairline)
                                    }
                                    val itemBorderWidth = if (selected) 1.dp else LinenCobaltStroke.hairline

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .linenPressScale(itemInteraction, pressedScale = 0.97f)
                                            .clip(LinenCobaltRadius.ButtonShape)
                                            .background(itemBg)
                                            .border(itemBorderWidth, itemBorderBrush, LinenCobaltRadius.ButtonShape)
                                            .clickable(
                                                interactionSource = itemInteraction,
                                                indication = null,
                                                role = Role.RadioButton,
                                            ) {
                                                if (!selected) {
                                                    haptics.tick()
                                                    onColorSchemeChange(preset)
                                                }
                                            }
                                            .padding(horizontal = 6.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        // 双色预览圆点（左：画布色温，右：点缀主色）
                                        Row(
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .background(canvasDot, CircleShape)
                                                    .border(0.5.dp, colors.borderControl, CircleShape),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = (-4).dp)
                                                    .size(15.dp)
                                                    .background(accentDot, CircleShape)
                                                    .border(0.5.dp, colors.borderControl, CircleShape),
                                            )
                                        }
                                        Text(
                                            text = preset.label,
                                            color = if (selected) colors.ink else colors.secondary,
                                            style = LinenCobaltTypography.caption.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            LinenInsetDivider(startIndent = 16.dp)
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
                            valueText = "${(nodeHeightDp * 100f / defaultNodeHeightDp).roundToInt()}%",
                            value = nodeHeightDp.toFloat(),
                            valueRange = 42f..84f,
                            hapticBucketCount = 21,
                            onValueChange = { nodeHeightDp = it.roundToInt() },
                            onValueChangeFinished = { persistCurrent(newNodeHeight = nodeHeightDp) },
                        )
                        LinenInsetDivider()
                        LinenSliderRow(
                            label = "卡片圆角",
                            valueText = cornerRadiusLabel(cardCornerDp),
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
                            label = "非本周不透明度",
                            valueText = "${(nonCurrentAlpha * 100).roundToInt()}%",
                            value = nonCurrentAlpha,
                            valueRange = 0.25f..0.80f,
                            hapticBucketCount = 11,
                            onValueChange = { nonCurrentAlpha = it },
                            onValueChangeFinished = { persistCurrent(newNonCurrentAlpha = nonCurrentAlpha) },
                        )
                        LinenInsetDivider()
                        LinenSliderRow(
                            label = "文字大小",
                            valueText = fontSizeLabel(fontSizeSp),
                            value = fontSizeSp.toFloat(),
                            valueRange = 10f..15f,
                            hapticBucketCount = 5,
                            onValueChange = { fontSizeSp = it.roundToInt() },
                            onValueChangeFinished = { persistCurrent(newFontSize = fontSizeSp) },
                        )
                        LinenInsetDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = "卡片文字对齐",
                                color = colors.ink,
                                style = LinenCobaltTypography.rowLabel,
                            )
                            Spacer(Modifier.height(10.dp))
                            LinenSegmentedPillRow(
                                options = alignLabels,
                                selectedIndex = if (centerCardText) 1 else 0,
                                onSelect = { idx ->
                                    val centered = idx == 1
                                    centerCardText = centered
                                    persistCurrent(newCenterText = centered)
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 区块 4：显示选项
                    LinenRuledSectionHead(title = "显示选项")
                    LinenGroupedCard {
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Weekend,
                            label = "显示周六",
                            checked = showSaturday,
                            onCheckedChange = {
                                showSaturday = it
                                persistCurrent(newShowSaturday = it)
                            },
                        )
                        LinenInsetDivider()
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Weekend,
                            label = "显示周日",
                            checked = showSunday,
                            onCheckedChange = {
                                showSunday = it
                                persistCurrent(newShowSunday = it)
                            },
                        )
                        LinenInsetDivider()
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Clock,
                            label = "节数栏显示时间",
                            checked = showTimeAxisTimes,
                            onCheckedChange = {
                                showTimeAxisTimes = it
                                persistCurrent(newShowTimeAxisTimes = it)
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
                            icon = CadenceLineIcons.LocationPin,
                            label = "卡片显示地点",
                            checked = showLocation,
                            onCheckedChange = {
                                showLocation = it
                                persistCurrent(newShowLocation = it)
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
                        LinenInsetDivider()
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Note,
                            label = "卡片显示备注",
                            checked = showNote,
                            onCheckedChange = {
                                showNote = it
                                persistCurrent(newShowNote = it)
                            },
                        )
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(36.dp))
            }

            // 吸顶预览容器下方 6dp 实色延伸 + 16dp 纵向渐隐过渡遮罩（共 22dp，彻底避免底边露弧）
            Spacer(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(stickyFadeBrush),
            )
        }
    }
}

@Composable
private fun AppearanceLivePreviewCard(
    weekGrid: WeekGridData,
    slotMap: Map<Int, TimeSlotEntity>,
    maxNodesPerDay: Int,
    bgPath: String?,
    blurRadius: Float,
    dimAlpha: Float,
    nodeHeightDp: Int,
    cardCornerDp: Int,
    cardAlpha: Float,
    nonCurrentAlpha: Float,
    fontSizeSp: Int,
    centerCardText: Boolean,
    showTimeAxisTimes: Boolean,
    showGridLines: Boolean,
    showLocation: Boolean,
    showTeacher: Boolean,
    showNote: Boolean,
    showNonCurrent: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current

    val gridLineColor = if (colors.isDark) {
        Color.White.copy(alpha = 0.055f)
    } else {
        colors.ink.copy(alpha = 0.055f)
    }
    val bottomFadeBrush = remember(colors.card) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color.Transparent,
                0.45f to colors.card.copy(alpha = 0.74f),
                0.82f to colors.card,
                1.00f to colors.card,
            ),
        )
    }
    val fixedPreviewViewportHeight = 166.dp
    val scaledRowHeight = (nodeHeightDp * 0.80f).coerceIn(34f, 68f).dp
    val cornerDp = cardCornerDp.coerceIn(4, 16).dp
    val hasRealCourses = remember(weekGrid) {
        weekGrid.columns.any { it.conflictGroups.isNotEmpty() }
    }
    val visibleDayCount = weekGrid.columns.size.coerceAtLeast(1)
    val timeAxisWidth = if (showTimeAxisTimes) 34.dp else 20.dp
    val headerBg = colors.card.copy(alpha = if (bgPath != null) 0.88f else 1f)

    // 计算真实预览的起始节次窗口（默认第 1-4 节；若前 4 节全空则自动对齐到最早一门课的起始节）
    val windowStartNode = remember(weekGrid, maxNodesPerDay, hasRealCourses) {
        if (!hasRealCourses) {
            1
        } else {
            val allGroups = weekGrid.columns.flatMap { it.conflictGroups }
            val hasEarly = allGroups.any { it.primary.startNode <= 4 }
            if (hasEarly) {
                1
            } else {
                val earliest = allGroups.minOfOrNull { it.primary.startNode } ?: 1
                earliest.coerceIn(1, (maxNodesPerDay - 3).coerceAtLeast(1))
            }
        }
    }
    val windowRowCount = minOf(4, (maxNodesPerDay - windowStartNode + 1).coerceAtLeast(1))
    val windowEndNode = windowStartNode + windowRowCount - 1

    // 彻底零阴影：bgSurface + 0.65dp borderHairline + 10dp 圆角
    Box(
        modifier = modifier
            .clip(LinenCobaltRadius.CardShape)
            .background(colors.card)
            .border(LinenCobaltStroke.hairline, colors.hairline, LinenCobaltRadius.CardShape),
    ) {
        // 底层静态背景图预览
        ScheduleBackgroundLayer(
            backgroundPath = bgPath,
            blurRadius = blurRadius,
            dimAlpha = dimAlpha,
            modifier = Modifier.matchParentSize(),
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            // 顶部预览微状态条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (hasRealCourses) "实时预览 · 第 ${weekGrid.weekNumber} 周" else "实时预览 · 示例课表",
                    color = colors.secondary,
                    style = LinenCobaltTypography.caption,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .background(colors.well, LinenCobaltRadius.BadgeShape)
                        .border(LinenCobaltStroke.hairline, colors.hairline, LinenCobaltRadius.BadgeShape)
                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$visibleDayCount 天视图",
                        color = colors.secondary,
                        style = LinenCobaltTypography.caption.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }

            if (hasRealCourses) {
                // 真实星期与日期微表头
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .drawBehind {
                            val lineH = LinenCobaltStroke.hairline.toPx()
                            drawRect(
                                color = colors.hairline,
                                topLeft = Offset(0f, size.height - lineH),
                                size = Size(size.width, lineH),
                            )
                        }
                        .padding(top = 2.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.width(timeAxisWidth),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = weekGrid.monthLabel,
                            color = colors.tertiary,
                            style = LinenCobaltTypography.monoSmall.copy(fontSize = 9.5.sp),
                            maxLines = 1,
                        )
                    }
                    weekGrid.columns.forEach { col ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = WeekRangeFormatter.dayOfWeekShortLabel(col.dayOfWeek),
                                color = if (col.isToday) colors.cobalt else colors.secondary,
                                fontFamily = LinenUiFont,
                                fontSize = 9.5.sp,
                                fontWeight = if (col.isToday) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(1.dp))
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .then(
                                        if (col.isToday) {
                                            Modifier.background(colors.cobaltFill, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = col.date.dayOfMonth.toString(),
                                    color = if (col.isToday) colors.onCobalt else colors.ink,
                                    style = LinenCobaltTypography.monoSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = if (col.isToday) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // 真实课表前 4 节微网格 + 底部 24dp 背景色平滑渐隐遮罩（消除第 3 节生硬截断）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fixedPreviewViewportHeight)
                        .clipToBounds(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(align = Alignment.Top, unbounded = true)
                            .height(scaledRowHeight * windowRowCount)
                            .padding(end = 4.dp),
                    ) {
                        // 左侧节数栏
                        Column(
                            modifier = Modifier
                                .width(timeAxisWidth)
                                .fillMaxHeight()
                                .drawBehind {
                                    if (bgPath != null) {
                                        drawRect(colors.paper.copy(alpha = 0.62f))
                                    }
                                },
                        ) {
                            for (nodeIndex in windowStartNode..windowEndNode) {
                                val slot = slotMap[nodeIndex]
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(scaledRowHeight),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = nodeIndex.toString(),
                                        color = colors.ink,
                                        style = LinenCobaltTypography.monoSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                    )
                                    if (showTimeAxisTimes && slot != null) {
                                        Text(
                                            text = slot.startTime,
                                            color = colors.tertiary,
                                            style = LinenCobaltTypography.monoSmall.copy(
                                                fontSize = 7.5.sp,
                                                lineHeight = 9.sp,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        // 右侧真实课卡网格（自定义 Layout 消除 BoxWithConstraints 滑块拖动期子组合）
                        val previewCardShape = remember(cornerDp) { RoundedCornerShape(cornerDp) }
                        Layout(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .drawBehind {
                                    if (showGridLines) {
                                        val stroke = 0.5.dp.toPx()
                                        val rowH = scaledRowHeight.toPx().coerceAtLeast(16.dp.toPx())
                                        val colW = size.width / visibleDayCount
                                        for (r in 1 until windowRowCount) {
                                            val y = r * rowH
                                            drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), stroke)
                                        }
                                        for (c in 1 until visibleDayCount) {
                                            val x = c * colW
                                            drawLine(
                                                gridLineColor.copy(alpha = gridLineColor.alpha * 0.7f),
                                                Offset(x, 0f),
                                                Offset(x, size.height),
                                                stroke,
                                            )
                                        }
                                    }
                                },
                            content = {
                                val previewFontSizeSp = (fontSizeSp * 0.86f).roundToInt().coerceAtLeast(9)
                                weekGrid.columns.forEachIndexed { colIndex, col ->
                                    col.conflictGroups.forEach { group ->
                                        val primary = group.primary
                                        if (primary.endNode < windowStartNode || primary.startNode > windowEndNode) {
                                            return@forEach
                                        }
                                        val clampedStart = primary.startNode.coerceIn(windowStartNode, windowEndNode)
                                        val clampedEnd = primary.endNode.coerceIn(clampedStart, windowEndNode)
                                        val span = (clampedEnd - clampedStart + 1).coerceAtLeast(1)
                                        val blockHeight = scaledRowHeight * span
                                        val showConflictBadge = group.hasConflict && (
                                            primary.isCurrentWeek || group.allItems.map { it.course.id }.distinct().size > 1
                                        )

                                        // 预览卡片比主课表窄约 40dp，按微缩比例轻调字号使居中完整房号与主课表观感一致，避免 3A2... 截断
                                        CourseGridCard(
                                            title = primary.course.name,
                                            room = primary.node.room,
                                            teacher = primary.node.teacher,
                                            note = primary.course.note,
                                            colorHex = primary.course.colorHex,
                                            isCurrentWeek = primary.isCurrentWeek,
                                            cardCornerRadius = cornerDp,
                                            sharedShape = previewCardShape,
                                            cardAlpha = cardAlpha,
                                            fontSizeSp = previewFontSizeSp,
                                            showTeacher = showTeacher,
                                            cardHeightDp = blockHeight,
                                            showLocation = showLocation,
                                            showNote = showNote,
                                            centerText = centerCardText,
                                            nonCurrentWeekAlpha = nonCurrentAlpha,
                                            conflictBadgeCount = if (showConflictBadge) group.conflictCount else 0,
                                            compactPadding = true,
                                            modifier = PreviewGridSlotModifier(
                                                colIndex = colIndex,
                                                rowOffset = clampedStart - windowStartNode,
                                                spanRows = span,
                                            ).padding(horizontal = 2.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            },
                        ) { measurables, constraints ->
                            val totalW = constraints.maxWidth.coerceAtLeast(1)
                            val rowHPx = scaledRowHeight.toPx()
                            val totalH = constraints.maxHeight.coerceAtLeast((rowHPx * windowRowCount).roundToInt())
                            val colW = totalW.toFloat() / visibleDayCount.coerceAtLeast(1)
                            val placements = measurables.map { measurable ->
                                val slot = measurable.parentData as? PreviewGridSlotData
                                if (slot != null) {
                                    val xStart = (colW * slot.colIndex).roundToInt()
                                    val xEnd = (colW * (slot.colIndex + 1)).roundToInt()
                                    val w = (xEnd - xStart).coerceAtLeast(1)
                                    val yStart = (rowHPx * slot.rowOffset).roundToInt()
                                    val yEnd = (rowHPx * (slot.rowOffset + slot.spanRows)).roundToInt()
                                    val h = (yEnd - yStart).coerceAtLeast(1)
                                    val placeable = measurable.measure(Constraints.fixed(w, h))
                                    Triple(placeable, xStart, yStart)
                                } else {
                                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                                    Triple(placeable, 0, 0)
                                }
                            }
                            layout(totalW, totalH) {
                                placements.forEach { (placeable, x, y) ->
                                    placeable.placeRelative(x, y)
                                }
                            }
                        }
                    }
                    // 底部 56dp 背景色平滑渐隐遮罩，彻底遮净浅色下第 3 节底部微露字符
                    Spacer(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(bottomFadeBrush),
                    )
                }
            } else {
                // 空课表兜底：展示 3 列样板课，完整响应全部开关与滑块 + 底部 24dp 渐隐遮罩
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fixedPreviewViewportHeight)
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val fallbackTileH = (scaledRowHeight * 2 - 4.dp).coerceAtLeast(40.dp)
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            CourseGridCard(
                                title = "计算机网络A",
                                room = "北3A203",
                                teacher = "蒋巍巍",
                                note = "带实验报告",
                                colorHex = "#3B6FD4",
                                isCurrentWeek = true,
                                cardCornerRadius = cornerDp,
                                cardAlpha = cardAlpha,
                                fontSizeSp = fontSizeSp,
                                showTeacher = showTeacher,
                                cardHeightDp = fallbackTileH,
                                showLocation = showLocation,
                                showNote = showNote,
                                centerText = centerCardText,
                                nonCurrentWeekAlpha = nonCurrentAlpha,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(fallbackTileH),
                            )
                        }
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Spacer(Modifier.height(scaledRowHeight))
                            CourseGridCard(
                                title = "操作系统A",
                                room = "北3C403",
                                teacher = "彭春",
                                note = "双周上机",
                                colorHex = "#2E855E",
                                isCurrentWeek = true,
                                cardCornerRadius = cornerDp,
                                cardAlpha = cardAlpha,
                                fontSizeSp = fontSizeSp,
                                showTeacher = showTeacher,
                                cardHeightDp = fallbackTileH,
                                showLocation = showLocation,
                                showNote = showNote,
                                centerText = centerCardText,
                                nonCurrentWeekAlpha = nonCurrentAlpha,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(fallbackTileH),
                            )
                        }
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (showNonCurrent) {
                                CourseGridCard(
                                    title = "数字图像",
                                    room = "北3A302",
                                    teacher = "王健庆",
                                    note = "单周实验",
                                    colorHex = "#6B788E",
                                    isCurrentWeek = false,
                                    cardCornerRadius = cornerDp,
                                    cardAlpha = cardAlpha,
                                    fontSizeSp = fontSizeSp,
                                    showTeacher = showTeacher,
                                    cardHeightDp = fallbackTileH,
                                    showLocation = showLocation,
                                    showNote = showNote,
                                    centerText = centerCardText,
                                    nonCurrentWeekAlpha = nonCurrentAlpha,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(fallbackTileH),
                                )
                            }
                        }
                    }
                    Spacer(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(bottomFadeBrush),
                    )
                }
            }
        }
    }
}

private data class PreviewGridSlotData(
    val colIndex: Int,
    val rowOffset: Int,
    val spanRows: Int,
)

private class PreviewGridSlotModifier(
    private val colIndex: Int,
    private val rowOffset: Int,
    private val spanRows: Int,
) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any =
        PreviewGridSlotData(colIndex = colIndex, rowOffset = rowOffset, spanRows = spanRows)
}
