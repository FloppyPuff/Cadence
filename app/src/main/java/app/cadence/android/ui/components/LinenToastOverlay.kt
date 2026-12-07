package app.cadence.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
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
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current

    var renderedToast by remember { mutableStateOf(toast) }
    var visible by remember { mutableStateOf(toast != null) }

    LaunchedEffect(toast?.id) {
        if (toast != null) {
            renderedToast = toast
            visible = true
            delay(toast.durationMs)
            visible = false
            delay(180L)
            onDismiss()
        } else {
            visible = false
        }
    }

    val current = renderedToast ?: return
    val toastBg = (if (colors.isDark) colors.floatingBar else Color.White).copy(
        alpha = if (colors.isDark) 0.96f else 0.97f,
    )
    val toastInk = if (colors.isDark) Color(0xFFF8FAFC) else Color(0xFF1E293B)
    val toastBorder = when {
        current.isError -> colors.danger.copy(alpha = if (colors.isDark) 0.36f else 0.24f)
        colors.isDark -> Color.White.copy(alpha = 0.16f)
        else -> Color(0x14000000)
    }
    val badgeColor = if (current.isError) colors.danger else colors.success

    val badgePop = remember(current.id) { Animatable(if (reducedMotion) 1f else 0.6f) }
    LaunchedEffect(current.id, visible, reducedMotion) {
        if (visible && !reducedMotion) {
            badgePop.snapTo(0.6f)
            badgePop.animateTo(1f, animationSpec = LinenMotion.PopSpring)
        } else {
            badgePop.snapTo(1f)
        }
    }

    val toastShadow = if (!colors.isDark) {
        Modifier.dropShadow(
            shape = CircleShape,
            shadow = Shadow(
                radius = 12.dp,
                color = Color(0xFF0F1115),
                offset = DpOffset(0.dp, 4.dp),
                alpha = 0.10f,
            ),
        )
    } else {
        Modifier.dropShadow(
            shape = CircleShape,
            shadow = Shadow(
                radius = 12.dp,
                color = Color.Black,
                offset = DpOffset(0.dp, 4.dp),
                alpha = 0.28f,
            ),
        )
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = bottomPadding),
        enter = if (reducedMotion) {
            fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
        } else {
            fadeIn(tween(durationMillis = 190, easing = LinenMotion.EmphasizedEasing)) +
                scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                ) +
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
                ) { with(density) { 10.dp.roundToPx() } }
        },
        exit = if (reducedMotion) {
            fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
        } else {
            fadeOut(tween(durationMillis = 160, easing = LinenMotion.EmphasizedEasing)) +
                scaleOut(
                    targetScale = 0.95f,
                    animationSpec = tween(durationMillis = 160, easing = LinenMotion.EmphasizedEasing),
                ) +
                slideOutVertically(
                    animationSpec = tween(durationMillis = 160, easing = LinenMotion.EmphasizedEasing),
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
                    .defaultMinSize(minHeight = 36.dp)
                    .then(toastShadow)
                    .background(toastBg, CircleShape)
                    .border(1.dp, toastBorder, CircleShape)
                    .padding(horizontal = 13.dp, vertical = 7.dp),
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
                        tint = Color.White,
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
