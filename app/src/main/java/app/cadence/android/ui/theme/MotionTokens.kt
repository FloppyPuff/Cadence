package app.cadence.android.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import app.cadence.android.ui.motion.MotionSpeedPreset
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

    /** 按压回弹：Micro 空间弹簧（SMOOTH 基准）。 */
    val PressSpring: SpringSpec<Float> =
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, MotionSpeedPreset.SMOOTH)

    /** 开关滑块：Micro 空间弹簧。 */
    val SwitchThumbSpring: SpringSpec<Float> =
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, MotionSpeedPreset.SMOOTH)

    /** 弹窗与结果图标入场：Micro 空间弹簧。 */
    val PopSpring: SpringSpec<Float> =
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, MotionSpeedPreset.SMOOTH)

    /** Tab 选中图标轻弹：Micro 空间弹簧。 */
    val IconBounceSpring: SpringSpec<Float> =
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, MotionSpeedPreset.SMOOTH)

    /** 液态果冻按压：Micro 空间弹簧。 */
    val JellyPressSpring: SpringSpec<Float> =
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, MotionSpeedPreset.SMOOTH)

    /** 液态果冻回弹：Micro 空间弹簧。 */
    val JellyReboundSpring: SpringSpec<Float> =
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, MotionSpeedPreset.SMOOTH)

    /** 底栏液态胶囊：Compact 空间弹簧。 */
    val TabLiquidSpring: SpringSpec<Float> =
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Compact, MotionSpeedPreset.SMOOTH)

    /** 底栏横向展开胶囊 / 分段滑块：Compact 空间弹簧。 */
    val TabExpandSpring: SpringSpec<Float> =
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Compact, MotionSpeedPreset.SMOOTH)

    /** 颜色切换：临界阻尼，连点无跳色。 */
    val ColorShiftSpring: SpringSpec<Float> = CadenceMotion.ColorShift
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
