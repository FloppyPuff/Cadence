package app.cadence.android.ui.appearance

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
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
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenCardActionTone
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.CadenceGlassPreset
import app.cadence.android.ui.components.LinenGlassScaffold
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.LocalGlassBackdrop
import app.cadence.android.ui.components.LocalGlassBlurEnabled
import app.cadence.android.ui.components.cadenceGlassSurface
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenSliderRow
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.LinenTopBarTonalButton
import app.cadence.android.ui.components.linenBentoCardSurface
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.CadenceSubScreenBackHandler
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.animateCadenceColorAsState
import app.cadence.android.ui.theme.cadenceExpandEnter
import app.cadence.android.ui.theme.cadenceScaleFadeEnter
import app.cadence.android.ui.theme.cadenceScaleFadeExit
import app.cadence.android.ui.theme.cadenceShrinkExit
import app.cadence.android.ui.theme.LinenDisplayFont
import app.cadence.android.ui.theme.LinenThemeMode
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** 单节行高以持久层默认值（56dp）为 100% 基准：仅改展示，底层 dp 计算与存储保持不变。 */
private val defaultNodeHeightDp: Int = ScheduleAppearance().nodeHeightDp

/** 外观与主题三分栏：固定实时预览下按功能分组，避免长列表单屏拥挤与滑块误触。 */
private enum class AppearanceTab(val label: String) {
    THEME("主题"),
    CARD("卡片"),
    DISPLAY("显示"),
}

/** 卡片圆角四档预设（与既有持久层 dp 值无损映射）。 */
private val CornerPresets = listOf("方正" to 6, "微圆" to 9, "柔和" to 12, "圆润" to 15)

private fun cornerPresetIndex(radiusDp: Int): Int = when {
    radiusDp <= 6 -> 0
    radiusDp <= 9 -> 1
    radiusDp <= 12 -> 2
    else -> 3
}

/** 卡片字号四档预设（与既有持久层 sp 值无损映射）。 */
private val FontSizePresets = listOf("紧凑" to 10, "标准" to 12, "偏大" to 14, "特大" to 15)

private fun fontSizePresetIndex(sizeSp: Int): Int = when {
    sizeSp <= 10 -> 0
    sizeSp <= 12 -> 1
    sizeSp <= 14 -> 2
    else -> 3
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
    displayFont: LinenDisplayFont,
    christmasSnowEnabled: Boolean,
    glassBlurEnabled: Boolean,
    onBack: () -> Unit,
    onUpdateSchedule: (ScheduleTableEntity) -> Unit,
    onThemeModeChange: (LinenThemeMode) -> Unit,
    onColorSchemeChange: (LinenColorScheme) -> Unit,
    onDisplayFontChange: (LinenDisplayFont) -> Unit,
    onChristmasSnowEnabledChange: (Boolean) -> Unit,
    onGlassBlurEnabledChange: (Boolean) -> Unit,
    onToast: (String, Boolean) -> Unit,
) {
    CadenceSubScreenBackHandler(onBack = onBack)

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(AppearanceTab.THEME) }
    val themeScrollState = rememberScrollState()
    val cardScrollState = rememberScrollState()
    val displayScrollState = rememberScrollState()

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
    var lastCropUri by remember { mutableStateOf<Uri?>(null) }
    var lastCropExistingPath by remember { mutableStateOf<String?>(null) }
    val showCropOverlay = pendingCropUri != null || (reCroppingExisting && !bgPath.isNullOrBlank())
    if (showCropOverlay) {
        lastCropUri = pendingCropUri
        lastCropExistingPath = if (reCroppingExisting) bgPath else null
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            reCroppingExisting = false
            pendingCropUri = uri
        }
    }

    val tabLabels = remember { AppearanceTab.entries.map { it.label } }
    val themeModes = remember { listOf(LinenThemeMode.SYSTEM, LinenThemeMode.LIGHT, LinenThemeMode.DARK) }
    val themeLabels = remember { listOf("跟随系统", "浅色", "深色") }
    val selectedThemeIndex = themeModes.indexOf(themeMode).coerceAtLeast(0)
    val displayFonts = remember { LinenDisplayFont.entries }
    val displayFontLabels = remember { displayFonts.map { it.label } }
    val selectedDisplayFontIndex = displayFonts.indexOf(displayFont).coerceAtLeast(0)
    val cornerLabels = remember { CornerPresets.map { it.first } }
    val fontSizeLabels = remember { FontSizePresets.map { it.first } }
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

    val appearanceGlassActive = LocalGlassBlurEnabled.current &&
        !reducedMotion &&
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val appearanceScrollProvider: () -> Int = {
        when (selectedTab) {
            AppearanceTab.THEME -> themeScrollState.value
            AppearanceTab.CARD -> cardScrollState.value
            AppearanceTab.DISPLAY -> displayScrollState.value
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
    LinenGlassScaffold(
        scrollInvalidationProvider = appearanceScrollProvider,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (appearanceGlassActive) {
                            Modifier.cadenceGlassSurface(
                                shape = androidx.compose.ui.graphics.RectangleShape,
                                preset = CadenceGlassPreset.TOP_BAR,
                                activeAlphaProvider = {
                                    (appearanceScrollProvider() / 40f).coerceIn(0f, 1f)
                                },
                            )
                        } else {
                            Modifier.background(colors.paper)
                        },
                    ),
            ) {
                androidx.compose.runtime.CompositionLocalProvider(LocalGlassBackdrop provides null) {
                    LinenSecondaryTopBar(
                        title = "外观与主题",
                        onBack = onBack,
                        subtitle = schedule.name,
                        showDivider = false,
                        actions = {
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
                                    onToast("已恢复默认外观", false)
                                },
                            )
                        },
                    )
                }

                // 顶部吸顶实时预览卡 + 三分栏切换（直接展示当前真实课表，空课表自动退回样板课）
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 10.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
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
                    Spacer(Modifier.height(12.dp))
                    LinenSegmentedPillRow(
                        options = tabLabels,
                        selectedIndex = selectedTab.ordinal,
                        onSelect = { idx -> selectedTab = AppearanceTab.entries[idx] },
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth(),
                    )
                }
            }
        },
    ) { topBarHeight, _ ->
        // 下方分栏内容 + 非模糊态保留顶部渐隐遮罩
        val stickyFadeBrush = remember(colors.paper) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to colors.paper,
                    0.28f to colors.paper,
                    1.0f to colors.paper.copy(alpha = 0f),
                ),
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    if (reducedMotion) {
                        fadeIn(CadenceMotion.Effects.enterSpec(effectiveSpeed, CadenceMotion.Spatial.Compact)) togetherWith
                            fadeOut(CadenceMotion.Effects.exitSpec(effectiveSpeed, CadenceMotion.Spatial.Compact))
                    } else {
                        (
                            fadeIn(CadenceMotion.Effects.enterSpec(effectiveSpeed, CadenceMotion.Spatial.Compact)) +
                                slideInHorizontally(CadenceMotion.spatialSpecIntOffset(CadenceMotion.Spatial.Compact, effectiveSpeed)) {
                                    direction * (it / 10)
                                }
                            ) togetherWith (
                            fadeOut(CadenceMotion.Effects.exitSpec(effectiveSpeed, CadenceMotion.Spatial.Compact)) +
                                slideOutHorizontally(CadenceMotion.spatialSpecIntOffset(CadenceMotion.Spatial.Compact, effectiveSpeed)) {
                                    -direction * (it / 12)
                                }
                            )
                    }
                },
                label = "appearanceTabContent",
                modifier = Modifier.fillMaxSize(),
            ) { tab ->
                val tabScrollState: ScrollState = when (tab) {
                    AppearanceTab.THEME -> themeScrollState
                    AppearanceTab.CARD -> cardScrollState
                    AppearanceTab.DISPLAY -> displayScrollState
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .linenEdgeArrivalHaptics(tabScrollState)
                        .verticalScroll(tabScrollState)
                        .padding(top = topBarHeight)
                        .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 10.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                        when (tab) {
                            AppearanceTab.THEME -> {
                                LinenRuledSectionHead(title = "色彩与字体")
                                LinenGroupedCard(clipContent = false) {
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                                        LinenFormCaption(text = "深浅模式")
                                        LinenSegmentedPillRow(
                                            options = themeLabels,
                                            selectedIndex = selectedThemeIndex,
                                            onSelect = { idx -> onThemeModeChange(themeModes[idx]) },
                                        )
                                        Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                                        LinenFormCaption(text = "配色")
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            LinenColorScheme.entries.forEach { preset ->
                                                val selected = preset == colorScheme
                                                val canvasDot = if (colors.isDark) preset.darkCanvasPreview else preset.lightCanvasPreview
                                                val accentDot = if (colors.isDark) preset.darkAccentPreview else preset.lightAccentPreview
                                                val itemBg by animateCadenceColorAsState(
                                                    targetValue = if (selected) colors.cardActionAccentBg else colors.cardActionNeutralBg,
                                                    label = "schemeCardBg_${preset.name}",
                                                )
                                                val itemFg by animateCadenceColorAsState(
                                                    targetValue = if (selected) colors.cardActionAccentFg else colors.ink,
                                                    label = "schemeCardFg_${preset.name}",
                                                )
                                                val itemShape = remember { ContinuousRoundedCornerShape(14.dp) }

                                                JellyInteractive(
                                                    spec = JellyTouchSpec.WideButton,
                                                    shape = itemShape,
                                                    luminousOverlayColor = Color.Transparent,
                                                    luminousRimColor = Color.Transparent,
                                                    onClick = {
                                                        if (!selected) {
                                                            haptics.tick()
                                                            onColorSchemeChange(preset)
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    surfaceModifier = Modifier
                                                        .clip(itemShape)
                                                        .background(itemBg)
                                                        .then(
                                                            if (selected) {
                                                                Modifier.border(
                                                                    width = 1.dp,
                                                                    brush = Brush.verticalGradient(
                                                                        0f to colors.lavenderPeak.copy(alpha = if (colors.isDark) 0.55f else 0.42f),
                                                                        1f to colors.lavenderPeak.copy(alpha = if (colors.isDark) 0.16f else 0.14f),
                                                                    ),
                                                                    shape = itemShape,
                                                                )
                                                            } else {
                                                                Modifier
                                                            },
                                                        ),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                                    hapticOnPress = false,
                                                    hapticOnClick = false,
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center,
                                                    ) {
                                                        // 双色预览圆点（左：画布色温，右：点缀主色）
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(14.dp)
                                                                    .background(canvasDot, CircleShape)
                                                                    .border(0.75.dp, colors.borderControl, CircleShape),
                                                            )
                                                            Box(
                                                                modifier = Modifier
                                                                    .offset(x = (-4).dp)
                                                                    .size(14.dp)
                                                                    .background(accentDot, CircleShape)
                                                                    .border(0.75.dp, colors.borderControl, CircleShape),
                                                            )
                                                        }
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = preset.label,
                                                            color = itemFg,
                                                            style = LinenCobaltTypography.optionTitle.copy(
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                            ),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        AnimatedVisibility(
                                            visible = colorScheme == LinenColorScheme.CHRISTMAS,
                                            enter = cadenceExpandEnter(CadenceMotion.Spatial.Compact),
                                            exit = cadenceShrinkExit(CadenceMotion.Spatial.Compact),
                                        ) {
                                            Column {
                                                Spacer(Modifier.height(10.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(ContinuousRoundedCornerShape(14.dp))
                                                        .background(colors.well),
                                                ) {
                                                    LinenSwitchRow(
                                                        icon = CadenceLineIcons.Snowflake,
                                                        label = "雪花飘落",
                                                        checked = christmasSnowEnabled,
                                                        onCheckedChange = onChristmasSnowEnabledChange,
                                                        minHeight = 46.dp,
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                                        LinenFormCaption(text = "数字字体")
                                        LinenSegmentedPillRow(
                                            options = displayFontLabels,
                                            selectedIndex = selectedDisplayFontIndex,
                                            onSelect = { idx -> onDisplayFontChange(displayFonts[idx]) },
                                        )
                                        Spacer(Modifier.height(LinenCobaltSpacing.cardSectionLabelGap))
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(ContinuousRoundedCornerShape(14.dp))
                                                .background(colors.well)
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                        ) {
                                            Text(
                                                text = "08:30–09:55 · 第 14 周",
                                                color = colors.ink,
                                                style = LinenCobaltTypography.rowLabel,
                                                maxLines = 1,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "北2A204 · 计算机网络实验",
                                                color = colors.secondary,
                                                style = LinenCobaltTypography.rowSub,
                                                maxLines = 1,
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(ContinuousRoundedCornerShape(14.dp))
                                                .background(colors.well),
                                        ) {
                                            LinenSwitchRow(
                                                icon = CadenceLineIcons.Eye,
                                                label = "背景模糊",
                                                checked = glassBlurEnabled,
                                                onCheckedChange = onGlassBlurEnabledChange,
                                                minHeight = 46.dp,
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                                LinenRuledSectionHead(title = "课表背景")
                                LinenGroupedCard {
                                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                                    LinenListRow(
                                        icon = CadenceLineIcons.Image,
                                        label = if (bgPath != null) "更换图片" else "选择图片",
                                        trailingText = if (bgPath != null) "已设置" else "未设置",
                                        onClick = {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        },
                                    )
                                    AnimatedVisibility(
                                        visible = bgPath != null,
                                        enter = cadenceExpandEnter(),
                                        exit = cadenceShrinkExit(),
                                    ) {
                                        Column {
                                            LinenListRow(
                                                icon = CadenceLineIcons.Crop,
                                                label = "调整裁切",
                                                onClick = {
                                                    pendingCropUri = null
                                                    reCroppingExisting = true
                                                },
                                            )
                                            LinenListRow(
                                                icon = CadenceLineIcons.Trash,
                                                label = "移除背景",
                                                showChevron = false,
                                                onClick = {
                                                    val old = bgPath
                                                    bgPath = null
                                                    persistCurrent(newBgPath = null)
                                                    scope.launch { ScheduleBackgroundStore.deleteBackgroundFile(old) }
                                                    haptics.confirm()
                                                    onToast("已移除背景", false)
                                                },
                                            )
                                            Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                                            LinenSliderRow(
                                                label = "背景模糊",
                                                valueText = "${blurRadius.roundToInt()}",
                                                value = blurRadius,
                                                valueRange = 0f..25f,
                                                hapticBucketCount = 25,
                                                stepAmount = 1f,
                                                onValueChange = { blurRadius = it },
                                                onValueChangeFinished = { persistCurrent(newBlur = blurRadius) },
                                            )
                                            LinenSliderRow(
                                                label = "背景压暗",
                                                valueText = "${(dimAlpha * 100).roundToInt()}%",
                                                value = dimAlpha,
                                                valueRange = 0f..0.8f,
                                                hapticBucketCount = 16,
                                                stepAmount = 0.05f,
                                                onValueChange = { dimAlpha = it },
                                                onValueChangeFinished = { persistCurrent(newDim = dimAlpha) },
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                                }
                            }

                            AppearanceTab.CARD -> {
                                // 离散档位统一收口为分段胶囊（零滑块误触）
                                LinenRuledSectionHead(title = "卡片样式")
                                LinenGroupedCard(clipContent = false) {
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                                        LinenFormCaption(text = "卡片圆角")
                                        LinenSegmentedPillRow(
                                            options = cornerLabels,
                                            selectedIndex = cornerPresetIndex(cardCornerDp),
                                            onSelect = { idx ->
                                                val next = CornerPresets[idx].second
                                                cardCornerDp = next
                                                persistCurrent(newCorner = next)
                                            },
                                        )
                                        Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                                        LinenFormCaption(text = "文字大小")
                                        LinenSegmentedPillRow(
                                            options = fontSizeLabels,
                                            selectedIndex = fontSizePresetIndex(fontSizeSp),
                                            onSelect = { idx ->
                                                val next = FontSizePresets[idx].second
                                                fontSizeSp = next
                                                persistCurrent(newFontSize = next)
                                            },
                                        )
                                        Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                                        LinenFormCaption(text = "文字对齐")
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

                                // 连续百分比调节：竖向滚动免疫 + 横向相对拖调 + −/+ 精准步进
                                LinenRuledSectionHead(title = "尺寸与透明度")
                                LinenGroupedCard(clipContent = false) {
                                    LinenSliderRow(
                                        label = "单节行高",
                                        valueText = "${(nodeHeightDp * 100f / defaultNodeHeightDp).roundToInt()}%",
                                        value = nodeHeightDp.toFloat(),
                                        valueRange = 42f..84f,
                                        hapticBucketCount = 21,
                                        stepAmount = 2f,
                                        onValueChange = { nodeHeightDp = it.roundToInt() },
                                        onValueChangeFinished = { persistCurrent(newNodeHeight = nodeHeightDp) },
                                    )
                                    LinenSliderRow(
                                        label = "卡片不透明度",
                                        valueText = "${(cardAlpha * 100).roundToInt()}%",
                                        value = cardAlpha,
                                        valueRange = 0.30f..1.0f,
                                        hapticBucketCount = 14,
                                        stepAmount = 0.05f,
                                        onValueChange = { cardAlpha = it },
                                        onValueChangeFinished = { persistCurrent(newCardAlpha = cardAlpha) },
                                    )
                                    LinenSliderRow(
                                        label = "非本周不透明度",
                                        valueText = "${(nonCurrentAlpha * 100).roundToInt()}%",
                                        value = nonCurrentAlpha,
                                        valueRange = 0.25f..0.80f,
                                        hapticBucketCount = 11,
                                        stepAmount = 0.05f,
                                        onValueChange = { nonCurrentAlpha = it },
                                        onValueChangeFinished = { persistCurrent(newNonCurrentAlpha = nonCurrentAlpha) },
                                    )
                                }
                            }

                            AppearanceTab.DISPLAY -> {
                                LinenRuledSectionHead(title = "课表范围")
                                LinenGroupedCard {
                                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                                    LinenSwitchRow(
                                        icon = CadenceLineIcons.Weekend,
                                        label = "显示周六",
                                        checked = showSaturday,
                                        onCheckedChange = {
                                            showSaturday = it
                                            persistCurrent(newShowSaturday = it)
                                        },
                                    )
                                    LinenSwitchRow(
                                        icon = CadenceLineIcons.Weekend,
                                        label = "显示周日",
                                        checked = showSunday,
                                        onCheckedChange = {
                                            showSunday = it
                                            persistCurrent(newShowSunday = it)
                                        },
                                    )
                                    LinenSwitchRow(
                                        icon = CadenceLineIcons.Eye,
                                        label = "显示非本周课程",
                                        checked = showNonCurrent,
                                        onCheckedChange = {
                                            showNonCurrent = it
                                            persistCurrent(newShowNonCurrent = it)
                                        },
                                    )
                                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                                }

                                Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                                LinenRuledSectionHead(title = "网格与卡片信息")
                                LinenGroupedCard {
                                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                                    LinenSwitchRow(
                                        icon = CadenceLineIcons.Clock,
                                        label = "节数栏显示时间",
                                        checked = showTimeAxisTimes,
                                        onCheckedChange = {
                                            showTimeAxisTimes = it
                                            persistCurrent(newShowTimeAxisTimes = it)
                                        },
                                    )
                                    LinenSwitchRow(
                                        icon = CadenceLineIcons.GridLines,
                                        label = "显示网格线",
                                        checked = showGridLines,
                                        onCheckedChange = {
                                            showGridLines = it
                                            persistCurrent(newGridLines = it)
                                        },
                                    )
                                    LinenSwitchRow(
                                        icon = CadenceLineIcons.LocationPin,
                                        label = "卡片显示地点",
                                        checked = showLocation,
                                        onCheckedChange = {
                                            showLocation = it
                                            persistCurrent(newShowLocation = it)
                                        },
                                    )
                                    LinenSwitchRow(
                                        icon = CadenceLineIcons.Person,
                                        label = "卡片显示教师",
                                        checked = showTeacher,
                                        onCheckedChange = {
                                            showTeacher = it
                                            persistCurrent(newShowTeacher = it)
                                        },
                                    )
                                    LinenSwitchRow(
                                        icon = CadenceLineIcons.Note,
                                        label = "卡片显示备注",
                                        checked = showNote,
                                        onCheckedChange = {
                                            showNote = it
                                            persistCurrent(newShowNote = it)
                                        },
                                    )
                                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(36.dp))
                }
            }

            // 非模糊态保留吸顶预览容器下方渐隐过渡遮罩
            if (!appearanceGlassActive) {
                Spacer(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topBarHeight)
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(stickyFadeBrush),
                )
            }
        }
    }

    // 全屏背景裁切页叠加过渡（保留外观页滚动位置，遵循统一容器曲线）
    AnimatedVisibility(
        visible = showCropOverlay,
        enter = cadenceScaleFadeEnter(0.965f, CadenceMotion.Spatial.ContainerEnter),
        exit = cadenceScaleFadeExit(0.975f, CadenceMotion.Spatial.ContainerExit),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(4f),
    ) {
        if (lastCropUri != null || !lastCropExistingPath.isNullOrBlank()) {
            BackgroundCropScreen(
                sourceUri = lastCropUri,
                existingFilePath = lastCropExistingPath,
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
                    onToast("背景已更新", false)
                },
                onError = { msg -> onToast(msg, true) },
            )
        }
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

    Box(
        modifier = modifier.linenBentoCardSurface(
            shape = LinenCobaltRadius.CardShape,
            backgroundColor = colors.card,
        ),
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
                    text = if (hasRealCourses) "第 ${weekGrid.weekNumber} 周预览" else "示例预览",
                    color = colors.secondary,
                    style = LinenCobaltTypography.caption,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .background(colors.well, LinenCobaltRadius.BadgeShape)
                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$visibleDayCount 天",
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
                                color = if (col.isToday) colors.lavenderPeak else colors.secondary,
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
                                            Modifier.background(colors.lavenderPeak, CircleShape)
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
                        val previewCardShape = remember(cornerDp) { ContinuousRoundedCornerShape(cornerDp) }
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
                                            spanNodes = span,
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
