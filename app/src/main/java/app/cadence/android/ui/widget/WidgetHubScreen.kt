package app.cadence.android.ui.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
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
    val description: String,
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
    BackHandler(onBack = onBack)

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val topHairline = colors.hairline.copy(alpha = 0.72f)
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
                title = "下一节聚焦卡",
                sizeTag = "2 × 2",
                description = "展示进行中课程进度条与剩余分钟，或下一节开课倒计时。",
                receiverClass = FocusNextWidgetReceiver::class.java,
            ),
            WidgetCatalogEntry(
                title = "今日日程列表（主力）",
                sizeTag = "4 × 2",
                description = "高秩序纸感时间轴，顶栏支持原地一键切换「今日 / 明日」不跳出桌面。",
                receiverClass = TodayListWidgetReceiver::class.java,
            ),
            WidgetCatalogEntry(
                title = "今明双列卡",
                sizeTag = "4 × 2",
                description = "左右双列同屏预览今天与明天安排，提前准备次日早八。",
                receiverClass = DualDayWidgetReceiver::class.java,
            ),
            WidgetCatalogEntry(
                title = "整周课表网格",
                sizeTag = "4 × 4",
                description = "桌面整周总览，主题色胶囊高亮当天，支持冲突角标与周末开关。",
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
                onToast("已向桌面发起添加「${entry.title}」请求", false)
                scope.launch {
                    delay(1500)
                    reloadTrigger++
                }
                return
            }
        }
        haptics.tick()
        onToast("请长按手机桌面空白处 → 添加小组件 → 找到「Cadence」", false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(4f)
                .drawBehind {
                    drawRect(colors.paper)
                    drawRect(topHairline, Offset(0f, size.height - 0.5.dp.toPx()), Size(size.width, 0.5.dp.toPx()))
                }
                .statusBarsPadding()
                .padding(horizontal = LinenCobaltSpacing.margin, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinenBackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(
                text = "桌面小组件",
                color = colors.ink,
                style = LinenCobaltTypography.sectionHead,
                modifier = Modifier.weight(1f),
            )
            val refreshInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .linenPressScale(refreshInteraction, pressedScale = 0.92f)
                    .background(colors.cobaltSoft, CircleShape)
                    .clickable(
                        interactionSource = refreshInteraction,
                        indication = null,
                        role = Role.Button,
                    ) {
                        scope.launch {
                            WidgetRefreshHelper.refreshAll(context)
                            WidgetUpdateScheduler.scheduleNextTick(context)
                            haptics.confirm()
                            onToast("已立即刷新全部桌面小组件", false)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "刷新全部小组件",
                    tint = colors.cobalt,
                    modifier = Modifier.size(19.dp),
                )
            }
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
                    title = "4 种 Glance 桌面小组件（可在此直接调整已添加组件的透明度与配色）",
                    countText = "多实例独立",
                )

                catalog.forEach { entry ->
                    val instances = activeInstancesMap[entry.receiverClass].orEmpty()
                    LinenGroupedCard {
                        Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = entry.title,
                                    color = colors.ink,
                                    style = LinenCobaltTypography.cardTitle,
                                    modifier = Modifier.weight(1f),
                                )
                                if (instances.isNotEmpty()) {
                                    LinenPill(text = "桌面已添 ${instances.size}", tone = LinenPillTone.COBALT)
                                }
                                LinenPill(text = entry.sizeTag, tone = LinenPillTone.NEUTRAL)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = entry.description,
                                color = colors.secondary,
                                style = LinenCobaltTypography.rowSub,
                            )

                            if (instances.size > 1) {
                                Spacer(Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    instances.forEachIndexed { idx, inst ->
                                        val alphaPct = (inst.config.backgroundAlpha * 100).roundToInt()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.well, LinenCobaltRadius.FieldShape)
                                                .border(0.75.dp, colors.hairline, LinenCobaltRadius.FieldShape)
                                                .clickable(role = Role.Button) {
                                                    openWidgetConfig(inst.appWidgetId)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = null,
                                                tint = colors.cobalt,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "实例 #${idx + 1} · ${inst.config.themeMode.label} $alphaPct%",
                                                color = colors.ink,
                                                style = LinenCobaltTypography.rowLabel,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = "调整样式",
                                                color = colors.cobalt,
                                                style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            if (instances.size == 1) {
                                val inst = instances.first()
                                val alphaPct = (inst.config.backgroundAlpha * 100).roundToInt()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LinenSecondaryButton(
                                        text = "样式/透明度 ($alphaPct%)",
                                        onClick = { openWidgetConfig(inst.appWidgetId) },
                                        modifier = Modifier.weight(1.15f),
                                    )
                                    LinenPrimaryButton(
                                        text = "再添一个",
                                        onClick = { requestPin(entry) },
                                        modifier = Modifier.weight(0.85f),
                                    )
                                }
                            } else {
                                LinenPrimaryButton(
                                    text = if (instances.isEmpty()) "添加到桌面" else "再添加一个到桌面",
                                    onClick = { requestPin(entry) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(36.dp))
        }
    }
}
