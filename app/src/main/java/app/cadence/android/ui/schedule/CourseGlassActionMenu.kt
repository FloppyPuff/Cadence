package app.cadence.android.ui.schedule

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.CourseContextGlassGeometry
import app.cadence.android.ui.components.JellyAreaMode
import app.cadence.android.ui.components.JellyPhysics
import app.cadence.android.ui.components.courseContextGlassSurface
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.LocalMotionAnchorRegistry
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CONTINUOUS_CORNER_MIN_RADIUS_DP
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.buildContinuousRoundedRectPath
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val CourseGlassMenuShape = ContinuousRoundedCornerShape(24.dp)

private const val MENU_SPATIAL_ENTER_BASE_RESPONSE = 0.25f
private const val MENU_SPATIAL_ENTER_DAMPING = 0.76f
private const val MENU_EFFECT_ENTER_BASE_MS = 180
private const val MENU_DRAG_MAX_STRETCH = 0.024f
private const val SPOTLIGHT_RIM_WIDTH_DP = 1.25f
private const val SPOTLIGHT_HALO_WIDTH_DP = 4f
private const val SPOTLIGHT_CORNER_MARK_WIDTH_DP = 3f
private const val SPOTLIGHT_CORNER_MARK_OFFSET_DP = 2.5f
private const val SPOTLIGHT_CORNER_MARK_REACH_DP = 20f
private const val SPOTLIGHT_CORNER_MARK_MIN_REACH_DP = 8f
private const val SPOTLIGHT_CORNER_MARK_REACH_RATIO = 0.22f

/** 长按菜单当前激活锚点 key：供今日 Bento 已完成卡片在聚光聚焦态临时恢复对比度 */
val LocalActiveContextMenuAnchorKey = compositionLocalOf<String?> { null }

enum class GlassMenuAction {
    DETAILS,
    EDIT,
    COPY,
    DELETE,
}

/**
 * 一指连贯扫选共享状态：
 * - [rowBounds] 由 Overlay 内各行在 onGloballyPositioned 中写入，非 Compose State，不触发重组；
 * - [hoveredAction] 仅被菜单行读取用于高亮/内缩，根 pointerInput 更新它不会重组 CadenceRoot。
 */
@Stable
internal class GlassMenuSwipeState {
    val rowBounds: MutableMap<GlassMenuAction, Rect> = HashMap()
    var hoveredAction: GlassMenuAction? by mutableStateOf(null)
    var onAction: ((GlassMenuAction) -> Unit)? = null
    var onHoverTick: (() -> Unit)? = null

    /** 菜单跟手弹性偏移：拖拽期同步更新，仅在绘制/布局层读取，零重组。 */
    var menuDragOffset: Offset by mutableStateOf(Offset.Zero)
        internal set
    /** 释放回弹弹簧驱动器：仅在手势释放时由单个协程驱动。 */
    val menuDragReboundDriver = Animatable(Offset.Zero, Offset.VectorConverter)
    var sessionOrigin: Offset = Offset.Zero
    var menuBounds: Rect? = null
    internal var cancelDragRebound: (() -> Unit)? = null

    // 长按落点追踪：普通可变引用（非 Compose State），供 requestCourseMenu 即时读取
    var lastPointerPosition: Offset = Offset.Zero
    var hasLastPointerPosition: Boolean = false
    var lastPointerDown: Boolean = false
    var lastPointerEventUptimeMs: Long = 0L

    fun registerRow(action: GlassMenuAction, bounds: Rect) {
        rowBounds[action] = bounds
    }

    fun unregisterRow(action: GlassMenuAction) {
        rowBounds.remove(action)
    }

    fun findActionAt(rootPosition: Offset): GlassMenuAction? =
        rowBounds.entries.firstOrNull { (_, bounds) -> bounds.contains(rootPosition) }?.key

    fun clearHovered() {
        hoveredAction = null
    }

    fun clearAll() {
        rowBounds.clear()
        hoveredAction = null
        onAction = null
        onHoverTick = null
        sessionOrigin = Offset.Zero
        menuBounds = null
        cancelDragRebound?.invoke()
        menuDragOffset = Offset.Zero
    }
}

/**
 * 计算相对底形轮廓向外扩展 [outsetPx] 后的同心连续圆角半径：
 * `radius = clamp(baseCornerRadiusPx + outsetPx, 0, min(widthPx, heightPx) / 2)`。
 * 今日页 20dp 卡片与周课表 4–16dp 动态圆角卡片均复用同一规则，窄卡极端半径自动收敛不畸变。
 */
internal fun concentricOutsetCornerRadiusPx(
    baseCornerRadiusPx: Float,
    outsetPx: Float,
    widthPx: Float,
    heightPx: Float,
): Float {
    val base = if (baseCornerRadiusPx.isFinite()) baseCornerRadiusPx.coerceAtLeast(0f) else 0f
    val outset = if (outsetPx.isFinite()) outsetPx.coerceAtLeast(0f) else 0f
    val width = if (widthPx.isFinite()) widthPx.coerceAtLeast(0f) else 0f
    val height = if (heightPx.isFinite()) heightPx.coerceAtLeast(0f) else 0f
    val maxRadius = minOf(width, height) / 2f
    return (base + outset).coerceIn(0f, maxRadius)
}

@Immutable
internal data class CourseActionMenuTarget(
    val id: Long,
    val group: CourseConflictGroup,
    val sourceTag: String,
    val anchorKey: String,
    val backdrop: ImageBitmap?,
    val spotlightBounds: Rect?,
    val spotlightCornerRadiusDp: Float,
    val anchorTouchPoint: Offset? = null,
)

/**
 * 长按课程卡/课块弹出的聚光灯 + 冷雾玻璃菜单：
 * - 背景使用打开菜单前一次性截取并模糊的静态快照，并从模糊层中挖出被长按主体的圆角聚光区，
 *   露出下方真实清晰的课程卡（包含进行中进度条等实时状态），外加柔光描边；
 * - 菜单测量后按主体矩形自动选择上 / 下 / 左 / 右邻近位置，避让状态栏与底部悬浮栏；
 * - 支持点击外部关闭、返回关闭、ReducedMotion 直通，并保持在根级最高浮层层级内。
 */
@Composable
internal fun CourseGlassActionMenuOverlay(
    target: CourseActionMenuTarget?,
    swipeState: GlassMenuSwipeState,
    onDismiss: () -> Unit,
    onOpenDetail: (CourseConflictGroup, sourceTag: String) -> Unit,
    onEdit: (courseId: Long, sourceTag: String) -> Unit,
    onCopyRoom: (String) -> Unit,
    onDelete: (DayCourseItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val density = LocalDensity.current
    val anchorRegistry = LocalMotionAnchorRegistry.current
    val reducedMotion = rememberReducedMotion()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    var renderedTarget by remember { mutableStateOf<CourseActionMenuTarget?>(null) }
    val spatialProgress = remember { Animatable(0f) }
    val effectProgress = remember { Animatable(0f) }

    val spatialEnterSpec = remember(effectiveSpeed) {
        spring(
            dampingRatio = MENU_SPATIAL_ENTER_DAMPING,
            stiffness = CadenceMotion.responseToStiffness(
                CadenceMotion.effectiveResponse(MENU_SPATIAL_ENTER_BASE_RESPONSE, effectiveSpeed),
            ),
            visibilityThreshold = CadenceMotion.NORMALIZED_VISIBILITY,
        )
    }
    val effectEnterSpec = remember(effectiveSpeed) {
        tween<Float>(
            durationMillis = CadenceMotion.effectsEnterMs(
                preset = effectiveSpeed,
                baseMs = MENU_EFFECT_ENTER_BASE_MS,
            ),
            easing = FastOutSlowInEasing,
        )
    }
    val exitSpec = remember(effectiveSpeed) {
        CadenceMotion.Effects.exitSpec(
            preset = effectiveSpeed,
            spatial = CadenceMotion.Spatial.ContainerExit,
            ratio = 0.44f,
        )
    }

    LaunchedEffect(target?.id) {
        val incoming = target
        if (incoming == null) {
            if (renderedTarget != null) {
                swipeState.clearHovered()
                if (reducedMotion) {
                    spatialProgress.snapTo(0f)
                    effectProgress.snapTo(0f)
                } else {
                    coroutineScope {
                        launch { spatialProgress.animateTo(0f, exitSpec) }
                        launch { effectProgress.animateTo(0f, exitSpec) }
                    }
                }
                renderedTarget = null
            }
            return@LaunchedEffect
        }
        renderedTarget = incoming
        swipeState.clearHovered()
        swipeState.menuDragOffset = Offset.Zero
        if (reducedMotion) {
            spatialProgress.snapTo(1f)
            effectProgress.snapTo(1f)
        } else {
            coroutineScope {
                launch { spatialProgress.animateTo(1f, spatialEnterSpec) }
                launch { effectProgress.animateTo(1f, effectEnterSpec) }
            }
        }
    }

    BackHandler(enabled = target != null) {
        currentOnDismiss()
    }

    val current = renderedTarget ?: return
    val backdrop = current.backdrop
    val spotlight = current.spotlightBounds
    val spotlightCornerPx = with(density) {
        current.spotlightCornerRadiusDp.coerceAtLeast(0f).dp.toPx()
    }
    val primary = current.group.primary
    val room = primary.node.room.trim()
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val menuSurfaceGeometry = remember(current.id) {
        mutableStateOf<CourseContextGlassGeometry?>(null)
    }

    val performMenuAction: (GlassMenuAction) -> Unit = { action ->
        when (action) {
            GlassMenuAction.DETAILS -> {
                haptics.click()
                currentOnDismiss()
                onOpenDetail(current.group, current.sourceTag)
            }
            GlassMenuAction.EDIT -> {
                haptics.click()
                currentOnDismiss()
                onEdit(primary.course.id, current.sourceTag)
            }
            GlassMenuAction.COPY -> {
                haptics.click()
                currentOnDismiss()
                onCopyRoom(room)
            }
            GlassMenuAction.DELETE -> {
                haptics.reject()
                currentOnDismiss()
                onDelete(primary)
            }
        }
    }
    SideEffect {
        swipeState.onAction = performMenuAction
        swipeState.onHoverTick = { haptics.hoverTick() }
    }
    DisposableEffect(swipeState) {
        onDispose { swipeState.clearAll() }
    }
    val backdropDim = if (backdrop != null) {
        if (colors.isDark) {
            Color.Black.copy(alpha = 0.24f)
        } else {
            Color(0xFF0F172A).copy(alpha = 0.11f)
        }
    } else {
        if (colors.isDark) {
            Color.Black.copy(alpha = 0.52f)
        } else {
            Color(0xFF0F172A).copy(alpha = 0.28f)
        }
    }
    val spotlightRimColor = if (colors.isDark) {
        colors.ink.copy(alpha = 0.78f)
    } else {
        colors.card.copy(alpha = 0.96f)
    }
    val spotlightHaloColor = if (colors.isDark) {
        colors.ink.copy(alpha = 0.14f)
    } else {
        colors.ink.copy(alpha = 0.08f)
    }
    // 选区右下角白色圆头角标：浅色取卡片白，暗色取高对比浅白
    val spotlightCornerMarkColor = if (colors.isDark) {
        colors.ink.copy(alpha = 0.96f)
    } else {
        colors.card
    }
    val bodyShadowAlpha = if (colors.isDark) 0.38f else 0.14f

    val safeTopBasePx = WindowInsets.statusBars.getTop(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val dockTopPx = anchorRegistry?.getBottomOccludingTopPx()
    val menuWidthPx = with(density) { 232.dp.roundToPx() }
    val edgeMarginPx = with(density) { 16.dp.roundToPx() }
    val gapPx = with(density) { 10.dp.roundToPx() }
    val safeTopOffsetPx = with(density) { 12.dp.roundToPx() }
    val safeBottomOffsetPx = with(density) { 10.dp.roundToPx() }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // 模糊压暗层：用连续圆角 EvenOdd 路径从主体区域挖空，直接露出下方真实清晰的课程卡；
        // 洞外投放柔和环境影，API 26–27 用 4 层极淡同心外扩路径退化；不再绘制白色双层保护壳。
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = effectProgress.value.coerceIn(0f, 1f) }
                .drawWithCache {
                    val dstSize = IntSize(
                        size.width.roundToInt().coerceAtLeast(1),
                        size.height.roundToInt().coerceAtLeast(1),
                    )
                    val activeSpotlight = spotlight?.takeIf { it.width > 1f && it.height > 1f }
                    val minSmoothRadiusPx = CONTINUOUS_CORNER_MIN_RADIUS_DP.dp.toPx()
                    val spotlightBodyPath = Path()
                    val spotlightOutsidePath = Path()
                    val bodyCornerPx = activeSpotlight?.let {
                        concentricOutsetCornerRadiusPx(
                            baseCornerRadiusPx = spotlightCornerPx,
                            outsetPx = 0f,
                            widthPx = it.width,
                            heightPx = it.height,
                        )
                    } ?: 0f
                    if (activeSpotlight != null) {
                        buildContinuousRoundedRectPath(
                            outPath = spotlightBodyPath,
                            width = activeSpotlight.width,
                            height = activeSpotlight.height,
                            topLeftRadius = bodyCornerPx,
                            topRightRadius = bodyCornerPx,
                            bottomRightRadius = bodyCornerPx,
                            bottomLeftRadius = bodyCornerPx,
                            left = activeSpotlight.left,
                            top = activeSpotlight.top,
                            minSmoothRadiusPx = minSmoothRadiusPx,
                        )
                        spotlightOutsidePath.fillType = PathFillType.EvenOdd
                        spotlightOutsidePath.addRect(Rect(0f, 0f, size.width, size.height))
                        spotlightOutsidePath.addPath(spotlightBodyPath)
                    }

                    val shadowOffsetPx = 4.dp.toPx()
                    val shadowBlurRadiusPx = 14.dp.toPx()
                    val bodyShadowPaint = if (
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                        activeSpotlight != null
                    ) {
                        AndroidPaint().apply {
                            isAntiAlias = true
                            color = Color.Black.copy(alpha = bodyShadowAlpha).toArgb()
                            maskFilter = BlurMaskFilter(
                                shadowBlurRadiusPx,
                                BlurMaskFilter.Blur.NORMAL,
                            )
                        }
                    } else {
                        null
                    }
                    val fallbackShadowLayers: List<Pair<Path, Float>> = if (
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.P &&
                        activeSpotlight != null
                    ) {
                        val outsetsDp = floatArrayOf(3f, 6f, 9f, 12f)
                        val alphaFactors = floatArrayOf(0.22f, 0.18f, 0.12f, 0.06f)
                        outsetsDp.indices.map { index ->
                            val outsetPx = outsetsDp[index].dp.toPx()
                            val outerWidth = activeSpotlight.width + outsetPx * 2f
                            val outerHeight = activeSpotlight.height + outsetPx * 2f
                            val outerCornerPx = concentricOutsetCornerRadiusPx(
                                baseCornerRadiusPx = spotlightCornerPx,
                                outsetPx = outsetPx,
                                widthPx = outerWidth,
                                heightPx = outerHeight,
                            )
                            val fallbackPath = Path()
                            buildContinuousRoundedRectPath(
                                outPath = fallbackPath,
                                width = outerWidth,
                                height = outerHeight,
                                topLeftRadius = outerCornerPx,
                                topRightRadius = outerCornerPx,
                                bottomRightRadius = outerCornerPx,
                                bottomLeftRadius = outerCornerPx,
                                left = activeSpotlight.left - outsetPx,
                                top = activeSpotlight.top - outsetPx,
                                minSmoothRadiusPx = minSmoothRadiusPx,
                            )
                            fallbackPath to (bodyShadowAlpha * alphaFactors[index])
                        }
                    } else {
                        emptyList()
                    }
                    val spotlightRimStroke = Stroke(
                        width = SPOTLIGHT_RIM_WIDTH_DP.dp.toPx(),
                        join = StrokeJoin.Round,
                    )
                    val spotlightHaloStroke = Stroke(
                        width = SPOTLIGHT_HALO_WIDTH_DP.dp.toPx(),
                        join = StrokeJoin.Round,
                    )
                    val spotlightCornerMarkStroke = Stroke(
                        width = SPOTLIGHT_CORNER_MARK_WIDTH_DP.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    )
                    val spotlightCornerMarkPath = Path()
                    if (activeSpotlight != null) {
                        val markOffset = SPOTLIGHT_CORNER_MARK_OFFSET_DP.dp.toPx()
                        val minSide = minOf(activeSpotlight.width, activeSpotlight.height)
                        val markReach = (minSide * SPOTLIGHT_CORNER_MARK_REACH_RATIO).coerceIn(
                            SPOTLIGHT_CORNER_MARK_MIN_REACH_DP.dp.toPx(),
                            SPOTLIGHT_CORNER_MARK_REACH_DP.dp.toPx(),
                        )
                        val outerRight = activeSpotlight.right + markOffset
                        val outerBottom = activeSpotlight.bottom + markOffset
                        val outerCorner = (bodyCornerPx + markOffset).coerceAtLeast(0f)
                        val outerLeftLimit = activeSpotlight.left - markOffset
                        val outerTopLimit = activeSpotlight.top - markOffset
                        val cornerCenterX = outerRight - outerCorner
                        val cornerCenterY = outerBottom - outerCorner
                        val startY = (cornerCenterY - markReach).coerceAtLeast(outerTopLimit)
                        val endX = (cornerCenterX - markReach).coerceAtLeast(outerLeftLimit)
                        spotlightCornerMarkPath.moveTo(outerRight, startY)
                        if (outerCorner > 0.5f) {
                            spotlightCornerMarkPath.lineTo(outerRight, cornerCenterY)
                            spotlightCornerMarkPath.arcTo(
                                rect = Rect(
                                    left = cornerCenterX - outerCorner,
                                    top = cornerCenterY - outerCorner,
                                    right = cornerCenterX + outerCorner,
                                    bottom = cornerCenterY + outerCorner,
                                ),
                                startAngleDegrees = 0f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false,
                            )
                            spotlightCornerMarkPath.lineTo(endX, outerBottom)
                        } else {
                            spotlightCornerMarkPath.lineTo(outerRight, outerBottom)
                            spotlightCornerMarkPath.lineTo(endX, outerBottom)
                        }
                    }

                    onDrawBehind {
                        if (activeSpotlight != null) {
                            clipPath(spotlightOutsidePath) {
                                if (backdrop != null) {
                                    drawImage(
                                        image = backdrop,
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(backdrop.width, backdrop.height),
                                        dstOffset = IntOffset.Zero,
                                        dstSize = dstSize,
                                        filterQuality = FilterQuality.High,
                                    )
                                }
                                drawRect(color = backdropDim)
                                // 仅洞外可见的柔和环境影，建立主体悬浮分离感，不污染卡片内部
                                if (bodyShadowPaint != null) {
                                    drawContext.canvas.nativeCanvas.apply {
                                        save()
                                        translate(0f, shadowOffsetPx)
                                        drawPath(spotlightBodyPath.asAndroidPath(), bodyShadowPaint)
                                        restore()
                                    }
                                } else {
                                    for ((fallbackPath, layerAlpha) in fallbackShadowLayers) {
                                        drawPath(
                                            path = fallbackPath,
                                            color = Color.Black.copy(alpha = layerAlpha),
                                        )
                                    }
                                }
                                // 洞外柔和光晕：只保留主体外沿一半，避免染入卡片内部
                                drawPath(
                                    path = spotlightBodyPath,
                                    color = spotlightHaloColor,
                                    style = spotlightHaloStroke,
                                )
                            }
                            // 主描边：跨边缘完整绘制，强化长按主体的边缘轮廓
                            drawPath(
                                path = spotlightBodyPath,
                                color = spotlightRimColor,
                                style = spotlightRimStroke,
                            )
                            // 选中态右下角圆头白色角标（呼应系统桌面长按选中视觉）
                            drawPath(
                                path = spotlightCornerMarkPath,
                                color = spotlightCornerMarkColor,
                                style = spotlightCornerMarkStroke,
                            )
                        } else {
                            if (backdrop != null) {
                                drawImage(
                                    image = backdrop,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = IntSize(backdrop.width, backdrop.height),
                                    dstOffset = IntOffset.Zero,
                                    dstSize = dstSize,
                                    filterQuality = FilterQuality.High,
                                )
                            }
                            drawRect(color = backdropDim)
                        }
                    }
                },
        )
        // 全屏透明遮罩层：仅负责拦截外部点击并关闭，不遮挡聚光主体
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        // 菜单测量后按主体矩形就近定位
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .courseContextGlassSurface(
                            shape = CourseGlassMenuShape,
                            backdrop = backdrop,
                            geometry = menuSurfaceGeometry,
                            dragOffsetProvider = { swipeState.menuDragOffset },
                        )
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Spacer(Modifier.height(5.dp))
                    GlassMenuRow(
                        action = GlassMenuAction.DETAILS,
                        icon = CadenceLineIcons.Eye,
                        label = "查看详情",
                        swipeState = swipeState,
                        menuGeometry = menuSurfaceGeometry,
                        onClick = { performMenuAction(GlassMenuAction.DETAILS) },
                    )
                    GlassMenuRow(
                        action = GlassMenuAction.EDIT,
                        icon = CadenceLineIcons.Edit,
                        label = "编辑课程",
                        swipeState = swipeState,
                        menuGeometry = menuSurfaceGeometry,
                        onClick = { performMenuAction(GlassMenuAction.EDIT) },
                    )
                    if (room.isNotBlank()) {
                        GlassMenuRow(
                            action = GlassMenuAction.COPY,
                            icon = CadenceLineIcons.Copy,
                            label = "复制教室",
                            swipeState = swipeState,
                            menuGeometry = menuSurfaceGeometry,
                            onClick = { performMenuAction(GlassMenuAction.COPY) },
                        )
                    }
                    GlassMenuDivider()
                    GlassMenuRow(
                        action = GlassMenuAction.DELETE,
                        icon = CadenceLineIcons.Trash,
                        label = "删除课程",
                        swipeState = swipeState,
                        menuGeometry = menuSurfaceGeometry,
                        tint = colors.danger,
                        iconTint = colors.danger,
                        onClick = { performMenuAction(GlassMenuAction.DELETE) },
                    )
                    Spacer(Modifier.height(5.dp))
                }
            },
        ) { measurables, constraints ->
            val rootW = constraints.maxWidth
            val rootH = constraints.maxHeight
            val maxMenuW = (rootW - edgeMarginPx * 2).coerceAtLeast(1)
            val menuW = minOf(menuWidthPx, maxMenuW)
            val placeable = measurables.first().measure(
                Constraints(
                    minWidth = menuW,
                    maxWidth = menuW,
                ),
            )
            val safeTop = safeTopBasePx + safeTopOffsetPx
            val dockLimit = dockTopPx?.takeIf { it > 1f } ?: (rootH - navBottomPx).toFloat()
            val safeBottom = (minOf(dockLimit, (rootH - navBottomPx).toFloat()) - safeBottomOffsetPx)
                .roundToInt()
                .coerceAtLeast(safeTop + 1)
            val placement = computeGlassMenuPlacement(
                subject = spotlight,
                menuWidth = menuW,
                menuHeight = placeable.height,
                rootWidth = rootW,
                safeTop = safeTop,
                safeBottom = safeBottom,
                gap = gapPx,
                edgeMargin = edgeMarginPx,
                touchPoint = current.anchorTouchPoint,
            )
            val nextGeometry = CourseContextGlassGeometry(
                placementX = placement.x,
                placementY = placement.y,
                rootWidth = rootW,
                rootHeight = rootH,
            )
            if (menuSurfaceGeometry.value != nextGeometry) {
                menuSurfaceGeometry.value = nextGeometry
            }
            swipeState.menuBounds = Rect(
                left = placement.x.toFloat(),
                top = placement.y.toFloat(),
                right = (placement.x + menuW).toFloat(),
                bottom = (placement.y + placeable.height).toFloat(),
            )
            layout(rootW, rootH) {
                placeable.placeWithLayer(placement.x, placement.y) {
                    val spatialP = spatialProgress.value
                    val effectP = effectProgress.value.coerceIn(0f, 1f)
                    alpha = (effectP * 1.65f).coerceIn(0f, 1f)
                    val isExiting = target == null
                    val baseScale = if (isExiting) {
                        0.90f + 0.10f * spatialP
                    } else {
                        0.82f + 0.18f * spatialP
                    }
                    val dragOffset = swipeState.menuDragOffset
                    val maxDragXPx = 6.dp.toPx()
                    val maxDragYPx = 8.dp.toPx()
                    val dragStretch = JellyPhysics.computeDirectionalStretch(
                        dx = dragOffset.x,
                        dy = dragOffset.y,
                        maxOffsetPx = maxDragYPx,
                        maxStretch = MENU_DRAG_MAX_STRETCH,
                        areaMode = JellyAreaMode.TEXT_CAPSULE,
                    )
                    val stretchDelta = dragStretch.scaleAlong - 1f
                    val ax = abs(dragOffset.x)
                    val ay = abs(dragOffset.y)
                    val axisSum = ax + ay
                    val wx = if (axisSum > 0.001f) ax / axisSum else 0f
                    val wy = if (axisSum > 0.001f) ay / axisSum else 0f
                    val sx0 = 1f + 2f * stretchDelta * wx
                    val sy0 = 1f + 2f * stretchDelta * wy
                    val stretchNorm = 1f / sqrt(sx0 * sy0)
                    scaleX = baseScale * sx0 * stretchNorm
                    scaleY = baseScale * sy0 * stretchNorm
                    val pivotX = spotlight?.let { subject ->
                        val anchorX = current.anchorTouchPoint?.x ?: subject.center.x
                        ((anchorX - placement.x) / menuW.toFloat())
                            .coerceIn(0.14f, 0.86f)
                    } ?: 0.5f
                    val pivotY = when (placement.direction) {
                        MenuAnchorDirection.ABOVE -> 1f
                        MenuAnchorDirection.BELOW -> 0f
                        else -> 0.5f
                    }
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                    val shiftDp = if (isExiting) 6f else 11f
                    val shift = (1f - spatialP) * shiftDp.dp.toPx()
                    var baseTranslationX = 0f
                    var baseTranslationY = 0f
                    when (placement.direction) {
                        MenuAnchorDirection.ABOVE -> baseTranslationY = shift
                        MenuAnchorDirection.BELOW -> baseTranslationY = -shift
                        MenuAnchorDirection.RIGHT -> baseTranslationX = -shift
                        MenuAnchorDirection.LEFT -> baseTranslationX = shift
                        MenuAnchorDirection.CENTER -> baseTranslationY = shift
                    }
                    translationX = baseTranslationX + dragOffset.x.coerceIn(-maxDragXPx, maxDragXPx)
                    translationY = baseTranslationY + dragOffset.y.coerceIn(-maxDragYPx, maxDragYPx)
                }
            }
        }
    }
}

private enum class MenuAnchorDirection {
    ABOVE,
    BELOW,
    RIGHT,
    LEFT,
    CENTER,
}

private data class GlassMenuPlacement(
    val x: Int,
    val y: Int,
    val direction: MenuAnchorDirection,
)

private fun computeGlassMenuPlacement(
    subject: Rect?,
    menuWidth: Int,
    menuHeight: Int,
    rootWidth: Int,
    safeTop: Int,
    safeBottom: Int,
    gap: Int,
    edgeMargin: Int,
    touchPoint: Offset? = null,
): GlassMenuPlacement {
    val minX = edgeMargin
    val maxX = (rootWidth - edgeMargin - menuWidth).coerceAtLeast(minX)
    val minY = safeTop.coerceAtLeast(0)
    val maxY = (safeBottom - menuHeight).coerceAtLeast(minY)
    val centeredX = ((rootWidth - menuWidth) / 2).coerceIn(minX, maxX)
    val centeredY = ((minY + maxY) / 2).coerceIn(minY, maxY)
    if (subject == null || subject.width <= 1f || subject.height <= 1f) {
        return GlassMenuPlacement(centeredX, centeredY, MenuAnchorDirection.CENTER)
    }

    val isWideSubject = subject.width > rootWidth * 0.55f
    // ABOVE/BELOW 对齐：
    // - 全宽卡片按长按落点 x 在卡片左右边缘内跟随（贴左 / 居中手指 / 贴右）
    // - 窄课块按屏幕左右半区贴齐课块左/右边缘
    val verticalAlignedX = if (isWideSubject) {
        var cardMinX = floor(subject.left).toInt().coerceIn(minX, maxX)
        var cardMaxX = (ceil(subject.right).toInt() - menuWidth).coerceIn(minX, maxX)
        if (cardMaxX < cardMinX) {
            cardMinX = minX
            cardMaxX = maxX
        }
        if (touchPoint != null) {
            (touchPoint.x - menuWidth / 2f).roundToInt().coerceIn(cardMinX, cardMaxX)
        } else {
            cardMinX
        }
    } else if (subject.center.x <= rootWidth * 0.5f) {
        floor(subject.left).toInt().coerceIn(minX, maxX)
    } else {
        (ceil(subject.right).toInt() - menuWidth).coerceIn(minX, maxX)
    }
    val verticalAlignedY = if (!isWideSubject && touchPoint != null) {
        (touchPoint.y - menuHeight / 2f).roundToInt().coerceIn(minY, maxY)
    } else {
        (subject.center.y - menuHeight / 2f).roundToInt().coerceIn(minY, maxY)
    }

    fun above(): GlassMenuPlacement? {
        val y = floor(subject.top).toInt() - gap - menuHeight
        return if (y >= minY) {
            GlassMenuPlacement(verticalAlignedX, y, MenuAnchorDirection.ABOVE)
        } else {
            null
        }
    }

    fun below(): GlassMenuPlacement? {
        val y = ceil(subject.bottom).toInt() + gap
        return if (y <= maxY) {
            GlassMenuPlacement(verticalAlignedX, y, MenuAnchorDirection.BELOW)
        } else {
            null
        }
    }

    fun right(): GlassMenuPlacement? {
        val x = ceil(subject.right).toInt() + gap
        return if (x <= maxX) {
            GlassMenuPlacement(x, verticalAlignedY, MenuAnchorDirection.RIGHT)
        } else {
            null
        }
    }

    fun left(): GlassMenuPlacement? {
        val x = floor(subject.left).toInt() - gap - menuWidth
        return if (x >= minX) {
            GlassMenuPlacement(x, verticalAlignedY, MenuAnchorDirection.LEFT)
        } else {
            null
        }
    }

    // 与系统级桌面组件/文件夹长按菜单一致：宽卡与窄课块统一优先 ABOVE → BELOW → RIGHT → LEFT
    above()?.let { return it }
    below()?.let { return it }
    right()?.let { return it }
    left()?.let { return it }

    // 极端高卡兜底：选择纵向余量更大的一侧并钳制进安全区
    val spaceAbove = subject.top - minY
    val spaceBelow = safeBottom - subject.bottom
    return if (spaceAbove >= spaceBelow) {
        GlassMenuPlacement(
            x = verticalAlignedX,
            y = (floor(subject.top).toInt() - gap - menuHeight).coerceIn(minY, maxY),
            direction = MenuAnchorDirection.ABOVE,
        )
    } else {
        GlassMenuPlacement(
            x = verticalAlignedX,
            y = (ceil(subject.bottom).toInt() + gap).coerceIn(minY, maxY),
            direction = MenuAnchorDirection.BELOW,
        )
    }
}

@Composable
private fun GlassMenuDivider() {
    val colors = LocalLinenColors.current
    val dividerColor = if (colors.isDark) {
        Color.White.copy(alpha = 0.09f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(0.5.dp)
            .background(dividerColor),
    )
}

@Composable
private fun GlassMenuRow(
    action: GlassMenuAction,
    icon: ImageVector,
    label: String,
    swipeState: GlassMenuSwipeState,
    menuGeometry: State<CourseContextGlassGeometry?>,
    onClick: () -> Unit,
    tint: Color? = null,
    iconTint: Color? = null,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val isDragHovered = swipeState.hoveredAction == action
    val isHighlighted = isPressed || isDragHovered
    val reducedMotion = rememberReducedMotion()
    val highlightShape = remember { ContinuousRoundedCornerShape(14.dp) }
    val highlightColor = if (colors.isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }
    val highlightAlpha = animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = 90)
        },
        label = "glassMenuRowHighlight",
    )
    DisposableEffect(swipeState, action) {
        onDispose { swipeState.unregisterRow(action) }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .linenPressScale(
                interactionSource = interaction,
                pressedScale = 0.985f,
                externalPressed = isDragHovered,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .onGloballyPositioned { coords ->
                // 菜单容器通过 placeWithLayer 做缩放/位移时，boundsInRoot 会带入动画层变换；
                // 行命中区使用「最终落位 placement + 行在 Column 内的未变换布局偏移」得到稳定根坐标。
                val geometry = menuGeometry.value
                val finalBounds = if (geometry != null) {
                    val localOffset = coords.positionInParent()
                    val left = geometry.placementX + localOffset.x
                    val top = geometry.placementY + localOffset.y
                    Rect(
                        left = left,
                        top = top,
                        right = left + coords.size.width,
                        bottom = top + coords.size.height,
                    )
                } else {
                    coords.boundsInRoot()
                }
                swipeState.registerRow(action, finalBounds)
            },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 6.dp)
                .graphicsLayer { alpha = highlightAlpha.value }
                .clip(highlightShape)
                .background(highlightColor),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 11.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint ?: colors.ink.copy(alpha = 0.88f),
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = label,
                color = tint ?: colors.ink,
                style = LinenCobaltTypography.rowLabel.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Normal,
                ),
                maxLines = 1,
            )
        }
    }
}
