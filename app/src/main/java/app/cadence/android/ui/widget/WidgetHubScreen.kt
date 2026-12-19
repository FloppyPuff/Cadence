package app.cadence.android.ui.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import app.cadence.android.ui.components.rememberShowTopDivider
import app.cadence.android.ui.motion.CadenceSubScreenBackHandler
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.cadenceExpandEnter
import app.cadence.android.ui.theme.cadenceShrinkExit
import app.cadence.android.ui.theme.rememberCadenceSizeSpec
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.LinenCardActionButton
import app.cadence.android.ui.components.LinenCardActionTone
import app.cadence.android.ui.components.LinenCompactTonalButton
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenGlassScaffold
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenStatusBadgeTone
import app.cadence.android.ui.components.LinenTopBarIconButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.widget.DualDayWidgetReceiver
import app.cadence.android.widget.FocusNextWidgetReceiver
import app.cadence.android.widget.TodayListWidgetReceiver
import app.cadence.android.widget.WeekGridWidgetReceiver
import app.cadence.android.widget.WidgetInstanceConfig
import app.cadence.android.widget.WidgetRefreshHelper
import app.cadence.android.widget.WidgetUpdateScheduler
import app.cadence.android.widget.config.WidgetConfigActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class WidgetCatalogEntry(
    val title: String,
    val sizeTag: String,
    val previewKind: WidgetPreviewKind,
    val receiverClass: Class<*>,
)

private data class ActiveWidgetInstance(
    val appWidgetId: Int,
    val config: WidgetInstanceConfig,
)

@Composable
fun WidgetHubScreen(
    onBack: () -> Unit,
    onToast: (String, Boolean) -> Unit,
) {
    CadenceSubScreenBackHandler(onBack = onBack)

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val showTopDivider = rememberShowTopDivider(scrollState)
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var activeInstancesMap by remember { mutableStateOf<Map<Class<*>, List<ActiveWidgetInstance>>>(emptyMap()) }

    val configLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        reloadTrigger++
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reloadTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val catalog = remember {
        listOf(
            WidgetCatalogEntry(
                title = "下一节",
                sizeTag = "2 × 2",
                previewKind = WidgetPreviewKind.FOCUS_2X2,
                receiverClass = FocusNextWidgetReceiver::class.java,
            ),
            WidgetCatalogEntry(
                title = "今日课程",
                sizeTag = "4 × 2",
                previewKind = WidgetPreviewKind.TODAY_LIST_4X2,
                receiverClass = TodayListWidgetReceiver::class.java,
            ),
            WidgetCatalogEntry(
                title = "今明课程",
                sizeTag = "4 × 2",
                previewKind = WidgetPreviewKind.DUAL_DAY_4X2,
                receiverClass = DualDayWidgetReceiver::class.java,
            ),
            WidgetCatalogEntry(
                title = "整周课表",
                sizeTag = "4 × 4",
                previewKind = WidgetPreviewKind.WEEK_GRID_4X4,
                receiverClass = WeekGridWidgetReceiver::class.java,
            ),
        )
    }

    LaunchedEffect(reloadTrigger) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val glanceManager = GlanceAppWidgetManager(context)
        val map = mutableMapOf<Class<*>, List<ActiveWidgetInstance>>()
        for (entry in catalog) {
            val ids = runCatching {
                appWidgetManager.getAppWidgetIds(ComponentName(context, entry.receiverClass))
            }.getOrDefault(intArrayOf())
            val list = ids.map { id ->
                val cfg = runCatching {
                    val glanceId = glanceManager.getGlanceIdBy(id)
                    val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                    WidgetInstanceConfig.fromPreferences(prefs)
                }.getOrDefault(WidgetInstanceConfig())
                ActiveWidgetInstance(appWidgetId = id, config = cfg)
            }
            map[entry.receiverClass] = list
        }
        activeInstancesMap = map
    }

    fun openWidgetConfig(appWidgetId: Int) {
        haptics.click()
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        configLauncher.launch(intent)
    }

    fun requestPin(entry: WidgetCatalogEntry) {
        val manager = AppWidgetManager.getInstance(context)
        if (manager.isRequestPinAppWidgetSupported) {
            val provider = ComponentName(context, entry.receiverClass)
            val requested = runCatching {
                manager.requestPinAppWidget(provider, null, null)
            }.getOrDefault(false)
            if (requested) {
                haptics.confirm()
                onToast("已请求添加到桌面", false)
                scope.launch {
                    delay(1500)
                    reloadTrigger++
                }
                return
            }
        }
        haptics.tick()
        onToast("长按桌面空白处，在「小组件」中添加 Cadence", false)
    }

    LinenGlassScaffold(
        scrollInvalidationProvider = { scrollState.value },
        topBar = {
            LinenSecondaryTopBar(
                title = "桌面小组件",
                onBack = onBack,
                showDivider = showTopDivider,
                actions = {
                    LinenTopBarIconButton(
                        icon = CadenceLineIcons.Refresh,
                        contentDescription = "刷新全部小组件",
                        onClick = {
                            scope.launch {
                                WidgetRefreshHelper.refreshAll(context)
                                WidgetUpdateScheduler.scheduleNextTick(context)
                                haptics.confirm()
                                onToast("已刷新小组件", false)
                            }
                        },
                    )
                },
            )
        },
    ) { topBarHeight, _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .linenEdgeArrivalHaptics(scrollState)
                .verticalScroll(scrollState)
                .padding(top = topBarHeight)
                .padding(horizontal = LinenCobaltSpacing.margin, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val sizeSpec = rememberCadenceSizeSpec()
                catalog.forEach { entry ->
                    val instances = activeInstancesMap[entry.receiverClass].orEmpty()
                    LinenGroupedCard(clipContent = false) {
                        Column(
                            modifier = Modifier
                                .animateContentSize(animationSpec = sizeSpec)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WidgetMiniSkeletonPreview(kind = entry.previewKind)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = entry.title,
                                            color = colors.ink,
                                            style = LinenCobaltTypography.optionTitle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        LinenPill(text = entry.sizeTag, tone = LinenPillTone.NEUTRAL)
                                        if (instances.isNotEmpty()) {
                                            // 数量计数走中性纯文字，不再与激活/成功态争夺视觉权重
                                            LinenStatusBadge(
                                                text = "${instances.size} 个",
                                                tone = LinenStatusBadgeTone.NEUTRAL,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (instances.size == 1) {
                                            val inst = instances.first()
                                            val alphaPct = (inst.config.backgroundAlpha * 100).roundToInt()
                                            LinenCardActionButton(
                                                label = "样式 · $alphaPct%",
                                                tone = LinenCardActionTone.NEUTRAL,
                                                onClick = { openWidgetConfig(inst.appWidgetId) },
                                            )
                                        }
                                        LinenCompactTonalButton(
                                            text = "添加",
                                            leadingIcon = CadenceLineIcons.Plus,
                                            tone = LinenCardActionTone.ACCENT,
                                            onClick = { requestPin(entry) },
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = instances.size > 1,
                                enter = cadenceExpandEnter(CadenceMotion.Spatial.Compact),
                                exit = cadenceShrinkExit(CadenceMotion.Spatial.Compact),
                            ) {
                                Column {
                                    Spacer(Modifier.height(12.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        instances.forEachIndexed { idx, inst ->
                                            val alphaPct = (inst.config.backgroundAlpha * 100).roundToInt()
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(colors.well, LinenCobaltRadius.ControlShape)
                                                    .clickable(role = Role.Button) {
                                                        openWidgetConfig(inst.appWidgetId)
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = CadenceLineIcons.Tune,
                                                    contentDescription = null,
                                                    tint = colors.secondary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "第 ${idx + 1} 个 · ${inst.config.themeMode.label} $alphaPct%",
                                                    color = colors.ink,
                                                    style = LinenCobaltTypography.rowLabel,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = "样式",
                                                    color = colors.cobalt,
                                                    style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(36.dp))
        }
    }
}
