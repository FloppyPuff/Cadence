package app.cadence.android.ui.reminder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.cadence.android.ui.components.rememberShowTopDivider
import app.cadence.android.ui.motion.CadenceSubScreenBackHandler
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.cadenceExpandEnter
import app.cadence.android.ui.theme.cadenceScaleFadeEnter
import app.cadence.android.ui.theme.cadenceScaleFadeExit
import app.cadence.android.ui.theme.cadenceShrinkExit
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.reminder.LiveUpdatePhase
import app.cadence.android.reminder.ReminderScheduler
import app.cadence.android.reminder.UpcomingClassReminder
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenGlassScaffold
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenStatusBadgeTone
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

/** 打开系统「流体云 / 实况通知权限」设置页（低版本或厂商缺失时自动回退至应用通知设置页）。 */
fun openPromotedNotificationSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
        val promoIntent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        val opened = runCatching {
            context.startActivity(promoIntent)
            true
        }.getOrDefault(false)
        if (opened) return
    }
    openAppNotificationSettings(context)
}

fun openAppNotificationSettings(context: Context) {
    val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    runCatching { context.startActivity(fallback) }
}

@Composable
fun ReminderSettingsScreen(
    schedule: ScheduleTableEntity,
    onBack: () -> Unit,
    onUpdateSchedule: (ScheduleTableEntity) -> Unit,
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
    val liveUpdateSupported = remember { ReminderScheduler.isLiveUpdateSupported() }

    var notifGranted by remember { mutableStateOf(ReminderScheduler.hasNotificationPermission(context)) }
    var exactGranted by remember { mutableStateOf(ReminderScheduler.canScheduleExactAlarms(context)) }
    var promotedGranted by remember { mutableStateOf(ReminderScheduler.canPostPromotedNotifications(context)) }
    var testLiveUpdateActive by remember { mutableStateOf(false) }
    var nextReminder by remember { mutableStateOf<UpcomingClassReminder?>(null) }

    var draftLeadMinutes by remember(schedule.id, schedule.reminderMinutesBefore) {
        mutableIntStateOf(schedule.reminderMinutesBefore.coerceIn(0, 30))
    }

    // 返回前台时自动刷新系统权限状态；权限从「未授权」恢复为「已授权」时立即重建排程，
    // 否则此前降级/未排上的闹钟会一直持续到用户再次改动设置。
    DisposableEffect(lifecycleOwner) {
        var lastNotifGranted = ReminderScheduler.hasNotificationPermission(context)
        var lastExactGranted = ReminderScheduler.canScheduleExactAlarms(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val newNotifGranted = ReminderScheduler.hasNotificationPermission(context)
                val newExactGranted = ReminderScheduler.canScheduleExactAlarms(context)
                notifGranted = newNotifGranted
                exactGranted = newExactGranted
                promotedGranted = ReminderScheduler.canPostPromotedNotifications(context)
                if ((newNotifGranted && !lastNotifGranted) || (newExactGranted && !lastExactGranted)) {
                    scope.launch {
                        ReminderScheduler.scheduleNext(context)
                        nextReminder = ReminderScheduler.previewNextReminder(context)
                    }
                }
                lastNotifGranted = newNotifGranted
                lastExactGranted = newExactGranted
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(schedule.id, schedule.reminderEnabled, schedule.reminderMinutesBefore) {
        nextReminder = ReminderScheduler.previewNextReminder(context)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted
        promotedGranted = ReminderScheduler.canPostPromotedNotifications(context)
        if (granted) {
            haptics.confirm()
            if (liveUpdateSupported && !promotedGranted) {
                onToast("通知已开启，再开下方流体云权限即可显示胶囊", false)
            } else {
                onToast("通知权限已开启", false)
            }
            scope.launch {
                ReminderScheduler.scheduleNext(context)
                nextReminder = ReminderScheduler.previewNextReminder(context)
            }
        } else {
            haptics.reject()
            onToast("未开启通知权限，无法提醒", true)
        }
    }

    fun applyLeadMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, 30)
        draftLeadMinutes = clamped
        if (clamped != schedule.reminderMinutesBefore) {
            onUpdateSchedule(schedule.copy(reminderMinutesBefore = clamped))
        }
        scope.launch {
            ReminderScheduler.scheduleNext(context)
            nextReminder = ReminderScheduler.previewNextReminder(context)
        }
    }

    val presetOptions = remember { listOf(0, 5, 10, 15, 20, 30) }
    val presetLabels = remember { listOf("0分", "5分", "10分", "15分", "20分", "30分") }
    val selectedPresetIndex = presetOptions.indexOf(draftLeadMinutes)
    val triggerDateFmt = remember { DateTimeFormatter.ofPattern("M月d日") }
    val triggerTimeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }

    LinenGlassScaffold(
        scrollInvalidationProvider = { scrollState.value },
        topBar = {
            LinenSecondaryTopBar(
                title = "上课提醒",
                onBack = onBack,
                showDivider = showTopDivider,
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
            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                // 1. 流体云提醒开关与精简分段提前量选择（0/5/10/15/20/30 分）
                LinenRuledSectionHead(title = "提醒")
                LinenGroupedCard(clipContent = false) {
                    LinenSwitchRow(
                        icon = CadenceLineIcons.LivePulse,
                        label = "开启上课提醒",
                        checked = schedule.reminderEnabled,
                        modifier = Modifier.clip(
                            ContinuousRoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        ),
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else if (liveUpdateSupported && !promotedGranted) {
                                    onToast("已开启，再开下方流体云权限即可显示胶囊", false)
                                } else if (!liveUpdateSupported) {
                                    onToast("当前系统不支持胶囊，将以进度通知显示", false)
                                }
                            }
                            onUpdateSchedule(schedule.copy(reminderEnabled = enabled))
                            scope.launch {
                                if (enabled) {
                                    ReminderScheduler.scheduleNext(context)
                                    nextReminder = ReminderScheduler.previewNextReminder(context)
                                } else {
                                    ReminderScheduler.cancelScheduled(context)
                                    ReminderScheduler.cancelLiveUpdate(context)
                                }
                            }
                        },
                    )
                    Spacer(Modifier.height(LinenCobaltSpacing.cardBlockGap))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "提前提醒",
                                color = colors.ink,
                                style = LinenCobaltTypography.rowLabel,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (draftLeadMinutes == 0) "准时" else "提前 $draftLeadMinutes 分钟",
                                color = colors.cobalt,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = LinenCobaltTypography.countPill,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LinenSegmentedPillRow(
                            options = presetLabels,
                            selectedIndex = selectedPresetIndex,
                            onSelect = { idx ->
                                presetOptions.getOrNull(idx)?.let { applyLeadMinutes(it) }
                            },
                        )
                    }
                }

                Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                // 2. 下一次流体云预告
                LinenRuledSectionHead(title = "下次提醒")
                LinenGroupedCard {
                    Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                        val upcoming = nextReminder
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    !schedule.reminderEnabled -> "提醒已关闭"
                                    upcoming != null -> upcoming.courseName
                                    else -> "近 14 天暂无课程"
                                },
                                color = colors.ink,
                                style = LinenCobaltTypography.cardTitle,
                                modifier = Modifier.weight(1f),
                            )
                            AnimatedVisibility(
                                visible = schedule.reminderEnabled && upcoming != null,
                                enter = cadenceScaleFadeEnter(0.90f),
                                exit = cadenceScaleFadeExit(0.90f),
                            ) {
                                LinenStatusBadge(text = "已预约", tone = LinenStatusBadgeTone.SUCCESS)
                            }
                        }
                        AnimatedVisibility(
                            visible = schedule.reminderEnabled && upcoming != null,
                            enter = cadenceExpandEnter(CadenceMotion.Spatial.Compact),
                            exit = cadenceShrinkExit(CadenceMotion.Spatial.Compact),
                        ) {
                            if (upcoming != null) {
                                Column {
                                    Spacer(Modifier.height(6.dp))
                                    val dayStr = WeekRangeFormatter.dayOfWeekFullLabel(upcoming.classStartDateTime.dayOfWeek.value)
                                    val (firstLine, secondLine) = CourseCardFormatter.formatNextReminderLines(
                                        triggerDateLabel = upcoming.triggerDateTime.format(triggerDateFmt),
                                        dayOfWeekFullLabel = dayStr,
                                        triggerTimeLabel = upcoming.triggerDateTime.format(triggerTimeFmt),
                                        leadMinutes = draftLeadMinutes,
                                        classStartTimeLabel = upcoming.startTimeText,
                                        rawRoom = upcoming.room,
                                    )
                                    Text(
                                        text = firstLine,
                                        color = colors.secondary,
                                        style = LinenCobaltTypography.rowSub,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = secondLine,
                                        color = colors.secondary,
                                        style = LinenCobaltTypography.rowSub,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                // 3. 系统权限状态（统一 1.75dp 圆头线性图标 + 翠绿/暖橙就绪态区分）
                LinenRuledSectionHead(title = "系统权限")
                LinenGroupedCard {
                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                    LinenListRow(
                        icon = CadenceLineIcons.Bell,
                        label = "通知权限",
                        trailingText = if (notifGranted) "已开启" else "去开启",
                        trailingStatusColor = if (notifGranted) colors.success else colors.warning,
                        trailingDotColor = if (notifGranted) colors.success else colors.warning,
                        onClick = {
                            if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                openAppNotificationSettings(context)
                            }
                        },
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                        LinenListRow(
                            icon = CadenceLineIcons.BellRing,
                            label = "流体云 / 实况通知",
                            trailingText = if (promotedGranted) "已开启" else "去开启",
                            trailingStatusColor = if (promotedGranted) colors.success else colors.warning,
                            trailingDotColor = if (promotedGranted) colors.success else colors.warning,
                            onClick = { openPromotedNotificationSettings(context) },
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        LinenListRow(
                            icon = CadenceLineIcons.AlarmClock,
                            label = "精确闹钟",
                            trailingText = if (exactGranted) "已开启" else "去开启",
                            trailingStatusColor = if (exactGranted) colors.success else colors.warning,
                            trailingDotColor = if (exactGranted) colors.success else colors.warning,
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            },
                        )
                    }
                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                }

                Spacer(Modifier.height(14.dp))
                // 降级为 Secondary 微边框扁平按钮，不抢上方核心开关的视觉焦点
                LinenSecondaryButton(
                    text = "发送测试提醒",
                    leadingIcon = CadenceLineIcons.PlayOutline,
                    onClick = {
                        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val res = ReminderScheduler.sendTestLiveUpdateNotification(
                                context = context,
                                scheduleId = schedule.id,
                                upcoming = nextReminder,
                                phase = LiveUpdatePhase.PRE_CLASS,
                            )
                            promotedGranted = ReminderScheduler.canPostPromotedNotifications(context)
                            if (!res.posted) {
                                haptics.reject()
                                onToast("请先开启通知权限", true)
                            } else {
                                testLiveUpdateActive = true
                                haptics.confirm()
                                val msg = when {
                                    !res.supportedOnOs ->
                                        "已发送测试通知"
                                    res.canPostPromoted && res.hasPromotableCharacteristics ->
                                        "已发送，可点下方切换上课中"
                                    !res.canPostPromoted ->
                                        "已发送，开启上方流体云权限后可显示胶囊"
                                    else ->
                                        "已发送（系统未启用实况形态）"
                                }
                                onToast(msg, false)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                AnimatedVisibility(
                    visible = testLiveUpdateActive,
                    enter = cadenceExpandEnter(CadenceMotion.Spatial.Compact),
                    exit = cadenceShrinkExit(CadenceMotion.Spatial.Compact),
                ) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LinenSecondaryButton(
                                text = "切为上课中",
                                onClick = {
                                    val res = ReminderScheduler.sendTestLiveUpdateNotification(
                                        context = context,
                                        scheduleId = schedule.id,
                                        upcoming = nextReminder,
                                        phase = LiveUpdatePhase.IN_CLASS,
                                    )
                                    if (res.posted) {
                                        haptics.confirm()
                                        onToast("已切换为上课中", false)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            LinenSecondaryButton(
                                text = "关闭测试",
                                onClick = {
                                    haptics.click()
                                    ReminderScheduler.cancelTestLiveUpdate(context)
                                    testLiveUpdateActive = false
                                    onToast("已关闭测试", false)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(36.dp))
        }
    }
}
