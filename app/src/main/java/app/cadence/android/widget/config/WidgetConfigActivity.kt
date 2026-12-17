package app.cadence.android.widget.config

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Weekend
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenFormCaption
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenTopBarIconButton
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenSliderRow
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.LinenTopBarPrimaryButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTheme
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.LinenThemeMode
import app.cadence.android.ui.theme.LocalLinenColors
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
            var hapticsEnabled by remember { mutableStateOf(true) }
            var schedules by remember { mutableStateOf<List<ScheduleTableEntity>>(emptyList()) }
            var initialConfig by remember { mutableStateOf<WidgetInstanceConfig?>(null) }

            LaunchedEffect(appWidgetId) {
                val prefs = userPrefs.preferencesFlow.first()
                appThemeMode = prefs.themeMode
                appColorScheme = prefs.colorScheme
                hapticsEnabled = prefs.hapticsEnabled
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
                hapticsEnabled = hapticsEnabled,
            ) {
                val loadedConfig = initialConfig
                if (loadedConfig != null) {
                    WidgetConfigScreen(
                        providerClassName = providerClassName,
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
    var darkWallpaperPreview by remember { mutableStateOf(colors.isDark) }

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
    val previewPalette = WidgetThemeResolver.resolve(
        context = context,
        config = liveConfig,
        forceDarkOverride = darkWallpaperPreview,
    )
    val isWeekWidget = providerClassName.endsWith(WeekGridWidgetReceiver::class.java.simpleName)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        LinenSecondaryTopBar(
            title = "小组件外观配置",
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

        // 顶部固定实时预览舞台（模拟浅/暗桌面壁纸）
        val wallpaperBrush = if (darkWallpaperPreview) {
            Brush.linearGradient(listOf(Color(0xFF1E1B4B), Color(0xFF0F172A), Color(0xFF020617)))
        } else {
            Brush.linearGradient(listOf(Color(0xFFDBEAFE), Color(0xFFEDE9FE), Color(0xFFFCE7F3)))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 12.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clip(LinenCobaltRadius.CardShape)
                    .background(wallpaperBrush)
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "桌面预览",
                        color = if (darkWallpaperPreview) Color.White.copy(alpha = 0.90f) else Color(0xFF1E293B),
                        style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    // 壁纸切换钮无硬框柔和半透明胶囊，明暗严格跟随「当前预览壁纸」：
                    // 浅色壁纸用 White@84% + 轻投影；深色壁纸用 White@14% 顶光暗胶囊 + 亮白字。
                    val darkCapsuleTopBorder = remember {
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.22f),
                            0.5f to Color.White.copy(alpha = 0.04f),
                            1f to Color.Transparent,
                        )
                    }
                    JellyInteractive(
                        spec = JellyTouchSpec.CardAction,
                        shape = CircleShape,
                        luminousOverlayColor = Color.Transparent,
                        luminousRimColor = Color.Transparent,
                        onClick = {
                            haptics.tick()
                            darkWallpaperPreview = !darkWallpaperPreview
                        },
                        surfaceModifier = if (darkWallpaperPreview) {
                            Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(0.75.dp, darkCapsuleTopBorder, CircleShape)
                        } else {
                            Modifier
                                .shadow(
                                    elevation = 6.dp,
                                    shape = CircleShape,
                                    clip = false,
                                    ambientColor = Color(0xFF1A1830).copy(alpha = 0.08f),
                                    spotColor = Color(0xFF1A1830).copy(alpha = 0.10f),
                                )
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.84f))
                        },
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                        hapticOnPress = false,
                        hapticOnClick = false,
                    ) {
                        Text(
                            text = if (darkWallpaperPreview) "切换浅色壁纸" else "切换深色壁纸",
                            color = if (darkWallpaperPreview) Color.White else Color(0xFF1E293B),
                            style = LinenCobaltTypography.countPill.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                // 模拟小组件缩略卡
                val courseColors = WidgetThemeResolver.resolveListCourseColors(
                    colorHex = "#4E6AF0",
                    palette = previewPalette,
                    isInProgress = true,
                    isFinished = false,
                )
                val previewShellShape = remember { ContinuousRoundedCornerShape(18.dp) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(previewShellShape)
                        .background(previewPalette.background)
                        .border(1.dp, previewPalette.border, previewShellShape)
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "周三 · 12月9日",
                            color = previewPalette.textPrimary,
                            fontSize = (12.5f + fontDelta).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "第12周",
                            color = previewPalette.textSecondary,
                            fontSize = (11 + fontDelta).sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "3节",
                            color = previewPalette.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(WidgetPreviewCourseRowShape)
                            .background(courseColors.cardBackground)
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
                                color = courseColors.titleColor,
                                fontFamily = DisplayFontFamily,
                                fontSize = (11 + fontDelta).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "09:40",
                                color = courseColors.subtitleColor,
                                fontFamily = DisplayFontFamily,
                                fontSize = (9.5f + fontDelta).sp,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "计算机网络A",
                                color = courseColors.titleColor,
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
                            color = courseColors.subtitleColor,
                            fontSize = (11 + fontDelta).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // 吸顶预览容器下方 6dp 实色延伸 + 16dp 纵向渐隐过渡（与 AppearanceScreen 同款）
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
            // 下方滚动配置项
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .linenEdgeArrivalHaptics(scrollState)
                    .verticalScroll(scrollState)
                    .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 16.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    // 1. 绑定课表（多实例隔离）
                    LinenRuledSectionHead(title = "绑定课表")
                    LinenGroupedCard {
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                        ScheduleBindRow(
                            name = "跟随主应用当前课表",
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

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 2. 背景材质与透明度
                    LinenRuledSectionHead(title = "背景与文字")
                    LinenGroupedCard(clipContent = false) {
                        Column(
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp,
                            ),
                        ) {
                            LinenFormCaption(text = "材质模式")
                            val themeEntries = WidgetThemeMode.entries
                            LinenSegmentedPillRow(
                                options = themeEntries.map { it.label },
                                selectedIndex = themeEntries.indexOf(themeMode).coerceAtLeast(0),
                                onSelect = { idx ->
                                    val selected = themeEntries[idx]
                                    themeMode = selected
                                    if (selected == WidgetThemeMode.CUSTOM_ALPHA && bgAlpha > 0.75f) {
                                        bgAlpha = 0.60f
                                    }
                                },
                            )
                        }
                        Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                        LinenSliderRow(
                            label = "背景不透明度",
                            valueText = "${(bgAlpha * 100).roundToInt()}%",
                            value = bgAlpha,
                            valueRange = 0f..1f,
                            hapticBucketCount = 20,
                            onValueChange = { bgAlpha = it },
                        )
                        Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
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

                    // 3. 显示行为开关
                    LinenRuledSectionHead(title = "显示行为")
                    LinenGroupedCard {
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                        LinenSwitchRow(
                            icon = Icons.Rounded.VisibilityOff,
                            label = "隐藏今日已结束课程",
                            checked = hideFinished,
                            onCheckedChange = { hideFinished = it },
                        )
                        LinenSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            label = "无课或结课后显示明日",
                            checked = autoTomorrow,
                            onCheckedChange = { autoTomorrow = it },
                        )
                        if (isWeekWidget) {
                            LinenSwitchRow(
                                icon = Icons.Rounded.Weekend,
                                label = "整周网格显示周末",
                                checked = showWeekend,
                                onCheckedChange = { showWeekend = it },
                            )
                        }
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(36.dp))
            }

            // 吸顶预览容器下方 22dp 柔和过渡：6dp 实色 + 16dp 渐隐，避免表单卡片在预览底沿硬切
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
private fun ScheduleBindRow(
    name: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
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
                color = if (selected) colors.cobalt else colors.ink,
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
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.cobalt,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
