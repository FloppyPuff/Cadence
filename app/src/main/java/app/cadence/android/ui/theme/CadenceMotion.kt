package app.cadence.android.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.motion.MotionSpeedPreset
import kotlin.math.PI
import kotlin.math.roundToInt

/**
 * Cadence 系统级物理动效 Token。
 *
 * - 空间动画统一用「感知周期 response + 阻尼比」建模，避免页面散落 stiffness 魔数；
 * - 四档速度只缩放响应周期（不线性乘刚度），并给高速档轻微加阻尼；
 * - 特效（透明度 / 颜色 / 模糊）与空间弹簧解耦，使用纯减速/纯加速曲线，避免欠阻尼闪烁；
 * - 所有 SpringSpec 显式给出 120Hz 友好的 visibilityThreshold，消除尾帧硬截断微跳。
 */
object CadenceMotion {

    // ===== 120Hz 尾帧阈值 =====
    const val NORMALIZED_VISIBILITY = 0.0005f
    const val PIXEL_VISIBILITY = 0.5f
    const val DEGREE_VISIBILITY = 0.1f
    val DP_VISIBILITY: Dp = 0.25.dp

    // ===== 视觉特效曲线 =====
    val EffectsEnterEasing: Easing = CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)
    val EffectsExitEasing: Easing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

    const val EFFECTS_ENTER_BASE_MS = 180
    const val EFFECTS_EXIT_BASE_MS = 95

    /** 颜色切换：临界阻尼，连点打断无跳色。 */
    val ColorShift: SpringSpec<Float> = spring(
        dampingRatio = 1f,
        stiffness = 900f,
        visibilityThreshold = NORMALIZED_VISIBILITY,
    )

    /** 关闭档/瞬切兜底弹簧（调用方仍应在 OFF 档直接 snapTo）。 */
    val Snap: SpringSpec<Float> = spring(
        dampingRatio = 1f,
        stiffness = 1000f,
        visibilityThreshold = NORMALIZED_VISIBILITY,
    )

    // ===== 四档非对称物理缩放 =====
    data class SpeedSpec(
        val preset: MotionSpeedPreset,
        val timeScale: Float,
        val dampingDelta: Float,
        val effectsScale: Float,
        val enabled: Boolean,
    )

    fun speedSpec(preset: MotionSpeedPreset): SpeedSpec = when (preset) {
        MotionSpeedPreset.SNAPPY -> SpeedSpec(preset, timeScale = 0.76f, dampingDelta = 0.02f, effectsScale = 0.80f, enabled = true)
        MotionSpeedPreset.SMOOTH -> SpeedSpec(preset, timeScale = 1.00f, dampingDelta = 0.00f, effectsScale = 1.00f, enabled = true)
        MotionSpeedPreset.ELEGANT -> SpeedSpec(preset, timeScale = 1.24f, dampingDelta = -0.01f, effectsScale = 1.22f, enabled = true)
        MotionSpeedPreset.OFF -> SpeedSpec(preset, timeScale = 1.00f, dampingDelta = 1.00f, effectsScale = 0f, enabled = false)
    }

    /** iOS / HarmonyOS 同款感知周期换算：stiffness = (2π / T)²。 */
    fun responseToStiffness(responseSeconds: Float): Float {
        val omega = (2.0 * PI / responseSeconds.coerceAtLeast(0.05f)).toFloat()
        return omega * omega
    }

    fun effectiveResponse(baseResponse: Float, preset: MotionSpeedPreset): Float =
        baseResponse * speedSpec(preset).timeScale

    fun effectiveDamping(baseDamping: Float, preset: MotionSpeedPreset): Float =
        (baseDamping + speedSpec(preset).dampingDelta).coerceIn(0.68f, 1f)

    fun effectiveEffectsScale(preset: MotionSpeedPreset): Float = speedSpec(preset).effectsScale

    // ===== 空间物理弹簧 =====
    enum class Spatial(
        val baseResponse: Float,
        val baseDamping: Float,
    ) {
        /** 拖拽 / 预测性返回跟手：保留旧 SMOOTH 下的实际时长（0.15 × 1.28）。 */
        Interactive(0.192f, 0.86f),

        /** 按钮按压、开关滑块、图标微表情、今日圆点：0.22 × 1.28。 */
        Micro(0.2816f, 0.74f),

        /** 底栏胶囊落位、分段滑块、悬浮返回胶囊：0.30 × 1.28。 */
        Compact(0.384f, 0.78f),

        /** BottomSheet 入场、相邻翻页、周次滚轮、跨周入场：0.38 × 1.28。 */
        Surface(0.4864f, 0.90f),

        /** 全屏容器展开：SMOOTH 基准 0.44s / damping .95，爆发起步后长尾滑行。 */
        ContainerEnter(0.44f, 0.95f),

        /** 全屏容器缩回 / Sheet 退场：SMOOTH 基准 0.38s / damping .97。 */
        ContainerExit(0.38f, 0.97f),
    }

    fun spatialSpring(
        token: Spatial,
        preset: MotionSpeedPreset,
        visibilityThreshold: Float = NORMALIZED_VISIBILITY,
    ): SpringSpec<Float> = spring(
        dampingRatio = effectiveDamping(token.baseDamping, preset),
        stiffness = responseToStiffness(effectiveResponse(token.baseResponse, preset)),
        visibilityThreshold = visibilityThreshold,
    )

    fun spatialSpringDp(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): SpringSpec<Dp> = spring(
        dampingRatio = effectiveDamping(token.baseDamping, preset),
        stiffness = responseToStiffness(effectiveResponse(token.baseResponse, preset)),
        visibilityThreshold = DP_VISIBILITY,
    )

    /** 像素级位移弹簧（拖拽/位移）。 */
    fun pixelSpring(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): SpringSpec<Float> = spatialSpring(token, preset, PIXEL_VISIBILITY)

    fun angleSpring(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): SpringSpec<Float> = spatialSpring(token, preset, DEGREE_VISIBILITY)

    // ===== 特效时长 =====
    fun effectsEnterMs(preset: MotionSpeedPreset, baseMs: Int = EFFECTS_ENTER_BASE_MS): Int =
        (baseMs * effectiveEffectsScale(preset)).roundToInt()

    fun effectsExitMs(preset: MotionSpeedPreset, baseMs: Int = EFFECTS_EXIT_BASE_MS): Int =
        (baseMs * effectiveEffectsScale(preset)).roundToInt()

    fun effectsEnter(
        preset: MotionSpeedPreset,
        baseMs: Int = EFFECTS_ENTER_BASE_MS,
    ): TweenSpec<Float> = tween(
        durationMillis = effectsEnterMs(preset, baseMs),
        easing = EffectsEnterEasing,
    )

    fun effectsExit(
        preset: MotionSpeedPreset,
        baseMs: Int = EFFECTS_EXIT_BASE_MS,
    ): TweenSpec<Float> = tween(
        durationMillis = effectsExitMs(preset, baseMs),
        easing = EffectsExitEasing,
    )

    fun isMotionEnabled(preset: MotionSpeedPreset): Boolean = speedSpec(preset).enabled
}
