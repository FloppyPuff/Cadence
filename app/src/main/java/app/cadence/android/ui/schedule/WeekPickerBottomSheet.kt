package app.cadence.android.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.domain.model.CurrentWeekInfo
import app.cadence.android.domain.model.TermPhase
import app.cadence.android.ui.components.LinenModalBottomSheet
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors

data class WeekPickerSheetRequest(
    val totalWeeks: Int,
    val selectedWeek: Int,
    val currentWeekInfo: CurrentWeekInfo?,
    val onSelectWeek: (Int) -> Unit,
    val onBackToCurrentWeek: () -> Unit,
)

@Composable
fun WeekPickerBottomSheet(
    visible: Boolean,
    totalWeeks: Int,
    selectedWeek: Int,
    currentWeekInfo: CurrentWeekInfo?,
    onSelectWeek: (Int) -> Unit,
    onBackToCurrentWeek: () -> Unit,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val realCurrentWeek = currentWeekInfo?.displayWeek ?: 1
    val safeTotal = totalWeeks.coerceAtLeast(1)

    LinenModalBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "选择周次",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead,
                )
                Spacer(Modifier.height(2.dp))
                val statusText = when (currentWeekInfo?.phase) {
                    TermPhase.NOT_STARTED -> "未开学 · 距开学 ${currentWeekInfo.daysUntilStart} 天"
                    TermPhase.ENDED -> "已结课 · 共 $safeTotal 周"
                    else -> "当前第 $realCurrentWeek 周 · 共 $safeTotal 周"
                }
                Text(
                    text = statusText,
                    color = colors.secondary,
                    style = LinenCobaltTypography.rowSub,
                )
            }
            if (selectedWeek != realCurrentWeek) {
                LinenPill(
                    text = "第 $realCurrentWeek 周",
                    tone = LinenPillTone.COBALT,
                    onClick = {
                        haptics.click()
                        onBackToCurrentWeek()
                        onDismiss()
                    },
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        val weeks = remember(safeTotal) { (1..safeTotal).toList() }
        val rows = remember(weeks) { weeks.chunked(5) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rows.forEach { rowWeeks ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowWeeks.forEach { week ->
                        val isSelected = week == selectedWeek
                        val isCurrent = week == realCurrentWeek &&
                            currentWeekInfo?.phase == TermPhase.IN_SESSION
                        val interaction = remember { MutableInteractionSource() }
                        val bg = when {
                            isSelected -> colors.cobaltFill
                            isCurrent -> colors.cobaltSoft
                            else -> colors.card
                        }
                        val fg = when {
                            isSelected -> colors.onCobalt
                            isCurrent -> colors.cobalt
                            else -> colors.ink
                        }
                        val borderColor = when {
                            isSelected -> colors.cobaltFill
                            isCurrent -> colors.cobaltRest
                            else -> colors.hairline
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .linenPressScale(interaction, pressedScale = 0.94f)
                                .background(bg, LinenCobaltRadius.FieldShape)
                                .border(0.75.dp, borderColor, LinenCobaltRadius.FieldShape)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.RadioButton,
                                ) {
                                    haptics.tick()
                                    onSelectWeek(week)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = week.toString(),
                                    color = fg,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    style = LinenCobaltTypography.countPill,
                                )
                                if (isCurrent) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .background(if (isSelected) colors.onCobalt else colors.cobalt, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                    repeat(5 - rowWeeks.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (selectedWeek != realCurrentWeek) {
            Spacer(Modifier.height(16.dp))
            LinenPrimaryButton(
                text = "回到本周（第 $realCurrentWeek 周）",
                style = app.cadence.android.ui.components.LinenPrimaryButtonStyle.WIDE,
                onClick = {
                    haptics.click()
                    onBackToCurrentWeek()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
