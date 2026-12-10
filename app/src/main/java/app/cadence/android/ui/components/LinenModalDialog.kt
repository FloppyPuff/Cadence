package app.cadence.android.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion

/**
 * Linen Cobalt 通用模态对话框。
 *
 * 动效与质感：
 * - 打开时卡片以 [LinenMotion.PopSpring] 从 0.93x + 10dp 位移自然落位，正文延迟 110ms 淡入；
 * - 关闭时按 [LinenMotion.EmphasizedEasing] 干脆收起；
 * - 暗夜模式顶部高光渐层描边，浅色模式极细 `hairline` 描边 + 克制单层投影。
 */
@Composable
fun LinenModalDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    dismissOnBackAndOutside: Boolean = true,
    dismissButton: (@Composable () -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    // 冷启动未打开过弹窗时直接短路，避免预建 updateTransition 与 5 路动画状态槽
    var hasEverOpened by remember { mutableStateOf(visible) }
    if (visible && !hasEverOpened) {
        hasEverOpened = true
    }
    if (!hasEverOpened) return

    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val transition = updateTransition(targetState = visible, label = "linenModalDialog")

    val scrimAlphaState = transition.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = when {
                    reducedMotion -> LinenMotion.REDUCED_MOTION_FADE_MS
                    targetState -> LinenMotion.DIALOG_OPEN_MS
                    else -> LinenMotion.DIALOG_CLOSE_MS
                },
                easing = LinenMotion.EmphasizedEasing,
            )
        },
        label = "dialogScrimAlpha",
    ) { shown -> if (shown) 1f else 0f }

    val cardScaleState = transition.animateFloat(
        transitionSpec = {
            when {
                reducedMotion -> tween(0)
                targetState -> LinenMotion.PopSpring
                else -> tween(
                    durationMillis = LinenMotion.DIALOG_CLOSE_MS,
                    easing = LinenMotion.EmphasizedEasing,
                )
            }
        },
        label = "dialogCardScale",
    ) { shown -> if (shown || reducedMotion) 1f else 0.93f }

    val cardOffsetDpState = transition.animateFloat(
        transitionSpec = {
            when {
                reducedMotion -> tween(0)
                targetState -> LinenMotion.PopSpring
                else -> tween(
                    durationMillis = LinenMotion.DIALOG_CLOSE_MS,
                    easing = LinenMotion.EmphasizedEasing,
                )
            }
        },
        label = "dialogCardOffsetY",
    ) { shown -> if (shown || reducedMotion) 0f else 10f }

    val cardAlphaState = transition.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180,
                easing = LinenMotion.EmphasizedEasing,
            )
        },
        label = "dialogCardAlpha",
    ) { shown -> if (shown) 1f else 0f }

    val bodyAlphaState = transition.animateFloat(
        transitionSpec = {
            when {
                reducedMotion -> tween(LinenMotion.REDUCED_MOTION_FADE_MS)
                targetState -> tween(
                    durationMillis = 190,
                    delayMillis = 110,
                    easing = LinenMotion.EmphasizedEasing,
                )
                else -> tween(
                    durationMillis = 100,
                    easing = LinenMotion.EmphasizedEasing,
                )
            }
        },
        label = "dialogBodyAlpha",
    ) { shown -> if (shown) 1f else 0f }

    val shouldMount by remember(visible) {
        derivedStateOf { visible || scrimAlphaState.value > 0.005f }
    }
    if (!shouldMount) return

    val titleFocusRequester = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) {
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = visible) {
        if (dismissOnBackAndOutside) {
            onDismissRequest()
        }
    }

    val maxScrimOpacity = if (colors.isDark) 0.52f else 0.28f
    val dialogContainerColor = colors.card

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color.Black.copy(alpha = maxScrimOpacity * scrimAlphaState.value))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (dismissOnBackAndOutside) onDismissRequest() },
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 280.dp, max = 340.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val s = cardScaleState.value
                    scaleX = s
                    scaleY = s
                    translationY = cardOffsetDpState.value.dp.toPx()
                    alpha = cardAlphaState.value
                }
                .clip(LinenCobaltRadius.DialogShape)
                .background(dialogContainerColor)
                .border(LinenCobaltStroke.control, colors.borderControl, LinenCobaltRadius.DialogShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .semantics { paneTitle = title }
                .padding(24.dp),
        ) {
            Text(
                text = title,
                color = colors.ink,
                style = LinenCobaltTypography.cardTitle,
                modifier = Modifier
                    .focusRequester(titleFocusRequester)
                    .focusable(),
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = bodyAlphaState.value },
            ) {
                content()
            }
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = bodyAlphaState.value },
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dismissButton != null) {
                    dismissButton()
                    Spacer(Modifier.width(8.dp))
                }
                confirmButton()
            }
        }
    }
}
