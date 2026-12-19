package app.cadence.android.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import kotlinx.coroutines.Job
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Linen Cobalt 无界渐隐底部悬浮导航栏（[LinenFloatingTabBar]）及纯数学计算核（[FloatingTabBarMath]）：
 * - 同包拆自 `LinenCobaltComponents.kt`，保持所有调用方零导入变更；
 * - 选中项路线 B 极简深墨/暗浮层胶囊 + 实心图标与标签，未选中仅图标，支持越界 `tanh` 橡皮筋拖拽。
 */

@Immutable
data class LinenTabItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    /** 落定微表情的旋转起始幅度（如设置齿轮传 `32f` → 从 -24° 柔和转回 0°），默认 `0f` 不旋转 */
    val rotateDegreesOnSelect: Float = 0f,
    /** 图标光学尺寸校正（默认 1f；用于平衡不同轮廓/描边的视觉包围盒） */
    val iconScale: Float = 1f,
)

/** 单一连续进度源解析出的单个槽位几何（px，相对内轨左缘）。 */
internal data class TabSlotGeometry(
    val index: Int,
    val expansionWeight: Float,
    val expandProgress: Float,
    val leftPx: Float,
    val widthPx: Float,
    val centerPx: Float,
)

/** 单一连续进度源同步解析出的整套 Tab 栏几何：槽位宽度/位置与选中胶囊边界同源派生。 */
internal data class TabBarGeometry(
    val progress: Float,
    val slots: List<TabSlotGeometry>,
    val pillLeftPx: Float,
    val pillRightPx: Float,
    val pillCenterPx: Float,
    val pillWidthPx: Float,
    /** 过渡中点呼吸系数：整页静止 0，相邻页正中 1（用于中点拉伸克制与宽度收缩）。 */
    val breathFactor: Float,
    val totalWidthPx: Float,
)

/**
 * 悬浮 Tab 栏纯数学计算核（单一相邻 progress 数据源，保证每帧总宽恒等、
 * 槽位宽度与胶囊几何像素级同步、无残字裁切与零漂移拖拽映射）。
 */
internal object FloatingTabBarMath {
    /** 文字延迟渐显阈值：低于 76% 时文字完全不可见，96% 达到全不透明 */
    const val LABEL_REVEAL_THRESHOLD = 0.76f
    private const val LABEL_FULL_ALPHA_WEIGHT = 0.96f
    private const val LABEL_REVEAL_SPAN = LABEL_FULL_ALPHA_WEIGHT - LABEL_REVEAL_THRESHOLD

    /** 液态胶囊速度拉伸上限（10%–11%） */
    const val MAX_STRETCH = 0.11f
    /** 每 dp/s 的速度拉伸系数：333/556dp/s 分别为 6%/10%，约 611dp/s 达到 11% 上限 */
    const val STRETCH_PER_DP_PER_SEC = 0.00018f
    /** 胶囊边缘裁切标签的柔化距离（px 由调用方按 6dp 折算） */
    const val LABEL_COVERAGE_FADE_DP = 6f

    /** 面积守恒弹性插值：两端导数为 0，槽宽过渡柔和且不会产生总宽抖动 */
    fun smoothStep(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** 模式 A（拖拽 / 相邻切页）下第 [index] 项的展开权重 w[i] ∈ [0, 1] */
    fun adjacentExpansion(progress: Float, index: Int): Float {
        return (1f - abs(progress - index.toFloat())).coerceIn(0f, 1f)
    }

    /** 模式 B（非相邻跨页直跳 0 ↔ 2）下第 [index] 项的展开权重，中间项恒为 0f */
    fun jumpExpansion(
        jumpProgress: Float,
        fromIndex: Int,
        toIndex: Int,
        index: Int,
    ): Float {
        val t = jumpProgress.coerceIn(0f, 1f)
        return when (index) {
            fromIndex -> 1f - t
            toIndex -> t
            else -> 0f
        }
    }

    /** 当前相邻进度下所有槽位的最大权重（用于胶囊呼吸闸门） */
    fun maxAdjacentWeight(progress: Float, count: Int): Float {
        var maxWeight = 0f
        for (i in 0 until count) {
            maxWeight = max(maxWeight, adjacentExpansion(progress, i))
        }
        return maxWeight
    }

    /** 直跳进度下的最大权重（from/to 两端） */
    fun maxJumpWeight(jumpProgress: Float): Float {
        val t = jumpProgress.coerceIn(0f, 1f)
        return max(t, 1f - t)
    }

    /** 任意展开权重对应的实时槽宽：w[i] = lerp(compact, expanded, smoothStep(weight)) */
    fun slotWidth(
        expansion: Float,
        unselectedWidthPx: Float,
        selectedWidthPx: Float,
    ): Float = unselectedWidthPx +
        (selectedWidthPx - unselectedWidthPx) * smoothStep(expansion)

    /** 静止态第 [index] 个槽位的图标/胶囊中心（选中槽宽 expanded、其余 compact） */
    fun restCenter(
        index: Int,
        selectedWidthPx: Float,
        unselectedWidthPx: Float,
    ): Float = selectedWidthPx / 2f + index * unselectedWidthPx

    /** 模式 A 液态胶囊中心：进度在相邻静止中心之间连续插值 */
    fun adjacentPillCenter(
        progress: Float,
        selectedWidthPx: Float,
        unselectedWidthPx: Float,
    ): Float = restCenter(0, selectedWidthPx, unselectedWidthPx) + progress * unselectedWidthPx

    /** 模式 B 液态胶囊中心：从/到静止中心之间连续插值，中间项不参与几何膨胀 */
    fun jumpPillCenter(
        jumpProgress: Float,
        fromIndex: Int,
        toIndex: Int,
        selectedWidthPx: Float,
        unselectedWidthPx: Float,
    ): Float = lerp(
        restCenter(fromIndex, selectedWidthPx, unselectedWidthPx),
        restCenter(toIndex, selectedWidthPx, unselectedWidthPx),
        smoothStep(jumpProgress),
    )

    /** 模式 A 底层指示胶囊左偏移（保留旧 API 供测试与外部调用） */
    fun adjacentPillOffsetX(
        progress: Float,
        unselectedWidthPx: Float,
        maxIndex: Int,
    ): Float = progress.coerceIn(0f, maxIndex.toFloat()) * unselectedWidthPx

    /** 模式 B 底层指示胶囊左偏移（保留旧 API 供测试与外部调用） */
    fun jumpPillOffsetX(
        jumpProgress: Float,
        fromIndex: Int,
        toIndex: Int,
        unselectedWidthPx: Float,
    ): Float = lerp(
        fromIndex * unselectedWidthPx,
        toIndex * unselectedWidthPx,
        smoothStep(jumpProgress.coerceIn(0f, 1f)),
    )

    /** 文字延迟阈值透明度曲线（weight <= 0.76 严格为 0，至 0.96 平滑到达 1） */
    fun labelAlpha(expansion: Float): Float {
        val raw = ((expansion - LABEL_REVEAL_THRESHOLD) / LABEL_REVEAL_SPAN).coerceIn(0f, 1f)
        return smoothStep(raw)
    }

    /**
     * 标签被液态胶囊完整包住时才允许出现；接近胶囊边缘时按 [fadePx] 柔化，
     * 杜绝「半截字」与硬裁切。
     */
    fun labelCoverage(
        labelLeft: Float,
        labelRight: Float,
        pillLeft: Float,
        pillRight: Float,
        fadePx: Float,
    ): Float {
        if (fadePx <= 0f) {
            return if (labelLeft >= pillLeft && labelRight <= pillRight) 1f else 0f
        }
        val left = ((labelLeft - pillLeft) / fadePx).coerceIn(0f, 1f)
        val right = ((pillRight - labelRight) / fadePx).coerceIn(0f, 1f)
        return min(left, right)
    }

    /** 文字展开曲线起始阈值：expandProgress < 0.55 时文字占位与透明度均为 0 */
    const val LABEL_EXPAND_START = 0.55f
    private const val LABEL_EXPAND_SPAN = 0.45f

    /** 展开比例后半段文字显现曲线：((expandProgress - 0.55) / 0.45).coerceIn(0f, 1f) */
    fun labelRevealProgress(expandProgress: Float): Float =
        ((expandProgress.coerceIn(0f, 1f) - LABEL_EXPAND_START) / LABEL_EXPAND_SPAN).coerceIn(0f, 1f)

    /**
     * 从单一连续进度 [progress] 同步解析三个槽位宽度/位置与选中胶囊几何：
     * - 槽位宽度：`unselected + (selected - unselected) * smoothStep(expansion)`；
     * - 选中胶囊在相邻整页间呼吸收缩：`t = smoothStep(frac)`，
     *   `breath = 4 * t * (1 - t)`（整页处 0 且导数 0，中点处 1 且导数 0，C¹ 连续），
     *   `pillWidth = lerp(selectedWidth, compactPillWidth, breath)`；
     * - 胶囊中心在相邻整页静止中心间按同一 `t` 插值；
     * - 任意进度下所有槽位宽度总和恒为 `selected + (count - 1) * unselected`，无重叠 / 缝隙，
     *   且胶囊边界严格落在 `[0, totalWidth]` 内、静止整页与选中槽位左右边界完全重合。
     */
    fun computeGeometry(
        progress: Float,
        count: Int,
        unselectedWidthPx: Float,
        selectedWidthPx: Float,
        compactPillWidthPx: Float,
    ): TabBarGeometry {
        val safeCount = count.coerceAtLeast(1)
        val maxIndex = (safeCount - 1).toFloat()
        val clamped = progress.coerceIn(0f, maxIndex)
        val delta = selectedWidthPx - unselectedWidthPx
        val slots = ArrayList<TabSlotGeometry>(safeCount)
        var cursor = 0f
        for (i in 0 until safeCount) {
            val weight = if (safeCount == 1) 1f else (1f - abs(clamped - i)).coerceIn(0f, 1f)
            val expand = smoothStep(weight)
            val width = (unselectedWidthPx + delta * expand).coerceAtLeast(0f)
            slots.add(
                TabSlotGeometry(
                    index = i,
                    expansionWeight = weight,
                    expandProgress = expand,
                    leftPx = cursor,
                    widthPx = width,
                    centerPx = cursor + width / 2f,
                ),
            )
            cursor += width
        }
        val totalWidth = cursor
        val lowerIndex = floor(clamped).toInt().coerceIn(0, safeCount - 1)
        val upperIndex = (lowerIndex + 1).coerceAtMost(safeCount - 1)
        val frac = (clamped - lowerIndex).coerceIn(0f, 1f)
        val t = smoothStep(frac)
        val breath = 4f * t * (1f - t)
        val compact = compactPillWidthPx.coerceIn(0f, selectedWidthPx.coerceAtLeast(0f))
        val pillWidth = lerp(selectedWidthPx.coerceAtLeast(0f), compact, breath)
        val lowerCenter = lowerIndex * unselectedWidthPx + selectedWidthPx / 2f
        val upperCenter = upperIndex * unselectedWidthPx + selectedWidthPx / 2f
        val rawCenter = lerp(lowerCenter, upperCenter, t)
        val half = pillWidth / 2f
        val center = rawCenter.coerceIn(half, (totalWidth - half).coerceAtLeast(half))
        val pillLeft = center - half
        return TabBarGeometry(
            progress = clamped,
            slots = slots,
            pillLeftPx = pillLeft,
            pillRightPx = center + half,
            pillCenterPx = center,
            pillWidthPx = pillWidth,
            breathFactor = breath,
            totalWidthPx = totalWidth,
        )
    }

    /** 图标真实包围盒与胶囊实时区间的水平重叠比例（0f..1f）。 */
    fun iconOverlapRatio(
        iconCenterX: Float,
        iconHalfWidthPx: Float,
        pillLeftPx: Float,
        pillRightPx: Float,
    ): Float {
        val half = iconHalfWidthPx.coerceAtLeast(0f)
        val iconLeft = iconCenterX - half
        val iconRight = iconCenterX + half
        val width = iconRight - iconLeft
        if (width <= 0f || pillRightPx <= pillLeftPx) return 0f
        val overlap = min(iconRight, pillRightPx) - max(iconLeft, pillLeftPx)
        if (overlap <= 0f) return 0f
        return (overlap / width).coerceIn(0f, 1f)
    }

    /** 绝对坐标拖拽进度映射（保留旧 API 供测试与外部调用） */
    fun computeDragProgress(
        touchXInTrackPx: Float,
        selectedWidthPx: Float,
        unselectedWidthPx: Float,
        maxIndex: Int,
    ): Float {
        if (maxIndex <= 0 || unselectedWidthPx <= 0f) return 0f
        return ((touchXInTrackPx - selectedWidthPx / 2f) / unselectedWidthPx)
            .coerceIn(0f, maxIndex.toFloat())
    }

    /** 拖拽越界渐近上限（槽位）：tanh 橡皮筋最多越界 0.35 格 */
    const val DRAG_MAX_OVERSCROLL_SLOTS = 0.35f

    /**
     * 手指相对位移映射：从拖拽起始视觉进度出发 1:1 跟手，
     * 越过 [0, maxIndex] 后按 tanh 渐近曲线做橡皮筋抵抗，绝不产生按下即跳位。
     */
    fun dragProgressFromDelta(
        startProgress: Float,
        deltaXPx: Float,
        unselectedWidthPx: Float,
        maxIndex: Int,
    ): Float {
        if (maxIndex <= 0 || unselectedWidthPx <= 0f) return 0f
        val raw = startProgress + deltaXPx / unselectedWidthPx
        return rubberBand(raw, 0f, maxIndex.toFloat(), DRAG_MAX_OVERSCROLL_SLOTS)
    }

    /** tanh 渐近橡皮筋：越界位移平滑收敛到 [maxOverscroll]，边界导数为 0、无硬折点 */
    fun rubberBand(
        value: Float,
        minValue: Float,
        maxValue: Float,
        maxOverscroll: Float = DRAG_MAX_OVERSCROLL_SLOTS,
    ): Float {
        val limit = maxOverscroll.coerceAtLeast(0f)
        if (limit <= 0f) return value.coerceIn(minValue, maxValue)
        return when {
            value < minValue -> minValue - limit * tanh(((minValue - value) / limit).toDouble()).toFloat()
            value > maxValue -> maxValue + limit * tanh(((value - maxValue) / limit).toDouble()).toFloat()
            else -> value
        }
    }

    /** 过渡中段收缩目标：114dp → 88dp（保持胶囊中心与高度不变） */
    const val MID_TRANSIT_WIDTH_RATIO = 88f / 114f

    /** 以当前最大槽位权重为呼吸闸门：满权重 1f → 中段 0.5f 时收至 88/114 */
    fun capsuleBreathFactor(maxWeight: Float): Float {
        val transit = ((1f - maxWeight.coerceIn(0f, 1f)) / 0.5f).coerceIn(0f, 1f)
        return lerp(1f, MID_TRANSIT_WIDTH_RATIO, smoothStep(transit))
    }

    /** 速度驱动的液态横向拉伸：1f → 1.11f */
    fun capsuleStretch(velocityDpPerSec: Float): Float =
        1f + (abs(velocityDpPerSec) * STRETCH_PER_DP_PER_SEC).coerceAtMost(MAX_STRETCH)

    /** 面积守恒的纵向微压扁：1 / sqrt(stretchX) */
    fun capsuleSquish(stretchX: Float): Float =
        1f / sqrt(stretchX.coerceAtLeast(0.01f))

    /** 松手速度感知吸附：超过 ±flingThresholdPxPerSec 向滑动方向进一档，否则吸附至最近整数 */
    fun resolveDragTargetIndex(
        dragProgress: Float,
        velocityXPxPerSec: Float,
        flingThresholdPxPerSec: Float,
        maxIndex: Int,
    ): Int {
        if (maxIndex <= 0) return 0
        val p = dragProgress.coerceIn(0f, maxIndex.toFloat())
        val target = when {
            velocityXPxPerSec > flingThresholdPxPerSec -> ceil(p - 0.12f).toInt()
            velocityXPxPerSec < -flingThresholdPxPerSec -> floor(p + 0.12f).toInt()
            else -> p.roundToInt()
        }
        return target.coerceIn(0, maxIndex)
    }

    /** 基于当前各槽位真实展开权重解析点击命中的 Tab 索引 */
    fun resolveTapIndex(
        touchXInTrackPx: Float,
        expansions: FloatArray,
        unselectedWidthPx: Float,
        selectedWidthPx: Float,
    ): Int {
        var cursor = 0f
        for (i in expansions.indices) {
            cursor += slotWidth(expansions[i], unselectedWidthPx, selectedWidthPx)
            if (touchXInTrackPx <= cursor) return i
        }
        return (expansions.size - 1).coerceAtLeast(0)
    }
}

/**
 * 底部渐隐遮罩（不可点击、不拦截触摸）：
 * - 120dp 高度内使用多段缓动停靠点从 Transparent 平滑压暗至页面背景色 95%（玻璃开启）～100%（纯色回退），
 *   让课表色块与设置页右侧绿色开关在进入悬浮底栏区域前更柔和地融入纸面；
 * - 导航栏底部安全条带保持 95%–100% 纸色收口；
 * - 关闭模糊、低版本或系统移除动画时使用更早到达不透明的纸色渐隐墙。
 */
@Composable
fun LinenBottomDockScrim(
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val glassActive = LocalGlassBlurEnabled.current &&
        !reducedMotion &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scrimBrush = remember(colors.paper, glassActive) {
        if (glassActive) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to colors.paper.copy(alpha = 0f),
                    0.22f to colors.paper.copy(alpha = 0.08f),
                    0.46f to colors.paper.copy(alpha = 0.34f),
                    0.72f to colors.paper.copy(alpha = 0.72f),
                    0.90f to colors.paper.copy(alpha = 0.92f),
                    1.00f to colors.paper.copy(alpha = 0.95f),
                ),
            )
        } else {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to colors.paper.copy(alpha = 0f),
                    0.24f to colors.paper.copy(alpha = 0.42f),
                    0.52f to colors.paper.copy(alpha = 0.90f),
                    0.68f to colors.paper,
                    1.00f to colors.paper,
                ),
            )
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(LinenCobaltSpacing.floatingDockScrimHeight)
                .background(scrimBrush),
        )
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (glassActive) colors.paper.copy(alpha = 0.95f) else colors.paper)
                .navigationBarsPadding(),
        )
    }
}

/**
 * 带悬浮底栏的一级页面滚动区底部留白（今日 / 课表 / 设置统一入口）。
 */
@Composable
fun LinenBottomDockContentSpacer(modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier
            .navigationBarsPadding()
            .height(LinenCobaltSpacing.bottomScrollClearance),
    )
}

private const val DOCK_MAX_HORIZONTAL_SHIFT_DP = 7f
private const val DOCK_MAX_VERTICAL_FOLLOW_DP = 3.5f
private const val DOCK_VERTICAL_DAMPING_DP = 48f
private const val DOCK_MAX_HORIZONTAL_STRETCH = 0.022f
private const val DOCK_RELEASE_DAMPING = 0.62f
private const val DOCK_RELEASE_BASE_RESPONSE = 0.26f

/**
 * 极简深墨锚点悬浮 Tab 栏（路线 B：单一连续几何源 + 重叠着色 + 恒定总宽槽位数学模型）：
 * - 外层统一悬浮玻璃底托（模糊开启走 `FLOATING_DOCK`，关闭走 `0.94–0.97` 高不透明主题表面 + 主题色温描边 + 克制阴影），
 *   内边距统一 `4dp`、总高 `56dp`（内胶囊 `48dp` 严格同心圆角）；
 * - 固定几何：`compact = 54dp`、`expanded = 90dp`、内边距 `4dp`；任意 progress 下槽宽总和恒定；
 * - 浅色选中胶囊为带主题色温的深墨色（`#221D2E / #1B2330 / #1A382D` 系），深色为克制主题微染暗浮层（杜绝大面积亮白块）；
 * - Layer 1 仅绘制未选中线框图标；Layer 2 绘制抬升选中胶囊；Layer 3 用同一胶囊路径裁剪实心图标与标签，
 *   胶囊内部绝不会残留深灰线框或半透明灰字；
 * - 单一 `Animatable<Float>` 驱动 progress，速度拉伸、纵向压扁、按压缩放、图标落定微表情全部在
 *   Layout / Draw / graphicsLayer 阶段读取，动画全程零重组；
 * - 三档速度弹簧：迅捷 / 丝滑（默认） / 优雅；系统移除动画直接 snap；
 * - 拖拽 1:1 跟手 + 边缘 0.25x 橡皮筋 + VelocityTracker 弹簧续飞 + 跨中线轻触感；
 * - 跨两格点击使用 jump 进度快速掠过中间项，仅点亮中间图标、抑制其文字展开。
 */
@Composable
fun LinenFloatingTabBar(
    items: List<LinenTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onSelectWithSource: ((targetIndex: Int, fromDragRelease: Boolean) -> Unit)? = null,
    onDragTabChanged: ((Int) -> Unit)? = null,
    onDragProgressChanged: ((Float) -> Unit)? = null,
    onDragStateChanged: ((Boolean) -> Unit)? = null,
    swipePositionProvider: (() -> Float)? = null,
    isSwipeActive: Boolean = false,
    barWidth: Dp? = null,
    showBottomScrim: Boolean = true,
    onBarTopPositioned: ((Float) -> Unit)? = null,
) {
    if (items.isEmpty()) return

    val count = items.size
    val maxIndex = (count - 1).coerceAtLeast(0)
    val clampedSelected = selectedIndex.coerceIn(0, maxIndex)
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val effectiveMotionSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val motionOff = reducedMotion

    // 统一 CadenceMotion：胶囊落位 Compact、按压/落定微表情 Micro
    val barSpring: SpringSpec<Float> = remember(effectiveMotionSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Compact, effectiveMotionSpeed)
    }
    val pressSpring: SpringSpec<Float> = remember(effectiveMotionSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, effectiveMotionSpeed)
    }
    val delightSpring: SpringSpec<Float> = remember(effectiveMotionSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, effectiveMotionSpeed)
    }
    val delightPeakSpring: SpringSpec<Float> = remember(effectiveMotionSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, effectiveMotionSpeed)
    }

    // 固定几何常数：总内轨宽恒等于 selected + (count - 1) * unselected
    // 路线 B 极简深墨：56dp 外壳 + 4dp 内边距 = 48dp 同心选中胶囊；选中宽 90dp（左右留白约 17–18dp），未选中 54dp（≥48dp 热区）
    // 过渡中点呼吸收缩至 52dp（>48dp 胶囊高度，清晰收在两枚 21dp 图标之间）
    val defaultSelectedDp = 90.dp
    val defaultUnselectedDp = 54.dp
    val compactPillDp = 52.dp
    val innerPadDp = 4.dp
    val defaultInnerWidthDp = defaultSelectedDp + defaultUnselectedDp * (count - 1)
    val innerWidthDp = barWidth?.let { (it - innerPadDp * 2).coerceAtLeast(180.dp) } ?: defaultInnerWidthDp
    val outerWidthDp = innerWidthDp + innerPadDp * 2

    val innerPadPx = with(density) { innerPadDp.toPx() }
    val totalInnerWidthPx = with(density) { innerWidthDp.toPx() }
    val widthScale = (totalInnerWidthPx / with(density) { defaultInnerWidthDp.toPx() }).coerceAtLeast(0.5f)
    val selectedWidthPx = with(density) { defaultSelectedDp.toPx() } * widthScale
    val compactPillWidthPx = with(density) { compactPillDp.toPx() } * widthScale
    val unselectedWidthPx = if (count > 1) {
        ((totalInnerWidthPx - selectedWidthPx) / (count - 1)).coerceAtLeast(1f)
    } else {
        totalInnerWidthPx
    }

    val iconBoxDp = 21.dp
    val iconBoxPx = with(density) { iconBoxDp.toPx() }
    val iconLabelGapPx = with(density) { 6.dp.toPx() }
    val labelCoverageFadePx = with(density) { FloatingTabBarMath.LABEL_COVERAGE_FADE_DP.dp.toPx() }
    val flingThresholdPxPerSec = with(density) { 400.dp.toPx() }
    val tapVerticalTolerancePx = with(density) { 24.dp.toPx() }
    val tapHorizontalTolerancePx = with(density) { 8.dp.toPx() }

    val currentOnBarTopPositioned by rememberUpdatedState(onBarTopPositioned)
    val latestSelected by rememberUpdatedState(clampedSelected)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnSelectWithSource by rememberUpdatedState(onSelectWithSource)
    val latestOnDragTabChanged by rememberUpdatedState(onDragTabChanged)
    val latestOnDragProgressChanged by rememberUpdatedState(onDragProgressChanged)
    val latestOnDragStateChanged by rememberUpdatedState(onDragStateChanged)
    val latestHaptics by rememberUpdatedState(haptics)
    val latestSwipeProvider by rememberUpdatedState(swipePositionProvider)
    val latestSwipeActive by rememberUpdatedState(isSwipeActive)
    val latestMotionOff by rememberUpdatedState(motionOff)
    val latestBarSpring by rememberUpdatedState(barSpring)
    val latestPressSpring by rememberUpdatedState(pressSpring)
    val latestDelightSpring by rememberUpdatedState(delightSpring)
    val latestDelightPeakSpring by rememberUpdatedState(delightPeakSpring)

    val dockShiftReleaseSpring = remember(effectiveMotionSpeed) {
        spring<Offset>(
            dampingRatio = DOCK_RELEASE_DAMPING,
            stiffness = CadenceMotion.responseToStiffness(
                CadenceMotion.effectiveResponse(DOCK_RELEASE_BASE_RESPONSE, effectiveMotionSpeed),
            ),
            visibilityThreshold = Offset(0.5f, 0.5f),
        )
    }
    val dockStretchReleaseSpring = remember(effectiveMotionSpeed) {
        spring<Float>(
            dampingRatio = DOCK_RELEASE_DAMPING,
            stiffness = CadenceMotion.responseToStiffness(
                CadenceMotion.effectiveResponse(DOCK_RELEASE_BASE_RESPONSE, effectiveMotionSpeed),
            ),
            visibilityThreshold = 0.001f,
        )
    }
    val latestDockShiftReleaseSpring by rememberUpdatedState(dockShiftReleaseSpring)
    val latestDockStretchReleaseSpring by rememberUpdatedState(dockStretchReleaseSpring)

    // 单一连续物理进度源：所有逐帧读取都留在同一自定义 Layout / Draw 阶段
    val progress = remember { Animatable(clampedSelected.toFloat()) }
    val pillScale = remember { Animatable(1f) }
    val delightScale = remember { Animatable(1f) }
    val delightRotation = remember { Animatable(0f) }
    val delightLift = remember { Animatable(0f) }

    var isDragging by remember { mutableStateOf(false) }
    var dragOverrideActive by remember { mutableStateOf(false) }
    var dragProgressOverride by remember { mutableFloatStateOf(0f) }
    var lastAnimatedTarget by remember { mutableIntStateOf(clampedSelected) }
    var activeTransitionJob by remember { mutableStateOf<Job?>(null) }
    var activeScaleJob by remember { mutableStateOf<Job?>(null) }
    var delightJob by remember { mutableStateOf<Job?>(null) }
    var delightIndex by remember { mutableIntStateOf(-1) }
    var dragVelocityDpPerSec by remember { mutableFloatStateOf(0f) }

    // 外轨 Dock 联动形变：越界横向位移 + 轴向拉伸、纵向轻度跟手，松手统一阻尼 0.62 弹回
    var dockShift by remember { mutableStateOf(Offset.Zero) }
    var dockStretch by remember { mutableFloatStateOf(1f) }
    val dockShiftDriver = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val dockStretchDriver = remember { Animatable(1f) }
    val dockReleaseJob = remember { arrayOfNulls<Job>(1) }

    fun dispatchSelect(target: Int, fromDragRelease: Boolean) {
        val cbWithSource = latestOnSelectWithSource
        if (cbWithSource != null) {
            cbWithSource(target, fromDragRelease)
        } else {
            latestOnSelect(target)
        }
    }

    fun currentVisualProgress(): Float {
        return when {
            dragOverrideActive -> dragProgressOverride
            !isDragging && latestSwipeActive && latestSwipeProvider != null ->
                latestSwipeProvider!!.invoke().coerceIn(0f, maxIndex.toFloat())
            else -> progress.value
        }
    }

    fun cancelDockRelease() {
        dockReleaseJob[0]?.cancel()
        dockReleaseJob[0] = null
    }

    fun releaseDock() {
        cancelDockRelease()
        if (latestMotionOff) {
            dockShift = Offset.Zero
            dockStretch = 1f
            return
        }
        val startShift = dockShift
        val startStretch = dockStretch
        if (startShift == Offset.Zero && abs(startStretch - 1f) < 0.0005f) return
        dockReleaseJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            coroutineScope {
                launch {
                    dockShiftDriver.snapTo(startShift)
                    dockShiftDriver.animateTo(
                        targetValue = Offset.Zero,
                        animationSpec = latestDockShiftReleaseSpring,
                    ) {
                        dockShift = value
                    }
                }
                launch {
                    dockStretchDriver.snapTo(startStretch)
                    dockStretchDriver.animateTo(
                        targetValue = 1f,
                        animationSpec = latestDockStretchReleaseSpring,
                    ) {
                        dockStretch = value
                    }
                }
            }
        }
    }

    fun applyDockDrag(overscrollProgress: Float, rawDy: Float) {
        cancelDockRelease()
        if (latestMotionOff) {
            dockShift = Offset.Zero
            dockStretch = 1f
            return
        }
        val clamped = overscrollProgress.coerceIn(0f, maxIndex.toFloat())
        val overscroll = overscrollProgress - clamped
        val overscrollPx = overscroll * unselectedWidthPx
        val maxShiftX = with(density) { DOCK_MAX_HORIZONTAL_SHIFT_DP.dp.toPx() }
        val maxShiftY = with(density) { DOCK_MAX_VERTICAL_FOLLOW_DP.dp.toPx() }
        val dampingPx = with(density) { DOCK_VERTICAL_DAMPING_DP.dp.toPx() }
        val shiftX = JellyPhysics.rubberBand(overscrollPx, maxShiftX, dampingPx)
        val shiftY = JellyPhysics.rubberBand(rawDy, maxShiftY, dampingPx)
        val stretchRatio = (
            abs(overscroll) / FloatingTabBarMath.DRAG_MAX_OVERSCROLL_SLOTS
            ).coerceIn(0f, 1f)
        dockShift = Offset(shiftX, shiftY)
        dockStretch = 1f + DOCK_MAX_HORIZONTAL_STRETCH * stretchRatio
    }

    fun currentVisualVelocity(): Float {
        return if (latestSwipeActive) 0f else progress.velocity
    }

    fun animateScaleTo(targetScale: Float) {
        activeScaleJob?.cancel()
        if (latestMotionOff) {
            activeScaleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                pillScale.snapTo(1f)
            }
        } else {
            activeScaleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                pillScale.animateTo(targetScale, latestPressSpring)
            }
        }
    }

    fun resetIconDelight() {
        // 只取消并撤销 index；值由下一次 runIconDelight 在设置 index 前 snap，避免旧 reset 协程与新动画抢值
        delightJob?.cancel()
        delightJob = null
        delightIndex = -1
    }

    fun runIconDelight(index: Int) {
        if (latestMotionOff || index !in items.indices) {
            resetIconDelight()
            return
        }
        if (delightIndex == index && delightJob?.isActive == true) return

        delightJob?.cancel()
        val item = items[index]
        val hasRotation = item.rotateDegreesOnSelect != 0f
        val startScale = if (hasRotation) 0.90f else 0.88f
        val peakScale = when (index) {
            0 -> 1.06f
            1 -> 1.07f
            else -> if (hasRotation) 1.05f else 1.06f
        }
        val startRotation = if (hasRotation) -item.rotateDegreesOnSelect * 0.75f else 0f
        val startLift = if (index == 0) -with(density) { 1.5.dp.toPx() } else 0f

        delightJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            delightScale.snapTo(startScale)
            delightRotation.snapTo(startRotation)
            delightLift.snapTo(startLift)
            ensureActive()
            delightIndex = index
            coroutineScope {
                launch {
                    delightScale.animateTo(peakScale, latestDelightPeakSpring)
                    delightScale.animateTo(1f, latestDelightSpring)
                }
                launch { delightRotation.animateTo(0f, latestDelightSpring) }
                launch { delightLift.animateTo(0f, latestDelightSpring) }
            }
        }
    }

    fun animateToTarget(
        target: Int,
        initialVelocity: Float = 0f,
        runDelight: Boolean = true,
    ) {
        val clampedTarget = target.coerceIn(0, maxIndex)
        val inheritedVelocity = currentVisualVelocity()
        activeTransitionJob?.cancel()
        resetIconDelight()
        lastAnimatedTarget = clampedTarget

        if (latestMotionOff) {
            activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                progress.snapTo(clampedTarget.toFloat())
                pillScale.snapTo(1f)
            }
            return
        }

        val visualP = currentVisualProgress().coerceIn(0f, maxIndex.toFloat())
        val startVelocity = (if (initialVelocity != 0f) initialVelocity else inheritedVelocity)
            .coerceIn(-12f, 12f)

        activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            // 从当前真实视觉位置（含 Pager 跟手位置 / 拖拽中间态）起跑，避免先跳回旧值再追新页
            if (abs(progress.value - visualP) > 0.0001f) {
                progress.snapTo(visualP)
            }
            progress.animateTo(
                targetValue = clampedTarget.toFloat(),
                animationSpec = latestBarSpring,
                initialVelocity = startVelocity,
            )
            if (runDelight) runIconDelight(clampedTarget)
        }
    }

    fun selectTab(index: Int, fromDragRelease: Boolean = false) {
        val target = index.coerceIn(0, maxIndex)
        val visual = currentVisualProgress().coerceIn(0f, maxIndex.toFloat())
        val isSwitch = target != latestSelected
        if (target == latestSelected) {
            if (abs(visual - target) < 0.01f) return
            if (activeTransitionJob?.isActive == true) return
        }
        latestHaptics.tick()
        animateToTarget(target, runDelight = isSwitch)
        dispatchSelect(target, fromDragRelease)
    }

    // 外部 Pager 手势/点击程序化切页同步：视觉由 Pager 连续进度实时驱动，落定后仅补齐弹簧与 delight
    LaunchedEffect(clampedSelected, isDragging, isSwipeActive) {
        if (isDragging || isSwipeActive) return@LaunchedEffect
        val pagerEndPos = latestSwipeProvider?.invoke()?.coerceIn(0f, maxIndex.toFloat())
        if (activeTransitionJob?.isActive != true) {
            if (pagerEndPos != null && abs(progress.value - pagerEndPos) > 0.001f) {
                progress.snapTo(pagerEndPos)
            }
        }
        if (clampedSelected != lastAnimatedTarget && activeTransitionJob?.isActive != true) {
            animateToTarget(clampedSelected, runDelight = true)
        } else if (activeTransitionJob?.isActive != true &&
            abs(progress.value - clampedSelected) > 0.001f
        ) {
            // Pager 尚未把 settledPage 回传时不要抢先回弹，避免「先回旧页再追新页」的双跳
            if (pagerEndPos != null && abs(pagerEndPos - clampedSelected) > 0.01f) {
                return@LaunchedEffect
            }
            if (latestMotionOff) {
                progress.snapTo(clampedSelected.toFloat())
            } else {
                progress.animateTo(clampedSelected.toFloat(), latestBarSpring)
            }
        }
    }

    // 路线 B 极简深墨锚点：100% 由 Tab Dock 专属 Token 驱动（不占用 CTA/Hero 共享的 anchorGrad*）
    // - 浅色：带主题色温的深墨胶囊 + 浅色图文；
    // - 深色：比外层容器抬升一档的主题微染暗灰胶囊 + 顶部 0.5dp 极细高光描边，杜绝大面积亮白块。
    val activePillBrush = remember(colors.tabDockSelectedTop, colors.tabDockSelectedBottom) {
        Brush.verticalGradient(
            listOf(colors.tabDockSelectedTop, colors.tabDockSelectedBottom),
        )
    }
    val activePillBorderBrush = remember(colors.isDark, colors.tabDockSelectedRim) {
        if (colors.isDark) {
            // 深色端头改顶亮底隐渐变，消除最左/最右圆弧与外层 White 9% 外描边双线套叠
            val rim = colors.tabDockSelectedRim
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to rim.copy(alpha = 0.15f),
                    0.50f to rim.copy(alpha = 0.04f),
                    1.00f to Color.Transparent,
                ),
            )
        } else {
            val rim = colors.tabDockSelectedRim
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to rim,
                    0.50f to rim.copy(alpha = rim.alpha * 0.30f),
                    1.00f to rim.copy(alpha = rim.alpha * 0.10f),
                ),
            )
        }
    }
    val activePillBorderWidth = if (colors.isDark) 0.5.dp else 0.75.dp
    val activePillContent = colors.tabSelectedFg
    val inactivePillContent = colors.tabUnselectedFg

    // 所有 provider 仅在 Layout / Draw / graphicsLayer 阶段读取，动画全程不触发三页树重组
    val progressProvider: () -> Float = { currentVisualProgress() }
    val pillScaleProvider: () -> Float = { pillScale.value }
    val delightIndexProvider: () -> Int = { delightIndex }
    val delightScaleProvider: () -> Float = { delightScale.value }
    val delightRotationProvider: () -> Float = { delightRotation.value }
    val delightLiftProvider: () -> Float = { delightLift.value }
    val stretchProvider: () -> Float = {
        if (latestMotionOff) {
            1f
        } else {
            val velocityDpPerSec = when {
                isDragging -> dragVelocityDpPerSec
                latestSwipeActive -> 0f
                else -> abs(progress.velocity) * unselectedWidthPx / density.density
            }
            FloatingTabBarMath.capsuleStretch(velocityDpPerSec)
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (showBottomScrim) {
            LinenBottomDockScrim(modifier = Modifier.align(Alignment.BottomCenter))
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = LinenCobaltSpacing.floatingDockBottomMargin)
                .width(outerWidthDp)
                .height(LinenCobaltSpacing.bottomNavHeight)
                .graphicsLayer {
                    if (motionOff) return@graphicsLayer
                    val shift = dockShift
                    translationX = shift.x
                    translationY = shift.y
                    val stretch = dockStretch.coerceAtLeast(0.5f)
                    scaleX = stretch
                    scaleY = 1f / sqrt(stretch)
                }
                .then(
                    if (
                        LocalGlassBackdrop.current != null &&
                        LocalGlassBlurEnabled.current &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    ) {
                        Modifier.cadenceGlassSurface(
                            shape = CircleShape,
                            preset = CadenceGlassPreset.FLOATING_DOCK,
                            elevation = 10.dp,
                            extraOffsetProvider = { dockShift },
                            shadowAmbientColor = if (colors.isDark) {
                                Color.Black.copy(alpha = 0.28f)
                            } else {
                                colors.shadowTint.copy(alpha = 0.06f)
                            },
                            shadowSpotColor = if (colors.isDark) {
                                Color.Black.copy(alpha = 0.34f)
                            } else {
                                colors.shadowTint.copy(alpha = 0.08f)
                            },
                        )
                    } else {
                        Modifier
                            .shadow(
                                elevation = 10.dp,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = if (colors.isDark) {
                                    Color.Black.copy(alpha = 0.28f)
                                } else {
                                    colors.shadowTint.copy(alpha = 0.06f)
                                },
                                spotColor = if (colors.isDark) {
                                    Color.Black.copy(alpha = 0.34f)
                                } else {
                                    colors.shadowTint.copy(alpha = 0.08f)
                                },
                            )
                            .background(
                                colors.tabBarSurfaceTop.copy(
                                    alpha = if (colors.isDark) 0.94f else 0.97f,
                                ),
                                CircleShape,
                            )
                    },
                )
                // 统一命题外轮廓描边：浅色主题色温浅灰（0.9dp）/ 深色 White 9%（0.65dp），
                // 无论玻璃模糊或纯色回退都保证纯白底轮廓利落不融底。
                .border(
                    width = if (colors.isDark) 0.65.dp else 0.9.dp,
                    color = colors.tabDockBorder,
                    shape = CircleShape,
                )
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        currentOnBarTopPositioned?.invoke(coords.boundsInRoot().top)
                    }
                }
                .pointerInput(count, innerPadPx, selectedWidthPx, unselectedWidthPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        val downPos = down.position
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, downPos)

                        var dragging = false
                        var completedCleanly = false
                        var verticallyMoved = false
                        var lastPos = downPos
                        var lastMove = downPos
                        var lastMoveTime = down.uptimeMillis
                        var dragStartProgress = currentVisualProgress().coerceIn(0f, maxIndex.toFloat())
                        var dragStartX = downPos.x
                        var dragStartVisualIndex = dragStartProgress.roundToInt().coerceIn(0, maxIndex)
                        var lastDragProgress = dragStartProgress
                        var lastPreviewIndex = dragStartVisualIndex

                        // 按下即蓄力：胶囊 0.97 缩放，拖拽态放大至 1.035 叠加液态速度拉伸
                        animateScaleTo(0.97f)
                        dragVelocityDpPerSec = 0f

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } > 1) {
                                    // 多指保护：立即中止手势并平滑回弹
                                    break
                                }
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                lastPos = change.position
                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                if (!change.pressed) {
                                    completedCleanly = true
                                    break
                                }

                                val dx = change.position.x - downPos.x
                                val dy = change.position.y - downPos.y
                                if (!dragging && abs(dy) > touchSlop && abs(dy) > abs(dx) * 1.2f) {
                                    // 纵向滚动优先：立即中止横向追踪，不再把这一手势误判成 Tab 点击或拖拽
                                    verticallyMoved = true
                                    break
                                }
                                if (!dragging && abs(dx) > touchSlop) {
                                    dragging = true
                                    cancelDockRelease()
                                    dockShift = Offset.Zero
                                    dockStretch = 1f
                                    latestOnDragStateChanged?.invoke(true)
                                    activeTransitionJob?.cancel()
                                    resetIconDelight()
                                    val startVisual = currentVisualProgress().coerceIn(0f, maxIndex.toFloat())
                                    dragStartProgress = startVisual
                                    dragStartVisualIndex = startVisual.roundToInt().coerceIn(0, maxIndex)
                                    dragStartX = change.position.x
                                    lastDragProgress = startVisual
                                    dragProgressOverride = startVisual
                                    dragOverrideActive = true
                                    isDragging = true
                                    lastPreviewIndex = dragStartVisualIndex
                                    // 拖拽开始即把当前连续进度单向镜像到 Pager，避免起手空窗
                                    latestOnDragProgressChanged?.invoke(startVisual)
                                    animateScaleTo(1.035f)
                                    change.consume()
                                }

                                if (dragging) {
                                    change.consume()
                                    val dt = (change.uptimeMillis - lastMoveTime).coerceAtLeast(1L)
                                    val rawVelocity = ((change.position.x - lastMove.x) * 1000f / dt) / density.density
                                    dragVelocityDpPerSec = lerp(dragVelocityDpPerSec, rawVelocity, 0.35f)
                                    lastMove = change.position
                                    lastMoveTime = change.uptimeMillis

                                    val nextProgress = FloatingTabBarMath.dragProgressFromDelta(
                                        startProgress = dragStartProgress,
                                        deltaXPx = change.position.x - dragStartX,
                                        unselectedWidthPx = unselectedWidthPx,
                                        maxIndex = maxIndex,
                                    )
                                    lastDragProgress = nextProgress
                                    dragProgressOverride = nextProgress
                                    applyDockDrag(nextProgress, dy)
                                    // 单向实时镜像：底栏 dragProgress 为唯一数据源，逐帧同步 Pager 连续位置
                                    latestOnDragProgressChanged?.invoke(nextProgress)

                                    val previewIndex = nextProgress.coerceIn(0f, maxIndex.toFloat()).roundToInt()
                                    if (previewIndex != lastPreviewIndex) {
                                        lastPreviewIndex = previewIndex
                                        lastAnimatedTarget = previewIndex
                                        latestHaptics.tick()
                                        latestOnDragTabChanged?.invoke(previewIndex)
                                    }
                                }
                            }
                        } finally {
                            if (dragging) {
                                val vx = velocityTracker.calculateVelocity().x
                                val finalTarget = if (completedCleanly) {
                                    FloatingTabBarMath.resolveDragTargetIndex(
                                        dragProgress = lastDragProgress,
                                        velocityXPxPerSec = vx,
                                        flingThresholdPxPerSec = flingThresholdPxPerSec,
                                        maxIndex = maxIndex,
                                    )
                                } else {
                                    dragStartVisualIndex
                                }
                                if (completedCleanly && finalTarget != lastPreviewIndex) {
                                    latestHaptics.tick()
                                }
                                // 松手前把最后一帧连续进度精确镜像到 Pager，消除松手瞬间 1 帧微跳
                                latestOnDragProgressChanged?.invoke(lastDragProgress)
                                val rawProgress = lastDragProgress
                                val clampedProgress = rawProgress.coerceIn(0f, maxIndex.toFloat())
                                val overscrolled = rawProgress < 0f || rawProgress > maxIndex.toFloat()
                                val pagerSettlementNeeded = !latestMotionOff &&
                                    !overscrolled &&
                                    abs(clampedProgress - finalTarget.toFloat()) > 0.001f
                                isDragging = false
                                latestOnDragStateChanged?.invoke(false)
                                dragVelocityDpPerSec = 0f
                                animateScaleTo(1f)
                                releaseDock()
                                activeTransitionJob?.cancel()
                                if (latestMotionOff) {
                                    // 减弱动态效果：底栏无过冲直接落到目标页，Pager 立即同步对齐
                                    activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        progress.snapTo(finalTarget.toFloat())
                                        dragOverrideActive = false
                                    }
                                    runIconDelight(finalTarget)
                                } else if (pagerSettlementNeeded) {
                                    // 正常拖拽松手：交出自身弹簧，保持与 Pager 起始连续进度完全一致，
                                    // 由父级 navigateToTab 走 Pager 同步吸附通道，底栏直接跟随 Pager 连续进度落位
                                    activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        progress.snapTo(clampedProgress)
                                        dragOverrideActive = false
                                    }
                                    if (finalTarget != dragStartVisualIndex) {
                                        runIconDelight(finalTarget)
                                    }
                                } else {
                                    // 越界橡皮筋区（p<0 / p>2）或恰好停在整页：Pager 已在边界页，
                                    // 底栏仅执行自身橡皮筋/弹簧回弹归位，不触发多余翻页动画
                                    activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        progress.snapTo(rawProgress)
                                        dragOverrideActive = false
                                        progress.animateTo(
                                            targetValue = finalTarget.toFloat(),
                                            animationSpec = latestBarSpring,
                                            initialVelocity = (vx / unselectedWidthPx).coerceIn(-15f, 15f),
                                        )
                                        if (finalTarget != dragStartVisualIndex) {
                                            runIconDelight(finalTarget)
                                        }
                                    }
                                }
                                lastAnimatedTarget = finalTarget
                                // 始终通知父级结算：Pager 精确在目标页时由父级静默对齐 activeTabIndex，
                                // 存在连续偏移时则由父级启动 Pager 动画并由 gate 跟手驱动底栏
                                dispatchSelect(finalTarget, fromDragRelease = true)
                            } else if (completedCleanly) {
                                animateScaleTo(1f)
                                releaseDock()
                                val inVertical = lastPos.y >= -tapVerticalTolerancePx &&
                                    lastPos.y <= size.height + tapVerticalTolerancePx
                                val inHorizontal = lastPos.x >= -tapHorizontalTolerancePx &&
                                    lastPos.x <= size.width + tapHorizontalTolerancePx
                                if (!verticallyMoved && inVertical && inHorizontal) {
                                    val p = currentVisualProgress().coerceIn(0f, maxIndex.toFloat())
                                    val expansions = FloatArray(count) { i ->
                                        FloatingTabBarMath.adjacentExpansion(p, i)
                                    }
                                    val hitIndex = FloatingTabBarMath.resolveTapIndex(
                                        touchXInTrackPx = lastPos.x - innerPadPx,
                                        expansions = expansions,
                                        unselectedWidthPx = unselectedWidthPx,
                                        selectedWidthPx = selectedWidthPx,
                                    )
                                    selectTab(hitIndex)
                                }
                            } else {
                                animateScaleTo(1f)
                                releaseDock()
                            }
                        }
                    }
                }
                .padding(innerPadDp),
        ) {
            TabBarContentLayer(
                items = items,
                selectedIndex = clampedSelected,
                selectedWidthPx = selectedWidthPx,
                compactPillWidthPx = compactPillWidthPx,
                unselectedWidthPx = unselectedWidthPx,
                innerPadPx = innerPadPx,
                iconBoxPx = iconBoxPx,
                iconLabelGapPx = iconLabelGapPx,
                labelCoverageFadePx = labelCoverageFadePx,
                activeColor = activePillContent,
                inactiveColor = inactivePillContent,
                pillBrush = activePillBrush,
                pillBorderBrush = activePillBorderBrush,
                pillBorderWidth = activePillBorderWidth,
                progressProvider = progressProvider,
                stretchProvider = stretchProvider,
                pillScaleProvider = pillScaleProvider,
                delightIndexProvider = delightIndexProvider,
                delightScaleProvider = delightScaleProvider,
                delightRotationProvider = delightRotationProvider,
                delightLiftProvider = delightLiftProvider,
                onTabClick = { index -> selectTab(index) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 单一几何数据源绘制层：
 * - 在单次自定义 Layout 的绘制阶段由同一连续进度解析三个槽位宽度/位置与选中胶囊边界；
 * - 胶囊先绘制，图标与文字始终绘制在其上方，绝不通过路径裁剪把图标吞进胶囊；
 * - 每个图标按其真实包围盒与胶囊实时区间的重叠比例做前景色 `lerp(unselected, selected, overlap)`；
 * - 文字占位随 expandProgress 后半段曲线释放，未展开时图标在当前槽位内保持水平居中，消除空胶囊断层。
 */
@Composable
private fun TabBarContentLayer(
    items: List<LinenTabItem>,
    selectedIndex: Int,
    selectedWidthPx: Float,
    compactPillWidthPx: Float,
    unselectedWidthPx: Float,
    innerPadPx: Float,
    iconBoxPx: Float,
    iconLabelGapPx: Float,
    labelCoverageFadePx: Float,
    activeColor: Color,
    inactiveColor: Color,
    pillBrush: Brush,
    pillBorderBrush: Brush?,
    pillBorderWidth: Dp,
    progressProvider: () -> Float,
    stretchProvider: () -> Float,
    pillScaleProvider: () -> Float,
    delightIndexProvider: () -> Int,
    delightScaleProvider: () -> Float,
    delightRotationProvider: () -> Float,
    delightLiftProvider: () -> Float,
    onTabClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = items.size
    val displayFontFamily = DisplayFontFamily
    val textMeasurer = rememberTextMeasurer()
    val labelLayouts = remember(items, displayFontFamily) {
        val style = TextStyle(
            fontFamily = displayFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        items.map { item ->
            textMeasurer.measure(
                text = item.label,
                style = style,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
    val outlinePainters = items.map { rememberVectorPainter(it.icon) }
    val filledPainters = items.map { rememberVectorPainter(it.selectedIcon) }
    val capsulePath = remember { Path() }

    Layout(
        modifier = modifier.drawWithCache {
            val borderStroke = Stroke(width = pillBorderWidth.toPx())
            onDrawBehind {
                if (count == 0) return@onDrawBehind
                val progress = progressProvider().coerceIn(0f, (count - 1).toFloat())
                val geometry = FloatingTabBarMath.computeGeometry(
                    progress = progress,
                    count = count,
                    unselectedWidthPx = unselectedWidthPx,
                    selectedWidthPx = selectedWidthPx,
                    compactPillWidthPx = compactPillWidthPx,
                )
                // 过渡中点附近按 breathFactor 克制速度拉伸，避免把刚收缩好的紧凑胶囊再次拉宽擦到两侧图标
                val rawStretch = stretchProvider().coerceAtLeast(0.01f)
                val stretchX = 1f + (rawStretch - 1f) * (1f - geometry.breathFactor)
                val pressScale = pillScaleProvider().coerceAtLeast(0.01f)
                val scaleX = (stretchX * pressScale).coerceAtLeast(0.01f)
                val scaleY = (FloatingTabBarMath.capsuleSquish(stretchX) * pressScale)
                    .coerceAtLeast(0.01f)
                val capsuleWidth = geometry.pillWidthPx
                val halfWidth = capsuleWidth * scaleX / 2f
                val minCenter = (halfWidth - innerPadPx).coerceAtMost(size.width / 2f)
                val maxCenter = (size.width - halfWidth + innerPadPx).coerceAtLeast(size.width / 2f)
                val centerX = geometry.pillCenterPx.coerceIn(minCenter, maxCenter)
                val capsuleRect = Rect(
                    left = centerX - capsuleWidth / 2f,
                    top = 0f,
                    right = centerX + capsuleWidth / 2f,
                    bottom = size.height,
                )
                val pivot = Offset(centerX, size.height / 2f)
                withTransform({
                    translate(pivot.x, pivot.y)
                    scale(scaleX, scaleY)
                    translate(-pivot.x, -pivot.y)
                }) {
                    capsulePath.reset()
                    capsulePath.addRoundRect(
                        RoundRect(
                            rect = capsuleRect,
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        ),
                    )
                    drawPath(capsulePath, brush = pillBrush)
                    if (pillBorderBrush != null) {
                        drawPath(capsulePath, brush = pillBorderBrush, style = borderStroke)
                    }
                }

                // 选中胶囊实时视觉区间（含速度拉伸 / 按压缩放），用于图标真实重叠比例与文字覆盖率
                val visualHalfWidth = capsuleWidth * scaleX / 2f
                val pillLeft = centerX - visualHalfWidth
                val pillRight = centerX + visualHalfWidth
                val delightTarget = delightIndexProvider()
                val delightScale = delightScaleProvider()
                val delightRotation = delightRotationProvider()
                val delightLift = delightLiftProvider()
                val iconTop = (size.height - iconBoxPx) / 2f

                // 图标层：全部绘制在胶囊之上，按真实重叠比例平滑反色，绝不出现被胶囊吞没的黑底黑字
                for (i in 0 until count) {
                    val slot = geometry.slots[i]
                    val labelWidth = labelLayouts[i].size.width.toFloat()
                    val labelProgress = FloatingTabBarMath.labelRevealProgress(slot.expandProgress)
                    val iconCenterX = slot.centerPx - (iconLabelGapPx + labelWidth) * labelProgress * 0.5f
                    val iconLeft = iconCenterX - iconBoxPx / 2f
                    val overlap = FloatingTabBarMath.iconOverlapRatio(
                        iconCenterX = iconCenterX,
                        iconHalfWidthPx = iconBoxPx / 2f,
                        pillLeftPx = pillLeft,
                        pillRightPx = pillRight,
                    )
                    val iconColor = lerpColor(inactiveColor, activeColor, overlap)
                    val fillBlend = FloatingTabBarMath.smoothStep(overlap)
                    val isDelight = i == delightTarget
                    val totalScale = items[i].iconScale *
                        (if (isDelight) delightScale.coerceAtLeast(0.01f) else 1f)
                    val rotation = if (isDelight) delightRotation else 0f
                    val lift = if (isDelight) delightLift else 0f
                    drawTabIcon(
                        painter = outlinePainters[i],
                        tint = iconColor,
                        alpha = 1f - fillBlend,
                        left = iconLeft,
                        top = iconTop,
                        boxSize = iconBoxPx,
                        scale = totalScale,
                        rotationDegrees = rotation,
                        translationY = lift,
                    )
                    drawTabIcon(
                        painter = filledPainters[i],
                        tint = iconColor,
                        alpha = fillBlend,
                        left = iconLeft,
                        top = iconTop,
                        boxSize = iconBoxPx,
                        scale = totalScale,
                        rotationDegrees = rotation,
                        translationY = lift,
                    )
                }

                // 文字层：透明度绑定 expandProgress 后半段曲线，并叠加胶囊覆盖淡出防露字
                for (i in 0 until count) {
                    val slot = geometry.slots[i]
                    val layout = labelLayouts[i]
                    val labelWidth = layout.size.width.toFloat()
                    val labelProgress = FloatingTabBarMath.labelRevealProgress(slot.expandProgress)
                    if (labelProgress <= 0.001f) continue
                    val iconCenterX = slot.centerPx - (iconLabelGapPx + labelWidth) * labelProgress * 0.5f
                    val labelLeft = iconCenterX + iconBoxPx / 2f + iconLabelGapPx
                    val labelRight = labelLeft + labelWidth
                    val coverage = FloatingTabBarMath.labelCoverage(
                        labelLeft = labelLeft,
                        labelRight = labelRight,
                        pillLeft = pillLeft,
                        pillRight = pillRight,
                        fadePx = labelCoverageFadePx,
                    )
                    val labelAlpha = labelProgress * coverage
                    if (labelAlpha <= 0.01f) continue
                    val labelOverlap = FloatingTabBarMath.iconOverlapRatio(
                        iconCenterX = (labelLeft + labelRight) / 2f,
                        iconHalfWidthPx = labelWidth / 2f,
                        pillLeftPx = pillLeft,
                        pillRightPx = pillRight,
                    )
                    val labelColor = lerpColor(inactiveColor, activeColor, labelOverlap)
                    val labelTop = (size.height - layout.size.height) / 2f
                    drawText(
                        textLayoutResult = layout,
                        color = labelColor,
                        topLeft = Offset(labelLeft, labelTop),
                        alpha = labelAlpha,
                    )
                }
            }
        },
        content = {
            items.forEachIndexed { index, item ->
                Box(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = item.label
                        role = Role.Tab
                        selected = index == selectedIndex
                        onClick(label = item.label) {
                            onTabClick(index)
                            true
                        }
                    },
                )
            }
        },
    ) { measurables, constraints ->
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight
        val semanticHeight = (totalH + innerPadPx * 2f).roundToInt()
        val semanticTop = -innerPadPx.roundToInt()
        val semanticPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
        for (i in 0 until count) {
            val staticSlotW = (if (i == selectedIndex) selectedWidthPx else unselectedWidthPx)
                .roundToInt()
                .coerceAtLeast(1)
            semanticPlaceables.add(
                measurables[i].measure(Constraints.fixed(staticSlotW, semanticHeight)),
            )
        }
        layout(totalW, totalH) {
            var cursorX = 0
            for (i in 0 until count) {
                val placeable = semanticPlaceables[i]
                placeable.placeRelative(cursorX, semanticTop)
                cursorX += placeable.width
            }
        }
    }
}

private fun DrawScope.drawTabIcon(
    painter: VectorPainter,
    tint: Color,
    alpha: Float,
    left: Float,
    top: Float,
    boxSize: Float,
    scale: Float,
    rotationDegrees: Float,
    translationY: Float,
) {
    if (alpha <= 0.01f) return
    withTransform({
        translate(left, top)
        translate(boxSize / 2f, boxSize / 2f + translationY)
        rotate(rotationDegrees, pivot = Offset.Zero)
        scale(scale, scale, pivot = Offset.Zero)
        translate(-boxSize / 2f, -boxSize / 2f)
    }) {
        with(painter) {
            draw(
                size = Size(boxSize, boxSize),
                alpha = alpha,
                colorFilter = ColorFilter.tint(tint),
            )
        }
    }
}
