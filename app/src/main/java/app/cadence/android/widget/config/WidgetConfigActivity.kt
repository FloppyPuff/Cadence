package app.cadence.android.widget.config

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import app.cadence.android.data.local.db.ScheduleDatabase
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.prefs.UserPreferencesDataStore
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenSliderRow
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.LinenTopBarIconButton
import app.cadence.android.ui.components.LinenTopBarPrimaryButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTheme
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.LinenDisplayFont
import app.cadence.android.ui.theme.LinenThemeMode
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.animateCadenceColorAsState
import app.cadence.android.ui.theme.cadenceScaleFadeEnter
import app.cadence.android.ui.theme.cadenceScaleFadeExit
import app.cadence.android.widget.DualDayWidget
import app.cadence.android.widget.DualDayWidgetReceiver
import app.cadence.android.widget.FocusNextWidget
import app.cadence.android.widget.FocusNextWidgetReceiver
import app.cadence.android.widget.TodayListWidget
import app.cadence.android.widget.TodayListWidgetReceiver
import app.cadence.android.widget.WeekGridWidget
import app.cadence.android.widget.WeekGridWidgetReceiver
import app.cadence.android.widget.WidgetInstanceConfig
import app.cadence.android.widget.WidgetPrefsKeys
import app.cadence.android.widget.WidgetTextColorMode
import app.cadence.android.widget.WidgetThemeMode
import app.cadence.android.widget.WidgetThemeResolver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

private val WidgetPreviewCourseRowShape = ContinuousRoundedCornerShape(10.dp)
private val WidgetThemeCardShape = ContinuousRoundedCornerShape(14.dp)

private data class WidgetTypeMeta(
    val title: String,
    val sizeTag: String,
)

private fun resolveWidgetTypeMeta(providerClassName: String): WidgetTypeMeta = when {
    providerClassName.endsWith(FocusNextWidgetReceiver::class.java.simpleName) -> WidgetTypeMeta("下一节", "2 × 2")
    providerClassName.endsWith(TodayListWidgetReceiver::class.java.simpleName) -> WidgetTypeMeta("今日课程", "4 × 2")
    providerClassName.endsWith(DualDayWidgetReceiver::class.java.simpleName) -> WidgetTypeMeta("今明课程", "4 × 2")
    providerClassName.endsWith(WeekGridWidgetReceiver::class.java.simpleName) -> WidgetTypeMeta("整周课表", "4 × 4")
    else -> WidgetTypeMeta("桌面小组件", "4 × 2")
}

@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {

    @Inject
    lateinit var database: ScheduleDatabase

    @Inject
    lateinit var userPrefs: UserPreferencesDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(
            Activity.RESULT_CANCELED,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
        )

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val providerClassName = AppWidgetManager.getInstance(this)
            .getAppWidgetInfo(appWidgetId)
            ?.provider
            ?.className
            .orEmpty()

        setContent {
            var appThemeMode by remember { mutableStateOf(LinenThemeMode.SYSTEM) }
            var appColorScheme by remember { mutableStateOf(LinenColorScheme.SOFT_BENTO) }
            var appDisplayFont by remember { mutableStateOf(LinenDisplayFont.Default) }
            var appMotionSpeed by remember { mutableStateOf(MotionSpeedPreset.SMOOTH) }
            var hapticsEnabled by remember { mutableStateOf(true) }
            var glassBlurEnabled by remember { mutableStateOf(true) }
            var schedules by remember { mutableStateOf<List<ScheduleTableEntity>>(emptyList()) }
            var initialConfig by remember { mutableStateOf<WidgetInstanceConfig?>(null) }

            LaunchedEffect(appWidgetId) {
                val prefs = userPrefs.preferencesFlow.first()
                appThemeMode = prefs.themeMode
                appColorScheme = prefs.colorScheme
                appDisplayFont = prefs.displayFont
                appMotionSpeed = prefs.motionSpeed
                hapticsEnabled = prefs.hapticsEnabled
                glassBlurEnabled = prefs.glassBlurEnabled
                schedules = database.scheduleTableDao().getAll()

                val loaded = runCatching {
                    val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId)
                    val state = getAppWidgetState(this@WidgetConfigActivity, PreferencesGlanceStateDefinition, glanceId)
                    WidgetInstanceConfig.fromPreferences(state)
                }.getOrDefault(WidgetInstanceConfig())
                initialConfig = loaded
            }

            LinenCobaltTheme(
                themeMode = appThemeMode,
                colorScheme = appColorScheme,
                displayFont = appDisplayFont,
                hapticsEnabled = hapticsEnabled,
                motionSpeed = appMotionSpeed,
                glassBlurEnabled = glassBlurEnabled,
            ) {
                val loadedConfig = initialConfig
                if (loadedConfig != null) {
                    WidgetConfigScreen(
                        providerClassName = providerClassName,
                        appColorScheme = appColorScheme,
                        schedules = schedules,
                        initialConfig = loadedConfig,
                        onCancel = { finish() },
                        onSaveConfig = { updated ->
                            saveAndFinish(appWidgetId, providerClassName, updated)
                        },
                    )
                }
            }
        }
    }

    private fun saveAndFinish(
        appWidgetId: Int,
        providerClassName: String,
        config: WidgetInstanceConfig,
    ) {
        val manager = GlanceAppWidgetManager(this)
        val activity = this
        kotlinx.coroutines.MainScope().launch {
            runCatching {
                val glanceId = manager.getGlanceIdBy(appWidgetId)
                updateAppWidgetState(activity, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                    prefs.toMutablePreferences().apply {
                        this[WidgetPrefsKeys.SCHEDULE_ID] = config.scheduleId
                        this[WidgetPrefsKeys.THEME_MODE] = config.themeMode.name
                        this[WidgetPrefsKeys.BACKGROUND_ALPHA] = config.backgroundAlpha
                        this[WidgetPrefsKeys.TEXT_COLOR_MODE] = config.textColorMode.name
                        this[WidgetPrefsKeys.FONT_SIZE_DELTA] = config.fontSizeDelta
                        this[WidgetPrefsKeys.HIDE_FINISHED] = config.hideFinished
                        this[WidgetPrefsKeys.AUTO_SWITCH_TOMORROW] = config.autoSwitchTomorrow
                        this[WidgetPrefsKeys.SHOW_WEEKEND] = config.showWeekend
                    }
                }
                when {
                    providerClassName.endsWith(FocusNextWidgetReceiver::class.java.simpleName) ->
                        FocusNextWidget().update(activity, glanceId)
                    providerClassName.endsWith(TodayListWidgetReceiver::class.java.simpleName) ->
                        TodayListWidget().update(activity, glanceId)
                    providerClassName.endsWith(DualDayWidgetReceiver::class.java.simpleName) ->
                        DualDayWidget().update(activity, glanceId)
                    providerClassName.endsWith(WeekGridWidgetReceiver::class.java.simpleName) ->
                        WeekGridWidget().update(activity, glanceId)
                    else -> {
                        FocusNextWidget().update(activity, glanceId)
                    }
                }
            }
            setResult(
                Activity.RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
            )
            finish()
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    providerClassName: String,
    appColorScheme: LinenColorScheme,
    schedules: List<ScheduleTableEntity>,
    initialConfig: WidgetInstanceConfig,
    onCancel: () -> Unit,
    onSaveConfig: (WidgetInstanceConfig) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var scheduleId by remember { mutableLongStateOf(initialConfig.scheduleId) }
    var themeMode by remember { mutableStateOf(initialConfig.themeMode) }
    var bgAlpha by remember { mutableFloatStateOf(initialConfig.backgroundAlpha) }
    var textMode by remember { mutableStateOf(initialConfig.textColorMode) }
    var fontDelta by remember { mutableIntStateOf(initialConfig.fontSizeDelta) }
    var hideFinished by remember { mutableStateOf(initialConfig.hideFinished) }
    var autoTomorrow by remember { mutableStateOf(initialConfig.autoSwitchTomorrow) }
    var showWeekend by remember { mutableStateOf(initialConfig.showWeekend) }

    val liveConfig = WidgetInstanceConfig(
        scheduleId = scheduleId,
        themeMode = themeMode,
        backgroundAlpha = bgAlpha,
        textColorMode = textMode,
        fontSizeDelta = fontDelta,
        hideFinished = hideFinished,
        autoSwitchTomorrow = autoTomorrow,
        showWeekend = showWeekend,
    )
    // 直接按当前系统明暗与应用配色解析真实小组件色票（不再模拟深/浅色桌面壁纸）
    val previewPalette = WidgetThemeResolver.resolve(
        context = context,
        config = liveConfig,
        appColorScheme = appColorScheme,
    )
    val widgetMeta = remember(providerClassName) { resolveWidgetTypeMeta(providerClassName) }
    val isWeekWidget = providerClassName.endsWith(WeekGridWidgetReceiver::class.java.simpleName)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        LinenSecondaryTopBar(
            title = "小组件样式",
            subtitle = widgetMeta.title,
            onBack = onCancel,
            showDivider = false,
            navigationIcon = {
                LinenTopBarIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "取消",
                    onClick = onCancel,
                )
            },
            actions = {
                LinenTopBarPrimaryButton(
                    text = "应用",
                    onClick = {
                        haptics.confirm()
                        onSaveConfig(liveConfig)
                    },
                    hapticOnClick = false,
                )
            },
        )

        // 顶部固定实时预览台（极简中性衬底，移除深/浅色壁纸预览与切换）
        val animatedCardBg by animateCadenceColorAsState(previewPalette.background, CadenceMotion.Spatial.Compact, "widgetPreviewCardBg")
        val animatedCardBorder by animateCadenceColorAsState(previewPalette.border, CadenceMotion.Spatial.Compact, "widgetPreviewCardBorder")
        val animatedTextPrimary by animateCadenceColorAsState(previewPalette.textPrimary, CadenceMotion.Spatial.Compact, "widgetPreviewTextPrimary")
        val animatedTextSecondary by animateCadenceColorAsState(previewPalette.textSecondary, CadenceMotion.Spatial.Compact, "widgetPreviewTextSecondary")
        val courseColors = WidgetThemeResolver.resolveListCourseColors(
            colorHex = "#4E6AF0",
            palette = previewPalette,
            isInProgress = true,
            isFinished = false,
        )
        val animatedCourseBg by animateCadenceColorAsState(courseColors.cardBackground, CadenceMotion.Spatial.Compact, "widgetPreviewCourseBg")
        val animatedCourseTitle by animateCadenceColorAsState(courseColors.titleColor, CadenceMotion.Spatial.Compact, "widgetPreviewCourseTitle")
        val animatedCourseSub by animateCadenceColorAsState(courseColors.subtitleColor, CadenceMotion.Spatial.Compact, "widgetPreviewCourseSub")
        val previewShellShape = remember { ContinuousRoundedCornerShape(18.dp) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 10.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clip(LinenCobaltRadius.CardShape)
                    .background(colors.well)
                    .border(0.75.dp, colors.hairline, LinenCobaltRadius.CardShape)
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "样式预览",
                        color = colors.secondary,
                        style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.weight(1f),
                    )
                    LinenPill(text = widgetMeta.sizeTag, tone = LinenPillTone.NEUTRAL)
                }
                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(previewShellShape)
                        .background(animatedCardBg)
                        .border(1.dp, animatedCardBorder, previewShellShape)
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "周三 · 12月9日",
                            color = animatedTextPrimary,
                            fontSize = (12.5f + fontDelta).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "第12周",
                            color = animatedTextSecondary,
                            fontSize = (11 + fontDelta).sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "3节",
                            color = animatedTextSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(WidgetPreviewCourseRowShape)
                            .background(animatedCourseBg)
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 3.dp, height = 26.dp)
                                .background(courseColors.barColor, CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.width(42.dp)) {
                            Text(
                                text = "08:00",
                                color = animatedCourseTitle,
                                fontFamily = DisplayFontFamily,
                                fontSize = (11 + fontDelta).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "09:40",
                                color = animatedCourseSub,
                                fontFamily = DisplayFontFamily,
                                fontSize = (9.5f + fontDelta).sp,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "计算机网络A",
                                color = animatedCourseTitle,
                                fontSize = (13 + fontDelta).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "1-2节 · 进行中",
                                color = previewPalette.success,
                                fontSize = (10 + fontDelta).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = "@北3A203",
                            color = animatedCourseSub,
                            fontSize = (11 + fontDelta).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // 吸顶预览容器下方 22dp 柔和渐隐过渡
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
                    .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 14.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    // 1. 样式配置前置，紧邻实时预览台，一屏即可直调核心外观
                    LinenRuledSectionHead(title = "背景与文字")
                    LinenGroupedCard(clipContent = false) {
                        Column(
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp,
                            ),
                        ) {
                            LinenFormCaption(text = "外观")
                            WidgetThemeModeGrid(
                                selected = themeMode,
                                onSelect = { selected ->
                                    themeMode = selected
                                    if (selected == WidgetThemeMode.CUSTOM_ALPHA && bgAlpha > 0.75f) {
                                        bgAlpha = 0.60f
                                    }
                                },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinenSliderRow(
                            label = "背景不透明度",
                            valueText = "${(bgAlpha * 100).roundToInt()}%",
                            value = bgAlpha,
                            valueRange = 0f..1f,
                            hapticBucketCount = 20,
                            stepAmount = 0.05f,
                            onValueChange = { bgAlpha = it },
                        )
                        Spacer(Modifier.height(6.dp))
                        Column(
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                            ),
                        ) {
                            LinenFormCaption(text = "文字颜色")
                            val textEntries = WidgetTextColorMode.entries
                            LinenSegmentedPillRow(
                                options = textEntries.map { it.label },
                                selectedIndex = textEntries.indexOf(textMode).coerceAtLeast(0),
                                onSelect = { idx -> textMode = textEntries[idx] },
                            )
                        }
                        Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                        Column(
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 16.dp,
                            ),
                        ) {
                            LinenFormCaption(text = "字号")
                            val deltas = listOf(-1, 0, 1)
                            val selectedDeltaIndex = deltas.indexOf(fontDelta).takeIf { it in deltas.indices } ?: 1
                            LinenSegmentedPillRow(
                                options = listOf("紧凑", "标准", "偏大"),
                                selectedIndex = selectedDeltaIndex,
                                onSelect = { idx -> fontDelta = deltas[idx] },
                            )
                        }
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 2. 显示开关
                    LinenRuledSectionHead(title = "显示")
                    LinenGroupedCard {
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Eye,
                            label = "隐藏已结束课程",
                            checked = hideFinished,
                            onCheckedChange = { hideFinished = it },
                        )
                        LinenSwitchRow(
                            icon = CadenceLineIcons.Clock,
                            label = "无课时自动显示明日",
                            checked = autoTomorrow,
                            onCheckedChange = { autoTomorrow = it },
                        )
                        if (isWeekWidget) {
                            LinenSwitchRow(
                                icon = CadenceLineIcons.Weekend,
                                label = "显示周末",
                                checked = showWeekend,
                                onCheckedChange = { showWeekend = it },
                            )
                        }
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 3. 绑定课表（多实例隔离）
                    LinenRuledSectionHead(title = "绑定课表")
                    LinenGroupedCard {
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                        ScheduleBindRow(
                            name = "跟随当前课表",
                            subtitle = null,
                            selected = scheduleId == -1L,
                            onClick = {
                                haptics.tick()
                                scheduleId = -1L
                            },
                        )
                        schedules.forEach { s ->
                            ScheduleBindRow(
                                name = s.name,
                                subtitle = "开学 ${s.startDate} · ${s.totalWeeks} 周",
                                selected = scheduleId == s.id,
                                onClick = {
                                    haptics.tick()
                                    scheduleId = s.id
                                },
                            )
                        }
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(36.dp))
            }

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

/**
 * 小组件外观 3 + 2 双行卡片网格：
 * 替代原先挤在一行内的 5 项分段条，保证每项拥有宽松点击区与材质色点辨识度。
 */
@Composable
private fun WidgetThemeModeGrid(
    selected: WidgetThemeMode,
    onSelect: (WidgetThemeMode) -> Unit,
) {
    val firstRow = remember {
        listOf(WidgetThemeMode.FOLLOW_SYSTEM, WidgetThemeMode.PAPER_LIGHT, WidgetThemeMode.OBSIDIAN_DARK)
    }
    val secondRow = remember {
        listOf(WidgetThemeMode.MATERIAL_YOU, WidgetThemeMode.CUSTOM_ALPHA, WidgetThemeMode.CHRISTMAS)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            firstRow.forEach { mode ->
                WidgetThemeModeChip(
                    mode = mode,
                    selected = mode == selected,
                    onClick = { onSelect(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            secondRow.forEach { mode ->
                WidgetThemeModeChip(
                    mode = mode,
                    selected = mode == selected,
                    onClick = { onSelect(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WidgetThemeModeChip(
    mode: WidgetThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val itemBg by animateCadenceColorAsState(
        targetValue = if (selected) colors.cardActionAccentBg else colors.cardActionNeutralBg,
        label = "widgetThemeBg_${mode.name}",
    )
    val itemFg by animateCadenceColorAsState(
        targetValue = if (selected) colors.cardActionAccentFg else colors.ink,
        label = "widgetThemeFg_${mode.name}",
    )

    JellyInteractive(
        spec = JellyTouchSpec.WideButton,
        shape = WidgetThemeCardShape,
        luminousOverlayColor = Color.Transparent,
        luminousRimColor = Color.Transparent,
        onClick = {
            if (!selected) {
                haptics.tick()
                onClick()
            }
        },
        modifier = modifier,
        surfaceModifier = Modifier
            .clip(WidgetThemeCardShape)
            .background(itemBg)
            .then(
                if (selected) {
                    Modifier.border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            0f to colors.lavenderPeak.copy(alpha = if (colors.isDark) 0.55f else 0.42f),
                            1f to colors.lavenderPeak.copy(alpha = if (colors.isDark) 0.16f else 0.14f),
                        ),
                        shape = WidgetThemeCardShape,
                    )
                } else {
                    Modifier
                },
            ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        hapticOnPress = false,
        hapticOnClick = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            WidgetThemeSwatchDot(mode = mode)
            Spacer(Modifier.width(6.dp))
            Text(
                text = mode.label,
                color = itemFg,
                style = LinenCobaltTypography.optionTitle.copy(
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 外观模式迷你材质色点（跟随系统半明暗 / 浅纸 / 深曜 / 动态主色 / 半透明环）。 */
@Composable
private fun WidgetThemeSwatchDot(mode: WidgetThemeMode) {
    val colors = LocalLinenColors.current
    val strokeColor = colors.borderControl
    val accent = colors.cobalt
    Canvas(modifier = Modifier.size(13.dp)) {
        val radius = size.minDimension / 2f
        val strokePx = 0.85.dp.toPx()
        when (mode) {
            WidgetThemeMode.FOLLOW_SYSTEM -> {
                drawArc(
                    color = Color(0xFFFAF9F6),
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                )
                drawArc(
                    color = Color(0xFF1F222A),
                    startAngle = -90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                )
                drawCircle(color = strokeColor, radius = radius - strokePx / 2f, style = Stroke(strokePx))
            }
            WidgetThemeMode.PAPER_LIGHT -> {
                drawCircle(color = Color(0xFFFAF9F6), radius = radius)
                drawCircle(color = strokeColor, radius = radius - strokePx / 2f, style = Stroke(strokePx))
            }
            WidgetThemeMode.OBSIDIAN_DARK -> {
                drawCircle(color = Color(0xFF1C1E24), radius = radius)
                drawCircle(color = strokeColor, radius = radius - strokePx / 2f, style = Stroke(strokePx))
            }
            WidgetThemeMode.MATERIAL_YOU -> {
                drawCircle(color = accent, radius = radius)
                drawCircle(color = strokeColor, radius = radius - strokePx / 2f, style = Stroke(strokePx))
            }
            WidgetThemeMode.CUSTOM_ALPHA -> {
                drawCircle(color = accent.copy(alpha = 0.24f), radius = radius)
                drawCircle(color = accent.copy(alpha = 0.65f), radius = radius - strokePx / 2f, style = Stroke(1.2.dp.toPx()))
            }
            WidgetThemeMode.CHRISTMAS -> {
                drawArc(
                    color = Color(0xFFC03A4B),
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                )
                drawArc(
                    color = Color(0xFF2A6F55),
                    startAngle = -90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                )
                drawCircle(color = strokeColor, radius = radius - strokePx / 2f, style = Stroke(strokePx))
            }
        }
    }
}

@Composable
private fun ScheduleBindRow(
    name: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val titleColor by animateCadenceColorAsState(
        if (selected) colors.cobalt else colors.ink,
        label = "widgetBindTitleColor",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(
                horizontal = 16.dp,
                vertical = LinenCobaltSpacing.multiLineRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = titleColor,
                style = LinenCobaltTypography.rowLabel.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = colors.secondary,
                    style = LinenCobaltTypography.rowSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AnimatedVisibility(
            visible = selected,
            enter = cadenceScaleFadeEnter(0.78f),
            exit = cadenceScaleFadeExit(0.78f),
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.cobalt,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
