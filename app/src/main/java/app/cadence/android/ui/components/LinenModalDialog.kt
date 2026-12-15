package app.cadence.android.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.runtime.CompositionLocalProvider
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
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors

/**
 * Linen Cobalt 通用模态对话框。
 *
 * 动效与质感（双轨 CadenceMotion）：
 * - 打开时卡片以 [CadenceMotion.Spatial.Micro] 从 0.93x + 10dp 位移自然落位，遮罩/透明度走 [CadenceMotion.Effects]；
 * - 关闭时空间以 [CadenceMotion.Spatial.ContainerExit] 干脆收起，遮罩与内容在 35%–45% 周期内提前淡净；
 * - OFF / 系统移除动画全量退化为 `snap()`，即刻显隐不卡半透明。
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
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = !CadenceMotion.isMotionEnabled(effectiveSpeed)
    val transition = updateTransition(targetState = visible, label = "linenModalDialog")

    val scrimAlphaState = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                CadenceMotion.Effects.enterSpec(
                    preset = effectiveSpeed,
                    spatial = CadenceMotion.Spatial.Micro,
                    ratio = 0.48f,
                )
            } else {
                CadenceMotion.Effects.exitSpec(
                    preset = effectiveSpeed,
                    spatial = CadenceMotion.Spatial.ContainerExit,
                    ratio = 0.38f,
                )
            }
        },
        label = "dialogScrimAlpha",
    ) { shown -> if (shown) 1f else 0f }

    val cardScaleState = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                CadenceMotion.spatialSpec(CadenceMotion.Spatial.Micro, effectiveSpeed)
            } else {
                CadenceMotion.spatialSpec(CadenceMotion.Spatial.ContainerExit, effectiveSpeed)
            }
        },
        label = "dialogCardScale",
    ) { shown -> if (shown || motionOff) 1f else 0.93f }

    val cardOffsetDpState = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                CadenceMotion.spatialSpec(
                    token = CadenceMotion.Spatial.Micro,
                    preset = effectiveSpeed,
                    visibilityThreshold = CadenceMotion.DP_VISIBILITY.value,
                )
            } else {
                CadenceMotion.spatialSpec(
                    token = CadenceMotion.Spatial.ContainerExit,
                    preset = effectiveSpeed,
                    visibilityThreshold = CadenceMotion.DP_VISIBILITY.value,
                )
            }
        },
        label = "dialogCardOffsetY",
    ) { shown -> if (shown || motionOff) 0f else 10f }

    val cardAlphaState = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                CadenceMotion.Effects.enterSpec(
                    preset = effectiveSpeed,
                    spatial = CadenceMotion.Spatial.Micro,
                    ratio = 0.45f,
                )
            } else {
                CadenceMotion.Effects.exitSpec(
                    preset = effectiveSpeed,
                    spatial = CadenceMotion.Spatial.ContainerExit,
                    ratio = 0.36f,
                )
            }
        },
        label = "dialogCardAlpha",
    ) { shown -> if (shown) 1f else 0f }

    val bodyAlphaState = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                CadenceMotion.Effects.enterSpec(
                    preset = effectiveSpeed,
                    spatial = CadenceMotion.Spatial.Micro,
                    ratio = 0.45f,
                    delayMillis = 45,
                )
            } else {
                CadenceMotion.Effects.exitSpec(
                    preset = effectiveSpeed,
                    spatial = CadenceMotion.Spatial.ContainerExit,
                    ratio = 0.35f,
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
                CompositionLocalProvider(LocalOnCardSurface provides true) {
                    if (dismissButton != null) {
                        dismissButton()
                        Spacer(Modifier.width(8.dp))
                    }
                    confirmButton()
                }
            }
        }
    }
}
