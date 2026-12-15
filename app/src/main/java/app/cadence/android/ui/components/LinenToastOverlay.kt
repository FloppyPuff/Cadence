package app.cadence.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import kotlinx.coroutines.delay

@Immutable
data class LinenToastMessage(
    val id: Long,
    val message: String,
    val isError: Boolean = false,
    val durationMs: Long = if (isError) 3_600L else 1_900L,
)

/**
 * 底部居中悬浮提示微胶囊（高不透明度纯色 + 图标弹簧弹入，零实时背景模糊开销）。
 *
 * 放置在页面根 `Box` 中，默认 `bottomPadding = 84.dp` 以避开底部悬浮胶囊 Tab 栏。
 */
@Composable
fun LinenToastOverlay(
    toast: LinenToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 84.dp,
) {
    val colors = LocalLinenColors.current
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = !CadenceMotion.isMotionEnabled(effectiveSpeed)
    val density = LocalDensity.current
    val exitDurationMs = CadenceMotion.Effects.coupledDurationMs(
        spatial = CadenceMotion.Spatial.Compact,
        preset = effectiveSpeed,
        ratio = 0.36f,
    )

    var renderedToast by remember { mutableStateOf(toast) }
    var visible by remember { mutableStateOf(toast != null) }

    LaunchedEffect(toast?.id) {
        if (toast != null) {
            renderedToast = toast
            visible = true
            delay(toast.durationMs)
            visible = false
            if (!motionOff) {
                delay((exitDurationMs + 40L).coerceAtLeast(160L))
            }
            renderedToast = null
            onDismiss()
        } else {
            visible = false
        }
    }

    val current = renderedToast ?: return
    val toastBg = colors.card
    val toastInk = colors.ink
    val toastBorder = if (current.isError) colors.dangerBorder else colors.borderControl
    val badgeColor = if (current.isError) colors.danger else colors.success

    val badgePop = remember(current.id) { Animatable(if (motionOff) 1f else 0.6f) }
    LaunchedEffect(current.id, visible, effectiveSpeed) {
        if (visible && !motionOff) {
            badgePop.snapTo(0.6f)
            badgePop.animateTo(
                targetValue = 1f,
                animationSpec = CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, effectiveSpeed),
            )
        } else {
            badgePop.snapTo(1f)
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = bottomPadding),
        enter = if (motionOff) {
            EnterTransition.None
        } else {
            fadeIn(
                CadenceMotion.Effects.enterSpec(
                    preset = effectiveSpeed,
                    spatial = CadenceMotion.Spatial.Micro,
                    ratio = 0.45f,
                ),
            ) + scaleIn(
                initialScale = 0.92f,
                animationSpec = CadenceMotion.spatialSpec(CadenceMotion.Spatial.Micro, effectiveSpeed),
            ) + slideInVertically(
                animationSpec = CadenceMotion.spatialSpecIntOffset(CadenceMotion.Spatial.Micro, effectiveSpeed),
            ) { with(density) { 10.dp.roundToPx() } }
        },
        exit = if (motionOff) {
            ExitTransition.None
        } else {
            fadeOut(
                CadenceMotion.Effects.exitSpec(
                    preset = effectiveSpeed,
                    spatial = CadenceMotion.Spatial.Compact,
                    ratio = 0.36f,
                ),
            ) + scaleOut(
                targetScale = 0.95f,
                animationSpec = CadenceMotion.spatialSpec(CadenceMotion.Spatial.Compact, effectiveSpeed),
            ) + slideOutVertically(
                animationSpec = CadenceMotion.spatialSpecIntOffset(CadenceMotion.Spatial.Compact, effectiveSpeed),
            ) { with(density) { 8.dp.roundToPx() } }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .defaultMinSize(minHeight = 38.dp)
                    .background(toastBg, LinenCobaltRadius.PillShape)
                    .border(LinenCobaltStroke.control, toastBorder, LinenCobaltRadius.PillShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            val s = badgePop.value
                            scaleX = s
                            scaleY = s
                        }
                        .background(badgeColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (current.isError) Icons.Rounded.Close else Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (colors.isDark) colors.paper else Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                }
                Spacer(Modifier.width(7.dp))
                Text(
                    text = current.message,
                    color = toastInk,
                    style = LinenCobaltTypography.rowSub.copy(
                        fontFamily = LinenUiFont,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
