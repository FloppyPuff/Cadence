package app.cadence.android.ui.motion

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import app.cadence.android.ui.theme.LocalReducedMotion
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * 全局动效速度档位：
 * - [ELEGANT] 优雅（~480ms）：从容大开大合的旗舰流体手感；
 * - [SMOOTH] 舒缓（默认，~360ms）：兼顾流畅丝滑与效率的 ColorOS 流体质感；
 * - [SNAPPY] 灵敏（~260ms）：紧致利落的快响应物理弹簧；
 * - [OFF] 关闭（120ms 轻淡入淡出）：跳过容器形变与高斯模糊。
 */
enum class MotionSpeedPreset(val label: String) {
    ELEGANT("优雅"),
    SMOOTH("舒缓"),
    SNAPPY("灵敏"),
    OFF("关闭"),
}

/**
 * 与 [MotionSpeedPreset] 一一对应的物理弹簧与节奏配置，确保所有档位均由物理刚度驱动而非线性拉长 Tween。
 */
@Immutable
data class MotionSpeedProfile(
    val preset: MotionSpeedPreset,
    val boundsSpring: SpringSpec<Float>,
    val predictiveCancelSpring: SpringSpec<Float>,
    val predictiveCommitSpring: SpringSpec<Float>,
    val tabExpandSpring: SpringSpec<Float>,
    val tabPagerScrollMs: Int,
    val segmentedLeadMs: Int,
    val segmentedTrailMs: Int,
    val fadeDurationMs: Int,
    val isContainerTransformEnabled: Boolean,
    val isDepthBlurEnabled: Boolean,
)

val LocalMotionSpeedPreset = staticCompositionLocalOf { MotionSpeedPreset.SMOOTH }

/**
 * 读取当前生效的动效速度档位：始终尊重系统级“移除动画”无障碍开关（开启时强制按 [MotionSpeedPreset.OFF] 处理）。
 */
@Composable
@ReadOnlyComposable
fun rememberEffectiveMotionSpeed(): MotionSpeedPreset {
    return if (LocalReducedMotion.current) MotionSpeedPreset.OFF else LocalMotionSpeedPreset.current
}

/**
 * ColorOS 级「原位共享容器变形 + 景深退场 + 2D 预测性返回」物理曲线与视觉参数中心。
 * 所有插值函数均为纯函数，便于直接做单元测试与零重组绘制阶段读取。
 */
object ContainerMotionTokens {

    /** 关闭档 / 系统移除动画降级轻量淡入淡出时长（ms） */
    const val REDUCED_MOTION_FADE_MS = 120

    private val ElegantProfile = MotionSpeedProfile(
        preset = MotionSpeedPreset.ELEGANT,
        boundsSpring = spring(dampingRatio = 0.85f, stiffness = 175f, visibilityThreshold = 0.001f),
        predictiveCancelSpring = spring(dampingRatio = 0.87f, stiffness = 195f, visibilityThreshold = 0.001f),
        predictiveCommitSpring = spring(dampingRatio = 0.85f, stiffness = 190f, visibilityThreshold = 0.001f),
        tabExpandSpring = spring(dampingRatio = 0.72f, stiffness = 240f),
        tabPagerScrollMs = 380,
        segmentedLeadMs = 340,
        segmentedTrailMs = 460,
        fadeDurationMs = REDUCED_MOTION_FADE_MS,
        isContainerTransformEnabled = true,
        isDepthBlurEnabled = true,
    )

    private val SmoothProfile = MotionSpeedProfile(
        preset = MotionSpeedPreset.SMOOTH,
        boundsSpring = spring(dampingRatio = 0.86f, stiffness = 260f, visibilityThreshold = 0.001f),
        predictiveCancelSpring = spring(dampingRatio = 0.88f, stiffness = 285f, visibilityThreshold = 0.001f),
        predictiveCommitSpring = spring(dampingRatio = 0.86f, stiffness = 280f, visibilityThreshold = 0.001f),
        tabExpandSpring = spring(dampingRatio = 0.70f, stiffness = 320f),
        tabPagerScrollMs = 320,
        segmentedLeadMs = 280,
        segmentedTrailMs = 380,
        fadeDurationMs = REDUCED_MOTION_FADE_MS,
        isContainerTransformEnabled = true,
        isDepthBlurEnabled = true,
    )

    private val SnappyProfile = MotionSpeedProfile(
        preset = MotionSpeedPreset.SNAPPY,
        boundsSpring = spring(dampingRatio = 0.88f, stiffness = 400f, visibilityThreshold = 0.001f),
        predictiveCancelSpring = spring(dampingRatio = 0.88f, stiffness = 420f, visibilityThreshold = 0.001f),
        predictiveCommitSpring = spring(dampingRatio = 0.86f, stiffness = 420f, visibilityThreshold = 0.001f),
        tabExpandSpring = spring(dampingRatio = 0.68f, stiffness = 420f),
        tabPagerScrollMs = 240,
        segmentedLeadMs = 220,
        segmentedTrailMs = 300,
        fadeDurationMs = REDUCED_MOTION_FADE_MS,
        isContainerTransformEnabled = true,
        isDepthBlurEnabled = true,
    )

    private val OffProfile = MotionSpeedProfile(
        preset = MotionSpeedPreset.OFF,
        boundsSpring = spring(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = 0.001f),
        predictiveCancelSpring = spring(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = 0.001f),
        predictiveCommitSpring = spring(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = 0.001f),
        tabExpandSpring = spring(dampingRatio = 1f, stiffness = 1000f),
        tabPagerScrollMs = 0,
        segmentedLeadMs = 0,
        segmentedTrailMs = 0,
        fadeDurationMs = REDUCED_MOTION_FADE_MS,
        isContainerTransformEnabled = false,
        isDepthBlurEnabled = false,
    )

    fun profileFor(preset: MotionSpeedPreset): MotionSpeedProfile = when (preset) {
        MotionSpeedPreset.ELEGANT -> ElegantProfile
        MotionSpeedPreset.SMOOTH -> SmoothProfile
        MotionSpeedPreset.SNAPPY -> SnappyProfile
        MotionSpeedPreset.OFF -> OffProfile
    }

    /** 默认容器边界弹簧（指向新默认「舒缓」档） */
    val BoundsSpring: SpringSpec<Float> get() = SmoothProfile.boundsSpring

    /** 默认预测性返回取消回弹弹簧 */
    val PredictiveCancelSpring: SpringSpec<Float> get() = SmoothProfile.predictiveCancelSpring

    /** 默认预测性返回提交吸回弹簧 */
    val PredictiveCommitSpring: SpringSpec<Float> get() = SmoothProfile.predictiveCommitSpring

    /** 底层母页与悬浮底栏最大退场缩放 */
    const val DEPTH_MIN_SCALE = 0.95f

    /** Android 12+ 底层母页最大实时高斯模糊半径（dp） */
    const val DEPTH_MAX_BLUR_DP = 16f

    /** 浅色 / 深色模式底层轻度压暗遮罩上限 */
    const val DEPTH_SCRIM_ALPHA_LIGHT = 0.11f
    const val DEPTH_SCRIM_ALPHA_DARK = 0.32f

    /** 容器飞行中段饱满悬浮大圆角（dp） */
    const val MID_FLIGHT_CORNER_DP = 34f

    /** 收起末段容器实体底板保持 100% 完全不透明的下限阈值（progress >= 0.06f 严格全不透明） */
    const val SURFACE_OPAQUE_FLOOR = 0.06f

    /** 收起末段底层源槽位保持隐藏的阈值（直至容器完全贴合原位 <= 0.015f 再交回，消除最后 ~50ms 视差重影） */
    const val SOURCE_REVEAL_PROGRESS_THRESHOLD = 0.015f

    /** 收起末段提前释放底层触摸穿透的进度阈值（支持高频连点抢占新卡片） */
    const val EARLY_DISMISS_TOUCH_THRESHOLD = 0.35f

    /** 预测性返回最大缩窗比例与 2D 位移系数 */
    const val PREDICTIVE_MIN_SCALE = 0.82f
    const val PREDICTIVE_MAX_X_FRACTION = 0.085f
    const val PREDICTIVE_MAX_Y_FRACTION = 0.08f

    /**
     * 飞行容器实体底板透明度：
     * - 有有效源锚点时，只要 `progress >= 0.06f`，底板严格保持 `alpha = 1f` 完全不透明，彻底隔绝底层母页穿透；
     * - 仅在最后贴合源槽位的极短收尾区间（`0.06f -> 0f`）平滑淡出交接；
     * - 无有效锚点降级时（如删除/漂移），随进度平滑淡出。
     */
    fun computeContainerSurfaceAlpha(progress: Float, hasValidAnchor: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        if (!hasValidAnchor) return p
        return if (p >= SURFACE_OPAQUE_FLOOR) 1f else (p / SURFACE_OPAQUE_FLOOR).coerceIn(0f, 1f)
    }

    /**
     * 源卡片快照内容透明度（近原位极速错峰交接，彻底消除上下双标题叠影）：
     * - 展开（isClosing = false）：`0.00f -> 0.16f` 快速淡出；
     * - 收回（isClosing = true）：待目标页退净后在 `0.18f -> 0.04f` 迅速浮现。
     */
    fun computeSourceContentAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            (1f - inverseLerp(0.00f, 0.16f, p)).coerceIn(0f, 1f)
        } else {
            (1f - inverseLerp(0.04f, 0.18f, p)).coerceIn(0f, 1f)
        }
    }

    /**
     * 源卡片主题色微柔底衬透明度（仅用于彩色课表块，与源快照同步错峰）：
     * - 展开：`0.00f -> 0.14f` 快速退场；
     * - 收回：`0.16f -> 0.04f` 柔和浮现。
     */
    fun computeSourceAccentAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            (1f - inverseLerp(0.00f, 0.14f, p)).coerceIn(0f, 1f)
        } else {
            (1f - inverseLerp(0.04f, 0.16f, p)).coerceIn(0f, 1f)
        }
    }

    /**
     * 目标页内容透明度（近原位极速错峰交接，把主体飞行时间留给清晰无重影的目标页）：
     * - 展开：`0.14f -> 0.36f` 快速淡入；
     * - 收回：`1.00f -> 0.30f` 保持 100% 清晰，集中在 `0.30f -> 0.16f` 快速淡出。
     */
    fun computeTargetContentAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            inverseLerp(0.14f, 0.36f, p).coerceIn(0f, 1f)
        } else {
            inverseLerp(0.16f, 0.30f, p).coerceIn(0f, 1f)
        }
    }

    /** 等宽微缩比例（`FillWidth + TopStart` 核心缩放因子，确保窄卡片展开时顶栏始终完整无截断） */
    fun computeEqualWidthScale(containerWidthPx: Float, rootWidthPx: Float): Float {
        if (rootWidthPx <= 1f) return 1f
        return (containerWidthPx / rootWidthPx).coerceIn(0.01f, 1f)
    }

    /**
     * 源卡片快照在飞行容器内的严格等比防放大缩放因子：
     * - 最大缩放恒不超过 `1.0f`，彻底杜绝 7 列窄课表卡片在较宽飞行容器中被放大成 1.5–2.5x 巨型字体；
     * - 容器宽于源卡片时保持 `1.0f` 原字号居中锚定，周边空白由实体同色底板自然填充；
     * - 仅当容器窄于源卡片宽度时才等比缩入（底部被视口裁切的卡片高度变小时仍保持 1.0f，由外层圆角框自然裁切）。
     */
    fun computeSourceSnapshotScale(containerWidthPx: Float, sourceWidthPx: Float): Float {
        if (sourceWidthPx <= 1f) return 1f
        return (containerWidthPx / sourceWidthPx).coerceIn(0.01f, 1f)
    }

    /**
     * 计算源锚点与可视滚动视口 / 悬浮底栏安全区的有效可见交集矩形：
     * - 防止位于课表底部、部分被悬浮底栏遮挡的卡片在收起末段戳穿并盖住悬浮底栏；
     * - 若卡片完全被底栏或滚动视口遮挡（有效宽/高过小），返回 `null` 触发安全原位微缩淡出。
     */
    fun clipAnchorToVisibleBounds(
        rawBounds: Rect,
        viewportClipRect: Rect?,
        bottomOccludingTopPx: Float?,
        minVisibleDimensionPx: Float = 20f,
    ): Rect? {
        if (rawBounds.width <= 1f || rawBounds.height <= 1f) return null
        var left = rawBounds.left
        var top = rawBounds.top
        var right = rawBounds.right
        var bottom = rawBounds.bottom

        if (viewportClipRect != null) {
            left = maxOf(left, viewportClipRect.left)
            top = maxOf(top, viewportClipRect.top)
            right = minOf(right, viewportClipRect.right)
            bottom = minOf(bottom, viewportClipRect.bottom)
        }
        if (bottomOccludingTopPx != null && bottomOccludingTopPx > 0f) {
            bottom = minOf(bottom, bottomOccludingTopPx)
        }

        if (right - left < minVisibleDimensionPx || bottom - top < minVisibleDimensionPx) {
            return null
        }
        return Rect(left = left, top = top, right = right, bottom = bottom)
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
