package app.cadence.android.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * Linen Cobalt 连续性动画统一运动令牌
 * - 展开/收起及胶囊移动采用快起慢收曲线 cubic-bezier(0.32, 0.72, 0, 1)
 * - 减弱动态效果（ANIMATOR_DURATION_SCALE == 0f）统一降级为约 150ms 淡入淡出
 */
object LinenMotion {
    val EmphasizedEasing: Easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val StandardEasing: Easing = FastOutSlowInEasing

    const val TAB_CAPSULE_LEAD_MS = 300
    const val TAB_CAPSULE_MS = 420
    const val CARD_MORPH_MS = 400
    const val PANEL_EXPAND_MS = 380
    const val PANEL_COLLAPSE_MS = 320
    const val DATA_TRANSITION_MS = 260
    const val DIALOG_OPEN_MS = 380
    const val DIALOG_CLOSE_MS = 300
    const val STAGGER_STEP_MS = 25
    const val REDUCED_MOTION_FADE_MS = 150

    /** 操作成功后的单色彩带撒花时长（减弱动态效果时整体跳过） */
    const val CONFETTI_MS = 1500

    /** 卡片确认完成时的克制回弹：下压段时长，回弹段用弹簧收尾 */
    const val CARD_CONFIRM_IN_MS = 90

    /** 卡片斜向扫光走过一遍的时长 */
    const val CARD_SHIMMER_MS = 620

    /** 按压回弹弹簧：短促干脆，带轻微分量感 */
    val PressSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 700f,
    )

    /** 开关滑块物理弹簧：微阻尼过冲收尾 */
    val SwitchThumbSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.70f,
        stiffness = 520f,
    )

    /** 弹窗与结果图标入场弹簧：克制抬升与自然落位 */
    val PopSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.76f,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** Tab 选中图标轻弹弹簧 */
    val IconBounceSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.52f,
        stiffness = 460f,
    )

    /** 液态果冻按钮按压微胀弹簧 */
    val JellyPressSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 620f,
    )

    /** 液态果冻松手二阶弹性回弹弹簧（克制干脆、去晃动感） */
    val JellyReboundSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.68f,
        stiffness = 460f,
    )

    /** 底部悬浮导航栏液态滑块停靠回正弹簧 */
    val TabLiquidSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.62f,
        stiffness = 420f,
    )

    /** 方案 B 横向展开极简液态胶囊槽位与滑块追随弹簧 */
    val TabExpandSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.68f,
        stiffness = 420f,
    )
}

@Composable
@ReadOnlyComposable
fun rememberReducedMotion(): Boolean = LocalReducedMotion.current

@Composable
internal fun observeReducedMotionState(): Boolean {
    val context = LocalContext.current

    fun readReduced(): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)

    var reduced by remember(context) { mutableStateOf(readReduced()) }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = readReduced()
            }
        }
        runCatching { resolver.registerContentObserver(uri, false, observer) }
        onDispose { runCatching { resolver.unregisterContentObserver(observer) } }
    }

    return reduced
}
