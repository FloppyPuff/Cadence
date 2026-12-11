package app.cadence.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.motion.LocalMotionSpeedPreset
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion

/**
 * 悬浮返回胶囊共享组件（「回到今日」/「回到本周」同一套样式与出入场）：
 * - 浅色白底细描边 + 6dp 极轻弥散阴影，深色炭灰卡片面 + 同色细描边，权重明确弱于底栏实心墨丸；
 * - 出现：淡入 + `0.92 → 1` 轻缩放 + 自下方 8dp 轻盈浮起；
 * - 消失：淡出 + `1 → 0.92` 收束 + 向右下 8dp 轻沉收起；
 * - 系统「移除动画」开启时退化为纯淡入淡出。
 */
@Composable
fun LinenFloatingReturnCapsule(
    visible: Boolean,
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val motionOff = !reducedMotion && LocalMotionSpeedPreset.current == MotionSpeedPreset.OFF
    val density = LocalDensity.current
    val driftPx = with(density) { 8.dp.roundToPx() }
    val fabShape = CircleShape
    // 全应用唯一允许的浮层层级阴影：仅「回到今日 / 回到本周」这枚悬浮胶囊，绝不进入滚动网格
    val shadowAlpha = if (colors.isDark) 0.42f else 0.09f
    val surfaceModifier = Modifier
        .shadow(
            elevation = 6.dp,
            shape = fabShape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = shadowAlpha * 0.8f),
            spotColor = Color.Black.copy(alpha = shadowAlpha),
        )
        .clip(fabShape)
        .background(colors.card)
        .border(LinenCobaltStroke.control, colors.borderControl, fabShape)

    val enter = when {
        motionOff -> EnterTransition.None
        reducedMotion -> fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
        else -> fadeIn(tween(200, easing = LinenMotion.EmphasizedEasing)) +
            scaleIn(tween(240, easing = LinenMotion.EmphasizedEasing), initialScale = 0.92f) +
            slideInVertically(tween(240, easing = LinenMotion.EmphasizedEasing)) { driftPx }
    }
    val exit = when {
        motionOff -> ExitTransition.None
        reducedMotion -> fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
        else -> fadeOut(tween(160, easing = LinenMotion.EmphasizedEasing)) +
            scaleOut(tween(180, easing = LinenMotion.EmphasizedEasing), targetScale = 0.92f) +
            slideOutVertically(tween(180, easing = LinenMotion.EmphasizedEasing)) { driftPx } +
            slideOutHorizontally(tween(180, easing = LinenMotion.EmphasizedEasing)) { driftPx }
    }

    AnimatedVisibility(
        visible = visible,
        enter = enter,
        exit = exit,
        modifier = modifier,
    ) {
        JellyInteractive(
            spec = JellyTouchSpec.TopBarCapsule,
            shape = fabShape,
            luminousOverlayColor = colors.bgPressed.copy(alpha = 0.55f),
            luminousRimColor = colors.borderControl,
            onClick = onClick,
            modifier = Modifier.defaultMinSize(minHeight = 42.dp),
            surfaceModifier = surfaceModifier,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            hapticOnPress = true,
            hapticOnClick = true,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = text,
                    color = colors.ink,
                    style = LinenCobaltTypography.action.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
            }
        }
    }
}
