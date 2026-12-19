package app.cadence.android.ui.importexport

import android.net.Uri
import androidx.activity.compose.BackHandler
import app.cadence.android.ui.motion.LocalContainerHandlesBack
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.parser.BackupRestoreMode
import app.cadence.android.data.parser.ParsedCourseItem
import app.cadence.android.data.parser.PdfParseResult
import app.cadence.android.data.parser.ScheduleBackupPayload
import app.cadence.android.data.parser.ScheduleBackupSerializer
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenModalDialog
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenGlassScaffold
import app.cadence.android.ui.components.LinenSecondaryTopBar
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.rememberShowTopDivider
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.cadenceFadeEnter
import app.cadence.android.ui.theme.cadenceFadeExit
import app.cadence.android.ui.theme.cadenceScaleFadeEnter
import app.cadence.android.ui.theme.cadenceScaleFadeExit
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlin.math.roundToInt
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
    val showTopDivider = rememberShowTopDivider(scrollState)

    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    var isBusy by remember { mutableStateOf(false) }
    var busyMessage by remember { mutableStateOf("") }
    var pendingPdfResult by remember { mutableStateOf<PdfParseResult?>(null) }
    var lastPdfResult by remember { mutableStateOf<PdfParseResult?>(null) }
    if (pendingPdfResult != null) {
        lastPdfResult = pendingPdfResult
    }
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

    // SAF 1: 选择 PDF 课表文件
    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            isBusy = true
            busyMessage = "正在解析 PDF…"
            scope.launch {
                val parsed = onParsePdfUri(uri)
                isBusy = false
                parsed.fold(
                    onSuccess = { result ->
                        if (result.items.isEmpty()) {
                            haptics.reject()
                            onToast("未识别到课程，请确认不是扫描版 PDF", true)
                        } else {
                            haptics.confirm()
                            pendingPdfResult = result
                        }
                    },
                    onFailure = { e ->
                        haptics.reject()
                        onToast("PDF 解析失败：${e.message ?: "无法读取"}", true)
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
            busyMessage = "正在导出备份…"
            scope.launch {
                val res = runCatching {
                    val json = onBuildJsonBackup()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("无法写入文件")
                    }
                }
                isBusy = false
                res.fold(
                    onSuccess = {
                        haptics.confirm()
                        onToast("备份已导出", false)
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
            busyMessage = "正在读取备份…"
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
                        onToast("备份文件无效：${e.message ?: "格式有误"}", true)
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
            busyMessage = "正在生成日历文件…"
            scope.launch {
                val res = onBuildIcsContent().mapCatching { (icsText, count) ->
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(icsText.toByteArray(Charsets.UTF_8))
                        } ?: error("无法写入文件")
                    }
                    count
                }
                isBusy = false
                res.fold(
                    onSuccess = { count ->
                        haptics.confirm()
                        onToast("日历已导出，共 $count 节", false)
                    },
                    onFailure = { e ->
                        haptics.reject()
                        onToast("导出失败：${e.message ?: "请检查课表设置"}", true)
                    },
                )
            }
        }
    }

    val todayStamp = remember { LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) }

    LinenGlassScaffold(
        scrollInvalidationProvider = { scrollState.value },
        topBar = {
            LinenSecondaryTopBar(
                title = "导入与备份",
                onBack = onBack,
                showDivider = showTopDivider,
            )
        },
        overlays = {
            // 处理中遮罩（柔和淡入淡出 + 卡片轻缩放）
            AnimatedVisibility(
                visible = isBusy,
                enter = cadenceFadeEnter(CadenceMotion.Spatial.Micro),
                exit = cadenceFadeExit(CadenceMotion.Spatial.Micro),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(5f),
            ) {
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
                    LinenGroupedCard(
                        modifier = Modifier
                            .padding(horizontal = 40.dp)
                            .animateEnterExit(
                                enter = cadenceScaleFadeEnter(0.94f, CadenceMotion.Spatial.Micro),
                                exit = cadenceScaleFadeExit(0.96f, CadenceMotion.Spatial.Micro),
                            ),
                    ) {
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

            // 二级流程：PDF 解析结果人工校验页（保留底层滚动状态 + 统一容器曲线过渡）
            AnimatedVisibility(
                visible = pendingPdfResult != null,
                enter = if (reducedMotion) {
                    fadeIn(tween(CadenceMotion.REDUCED_MOTION_FADE_MS))
                } else {
                    slideInHorizontally(
                        initialOffsetX = { (it * 0.08f).roundToInt() },
                        animationSpec = CadenceMotion.spatialSpecIntOffset(
                            CadenceMotion.Spatial.ContainerEnter,
                            effectiveSpeed,
                        ),
                    ) + fadeIn(
                        CadenceMotion.Effects.enterSpec(
                            effectiveSpeed,
                            CadenceMotion.Spatial.ContainerEnter,
                        ),
                    )
                },
                exit = if (reducedMotion) {
                    fadeOut(tween(CadenceMotion.REDUCED_MOTION_FADE_MS))
                } else {
                    slideOutHorizontally(
                        targetOffsetX = { (it * 0.08f).roundToInt() },
                        animationSpec = CadenceMotion.spatialSpecIntOffset(
                            CadenceMotion.Spatial.ContainerExit,
                            effectiveSpeed,
                        ),
                    ) + fadeOut(
                        CadenceMotion.Effects.exitSpec(
                            effectiveSpeed,
                            CadenceMotion.Spatial.ContainerExit,
                        ),
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(6f),
            ) {
                val pdfResult = lastPdfResult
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
                                onCelebrateSuccess("已导入 ${items.size} 节课程")
                                onBack()
                            }
                        },
                        onImportAsNew = { items, newName, mergeSame ->
                            onImportParsedCourses(items, null, newName, mergeSame) {
                                pendingPdfResult = null
                                haptics.confirm()
                                onCelebrateSuccess("已新建「$newName」并导入 ${items.size} 节课程")
                                onBack()
                            }
                        },
                        onValidationError = { msg -> onToast(msg, true) },
                    )
                }
            }

            // JSON 恢复模式选择弹窗（覆盖恢复 vs 增量合并）
            val restorePayload = pendingRestorePayload
            LinenModalDialog(
                visible = restorePayload != null,
                onDismissRequest = { pendingRestorePayload = null },
                title = "恢复备份",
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
                            busyMessage = "正在恢复数据…"
                            scope.launch {
                                val res = onRestoreJsonBackup(payload, BackupRestoreMode.OVERWRITE)
                                isBusy = false
                                res.fold(
                                    onSuccess = { count ->
                                        haptics.confirm()
                                        onCelebrateSuccess("已恢复 $count 个课表")
                                    },
                                    onFailure = { e ->
                                        haptics.reject()
                                        onToast("恢复失败：${e.message ?: "写入出错"}", true)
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
                            text = "包含 ${restorePayload.schedules.size} 个课表、${restorePayload.courses.size} 门课程、${restorePayload.templates.size} 套作息和 ${restorePayload.swaps.size} 条调休。",
                            color = colors.secondary,
                            style = LinenCobaltTypography.body,
                        )
                        LinenPrimaryButton(
                            text = "合并导入（保留现有课表）",
                            onClick = {
                                pendingRestorePayload = null
                                isBusy = true
                                busyMessage = "正在合并数据…"
                                scope.launch {
                                    val res = onRestoreJsonBackup(restorePayload, BackupRestoreMode.MERGE)
                                    isBusy = false
                                    res.fold(
                                        onSuccess = { count ->
                                            haptics.confirm()
                                            onCelebrateSuccess("已合并 $count 个课表")
                                        },
                                        onFailure = { e ->
                                            haptics.reject()
                                            onToast("合并失败：${e.message ?: "写入出错"}", true)
                                        },
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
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
                    // 卡片 1：PDF 课表导入
                    LinenRuledSectionHead(title = "课表导入")
                    LinenGroupedCard(clipContent = false) {
                        Column(modifier = Modifier.padding(LinenCobaltSpacing.cardPadding)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = CadenceLineIcons.DocumentPdf,
                                    contentDescription = null,
                                    tint = colors.secondary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "从 PDF 导入",
                                    color = colors.ink,
                                    style = LinenCobaltTypography.cardTitle,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            LinenPrimaryButton(
                                text = "选择 PDF 文件",
                                leadingIcon = CadenceLineIcons.UploadFile,
                                enabled = !isBusy,
                                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 卡片 2：JSON 全量备份与恢复（全页统一 1.5dp 细线性轮廓图标）
                    LinenRuledSectionHead(title = "数据备份")
                    LinenGroupedCard {
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                        LinenListRow(
                            icon = CadenceLineIcons.Download,
                            label = "导出备份",
                            trailingText = ".json",
                            trailingMono = true,
                            onClick = {
                                if (!isBusy) {
                                    jsonExportLauncher.launch("Cadence-backup-$todayStamp.json")
                                }
                            },
                        )
                        LinenListRow(
                            icon = CadenceLineIcons.Restore,
                            label = "恢复备份",
                            trailingText = "覆盖 / 合并",
                            onClick = {
                                if (!isBusy) {
                                    jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            },
                        )
                        Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                    }

                    Spacer(Modifier.height(LinenCobaltSpacing.sectionGap))

                    // 卡片 3：系统日历导出
                    LinenRuledSectionHead(title = "系统日历")
                    LinenGroupedCard {
                        LinenListRow(
                            icon = CadenceLineIcons.CalendarGrid,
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
                }
                Spacer(Modifier.navigationBarsPadding().height(36.dp))
            }
        }
    }
