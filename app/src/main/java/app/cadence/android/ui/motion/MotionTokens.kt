package app.cadence.android.ui.motion

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.core.SpringSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * 全局动效速度档位（按快 → 慢单调排列）：
 * - [SNAPPY] 迅捷（0.76x 周期）：紧致利落的快响应物理弹簧；
 * - [SMOOTH] 丝滑（默认，1.00x 周期）：ColorOS 流体基准手感；
 * - [ELEGANT] 优雅（1.24x 周期）：更舒缓、低初速的从容收尾；
 * - [OFF] 关闭：跳过容器形变、位移与高斯模糊，仅保留轻量淡入淡出。
 */
enum class MotionSpeedPreset(val label: String) {
    SNAPPY("迅捷"),
    SMOOTH("丝滑"),
    ELEGANT("优雅"),
    OFF("关闭"),
}

/**
 * 与 [MotionSpeedPreset] 一一对应的物理弹簧与节奏配置，确保所有档位均由物理刚度驱动而非线性拉长 Tween。
 */
@Immutable
data class MotionSpeedProfile(
    val preset: MotionSpeedPreset,
    val boundsSpring: SpringSpec<Float>,
    /** 收起弹簧：柔和起步、略从容收尾（近临界阻尼） */
    val closeSpring: SpringSpec<Float>,
    /** 展开方向正向爆发初速度（progress/s），需满足 v0² < stiffness 保证零过冲 */
    val openInitialVelocity: Float,
    val predictiveCancelSpring: SpringSpec<Float>,
    val predictiveCommitSpring: SpringSpec<Float>,
    val tabExpandSpring: SpringSpec<Float>,
    val tabPagerScrollMs: Int,
    /** 起飞同瞬间并发启动的底层静默平滑滚动时长（ms），与容器展开弹簧并行 */
    val silentScrollMs: Int,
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

    /** 收起弹簧尾帧阈值：0.003 让 p<0.005 的无效拖尾尽快结束 */
    const val CLOSE_VISIBILITY_THRESHOLD = 0.002f

    private val ElegantProfile = MotionSpeedProfile(
        preset = MotionSpeedPreset.ELEGANT,
        boundsSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.ContainerEnter, MotionSpeedPreset.ELEGANT),
        closeSpring = CadenceMotion.spatialSpring(
            CadenceMotion.Spatial.ContainerExit,
            MotionSpeedPreset.ELEGANT,
            visibilityThreshold = CLOSE_VISIBILITY_THRESHOLD,
        ),
        openInitialVelocity = 1.30f,
        predictiveCancelSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.ContainerEnter, MotionSpeedPreset.ELEGANT),
        predictiveCommitSpring = CadenceMotion.spatialSpring(
            CadenceMotion.Spatial.ContainerExit,
            MotionSpeedPreset.ELEGANT,
            visibilityThreshold = CLOSE_VISIBILITY_THRESHOLD,
        ),
        tabExpandSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.Compact, MotionSpeedPreset.ELEGANT),
        tabPagerScrollMs = 380,
        silentScrollMs = 360,
        segmentedLeadMs = 340,
        segmentedTrailMs = 460,
        fadeDurationMs = REDUCED_MOTION_FADE_MS,
        isContainerTransformEnabled = true,
        isDepthBlurEnabled = true,
    )

    private val SmoothProfile = MotionSpeedProfile(
        preset = MotionSpeedPreset.SMOOTH,
        boundsSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.ContainerEnter, MotionSpeedPreset.SMOOTH),
        closeSpring = CadenceMotion.spatialSpring(
            CadenceMotion.Spatial.ContainerExit,
            MotionSpeedPreset.SMOOTH,
            visibilityThreshold = CLOSE_VISIBILITY_THRESHOLD,
        ),
        openInitialVelocity = 1.85f,
        predictiveCancelSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.ContainerEnter, MotionSpeedPreset.SMOOTH),
        predictiveCommitSpring = CadenceMotion.spatialSpring(
            CadenceMotion.Spatial.ContainerExit,
            MotionSpeedPreset.SMOOTH,
            visibilityThreshold = CLOSE_VISIBILITY_THRESHOLD,
        ),
        tabExpandSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.Compact, MotionSpeedPreset.SMOOTH),
        tabPagerScrollMs = 320,
        silentScrollMs = 300,
        segmentedLeadMs = 280,
        segmentedTrailMs = 380,
        fadeDurationMs = REDUCED_MOTION_FADE_MS,
        isContainerTransformEnabled = true,
        isDepthBlurEnabled = true,
    )

    private val SnappyProfile = MotionSpeedProfile(
        preset = MotionSpeedPreset.SNAPPY,
        boundsSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.ContainerEnter, MotionSpeedPreset.SNAPPY),
        closeSpring = CadenceMotion.spatialSpring(
            CadenceMotion.Spatial.ContainerExit,
            MotionSpeedPreset.SNAPPY,
            visibilityThreshold = CLOSE_VISIBILITY_THRESHOLD,
        ),
        openInitialVelocity = 2.20f,
        predictiveCancelSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.ContainerEnter, MotionSpeedPreset.SNAPPY),
        predictiveCommitSpring = CadenceMotion.spatialSpring(
            CadenceMotion.Spatial.ContainerExit,
            MotionSpeedPreset.SNAPPY,
            visibilityThreshold = CLOSE_VISIBILITY_THRESHOLD,
        ),
        tabExpandSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.Compact, MotionSpeedPreset.SNAPPY),
        tabPagerScrollMs = 240,
        silentScrollMs = 240,
        segmentedLeadMs = 220,
        segmentedTrailMs = 300,
        fadeDurationMs = REDUCED_MOTION_FADE_MS,
        isContainerTransformEnabled = true,
        isDepthBlurEnabled = true,
    )

    private val OffProfile = MotionSpeedProfile(
        preset = MotionSpeedPreset.OFF,
        boundsSpring = CadenceMotion.Snap,
        closeSpring = CadenceMotion.Snap,
        openInitialVelocity = 0f,
        predictiveCancelSpring = CadenceMotion.Snap,
        predictiveCommitSpring = CadenceMotion.Snap,
        tabExpandSpring = CadenceMotion.Snap,
        tabPagerScrollMs = 0,
        silentScrollMs = 0,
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

    /** 默认容器边界弹簧（指向新默认「丝滑」档） */
    val BoundsSpring: SpringSpec<Float> get() = SmoothProfile.boundsSpring

    /** 默认预测性返回取消回弹弹簧 */
    val PredictiveCancelSpring: SpringSpec<Float> get() = SmoothProfile.predictiveCancelSpring

    /** 默认预测性返回提交吸回弹簧 */
    val PredictiveCommitSpring: SpringSpec<Float> get() = SmoothProfile.predictiveCommitSpring

    /** 底层母页与悬浮底栏最大退场缩放 */
    const val DEPTH_MIN_SCALE = 0.93f

    /** Android 12+ 底层母页最大实时高斯模糊半径（dp） */
    const val DEPTH_MAX_BLUR_DP = 26f

    /** 浅色 / 深色模式底层轻度压暗遮罩上限 */
    const val DEPTH_SCRIM_ALPHA_LIGHT = 0.13f
    const val DEPTH_SCRIM_ALPHA_DARK = 0.32f

    /** 容器飞行中段饱满悬浮大圆角（dp） */
    const val MID_FLIGHT_CORNER_DP = 34f

    /** 收起末段容器实体底板保持 100% 完全不透明的下限阈值（progress >= 0.06f 严格全不透明） */
    const val SURFACE_OPAQUE_FLOOR = 0.06f

    /** 展开方向外框/圆角提前贴边的起点与完全贴边进度（C1 Hermite，只压缩末段；近临界阻尼下弱化至 0.82 -> 0.96） */
    const val EDGE_SETTLE_ANCHOR_PROGRESS = 0.82f
    const val EDGE_SETTLE_PROGRESS = 0.96f

    /** 收起末段虚线非本周卡实体底板的淡出区间（0.14f -> 0f） */
    const val DASHED_SURFACE_FADE_START = 0.14f

    /** 底部悬浮底栏外阴影 / 描边向上安全距（dp），仅在裁切时统一扣减一次 */
    const val BOTTOM_BAR_SHADOW_SAFETY_DP = 5f

    /** 静默滚动落位时安全视口上下预留的呼吸留白（dp） */
    const val SILENT_REVEAL_BREATHING_DP = 12f

    /**
     * 收起末段底层源槽位重新显形的阈值：
     * 严格收敛到动画终点（<=1%），容器完全贴合源 Rect 前绝不恢复真实源控件，
     * 杜绝飞行容器内部源占位与底层真实 `+` / 设置行同帧双影。
     */
    const val SOURCE_REVEAL_PROGRESS_THRESHOLD = 0.01f

    /** 展开壳体快速浮现结束点（亚像素羽化，0 -> 1 在 1.5% 内完成） */
    const val CONTAINER_ALPHA_IN_END = 0.015f

    /** 收起壳体末端羽化区间：2.5% 开始，0% 完全透明 */
    const val CONTAINER_ALPHA_OUT_END = 0.025f
    const val CONTAINER_ALPHA_OUT_START = 0.00f

    /** 源控件交接：展开先实心垫底 1.5% 再退；收起 4.5% -> 2.5% 先实心垫底 */
    const val SOURCE_HOLD_END = 0.015f
    const val SOURCE_FADE_OUT_END = 0.035f
    const val SOURCE_FADE_IN_START = 0.045f
    const val SOURCE_FADE_IN_END = 0.025f

    /**
     * 转场容器整体 alpha（壳体 + 内部快照）：
     * 与源控件严格不交叉：展开在前 1.5% 内拉满，收起在源控件实心后才从 2.5% 淡出。
     */
    fun computeContainerAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            easeInOutSmooth(inverseLerp(0f, CONTAINER_ALPHA_IN_END, p))
        } else {
            easeInOutSmooth(inverseLerp(CONTAINER_ALPHA_OUT_START, CONTAINER_ALPHA_OUT_END, p))
        }
    }

    /**
     * 底层真实源控件 alpha：先垫底实心、后让容器淡出，避免 PD 合成总 alpha 低于 1。
     */
    fun computeSourceControlAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            if (p <= SOURCE_HOLD_END) {
                1f
            } else {
                1f - easeInOutSmooth(inverseLerp(SOURCE_HOLD_END, SOURCE_FADE_OUT_END, p))
            }
        } else {
            1f - easeInOutSmooth(inverseLerp(SOURCE_FADE_IN_END, SOURCE_FADE_IN_START, p))
        }
    }

    /** 收起末段提前释放底层触摸穿透的进度阈值（支持高频连点抢占新卡片） */
    const val EARLY_DISMISS_TOUCH_THRESHOLD = 0.35f

    /** 预测性返回最大缩窗比例与 2D 位移系数 */
    const val PREDICTIVE_MIN_SCALE = 0.82f
    const val PREDICTIVE_MAX_X_FRACTION = 0.085f
    const val PREDICTIVE_MAX_Y_FRACTION = 0.08f

    /**
     * 飞行容器实体底板透明度：
     * - 非虚线卡在存在有效锚点时，对 `p >= 0f` 全程死锁 `1f` 绝对不透明（避免 `p = 0f` 首帧门控或收起末段透出底层相邻卡片）；
     * - 虚线卡在 `p >= 0.06f` 或内容可见时保持 `1f`，极末段平滑交接；
     * - 无有效锚点降级时（如删除/漂移），随进度平滑淡出。
     */
    fun computeContainerSurfaceAlpha(
        progress: Float,
        hasValidAnchor: Boolean,
        contentVisible: Boolean = false,
        isDashedCard: Boolean = false,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        if (!hasValidAnchor) return p
        if (!isDashedCard) return 1f
        if (p >= SURFACE_OPAQUE_FLOOR || contentVisible) return 1f
        return (p / SURFACE_OPAQUE_FLOOR).coerceIn(0f, 1f)
    }

    /**
     * 小容器状态下的目标页顶部状态栏内边距向上抵消偏移（px，非正值）：
     * - 满屏贴顶（`containerTopPx <= 0f` 或 `progress >= 1f`）返回 `0f`，完整保留全屏状态栏避让；
     * - 容器缩在状态栏下方（`containerTopPx > 0f`）时，返回 `-min(containerTopPx, statusBarHeightPx) * (1f - progress)`，
     *   消除目标页自带 `statusBarsPadding()` 造成的标题栏下沉压行现象。
     */
    fun computeTargetTopInsetCompensationPx(
        containerTopPx: Float,
        statusBarHeightPx: Float,
        progress: Float,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        if (containerTopPx <= 0f || statusBarHeightPx <= 0f || p >= 1f) return 0f
        return -minOf(containerTopPx, statusBarHeightPx) * (1f - p)
    }

    /**
     * 展开方向外框 / 圆角的提前贴边映射：
     * - `0f -> 0.82f` 严格恒等，完整保留前中段从容舒展的节奏；
     * - `0.82f -> 0.96f` 用 C1 连续 Hermite（起点斜率 1、终点斜率 0）压缩末段拖尾；
     * - `>= 0.96f` 恒为 `1f`，外框与底部圆角已完全贴合全屏。
     * 仅用于展开方向；收起 / 预测性返回由控制器按当前实际绘制进度无缝衔接，绝不允许闪缩。
     */
    fun computeContainerBoundsProgress(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p <= EDGE_SETTLE_ANCHOR_PROGRESS) return p
        if (p >= EDGE_SETTLE_PROGRESS) return 1f
        val span = EDGE_SETTLE_PROGRESS - EDGE_SETTLE_ANCHOR_PROGRESS
        val u = ((p - EDGE_SETTLE_ANCHOR_PROGRESS) / span).coerceIn(0f, 1f)
        val h00 = 2f * u * u * u - 3f * u * u + 1f
        val h10 = u * u * u - 2f * u * u + u
        val h01 = -2f * u * u * u + 3f * u * u
        return (h00 * EDGE_SETTLE_ANCHOR_PROGRESS + h10 * span + h01).coerceIn(0f, 1f)
    }

    /**
     * 实体底板颜色在「源控件真实底色」与「目标全屏页面底色」之间的混合进度（按色差等级分流）：
     * - 低色差同色系源（`!isHighContrast`）：展开 `smoothstep(0.00 -> 0.30)`、收起 `smoothstep(0.22 -> 0.58)`，
     *   让浅色课表卡柔和底色与源文字/色条同步回归；
     * - 高反差反色源（`isHighContrast`）：展开 `smoothstep(0.08 -> 0.26)`、收起 `smoothstep(0.24 -> 0.36)`，
     *   压缩并延后切色窗，紧贴源胶囊切黑完成段，避免中灰大胶囊期提前暴露深色主体。
     */
    fun computeSurfaceColorBlendProgress(
        progress: Float,
        isClosing: Boolean,
        isHighContrast: Boolean = true,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            val start = if (isHighContrast) 0.08f else 0.00f
            val end = if (isHighContrast) 0.26f else 0.30f
            easeInOutSmooth(inverseLerp(start, end, p))
        } else {
            val start = if (isHighContrast) 0.24f else 0.22f
            val end = if (isHighContrast) 0.36f else 0.58f
            easeInOutSmooth(inverseLerp(start, end, p))
        }
    }

    /**
     * 虚线非本周卡收起末段实体底板淡出系数：
     * - `p >= 0.14f` 恒为 `1f`，目标页退场前绝不透底；
     * - `0.14f -> 0f` 用 smoothstep 从 `1f` 平滑降到 `0f`，与源卡片快照同步交回虚线框。
     */
    fun computeDashedSurfaceFillAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p >= DASHED_SURFACE_FADE_START) return 1f
        val t = (p / DASHED_SURFACE_FADE_START).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * 源快照内容透明度（按色差等级分流，消除纯零空白死区与中段纯色空壳）：
     * - 展开（EaseOut）：高反差 `0.00 -> 0.19`，低色差 `0.00 -> 0.24`，由 `1 -> 0`；
     * - 收起：
     *   - 高反差 `0.34 -> 0.18`（EaseOut 快速浮现，紧贴底色切黑完成段，杜绝中灰期双层套娃）；
     *   - 低色差 `0.50 -> 0.20`（smoothstep，前移 0.06 在目标退至 ~10%–15% 时顺滑接棒，消除 1 帧纯色空壳）。
     */
    fun computeSourceContentAlpha(
        progress: Float,
        isClosing: Boolean,
        isHighContrast: Boolean = true,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            val end = if (isHighContrast) 0.19f else 0.24f
            1f - easeOutPower(inverseLerp(0f, end, p), 2f)
        } else if (isHighContrast) {
            val fadeInT = (1f - inverseLerp(0.18f, 0.34f, p)).coerceIn(0f, 1f)
            easeOutPower(fadeInT, 2f)
        } else {
            1f - easeInOutSmooth(inverseLerp(0.20f, 0.50f, p))
        }
    }

    /**
     * 源卡片主题色微柔底衬透明度（仅用于彩色课表块，与源快照同步交接）：
     * - 展开：`0.04f -> 0.16f` 平滑退场；
     * - 收回：`0.22f -> 0.08f` 柔和浮现。
     */
    fun computeSourceAccentAlpha(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            (1f - inverseLerp(0.04f, 0.16f, p)).coerceIn(0f, 1f)
        } else {
            (1f - inverseLerp(0.08f, 0.22f, p)).coerceIn(0f, 1f)
        }
    }

    /**
     * 目标页内容透明度（按色差等级分流，低透明度区柔和接力）：
     * - 展开（EaseOutCubic）：高反差 `0.18 -> 0.54`，低色差 `0.14 -> 0.56`，由 `0 -> 1`；
     * - 收起（smoothstep）：高反差 `0.90 -> 0.315`（紧接 `0.34 -> 0.18` 源胶囊入场，零空帧），低色差 `0.90 -> 0.34`，由 `1 -> 0`。
     */
    fun computeTargetContentAlpha(
        progress: Float,
        isClosing: Boolean,
        isHighContrast: Boolean = true,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            val start = if (isHighContrast) 0.18f else 0.14f
            val end = if (isHighContrast) 0.54f else 0.56f
            easeOutPower(inverseLerp(start, end, p), 3f)
        } else {
            val start = if (isHighContrast) 0.315f else 0.34f
            easeInOutSmooth(inverseLerp(start, 0.90f, p))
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
    fun computeSourceSnapshotScale(
        containerWidthPx: Float,
        sourceWidthPx: Float,
        maxScale: Float = 1f,
    ): Float {
        if (sourceWidthPx <= 1f) return 1f
        return (containerWidthPx / sourceWidthPx).coerceIn(0.01f, maxScale.coerceAtLeast(0.01f))
    }

    /**
     * 高反差全胶囊/圆形源（如 `+ 添加课程`）收起中段的等比居中铺满缩放因子：
     * - 按 `max(curW / srcW, curH / srcH)` 等比放大至完整覆盖当前容器四边（外层由圆角 `clipPath` 精准裁切），
     *   彻底消除“外层中灰大胶囊 + 内部小一号深色源胶囊”的双层套娃边界；
     * - 随着容器缩回源尺寸，平滑单调回到 `1.0f`，文字保持 1:1 等比无拉伸。
     */
    fun computeHighContrastPillSnapshotScale(
        containerWidthPx: Float,
        containerHeightPx: Float,
        sourceWidthPx: Float,
        sourceHeightPx: Float,
    ): Float {
        if (sourceWidthPx <= 1f || sourceHeightPx <= 1f) return 1f
        val coverScale = maxOf(containerWidthPx / sourceWidthPx, containerHeightPx / sourceHeightPx)
        return coverScale.coerceIn(0.01f, 2.2f)
    }

    /** 判断源锚点是否为圆形/全胶囊源（与 `computeContainerCornerRadiusDp` 使用完全一致的 `0.42f` 比例阈值） */
    fun isPillOrCircleSource(
        sourceCornerDp: Float,
        sourceWidthPx: Float,
        sourceHeightPx: Float,
        density: Float,
    ): Boolean {
        val safeMinorDp = (minOf(sourceWidthPx, sourceHeightPx) / density.coerceAtLeast(0.01f)).coerceAtLeast(1f)
        return sourceCornerDp >= safeMinorDp * 0.42f
    }

    /**
     * 目标页完全遮蔽底层画布后，把被顶部表头 / 底部悬浮底栏遮挡的卡片完整推入安全可视区所需的静默滚动增量（px）。
     * 语义与 `scrollState.scrollTo(value + delta)` 一致：正值表示内容上移（卡片向上滚入），负值表示向下回滚。
     * - 卡片已完整落在预留呼吸留白后的安全区内：返回 `0f`，绝不无谓滚动；
     * - 超长连堂卡（高度 >= 安全区高度）：优先把顶边对齐到 `safeTop + breathingMarginPx`，保证顶部不压表头；
     * - 底部被遮挡：取最小正增量，并钳制滚动后顶边不越过安全顶边；
     * - 顶部被遮挡：取最小负增量，把顶边拉回安全区。
     */
    fun computeSilentRevealScrollDeltaPx(
        rawBounds: Rect,
        safeViewport: Rect,
        breathingMarginPx: Float,
    ): Float {
        if (rawBounds.width <= 1f || rawBounds.height <= 1f) return 0f
        val margin = breathingMarginPx.coerceAtLeast(0f)
        val safeTop = safeViewport.top + margin
        val safeBottom = safeViewport.bottom - margin
        val safeHeight = safeBottom - safeTop
        if (safeHeight <= 1f) return 0f
        val delta = when {
            rawBounds.height >= safeHeight -> rawBounds.top - safeTop
            rawBounds.bottom > safeBottom -> minOf(rawBounds.bottom - safeBottom, rawBounds.top - safeTop)
            rawBounds.top < safeTop -> rawBounds.top - safeTop
            else -> 0f
        }
        return if (abs(delta) < 0.5f) 0f else delta
    }

    /** 展开方向视觉防穿模掩膜：完全收束保持到该进度，随后 smoothstep 释放 */
    const val OVERLAY_CLIP_RELEASE_START = 0.05f
    const val OVERLAY_CLIP_RELEASE_END = 0.22f

    /** 收起方向视觉防穿模掩膜：该进度以下重新收束，0.24f 以上完全释放 */
    const val OVERLAY_CLIP_ENGAGE_START = 0.24f
    const val OVERLAY_CLIP_ENGAGE_END = 0.04f

    /**
     * 飞行容器垂直视觉防穿模掩膜释放进度：
     * - `1f` = 完全不裁切；`0f` = 完全收束到「表头下沿 .. 悬浮底栏上沿」的视觉安全边界；
     * - 展开方向 `p <= 0.05f` 保持收束（卡片从底栏/表头背后滑出，绝不压在清晰 Tab 栏上），
     *   `0.05f -> 0.22f` smoothstep 释放（此时底栏已被景深模糊，视觉自然）；
     * - 收起方向 `p >= 0.24f` 完全释放，`0.24f -> 0.04f` smoothstep 收紧：
     *   静默滚动已完整落位的卡片目标在掩膜内侧，天然零裁切；未落位/超长卡自然滑回底栏背后。
     */
    fun computeOverlayVerticalClipProgress(progress: Float, isClosing: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (!isClosing) {
            when {
                p <= OVERLAY_CLIP_RELEASE_START -> 0f
                p >= OVERLAY_CLIP_RELEASE_END -> 1f
                else -> easeInOutSmooth(
                    (p - OVERLAY_CLIP_RELEASE_START) /
                        (OVERLAY_CLIP_RELEASE_END - OVERLAY_CLIP_RELEASE_START),
                )
            }
        } else {
            when {
                p >= OVERLAY_CLIP_ENGAGE_START -> 1f
                p <= OVERLAY_CLIP_ENGAGE_END -> 0f
                else -> easeInOutSmooth(
                    (p - OVERLAY_CLIP_ENGAGE_END) /
                        (OVERLAY_CLIP_ENGAGE_START - OVERLAY_CLIP_ENGAGE_END),
                )
            }
        }
    }

    // ===== 宽高双轴非对称进度 =====

    /** 展开方向宽度领先量（t=0.35 时宽度进度 ≈ 0.432） */
    const val OPEN_WIDTH_LEAD = 0.09f

    /** 收起方向高度领先量（t=0.5 时高度进度 ≈ 0.61） */
    const val CLOSE_HEIGHT_LEAD = 0.11f

    /**
     * 轴进度领先映射：`t + lead * 4t(1-t)`，两端严格 0/1、全区间单调，
     * 峰值领先量落在 t=0.5（4t(1-t) 的最大值），不会把进度推过 1。
     */
    fun computeAxisLeadProgress(t: Float, lead: Float): Float {
        val p = t.coerceIn(0f, 1f)
        return (p + lead * 4f * p * (1f - p)).coerceIn(0f, 1f)
    }

    /** 轴解耦矩形插值：左右边缘随宽度进度，上下边缘随高度进度，中心 X/Y 自然各随其轴 */
    fun lerpRectAxis(start: Rect, end: Rect, widthProgress: Float, heightProgress: Float): Rect {
        val pw = widthProgress.coerceIn(0f, 1f)
        val ph = heightProgress.coerceIn(0f, 1f)
        return Rect(
            left = lerp(start.left, end.left, pw),
            top = lerp(start.top, end.top, ph),
            right = lerp(start.right, end.right, pw),
            bottom = lerp(start.bottom, end.bottom, ph),
        )
    }

    // ===== 背景景深早糊 / 早清（方向感知 + 反转锚点） =====

    const val DEPTH_OPEN_BLUR_END = 0.48f
    const val DEPTH_CLOSE_CLEAR_START = 0.055f
    const val DEPTH_CLOSE_FULL_START = 0.94f

    fun computeDepthOpenCurve(progress: Float): Float {
        val t = (progress.coerceIn(0f, 1f) / DEPTH_OPEN_BLUR_END).coerceIn(0f, 1f)
        return 1f - (1f - t).pow(2f)
    }

    fun computeDepthCloseCurve(progress: Float): Float {
        val t = ((progress.coerceIn(0f, 1f) - DEPTH_CLOSE_CLEAR_START) /
            (DEPTH_CLOSE_FULL_START - DEPTH_CLOSE_CLEAR_START)).coerceIn(0f, 1f)
        return t.pow(0.95f)
    }

    /**
     * 方向反转连续性锚点归一化：
     * - 展开：从 `anchorDepth` 连续升到 1；`anchorP >= 0.55f` 时 `fOpen(anchorP) == 1f`，
     *   改走镜像平滑分支（`smoothstep(anchorP, anchorP+0.30f, p)`），彻底杜绝 0/0 NaN；
     * - 收起：从 `anchorDepth` 连续降到 0；极早打断（`fClose(anchorP) ~ 0`）时按剩余行程清完。
     */
    fun computeAnchoredDepthProgress(
        progress: Float,
        isClosing: Boolean,
        anchorProgress: Float,
        anchorDepth: Float,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        val aD = anchorDepth.coerceIn(0f, 1f)
        val aP = anchorProgress.coerceIn(0f, 1f)
        return if (!isClosing) {
            val fStart = computeDepthOpenCurve(aP)
            val fNow = computeDepthOpenCurve(p)
            when {
                aP <= 0.001f && aD <= 0.001f -> fNow
                aP <= 0.001f -> (aD + (1f - aD) * fNow).coerceIn(0f, 1f)
                1f - fStart <= 0.001f -> {
                    if (aP >= 0.999f) {
                        1f
                    } else {
                        val endP = minOf(1f, aP + 0.30f)
                        val u = ((p - aP) / (endP - aP)).coerceIn(0f, 1f)
                        (aD + (1f - aD) * easeInOutSmooth(u)).coerceIn(0f, 1f)
                    }
                }
                else -> (aD + (1f - aD) * ((fNow - fStart) / (1f - fStart)).coerceIn(0f, 1f))
                    .coerceIn(0f, 1f)
            }
        } else {
            val fStart = computeDepthCloseCurve(aP)
            val fNow = computeDepthCloseCurve(p)
            when {
                aP <= 0.001f -> 0f
                fStart <= 0.001f -> (aD * easeInOutSmooth((p / aP).coerceIn(0f, 1f))).coerceIn(0f, 1f)
                else -> (aD * (fNow / fStart)).coerceIn(0f, 1f)
            }
        }
    }

    // ===== 详情页底部操作栏独立进退 =====

    const val FOOTER_ENTER_START = 0.32f
    const val FOOTER_ENTER_END = 0.72f
    const val FOOTER_CLOSE_START = 0.48f
    const val FOOTER_CLOSE_END = 0.92f
    const val FOOTER_BACK_FADE_END = 0.60f
    const val FOOTER_BACK_MIN_ALPHA = 0.25f

    /**
     * 底栏入场：`0.32 -> 0.72` 平滑淡入；
     * 侧滑跟手：`pBack 0 -> 0.60` 渐隐至 0.25f 保留实体感；
     * 松手提交 / 普通收起：`0.92 -> 0.48` 随主内容柔和退净。
     */
    fun computeFooterProgress(
        progress: Float,
        predictiveProgress: Float,
        isPredictiveCommitClosing: Boolean = false,
        isClosing: Boolean = false,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        val close = easeInOutSmooth(inverseLerp(FOOTER_CLOSE_START, FOOTER_CLOSE_END, p))
        if (isPredictiveCommitClosing) {
            return (FOOTER_BACK_MIN_ALPHA * close).coerceIn(0f, 1f)
        }
        val open = easeInOutSmooth(inverseLerp(FOOTER_ENTER_START, FOOTER_ENTER_END, p))
        val base = if (isClosing) close else open
        val back = predictiveProgress.coerceIn(0f, 1f)
        val backFade = easeInOutSmooth((back / FOOTER_BACK_FADE_END).coerceIn(0f, 1f))
        val backFactor = 1f - (1f - FOOTER_BACK_MIN_ALPHA) * backFade
        return (base * backFactor).coerceIn(0f, 1f)
    }

    // ===== 飞行中段轮廓线与浅色微投影 =====

    const val FLIGHT_RIM_PEAK_ALPHA = 0.10f
    const val LIGHT_FLIGHT_RIM_PEAK_ALPHA = 0.06f
    const val LIGHT_FLIGHT_SHADOW_PEAK_ALPHA = 0.08f

    /**
     * 深色飞行描边透明度：`p ∈ [0.10, 0.90]` 中段峰值 0.10，两端平滑归零；
     * 预测性侧滑缩窗期（p 恒为 1）用 `pBack` 补一条轮廓，避免黑底浮窗丢失受光边缘。
     */
    fun computeFlightRimAlpha(progress: Float, predictiveProgress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val back = predictiveProgress.coerceIn(0f, 1f)
        val rampIn = easeInOutSmooth(((p - 0.10f) / 0.40f).coerceIn(0f, 1f))
        val rampOut = 1f - easeInOutSmooth(((p - 0.50f) / 0.40f).coerceIn(0f, 1f))
        val base = FLIGHT_RIM_PEAK_ALPHA * rampIn * rampOut
        val backBoost = FLIGHT_RIM_PEAK_ALPHA * easeInOutSmooth(((back - 0.02f) / 0.18f).coerceIn(0f, 1f))
        return maxOf(base, backBoost).coerceIn(0f, FLIGHT_RIM_PEAK_ALPHA)
    }

    /** 归一化飞行边缘强调强度（`0f..1f`）：在 `p=0` 与 `p=1 && pBack=0` 时严格归零 */
    fun computeFlightRimStrength(progress: Float, predictiveProgress: Float): Float =
        (computeFlightRimAlpha(progress, predictiveProgress) / FLIGHT_RIM_PEAK_ALPHA).coerceIn(0f, 1f)

    /** 浅色模式极细内缩轮廓线透明度（峰值 `0.06f`） */
    fun computeLightFlightRimAlpha(progress: Float, predictiveProgress: Float): Float =
        LIGHT_FLIGHT_RIM_PEAK_ALPHA * computeFlightRimStrength(progress, predictiveProgress)

    /** 浅色模式柔和环境投影总透明度（峰值 `0.08f`） */
    fun computeLightFlightShadowAlpha(progress: Float, predictiveProgress: Float): Float =
        LIGHT_FLIGHT_SHADOW_PEAK_ALPHA * computeFlightRimStrength(progress, predictiveProgress)

    /**
     * 预测性返回提交初速换算：
     * 手势正向推进时 `predictiveVelocity > 0`，需取反并乘以 `0.6f` 收敛至 `[-4.5f, 0f]`，
     * 既延续跟手滑行节奏，又避免 `ELEGANT` 档快甩松手时砸回源槽过猛；回拉或停稳时归 `0f`。
     */
    fun computePredictiveReleaseVelocity(predictiveVelocityPerSec: Float): Float {
        if (predictiveVelocityPerSec <= 0f) return 0f
        return (-predictiveVelocityPerSec * 0.6f).coerceIn(-4.5f, 0f)
    }

    /**
     * 预测性拖拽实时悬窗矩形（拖拽绘制帧与松手提交回退计算共用同一纯函数，保证 < 0.5px 零跳变）：
     * - 满屏侧滑（`flightProgress >= 0.99f`）：直接返回 2D 缩窗 `backRect`；
     * - 展开半途侧滑（`flightProgress < 0.99f` 且 `dragStartRect != null`）：按双轴领先公式从 `dragStartRect` 混合至 `backRect`。
     */
    fun computePredictiveDragRect(
        predictiveProgress: Float,
        swipeEdge: Int,
        touchYDeltaPx: Float,
        rootWidthPx: Float,
        rootHeightPx: Float,
        flightBoundsProgress: Float,
        openingAxisProgress: Float,
        dragStartRect: Rect?,
    ): Rect {
        val backRect = computePredictiveBackRect(
            progress = predictiveProgress,
            swipeEdge = swipeEdge,
            touchYDeltaPx = touchYDeltaPx,
            rootWidthPx = rootWidthPx,
            rootHeightPx = rootHeightPx,
        )
        val validDragStart = dragStartRect != null &&
            dragStartRect.width > 1f &&
            dragStartRect.height > 1f
        return if (
            predictiveProgress <= 0.001f ||
            flightBoundsProgress >= 0.98f ||
            !validDragStart
        ) {
            backRect
        } else {
            lerpRectAxis(
                start = dragStartRect,
                end = backRect,
                widthProgress = computeAxisLeadProgress(openingAxisProgress, OPEN_WIDTH_LEAD),
                heightProgress = openingAxisProgress,
            )
        }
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
        bottomInsetPx: Float = 0f,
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
            // 统一在此处扣减底栏外阴影安全距，采集端只上报纯净 bar top，严禁两处重复扣减
            val safeTop = (bottomOccludingTopPx - bottomInsetPx).coerceAtLeast(0f)
            bottom = minOf(bottom, safeTop)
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

    /** 底层实时高斯模糊半径（按 `0.25.dp` 量化步进，静止态严格归 `0f` 以释放 RenderEffect） */
    fun computeDepthBlurDp(effectiveProgress: Float): Float {
        val p = effectiveProgress.coerceIn(0f, 1f)
        if (p <= 0.005f) return 0f
        val raw = p * DEPTH_MAX_BLUR_DP
        return (raw * 4f).roundToInt() / 4f
    }

    /** 底层浅/深色自适应压暗遮罩透明度 */
    fun computeDepthScrimAlpha(effectiveProgress: Float, isDark: Boolean): Float {
        val p = effectiveProgress.coerceIn(0f, 1f)
        val maxAlpha = if (isDark) DEPTH_SCRIM_ALPHA_DARK else DEPTH_SCRIM_ALPHA_LIGHT
        return p * maxAlpha
    }

    /** 容器落地阴影强度：`0.04 -> 0.22` 平滑归零，避免源按钮外圈灰晕。 */
    fun computeLandingShadowFade(progress: Float): Float =
        easeInOutSmooth(inverseLerp(0.04f, 0.22f, progress.coerceIn(0f, 1f)))

    /**
     * 普通返回 / 快速侧滑提交的景深锚点：
     * 静止全屏态必须从 1f 起步；只有已经跟手减轻过模糊的预测性提交才继承当前 effectiveDepth。
     */
    fun computeCloseDepthAnchor(
        progress: Float,
        predictiveProgress: Float,
        currentEffectiveDepth: Float,
        blurEnabled: Boolean,
    ): Float {
        if (!blurEnabled) return 0f
        return if (progress >= 0.999f && predictiveProgress <= 0.001f) {
            1f
        } else {
            currentEffectiveDepth.coerceIn(0f, 1f)
        }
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

    /**
     * 几何（对数）比例映射（含高缩放比轴收敛补偿）：
     * - `scaleFactor <= 2.34` 时指数约 `0.96`；
     * - 课表卡高度（`~5x–7x`）与设置单行 / `+ 添加课程` 胶囊高度（`16x–20x`）平滑提升至最高 `+0.32`，
     *   在收起低进度段更快压实高度，消除设置单行与课表卡的下方空底尾巴；
     * - 端点 `p=0/1` 严格精确，全区间单调连续。
     */
    fun computeGeometricAxisProgress(srcSize: Float, dstSize: Float, p: Float): Float {
        val clampedP = p.coerceIn(0f, 1f)
        if (clampedP <= 0f) return 0f
        if (clampedP >= 1f) return 1f
        if (srcSize <= 1f || dstSize <= 1f || abs(dstSize - srcSize) < 1f) {
            return clampedP
        }
        val ratio = (dstSize / srcSize).coerceAtLeast(0.01f)
        val scaleFactor = maxOf(srcSize, dstSize) / minOf(srcSize, dstSize)
        val ratioBoost = ((ln(scaleFactor.coerceAtLeast(1f)) - 0.85f) / 2.2f)
            .coerceIn(0f, 1f) * 0.32f
        val pShape = clampedP.pow(0.96f + ratioBoost)
        val currentSize = srcSize * ratio.pow(pShape)
        return ((currentSize - srcSize) / (dstSize - srcSize)).coerceIn(0f, 1f)
    }

    /**
     * 容器外框几何分轴插值：0 严格 sourceRect，1 严格 fullScreenRect。
     * 宽/高分别用对数比例反推进度，末端自动贴合源控件真实宽高比。
     */
    fun computeContainerRect(sourceRect: Rect, fullScreenRect: Rect, progress: Float): Rect {
        val px = computeGeometricAxisProgress(sourceRect.width, fullScreenRect.width, progress)
        val py = computeGeometricAxisProgress(sourceRect.height, fullScreenRect.height, progress)
        return Rect(
            left = lerp(sourceRect.left, fullScreenRect.left, px),
            top = lerp(sourceRect.top, fullScreenRect.top, py),
            right = lerp(sourceRect.right, fullScreenRect.right, px),
            bottom = lerp(sourceRect.bottom, fullScreenRect.bottom, py),
        )
    }

    /**
     * 尺寸比例自适应容器圆角插值：
     * - 圆形 / 全胶囊源（`sourceCornerDp >= min(srcW, srcH) * 0.42f`）：以当前短边一半 `halfMinorDp`
     *   为源端基准，按 `p.pow(1.65f)` 向 `screenCornerDp` 平滑过渡，消除中段变圆角正方形；
     * - 矩形卡片 / 列表项：由当前短边生长进度 `minorP`（65%）与 `p.pow(0.92f)`（35%）混合驱动，
     *   并施加上限 `min(curW, curH) * max(srcRatio + 0.04f, 0.24f)`（满屏端自然放开至 `screenCornerDp`），
     *   根治窄竖课表卡中段香肠畸变与落地圆角硬切。
     */
    fun computeContainerCornerRadiusDp(
        sourceCornerDp: Float,
        screenCornerDp: Float,
        progress: Float,
        sourceRect: Rect,
        targetRect: Rect,
        currentRect: Rect,
        density: Float = 1f,
    ): Float {
        val clampedP = progress.coerceIn(0f, 1f)
        val invDensity = 1f / density.coerceAtLeast(0.01f)
        val srcMinor = minOf(sourceRect.width, sourceRect.height) * invDensity
        val dstMinor = minOf(targetRect.width, targetRect.height) * invDensity
        val curMinor = (minOf(currentRect.width, currentRect.height) * invDensity).coerceAtLeast(0f)
        val safeSrcMinor = srcMinor.coerceAtLeast(1f)

        val isPillOrCircleSource = sourceCornerDp >= safeSrcMinor * 0.42f
        if (isPillOrCircleSource) {
            val halfMinorDp = curMinor / 2f
            val t = clampedP.pow(1.65f)
            return (halfMinorDp + (screenCornerDp - halfMinorDp) * t)
                .coerceIn(0f, halfMinorDp)
        }

        val minorSpan = (dstMinor.coerceAtLeast(1f) - safeSrcMinor).coerceAtLeast(1f)
        val minorP = ((curMinor - safeSrcMinor) / minorSpan).coerceIn(0f, 1f)
        val cornerProgress = (0.65f * minorP + 0.35f * clampedP.pow(0.92f)).coerceIn(0f, 1f)
        val rawCorner = lerp(sourceCornerDp, screenCornerDp, cornerProgress) +
            sin(minorP * PI.toFloat()) * 2.5f
        val srcRatio = (sourceCornerDp / safeSrcMinor).coerceIn(0.08f, 0.32f)
        val proportionalCap = curMinor * maxOf(srcRatio + 0.04f, 0.24f)
        val fullScreenRelease = lerp(0f, screenCornerDp, easeInOutSmooth(inverseLerp(0.75f, 1f, clampedP)))
        val effectiveCap = maxOf(proportionalCap, fullScreenRelease)
        return rawCorner.coerceAtMost(effectiveCap).coerceAtLeast(0f)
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
