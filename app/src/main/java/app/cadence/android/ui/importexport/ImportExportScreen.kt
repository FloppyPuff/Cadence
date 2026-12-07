package app.cadence.android.ui.importexport

import android.net.Uri
import androidx.activity.compose.BackHandler
import app.cadence.android.ui.motion.LocalContainerHandlesBack
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.parser.BackupRestoreMode
import app.cadence.android.data.parser.ParsedCourseItem
import app.cadence.android.data.parser.PdfParseResult
import app.cadence.android.data.parser.ScheduleBackupPayload
import app.cadence.android.data.parser.ScheduleBackupSerializer
import app.cadence.android.ui.components.LinenBackButton
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenModalDialog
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun ImportExportScreen(
    activeSchedule: ScheduleTableEntity?,
    coursesCount: Int,
    onBack: () -> Unit,
    onParsePdfUri: suspend (Uri) -> Result<PdfParseResult>,
    onImportParsedCourses: (
        items: List<ParsedCourseItem>,
        targetScheduleId: Long?,
        newScheduleName: String?,
        mergeSameName: Boolean,
        onDone: () -> Unit,
    ) -> Unit,
    onBuildJsonBackup: suspend () -> String,
    onRestoreJsonBackup: suspend (ScheduleBackupPayload, BackupRestoreMode) -> Result<Int>,
    onBuildIcsContent: suspend () -> Result<Pair<String, Int>>,
    onCelebrateSuccess: (String) -> Unit,
    onToast: (String, Boolean) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val topHairline = colors.hairline.copy(alpha = 0.72f)

    var isBusy by remember { mutableStateOf(false) }
    var busyMessage by remember { mutableStateOf("") }
    var pendingPdfResult by remember { mutableStateOf<PdfParseResult?>(null) }
    var pendingRestorePayload by remember { mutableStateOf<ScheduleBackupPayload?>(null) }

    val handledByContainer = LocalContainerHandlesBack.current
    if (pendingPdfResult != null || isBusy || !handledByContainer) {
        BackHandler {
            when {
                pendingPdfResult != null -> pendingPdfResult = null
                !isBusy -> onBack()
            }
        }
    }

    // 二级流程：进入 PDF 解析结果人工校验页
    val pdfResult = pendingPdfResult
    if (pdfResult != null) {
        PdfImportReviewScreen(
            parseResult = pdfResult,
            activeScheduleName = activeSchedule?.name ?: "当前课表",
            onBack = { pendingPdfResult = null },
            onImportToCurrent = { items, mergeSame ->
                val targetId = activeSchedule?.id
                onImportParsedCourses(items, targetId, null, mergeSame) {
                    pendingPdfResult = null
                    haptics.confirm()
                    onCelebrateSuccess("已导入 ${items.size} 个课程时段至当前课表")
                    onBack()
                }
            },
            onImportAsNew = { items, newName, mergeSame ->
                onImportParsedCourses(items, null, newName, mergeSame) {
                    pendingPdfResult = null
                    haptics.confirm()
                    onCelebrateSuccess("已新建课表「$newName」并导入 ${items.size} 个时段")
                    onBack()
                }
            },
            onValidationError = { msg -> onToast(msg, true) },
        )
        return
    }

    // SAF 1: 选择 PDF 课表文件
    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            isBusy = true
            busyMessage = "正在离线提取 PDF 坐标与课程表…"
            scope.launch {
                val parsed = onParsePdfUri(uri)
                isBusy = false
                parsed.fold(
                    onSuccess = { result ->
                        if (result.items.isEmpty()) {
                            haptics.reject()
                            onToast("未在 PDF 中检测到排课文本（请确认非纯扫描图片）", true)
                        } else {
                            haptics.confirm()
                            pendingPdfResult = result
                        }
                    },
                    onFailure = { e ->
                        haptics.reject()
                        onToast("PDF 解析失败：${e.message ?: "文件无法读取"}", true)
                    },
                )
            }
        }
    }

    // SAF 2: 导出 JSON 备份
    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            isBusy = true
            busyMessage = "正在写入本地 JSON 备份…"
            scope.launch {
                val res = runCatching {
                    val json = onBuildJsonBackup()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("无法打开目标写入文件")
                    }
                }
                isBusy = false
                res.fold(
                    onSuccess = {
                        haptics.confirm()
                        onToast("全量 JSON 备份已保存", false)
                    },
                    onFailure = { e ->
                        haptics.reject()
                        onToast("导出失败：${e.message ?: "写入出错"}", true)
                    },
                )
            }
        }
    }

    // SAF 3: 读取 JSON 备份文件
    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            isBusy = true
            busyMessage = "正在校验备份文件格式…"
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        val text = context.contentResolver.openInputStream(uri)?.use { input ->
                            input.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("无法读取该文件")
                        ScheduleBackupSerializer.decode(text).getOrThrow()
                    }
                }
                isBusy = false
                decoded.fold(
                    onSuccess = { payload ->
                        haptics.tick()
                        pendingRestorePayload = payload
                    },
                    onFailure = { e ->
                        haptics.reject()
                        onToast("备份校验失败：${e.message ?: "JSON 格式有误"}", true)
                    },
                )
            }
        }
    }

    // SAF 4: 导出 ICS 日历
    val icsExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar"),
    ) { uri ->
        if (uri != null) {
            isBusy = true
            busyMessage = "正在展开整学期课表与调休事件…"
            scope.launch {
                val res = onBuildIcsContent().mapCatching { (icsText, count) ->
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(icsText.toByteArray(Charsets.UTF_8))
                        } ?: error("无法写入 ICS 文件")
                    }
                    count
                }
                isBusy = false
                res.fold(
                    onSuccess = { count ->
                        haptics.confirm()
                        onToast("ICS 日历已导出（共 $count 节日程事件）", false)
                    },
                    onFailure = { e ->
                        haptics.reject()
                        onToast("ICS 导出失败：${e.message ?: "请检查课表配置"}", true)
                    },
                )
            }
        }
    }

    val todayStamp = remember { LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                Text(
                    text = "导入与备份",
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
                    // 离线安全说明
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.cobaltSoft, LinenCobaltRadius.FieldShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = colors.cobalt,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "PDF 解析、备份与日历导出均在本地完成",
                            color = colors.cobalt,
                            style = LinenCobaltTypography.rowSub,
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    // 卡片 1：PDF 课表导入
                    LinenRuledSectionHead(title = "课表导入")
                    LinenGroupedCard(clipContent = false) {
                        Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(colors.cobaltSoft, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        tint = colors.cobalt,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PDF 课表导入",
                                        color = colors.ink,
                                        style = LinenCobaltTypography.cardTitle,
                                    )
                                    Text(
                                        text = "支持多页续表、单双周、离散周次与导入校对",
                                        color = colors.secondary,
                                        style = LinenCobaltTypography.rowSub,
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            LinenPrimaryButton(
                                text = "选择 PDF 文件",
                                leadingIcon = Icons.Outlined.UploadFile,
                                enabled = !isBusy,
                                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 卡片 2：JSON 全量备份与恢复
                    LinenRuledSectionHead(title = "数据备份")
                    LinenGroupedCard {
                        LinenListRow(
                            icon = Icons.Rounded.Download,
                            label = "导出备份文件",
                            trailingText = ".json",
                            trailingMono = true,
                            onClick = {
                                if (!isBusy) {
                                    jsonExportLauncher.launch("Cadence-backup-$todayStamp.json")
                                }
                            },
                        )
                        LinenInsetDivider()
                        LinenListRow(
                            icon = Icons.Rounded.Restore,
                            label = "恢复备份文件",
                            trailingText = "覆盖 / 合并",
                            onClick = {
                                if (!isBusy) {
                                    jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            },
                        )
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 卡片 3：系统日历导出
                    LinenRuledSectionHead(title = "导出至系统日历")
                    LinenGroupedCard {
                        LinenListRow(
                            icon = Icons.Rounded.CalendarToday,
                            label = "导出当前课表",
                            trailingText = "$coursesCount 门课 · .ics",
                            onClick = {
                                if (!isBusy) {
                                    val safeName = (activeSchedule?.name ?: "Cadence")
                                        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                    icsExportLauncher.launch("$safeName-$todayStamp.ics")
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "导出日历时将自动应用已设置的调休与放假规则。",
                        color = colors.tertiary,
                        style = LinenCobaltTypography.caption,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(36.dp))
            }
        }

        // 处理中遮罩
        if (isBusy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.paper.copy(alpha = 0.82f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                contentAlignment = Alignment.Center,
            ) {
                LinenGroupedCard(modifier = Modifier.padding(horizontal = 40.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(
                            color = colors.cobalt,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = busyMessage,
                            color = colors.ink,
                            style = LinenCobaltTypography.body,
                        )
                    }
                }
            }
        }

        // JSON 恢复模式选择弹窗（覆盖恢复 vs 增量合并）
        val restorePayload = pendingRestorePayload
        LinenModalDialog(
            visible = restorePayload != null,
            onDismissRequest = { pendingRestorePayload = null },
            title = "选择备份恢复方式",
            dismissButton = {
                LinenSecondaryButton(
                    text = "取消",
                    onClick = {
                        haptics.click()
                        pendingRestorePayload = null
                    },
                )
            },
            confirmButton = {
                LinenSecondaryButton(
                    text = "覆盖恢复",
                    isDanger = true,
                    onClick = {
                        val payload = restorePayload ?: return@LinenSecondaryButton
                        pendingRestorePayload = null
                        isBusy = true
                        busyMessage = "正在覆盖恢复本地数据…"
                        scope.launch {
                            val res = onRestoreJsonBackup(payload, BackupRestoreMode.OVERWRITE)
                            isBusy = false
                            res.fold(
                                onSuccess = { count ->
                                    haptics.confirm()
                                    onCelebrateSuccess("已覆盖恢复 $count 个课表与全部关联数据")
                                },
                                onFailure = { e ->
                                    haptics.reject()
                                    onToast("恢复失败：${e.message ?: "事务异常"}", true)
                                },
                            )
                        }
                    },
                )
            },
        ) {
            if (restorePayload != null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "检测到有效备份（schema v${restorePayload.schemaVersion}）：包含 ${restorePayload.schedules.size} 个课表、${restorePayload.courses.size} 门课程、${restorePayload.templates.size} 套作息模板与 ${restorePayload.swaps.size} 条调休记录。",
                        color = colors.secondary,
                        style = LinenCobaltTypography.body,
                    )
                    LinenPrimaryButton(
                        text = "增量合并（保留现有课表）",
                        onClick = {
                            pendingRestorePayload = null
                            isBusy = true
                            busyMessage = "正在增量合并备份数据…"
                            scope.launch {
                                val res = onRestoreJsonBackup(restorePayload, BackupRestoreMode.MERGE)
                                isBusy = false
                                res.fold(
                                    onSuccess = { count ->
                                        haptics.confirm()
                                        onCelebrateSuccess("已增量合并 $count 个课表到本地")
                                    },
                                    onFailure = { e ->
                                        haptics.reject()
                                        onToast("合并失败：${e.message ?: "事务异常"}", true)
                                    },
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
