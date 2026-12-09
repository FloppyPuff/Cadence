package app.cadence.android.ui.reminder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import app.cadence.android.ui.motion.LocalContainerHandlesBack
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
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
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenSliderRow
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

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
    if (!LocalContainerHandlesBack.current) {
        BackHandler(onBack = onBack)
    }

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val topHairline = colors.hairline.copy(alpha = 0.72f)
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
                onToast("通知权限已开启，建议再开启下方「流体云权限」以展示胶囊", false)
            } else {
                onToast("通知权限已开启", false)
            }
            scope.launch {
                ReminderScheduler.scheduleNext(context)
                nextReminder = ReminderScheduler.previewNextReminder(context)
            }
        } else {
            haptics.reject()
            onToast("未授予通知权限，流体云提醒将无法弹出", true)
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
    val triggerDateFmt = remember { DateTimeFormatter.ofPattern("M月d日") }
    val triggerTimeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        // 顶部栏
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
                text = "流体云上课提醒",
                color = colors.ink,
                style = LinenCobaltTypography.sectionHead,
                modifier = Modifier.weight(1f),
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
                // 1. 流体云提醒开关与 0-30 分钟自定义提前量
                LinenRuledSectionHead(title = "流体云提醒")
                LinenGroupedCard {
                    LinenSwitchRow(
                        icon = CadenceLineIcons.Clock,
                        label = "开启流体云提醒",
                        checked = schedule.reminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else if (liveUpdateSupported && !promotedGranted) {
                                    onToast("已开启，请在下方打开「流体云 / 实况通知权限」以展示顶部胶囊", false)
                                } else if (!liveUpdateSupported) {
                                    onToast("当前系统低于 Android 16，将自动展示进度条实况通知", false)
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
                    LinenInsetDivider()
                    LinenSliderRow(
                        label = "提前提醒时间",
                        valueText = if (draftLeadMinutes == 0) "开课时（0 分钟）" else "提前 $draftLeadMinutes 分钟",
                        value = draftLeadMinutes.toFloat(),
                        valueRange = 0f..30f,
                        hapticBucketCount = 30,
                        onValueChange = { raw ->
                            draftLeadMinutes = raw.roundToInt().coerceIn(0, 30)
                        },
                        onValueChangeFinished = {
                            applyLeadMinutes(draftLeadMinutes)
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        presetOptions.forEach { preset ->
                            val selected = draftLeadMinutes == preset
                            val chipInteraction = remember(preset) { MutableInteractionSource() }
                            val chipShape = RoundedCornerShape(9.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .linenPressScale(chipInteraction, pressedScale = 0.94f)
                                    .background(
                                        color = if (selected) colors.cobaltSoft else colors.well,
                                        shape = chipShape,
                                    )
                                    .then(
                                        if (selected) {
                                            Modifier.border(0.75.dp, colors.cobaltRest, chipShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable(
                                        interactionSource = chipInteraction,
                                        indication = null,
                                        role = Role.Button,
                                    ) {
                                        haptics.tick()
                                        applyLeadMinutes(preset)
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (preset == 0) "0分" else "${preset}分",
                                    color = if (selected) colors.cobalt else colors.secondary,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                // 2. 下一次流体云预告
                LinenRuledSectionHead(title = "下次实况")
                LinenGroupedCard {
                    Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                        val upcoming = nextReminder
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    !schedule.reminderEnabled -> "流体云提醒已关闭"
                                    upcoming != null -> upcoming.courseName
                                    else -> "未来 14 天内暂无待提醒课程"
                                },
                                color = colors.ink,
                                style = LinenCobaltTypography.cardTitle,
                                modifier = Modifier.weight(1f),
                            )
                            if (schedule.reminderEnabled && upcoming != null) {
                                LinenStatusBadge(text = "已预约", isSuccess = true)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (schedule.reminderEnabled && upcoming != null) {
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
                        } else {
                            Text(
                                text = "零轮询省电模式：仅在课前与上课整点/小节边界按需唤醒，下课自动收回胶囊，重启手机后自动恢复。",
                                color = colors.secondary,
                                style = LinenCobaltTypography.rowSub,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                // 3. 系统权限状态（统一 1.75dp 圆头线性图标 + 翠绿/暖橙就绪态区分）
                LinenRuledSectionHead(title = "系统权限")
                LinenGroupedCard {
                    LinenListRow(
                        icon = CadenceLineIcons.Bell,
                        label = "通知权限",
                        trailingText = if (notifGranted) "已授权" else "点击授权",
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
                        LinenInsetDivider()
                        LinenListRow(
                            icon = CadenceLineIcons.BellRing,
                            label = "流体云 / 实况通知权限",
                            trailingText = if (promotedGranted) "已开启" else "去开启",
                            trailingStatusColor = if (promotedGranted) colors.success else colors.warning,
                            trailingDotColor = if (promotedGranted) colors.success else colors.warning,
                            onClick = { openPromotedNotificationSettings(context) },
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        LinenInsetDivider()
                        LinenListRow(
                            icon = CadenceLineIcons.AlarmClock,
                            label = "精确闹钟权限",
                            trailingText = if (exactGranted) "精准模式" else "降级模式 · 去开启",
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
                }

                Spacer(Modifier.height(14.dp))
                LinenPrimaryButton(
                    text = "预览流体云实况（即将上课）",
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
                                onToast("发送失败，请先开启系统通知权限", true)
                            } else {
                                testLiveUpdateActive = true
                                haptics.confirm()
                                val msg = when {
                                    !res.supportedOnOs ->
                                        "已发送实况进度预览（系统低于 Android 16，无胶囊形态）"
                                    res.canPostPromoted && res.hasPromotableCharacteristics ->
                                        "流体云测试已发出，可点下方切换体验「上课中」态"
                                    !res.canPostPromoted ->
                                        "已发出测试通知，但未获「流体云/实况通知」权限，请先在上方开启"
                                    else ->
                                        "测试通知已发出（系统未标记实况特征，已降级展示）"
                                }
                                onToast(msg, false)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (testLiveUpdateActive) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LinenSecondaryButton(
                            text = "切为「上课中」态",
                            onClick = {
                                val res = ReminderScheduler.sendTestLiveUpdateNotification(
                                    context = context,
                                    scheduleId = schedule.id,
                                    upcoming = nextReminder,
                                    phase = LiveUpdatePhase.IN_CLASS,
                                )
                                if (res.posted) {
                                    haptics.confirm()
                                    onToast("已原地推进为「上课中」进度态", false)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        LinenSecondaryButton(
                            text = "收回测试",
                            onClick = {
                                haptics.click()
                                ReminderScheduler.cancelTestLiveUpdate(context)
                                testLiveUpdateActive = false
                                onToast("已收回测试实况通知", false)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(36.dp))
        }
    }
}
