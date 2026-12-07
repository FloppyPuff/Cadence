package app.cadence.android.ui.motion

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * ColorOS 级「原位共享容器变形 + 景深退场 + 2D 预测性返回」物理曲线与视觉参数中心。
 * 所有插值函数均为纯函数，便于直接做单元测试与零重组绘制阶段读取。
 */
object ContainerMotionTokens {

    /** 容器边界弹簧：快启柔收、无多余晃动 */
    val BoundsSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 400f,
        visibilityThreshold = 0.001f,
    )

    /** 预测性返回取消（滑回边缘松手）回弹至全屏的弹簧 */
    val PredictiveCancelSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 420f,
        visibilityThreshold = 0.001f,
    )

    /** 预测性返回提交（松手飞回源卡片槽位）的吸回弹簧 */
    val PredictiveCommitSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 420f,
        visibilityThreshold = 0.001f,
    )

    /** 底层母页与悬浮底栏最大退场缩放 */
    const val DEPTH_MIN_SCALE = 0.95f

    /** Android 12+ 底层母页最大实时高斯模糊半径（dp） */
    const val DEPTH_MAX_BLUR_DP = 16f

    /** 浅色 / 深色模式底层轻度压暗遮罩上限 */
    const val DEPTH_SCRIM_ALPHA_LIGHT = 0.11f
    const val DEPTH_SCRIM_ALPHA_DARK = 0.28f

    /** 容器飞行中段饱满悬浮大圆角（dp） */
    const val MID_FLIGHT_CORNER_DP = 34f

    /** 收起末段容器实体底板保持完全不透明的下限阈值（仅最后 0.02 -> 0 贴合槽位时瞬时交接） */
    const val SURFACE_OPAQUE_FLOOR = 0.02f

    /** 收起末段底层源槽位保持隐藏的阈值（直至容器完全贴合原位 <= 0.015f 再交回，消除最后 ~50ms 视差重影） */
    const val SOURCE_REVEAL_PROGRESS_THRESHOLD = 0.015f

    /** 收起末段提前释放底层触摸穿透的进度阈值（支持高频连点抢占新卡片） */
    const val EARLY_DISMISS_TOUCH_THRESHOLD = 0.35f

    /** 预测性返回最大缩窗比例与 2D 位移系数 */
    const val PREDICTIVE_MIN_SCALE = 0.82f
    const val PREDICTIVE_MAX_X_FRACTION = 0.085f
    const val PREDICTIVE_MAX_Y_FRACTION = 0.08f

    /** 无障碍降级纯淡入淡出时长（ms） */
    const val REDUCED_MOTION_FADE_MS = 160

    /**
     * 飞行容器实体底板透明度：
     * - 有有效源锚点时，只要 `progress >= 0.08f`，底板严格保持 `alpha = 1f` 完全不透明，彻底隔绝底层母页穿透；
     * - 仅在最后贴合源槽位的极短收尾区间（`0.08f -> 0f`）平滑淡出交接；
     * - 无有效锚点降级时（如删除/漂移），随进度平滑淡出。
     */
    fun computeContainerSurfaceAlpha(progress: Float, hasValidAnchor: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        if (!hasValidAnchor) return p
        return if (p >= SURFACE_OPAQUE_FLOOR) 1f else (p / SURFACE_OPAQUE_FLOOR).coerceIn(0f, 1f)
    }

    /**
     * 源卡片快照内容透明度（非对称交错叠化）：
     * - 展开（isClosing = false）：`0% -> 24%` 快速淡出；
     * - 收回（isClosing = true）：在 `45% -> 15%` 提前平滑浮现，与目标页无缝接棒，消除中段白板空窗。
     */
    fun computeSourceContentAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            (1f - inverseLerp(0.00f, 0.24f, p)).coerceIn(0f, 1f)
        } else {
            (1f - inverseLerp(0.15f, 0.45f, p)).coerceIn(0f, 1f)
        }
    }

    /**
     * 源卡片主题色底衬锚点透明度（消除彩色窄格变全屏时的视觉割裂）：
     * - 展开：`0% -> 18%` 柔化退场；
     * - 收回：`28% -> 4%` 柔和浮现。
     */
    fun computeSourceAccentAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            (1f - inverseLerp(0.00f, 0.18f, p)).coerceIn(0f, 1f)
        } else {
            (1f - inverseLerp(0.04f, 0.28f, p)).coerceIn(0f, 1f)
        }
    }

    /**
     * 目标页内容透明度（非对称交错叠化）：
     * - 展开：`18% -> 72%` 柔和浮现；
     * - 收回：`52% -> 18%` 保留更久清晰可读，配合源快照 `45% -> 15%` 柔和接棒，杜绝白板发空。
     */
    fun computeTargetContentAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            inverseLerp(0.18f, 0.72f, p).coerceIn(0f, 1f)
        } else {
            inverseLerp(0.18f, 0.52f, p).coerceIn(0f, 1f)
        }
    }

    /** 等宽微缩比例（`FillWidth + TopStart` 核心缩放因子，确保窄卡片展开时顶栏始终完整无截断） */
    fun computeEqualWidthScale(containerWidthPx: Float, rootWidthPx: Float): Float {
        if (rootWidthPx <= 1f) return 1f
        return (containerWidthPx / rootWidthPx).coerceIn(0.01f, 1f)
    }

    /**
     * 饱满飞行圆角曲线（含物理屏幕圆角无缝衔接）：
     * - 若处于预测性返回实时拖拽（`predictiveProgress > 0f`），从真实屏幕圆角平滑抬升至 `34.dp` 浮窗大圆角；
     * - 若由预测性返回松手提交回位（`commitStartCornerDp != null`），从松手瞬间的浮窗圆角顺滑收敛至源卡片圆角；
     * - 常规展开 / 收回：从 `sourceCornerDp` 起飞，中段通过平滑弓形曲线维持饱满大圆角（`34.dp`），
     *   接近全屏时自然收敛至真实物理屏幕圆角 `screenCornerDp`（杜绝归 `0.dp` 导致的起手侧滑跳变）。
     */
    fun computeFlightCornerRadiusDp(
        progress: Float,
        sourceCornerDp: Float,
        screenCornerDp: Float,
        predictiveProgress: Float = 0f,
        commitStartCornerDp: Float? = null,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        val backP = predictiveProgress.coerceIn(0f, 1f)
        val midPeak = maxOf(MID_FLIGHT_CORNER_DP, sourceCornerDp, screenCornerDp)

        if (backP > 0.0001f) {
            val easedBack = easeOutPower(backP, 1.5f)
            return lerp(screenCornerDp, midPeak, easedBack)
        }

        if (commitStartCornerDp != null) {
            // progress 从 1f（松手浮窗态）落向 0f（源卡片态）
            val eased = easeOutPower(1f - p, 1.25f)
            return lerp(commitStartCornerDp, sourceCornerDp, eased)
        }

        // 常规起飞/落回：三段平滑弓形（0 -> 0.5 饱满抬升至 34dp，0.5 -> 1.0 平滑衔接屏幕物理圆角）
        return if (p <= 0.5f) {
            val t = easeOutPower(p / 0.5f, 1.4f)
            lerp(sourceCornerDp, midPeak, t)
        } else {
            val t = easeInOutSmooth((p - 0.5f) / 0.5f)
            lerp(midPeak, screenCornerDp, t)
        }
    }

    /** 底层画布缩退比例：`1.0f -> 0.95f` */
    fun computeDepthScale(effectiveProgress: Float): Float {
        val p = effectiveProgress.coerceIn(0f, 1f)
        return lerp(1f, DEPTH_MIN_SCALE, p)
    }

    /** 底层实时高斯模糊半径（按 `0.5.dp` 量化步进，静止态严格归 `0f` 以释放 RenderEffect） */
    fun computeDepthBlurDp(effectiveProgress: Float): Float {
        val p = effectiveProgress.coerceIn(0f, 1f)
        if (p <= 0.005f) return 0f
        val raw = p * DEPTH_MAX_BLUR_DP
        return (raw * 2f).roundToInt() / 2f
    }

    /** 底层浅/深色自适应压暗遮罩透明度 */
    fun computeDepthScrimAlpha(effectiveProgress: Float, isDark: Boolean): Float {
        val p = effectiveProgress.coerceIn(0f, 1f)
        val maxAlpha = if (isDark) DEPTH_SCRIM_ALPHA_DARK else DEPTH_SCRIM_ALPHA_LIGHT
        return p * maxAlpha
    }

    /**
     * 2D 预测性返回悬浮缩窗坐标计算（ColorOS 手感）：
     * - 随 `progress` 缩放至 `0.82f`；
     * - 沿侧滑反方向微移（左侧滑向右微移、右侧滑向左微移）；
     * - 结合手指纵向位移 `touchYDeltaPx` 施加软阻尼跟手偏移。
     */
    fun computePredictiveBackRect(
        progress: Float,
        swipeEdge: Int,
        touchYDeltaPx: Float,
        rootWidthPx: Float,
        rootHeightPx: Float,
    ): Rect {
        if (rootWidthPx <= 0f || rootHeightPx <= 0f) return Rect.Zero
        val p = progress.coerceIn(0f, 1f)
        val eased = easeOutPower(p, 1.55f)
        val scale = lerp(1f, PREDICTIVE_MIN_SCALE, eased)
        val w = rootWidthPx * scale
        val h = rootHeightPx * scale

        // BackEventCompat.EDGE_LEFT == 0 -> 向右微移；EDGE_RIGHT == 1 -> 向左微移
        val xDirection = if (swipeEdge == 0) 1f else -1f
        val shiftX = xDirection * eased * rootWidthPx * PREDICTIVE_MAX_X_FRACTION

        // 软阻尼橡胶绳纵向跟手：小幅度跟手灵敏，大幅度渐进限幅至 ±8% 屏高
        val maxShiftY = rootHeightPx * PREDICTIVE_MAX_Y_FRACTION
        val dampedY = if (maxShiftY > 0f) {
            val absDelta = abs(touchYDeltaPx)
            val norm = absDelta / (absDelta + maxShiftY * 1.6f)
            sign(touchYDeltaPx) * norm * maxShiftY * eased.coerceAtLeast(0.25f)
        } else {
            0f
        }

        val left = (rootWidthPx - w) / 2f + shiftX
        val top = (rootHeightPx - h) / 2f + dampedY
        return Rect(left = left, top = top, right = left + w, bottom = top + h)
    }

    /** 线性插值两个矩形（驱动源卡片 <-> 目标全屏/悬浮窗的零重组边界变换） */
    fun lerpRect(start: Rect, end: Rect, fraction: Float): Rect {
        val f = fraction.coerceIn(0f, 1f)
        return Rect(
            left = lerp(start.left, end.left, f),
            top = lerp(start.top, end.top, f),
            right = lerp(start.right, end.right, f),
            bottom = lerp(start.bottom, end.bottom, f),
        )
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction

    private fun inverseLerp(start: Float, end: Float, value: Float): Float {
        if (end <= start) return if (value >= end) 1f else 0f
        return ((value - start) / (end - start)).coerceIn(0f, 1f)
    }

    private fun easeOutPower(t: Float, power: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return 1f - (1f - c).pow(power)
    }

    private fun easeInOutSmooth(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
}

/**
 * 读取设备真实物理屏幕圆角（API 31+ `WindowInsets.getRoundedCorner`），
 * 确保全屏收敛态与侧滑起手态的圆角丝滑衔接；低版本或直屏安全回退为 `0f`。
 */
@Composable
fun rememberScreenCornerRadiusDp(): Float {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(view, density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val insets = view.rootWindowInsets
            val tl = insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
            val tr = insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
            val radiusPx = maxOf(tl, tr)
            if (radiusPx > 0) {
                with(density) { radiusPx.toDp().value }.coerceIn(0f, 48f)
            } else {
                0f
            }
        } else {
            0f
        }
    }
}
