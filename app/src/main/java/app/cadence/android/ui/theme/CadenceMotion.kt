package app.cadence.android.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.motion.MotionSpeedPreset
import kotlin.math.PI
import kotlin.math.roundToInt

val LocalReducedMotion = staticCompositionLocalOf { false }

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

/**
 * Cadence 系统级物理动效 Token 中枢（双轨体系：Spatial 空间弹簧 + Effects 视觉特效）。
 *
 * - 空间动画统一用「感知周期 response + 阻尼比」建模，避免页面散落 stiffness 魔数；
 * - 四档速度只缩放响应周期（不线性乘刚度），并给高速档轻微加阻尼；
 * - 按压反馈采用非对称策略：按下高刚度响应且慢速档钳制 <= 1.06x 防发粘，松手回弹完整跟随四档倍率；
 * - 特效（透明度 / 颜色 / 遮罩）与空间弹簧解耦，时长锚定在配对空间周期 T 的 35%–50%，早于位移干净收尾；
 * - 所有 SpringSpec 显式给出 120Hz 友好的 visibilityThreshold，消除尾帧硬截断微跳。
 */
object CadenceMotion {

    // ===== 120Hz 尾帧阈值 =====
    const val NORMALIZED_VISIBILITY = 0.0005f
    const val PIXEL_VISIBILITY = 0.5f
    const val DEGREE_VISIBILITY = 0.1f
    val DP_VISIBILITY: Dp = 0.25.dp
    val INT_OFFSET_VISIBILITY = IntOffset(1, 1)
    val INT_SIZE_VISIBILITY = IntSize(1, 1)

    // ===== 非对称按压基准 =====
    /** 按压下沉态：T = 0.15s (k ≈ 1755), d = 0.95，高刚度紧致无过冲；慢速档钳制 <= 1.06x 防发粘。 */
    const val PRESS_DOWN_BASE_RESPONSE = 0.15f
    const val PRESS_DOWN_BASE_DAMPING = 0.95f
    const val PRESS_DOWN_MAX_TIME_SCALE = 1.06f

    // ===== 视觉特效曲线与基准常量 =====
    val EffectsEnterEasing: Easing = CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)
    val EffectsExitEasing: Easing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

    const val EFFECTS_ENTER_BASE_MS = 180
    const val EFFECTS_EXIT_BASE_MS = 95
    const val REDUCED_MOTION_FADE_MS = 150
    const val STAGGER_STEP_MS = 25
    const val CONFETTI_MS = 1500

    /** 颜色切换：临界阻尼，连点打断无跳色。 */
    val ColorShift: SpringSpec<Float> = spring(
        dampingRatio = 1f,
        stiffness = 900f,
        visibilityThreshold = NORMALIZED_VISIBILITY,
    )

    /** 关闭档/瞬切兜底弹簧（调用方仍应在 OFF 档优先使用 snap() / snapTo）。 */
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

    /** 按下阶段倍率上限钳制（ELEGANT 1.24x → 1.06x），防止按压发粘。 */
    fun effectivePressDownResponse(preset: MotionSpeedPreset): Float =
        PRESS_DOWN_BASE_RESPONSE * speedSpec(preset).timeScale.coerceAtMost(PRESS_DOWN_MAX_TIME_SCALE)

    // ===== 空间物理弹簧（SMOOTH 1.00x 基准，k = (2π / T)²） =====
    enum class Spatial(
        val baseResponse: Float,
        val baseDamping: Float,
    ) {
        /** 拖拽 / 预测性返回跟手 / 按压回弹：T = 0.192s (k ≈ 1071), d = 0.86。 */
        Interactive(0.192f, 0.86f),

        /** 开关滑块、图标微表情、弹窗入场、今日圆点：T = 0.26s (k ≈ 584), d = 0.78。 */
        Micro(0.26f, 0.78f),

        /** 底栏胶囊落位、分段滑块、悬浮返回胶囊：T = 0.34s (k ≈ 342), d = 0.82。 */
        Compact(0.34f, 0.82f),

        /** 顶层 3-Tab 相邻翻页耦合吸附：T = 0.36s (k ≈ 305), d = 0.98，高阻尼零回弹。 */
        PagerSnap(0.36f, 0.98f),

        /** BottomSheet 入场、相邻翻日/翻周、跨周入场、折叠面板：T = 0.39s (k ≈ 260), d = 0.94（ELEGANT 0.484s 承接旧版 SMOOTH）。 */
        Surface(0.39f, 0.94f),

        /** 全屏容器展开：T = 0.39s (k ≈ 260), d = 0.96，配合起飞初速利落展开零过冲。 */
        ContainerEnter(0.39f, 0.96f),

        /** 全屏容器缩回 / Sheet 退场 / 弹窗收起：T = 0.34s (k ≈ 342), d = 0.98，强化进慢出快。 */
        ContainerExit(0.34f, 0.98f),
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

    /** 空间动画规范：启用态返回对应物理弹簧，OFF 档退化为 `snap()`。 */
    fun spatialSpec(
        token: Spatial,
        preset: MotionSpeedPreset,
        visibilityThreshold: Float = NORMALIZED_VISIBILITY,
    ): FiniteAnimationSpec<Float> = if (isMotionEnabled(preset)) {
        spatialSpring(token, preset, visibilityThreshold)
    } else {
        snap()
    }

    fun spatialSpringDp(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): SpringSpec<Dp> = spring(
        dampingRatio = effectiveDamping(token.baseDamping, preset),
        stiffness = responseToStiffness(effectiveResponse(token.baseResponse, preset)),
        visibilityThreshold = DP_VISIBILITY,
    )

    fun spatialSpecDp(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): FiniteAnimationSpec<Dp> = if (isMotionEnabled(preset)) {
        spatialSpringDp(token, preset)
    } else {
        snap()
    }

    fun spatialSpecIntOffset(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): FiniteAnimationSpec<IntOffset> = if (isMotionEnabled(preset)) {
        spring(
            dampingRatio = effectiveDamping(token.baseDamping, preset),
            stiffness = responseToStiffness(effectiveResponse(token.baseResponse, preset)),
            visibilityThreshold = INT_OFFSET_VISIBILITY,
        )
    } else {
        snap()
    }

    fun spatialSpecIntSize(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): FiniteAnimationSpec<IntSize> = if (isMotionEnabled(preset)) {
        spring(
            dampingRatio = effectiveDamping(token.baseDamping, preset),
            stiffness = responseToStiffness(effectiveResponse(token.baseResponse, preset)),
            visibilityThreshold = INT_SIZE_VISIBILITY,
        )
    } else {
        snap()
    }

    /** 像素级位移弹簧（拖拽/位移）。 */
    fun pixelSpring(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): SpringSpec<Float> = spatialSpring(token, preset, PIXEL_VISIBILITY)

    fun pixelSpec(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): FiniteAnimationSpec<Float> = spatialSpec(token, preset, PIXEL_VISIBILITY)

    fun angleSpring(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): SpringSpec<Float> = spatialSpring(token, preset, DEGREE_VISIBILITY)

    fun angleSpec(
        token: Spatial,
        preset: MotionSpeedPreset,
    ): FiniteAnimationSpec<Float> = spatialSpec(token, preset, DEGREE_VISIBILITY)

    // ===== 非对称按压反馈（按下高刚度钳制 <= 1.06x，松手完整跟随四档） =====

    /** 按下蓄力弹簧：高刚度干脆响应，慢速档倍率上限 1.06x 防止发粘。 */
    fun interactivePressDown(
        preset: MotionSpeedPreset,
        visibilityThreshold: Float = NORMALIZED_VISIBILITY,
    ): SpringSpec<Float> = spring(
        dampingRatio = effectiveDamping(PRESS_DOWN_BASE_DAMPING, preset),
        stiffness = responseToStiffness(effectivePressDownResponse(preset)),
        visibilityThreshold = visibilityThreshold,
    )

    fun interactivePressDownSpec(
        preset: MotionSpeedPreset,
        visibilityThreshold: Float = NORMALIZED_VISIBILITY,
    ): FiniteAnimationSpec<Float> = if (isMotionEnabled(preset)) {
        interactivePressDown(preset, visibilityThreshold)
    } else {
        snap()
    }

    /** 松手回弹弹簧：完整跟随四档速度倍率。 */
    fun interactiveRelease(
        preset: MotionSpeedPreset,
        visibilityThreshold: Float = NORMALIZED_VISIBILITY,
    ): SpringSpec<Float> = spatialSpring(Spatial.Interactive, preset, visibilityThreshold)

    fun interactiveReleaseSpec(
        preset: MotionSpeedPreset,
        visibilityThreshold: Float = NORMALIZED_VISIBILITY,
    ): FiniteAnimationSpec<Float> = spatialSpec(Spatial.Interactive, preset, visibilityThreshold)

    // ===== 特效轨道（透明度 / 遮罩 / 颜色） =====

    object Effects {
        val EnterEasing: Easing get() = EffectsEnterEasing
        val ExitEasing: Easing get() = EffectsExitEasing

        /**
         * 耦合配对空间弹簧周期 T 的 35%–50% 计算特效时长，确保淡入淡出早于位移收尾。
         */
        fun coupledDurationMs(
            spatial: Spatial,
            preset: MotionSpeedPreset,
            ratio: Float,
        ): Int {
            if (!isMotionEnabled(preset)) return 0
            val clampedRatio = ratio.coerceIn(0.35f, 0.50f)
            val baseMs = (spatial.baseResponse * 1000f * clampedRatio).roundToInt()
            return (baseMs * effectiveEffectsScale(preset)).roundToInt()
        }

        fun enterSpec(
            preset: MotionSpeedPreset,
            spatial: Spatial = Spatial.Compact,
            ratio: Float = 0.42f,
            delayMillis: Int = 0,
        ): FiniteAnimationSpec<Float> {
            if (!isMotionEnabled(preset)) return snap()
            val scaledDelay = (delayMillis * effectiveEffectsScale(preset)).roundToInt()
            return tween(
                durationMillis = coupledDurationMs(spatial, preset, ratio),
                delayMillis = scaledDelay,
                easing = EffectsEnterEasing,
            )
        }

        fun exitSpec(
            preset: MotionSpeedPreset,
            spatial: Spatial = Spatial.Compact,
            ratio: Float = 0.36f,
        ): FiniteAnimationSpec<Float> {
            if (!isMotionEnabled(preset)) return snap()
            return tween(
                durationMillis = coupledDurationMs(spatial, preset, ratio),
                easing = EffectsExitEasing,
            )
        }

        fun enterTween(
            preset: MotionSpeedPreset,
            baseMs: Int = EFFECTS_ENTER_BASE_MS,
            delayMillis: Int = 0,
        ): FiniteAnimationSpec<Float> {
            if (!isMotionEnabled(preset)) return snap()
            val scaledDelay = (delayMillis * effectiveEffectsScale(preset)).roundToInt()
            return tween(
                durationMillis = effectsEnterMs(preset, baseMs),
                delayMillis = scaledDelay,
                easing = EffectsEnterEasing,
            )
        }

        fun exitTween(
            preset: MotionSpeedPreset,
            baseMs: Int = EFFECTS_EXIT_BASE_MS,
        ): FiniteAnimationSpec<Float> {
            if (!isMotionEnabled(preset)) return snap()
            return tween(
                durationMillis = effectsExitMs(preset, baseMs),
                easing = EffectsExitEasing,
            )
        }

        fun colorSpec(
            preset: MotionSpeedPreset,
            spatial: Spatial = Spatial.Compact,
            ratio: Float = 0.42f,
        ): FiniteAnimationSpec<Color> {
            if (!isMotionEnabled(preset)) return snap()
            return tween(
                durationMillis = coupledDurationMs(spatial, preset, ratio),
                easing = EffectsEnterEasing,
            )
        }

        fun colorTween(
            preset: MotionSpeedPreset,
            baseMs: Int = EFFECTS_ENTER_BASE_MS,
        ): FiniteAnimationSpec<Color> {
            if (!isMotionEnabled(preset)) return snap()
            return tween(
                durationMillis = effectsEnterMs(preset, baseMs),
                easing = EffectsEnterEasing,
            )
        }
    }

    // ===== 兼容保留的顶层特效助手 =====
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
