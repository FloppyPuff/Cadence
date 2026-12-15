package app.cadence.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * 液态果冻物理交互分级参数规格。
 */
@Immutable
data class JellyTouchSpec(
    val maxOffset: Dp,
    val dampingFactor: Dp,
    val maxStretch: Float,
    val areaMode: JellyAreaMode,
    val pressSwellScale: Float,
    val hitSlopBuffer: Dp = 24.dp,
    /**
     * 为 `true` 时适配 `LazyColumn` / `verticalScroll` 滚动容器：
     * 绝不提前消费垂直滚动事件，发现父容器接管或明显纵向滑动立即平滑复位并释放手势。
     */
    val scrollSafe: Boolean = true,
) {
    companion object {
        /** 顶栏紧凑按钮：极轻克制按压微缩 0.985f */
        val Circular = JellyTouchSpec(
            maxOffset = 2.dp,
            dampingFactor = 160.dp,
            maxStretch = 0.015f,
            areaMode = JellyAreaMode.CIRCULAR,
            pressSwellScale = 0.985f,
            scrollSafe = false,
        )

        /** 顶栏小操作键 / 悬浮反色键：0.985f 利落实体按压反馈 */
        val TopBarCapsule = JellyTouchSpec(
            maxOffset = 1.5.dp,
            dampingFactor = 140.dp,
            maxStretch = 0.01f,
            areaMode = JellyAreaMode.TEXT_CAPSULE,
            pressSwellScale = 0.985f,
            scrollSafe = false,
        )

        /** 宽矩形主/次/危险按钮：0.985f 轻量微缩 + 滚动安全 */
        val WideButton = JellyTouchSpec(
            maxOffset = 1.5.dp,
            dampingFactor = 140.dp,
            maxStretch = 0.008f,
            areaMode = JellyAreaMode.TEXT_CAPSULE,
            pressSwellScale = 0.985f,
            scrollSafe = true,
        )

        /** 卡片内操作按钮（复制 / 编辑 / 删除 / 样式 / 添加）：0.985f 微缩 + 滚动安全 */
        val CardAction = JellyTouchSpec(
            maxOffset = 1.5.dp,
            dampingFactor = 135.dp,
            maxStretch = 0.01f,
            areaMode = JellyAreaMode.TEXT_CAPSULE,
            pressSwellScale = 0.985f,
            scrollSafe = true,
        )
    }
}

/**
 * 零重组果冻物理状态容器：所有动效数值均保存在 [Animatable] 中，
 * 仅在绘制阶段 (`drawWithContent` / `graphicsLayer`) 读取，确保 120Hz 零重组开销。
 */
@Stable
class JellyTouchState {
    val offsetX = Animatable(0f)
    val offsetY = Animatable(0f)
    val pressProgress = Animatable(0f)

    /** 仅在按下与回弹完全归位时切换两次，驱动 `zIndex` 置顶避免被同级兄弟遮挡，零逐帧重组。 */
    var isElevated by mutableStateOf(false)
        private set
    private var gestureGen = 0

    internal fun onPressStart(
        scope: CoroutineScope,
        motionOff: Boolean,
        pressSpring: SpringSpec<Float>,
    ) {
        gestureGen++
        isElevated = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (motionOff) {
                pressProgress.snapTo(1f)
            } else {
                pressProgress.animateTo(1f, pressSpring)
            }
        }
    }

    internal fun onDragSnap(scope: CoroutineScope, dx: Float, dy: Float, motionOff: Boolean) {
        if (motionOff) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            offsetX.snapTo(dx)
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            offsetY.snapTo(dy)
        }
    }

    internal fun onRelease(
        scope: CoroutineScope,
        motionOff: Boolean,
        reboundSpring: SpringSpec<Float>,
        offsetReboundSpring: SpringSpec<Float> = reboundSpring,
        initialVelocityX: Float = 0f,
        initialVelocityY: Float = 0f,
    ) {
        val safeVx = if (initialVelocityX.isFinite()) initialVelocityX else 0f
        val safeVy = if (initialVelocityY.isFinite()) initialVelocityY else 0f
        val gen = gestureGen
        val j1 = scope.launch {
            if (motionOff) {
                offsetX.snapTo(0f)
            } else {
                offsetX.animateTo(0f, offsetReboundSpring, initialVelocity = safeVx)
            }
        }
        val j2 = scope.launch {
            if (motionOff) {
                offsetY.snapTo(0f)
            } else {
                offsetY.animateTo(0f, offsetReboundSpring, initialVelocity = safeVy)
            }
        }
        val j3 = scope.launch {
            if (motionOff) {
                pressProgress.snapTo(0f)
            } else {
                pressProgress.animateTo(0f, reboundSpring)
            }
        }
        scope.launch {
            j1.join()
            j2.join()
            j3.join()
            if (gestureGen == gen) {
                isElevated = false
            }
        }
    }
}

@Composable
fun rememberJellyTouchState(): JellyTouchState = remember { JellyTouchState() }

/**
 * 监听按下、磁吸跟手拖拽、滚动冲突自动让位、热区外扩防误触与二阶弹簧回弹。
 */
fun Modifier.jellyTouchInput(
    state: JellyTouchState,
    spec: JellyTouchSpec,
    enabled: Boolean = true,
    hapticOnPress: Boolean = false,
    hapticOnClick: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val haptics = LocalLinenHaptics.current
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = !CadenceMotion.isMotionEnabled(effectiveSpeed)
    val pressSpring = remember(effectiveSpeed) {
        CadenceMotion.interactivePressDown(effectiveSpeed)
    }
    val reboundSpring = remember(effectiveSpeed) {
        CadenceMotion.interactiveRelease(effectiveSpeed)
    }
    val offsetReboundSpring = remember(effectiveSpeed) {
        CadenceMotion.interactiveRelease(effectiveSpeed, CadenceMotion.PIXEL_VISIBILITY)
    }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val currentOnClick by rememberUpdatedState(onClick)
    val currentHapticOnPress by rememberUpdatedState(hapticOnPress)
    val currentHapticOnClick by rememberUpdatedState(hapticOnClick)

    val maxOffsetPx = with(density) { spec.maxOffset.toPx() }
    val dampingPx = with(density) { spec.dampingFactor.toPx() }
    val hitSlopPx = with(density) { spec.hitSlopBuffer.toPx() }

    this
        .semantics(mergeDescendants = true) {
            role = Role.Button
            if (enabled) {
                onClick {
                    if (currentHapticOnClick) haptics.click()
                    currentOnClick()
                    true
                }
            }
        }
        .pointerInput(
            enabled,
            spec,
            motionOff,
            pressSpring,
            reboundSpring,
            offsetReboundSpring,
            maxOffsetPx,
            dampingPx,
            hitSlopPx,
        ) {
            if (!enabled) return@pointerInput
            val touchSlop = viewConfiguration.touchSlop

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (spec.scrollSafe && down.isConsumed) return@awaitEachGesture

                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)
                var hasDragged = false
                var dragMoveSamples = 0

                state.onPressStart(scope, motionOff, pressSpring)
                if (currentHapticOnPress) {
                    haptics.tick()
                }

                var cancelledByScroll = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (spec.scrollSafe && change.isConsumed) {
                            cancelledByScroll = true
                            break
                        }

                        if (change.changedToUpIgnoreConsumed()) {
                            val withinHitArea = JellyPhysics.isWithinHitSlop(
                                x = change.position.x,
                                y = change.position.y,
                                width = size.width.toFloat(),
                                height = size.height.toFloat(),
                                slopPx = hitSlopPx,
                            )
                            val validClick = !cancelledByScroll &&
                                (!spec.scrollSafe || !change.isConsumed) &&
                                withinHitArea
                            if (validClick) {
                                if (!spec.scrollSafe) change.consume()
                                if (currentHapticOnClick) haptics.click()
                                currentOnClick()
                            }
                            break
                        }

                        if (!change.pressed) break

                        val rawDx = change.position.x - down.position.x
                        val rawDy = change.position.y - down.position.y
                        val dragDist = hypot(rawDx.toDouble(), rawDy.toDouble())
                        if (dragDist > touchSlop * 0.25) {
                            hasDragged = true
                            dragMoveSamples++
                        }

                        if (spec.scrollSafe) {
                            // 嵌入滚动容器时：明显纵向拖动超过阈值或父容器已接管时平滑让位，避免轻微斜拖误弹回
                            if (abs(rawDy) > touchSlop * 1.6f && abs(rawDy) > abs(rawDx) * 1.35f) {
                                cancelledByScroll = true
                                break
                            }
                            val dx = JellyPhysics.rubberBand(rawDx, maxOffsetPx, dampingPx)
                            val dy = JellyPhysics.rubberBand(rawDy, maxOffsetPx, dampingPx)
                            state.onDragSnap(scope, dx, dy, motionOff)
                        } else {
                            if (dragDist > touchSlop * 0.4) {
                                change.consume()
                            }
                            val dx = JellyPhysics.rubberBand(rawDx, maxOffsetPx, dampingPx)
                            val dy = JellyPhysics.rubberBand(rawDy, maxOffsetPx, dampingPx)
                            state.onDragSnap(scope, dx, dy, motionOff)
                        }
                    }
                } finally {
                    val releaseVx: Float
                    val releaseVy: Float
                    if (!motionOff && hasDragged && dragMoveSamples >= 2 && !cancelledByScroll) {
                        val rawVelocity = velocityTracker.calculateVelocity()
                        val maxOffset = maxOffsetPx.coerceAtLeast(1f)
                        // 按最大形变位移映射到阻尼坐标空间并钳制，快速轻点或极短拖拽安全回退 0f
                        val dampRatio = (maxOffset / dampingPx.coerceAtLeast(1f)).coerceIn(0.01f, 0.25f)
                        val maxClampedPxPerSec = maxOffset * 10f
                        releaseVx = if (rawVelocity.x.isFinite()) {
                            (rawVelocity.x * dampRatio).coerceIn(-maxClampedPxPerSec, maxClampedPxPerSec)
                        } else {
                            0f
                        }
                        releaseVy = if (rawVelocity.y.isFinite()) {
                            (rawVelocity.y * dampRatio).coerceIn(-maxClampedPxPerSec, maxClampedPxPerSec)
                        } else {
                            0f
                        }
                    } else {
                        releaseVx = 0f
                        releaseVy = 0f
                    }
                    state.onRelease(
                        scope = scope,
                        motionOff = motionOff,
                        reboundSpring = reboundSpring,
                        offsetReboundSpring = offsetReboundSpring,
                        initialVelocityX = releaseVx,
                        initialVelocityY = releaseVy,
                    )
                }
            }
        }
}

/**
 * 背景绘制层变换：承接 100% 阻尼位移、360° 面积守恒果冻形变、按压微胀与光学提亮高光。
 * 所有状态均仅在 `drawWithContent` 绘制阶段消费，零 Recomposition。
 */
fun Modifier.jellySurfaceTransform(
    state: JellyTouchState,
    spec: JellyTouchSpec,
    shape: Shape,
    luminousOverlayColor: Color,
    luminousRimColor: Color = Color.Unspecified,
): Modifier = composed {
    val motionOff = !CadenceMotion.isMotionEnabled(rememberEffectiveMotionSpeed())
    val density = LocalDensity.current
    val maxOffsetPx = remember(density, spec.maxOffset) { with(density) { spec.maxOffset.toPx() } }
    val rimStroke = remember(density) { Stroke(width = with(density) { 0.75.dp.toPx() }) }

    this.drawWithContent {
        val dx = if (motionOff) 0f else state.offsetX.value
        val dy = if (motionOff) 0f else state.offsetY.value
        val press = state.pressProgress.value.coerceIn(0f, 1.4f)

        // 静息态快路径：99% 空闲帧零 JellyStretchTransform 分配、零矩阵压栈
        if (dx == 0f && dy == 0f && press <= 0.004f) {
            this@drawWithContent.drawContent()
            return@drawWithContent
        }

        val stretch = if (motionOff) {
            JellyStretchTransform(0f, 0f, 0f, 1f, 1f, 0f)
        } else {
            JellyPhysics.computeDirectionalStretch(
                dx = dx,
                dy = dy,
                maxOffsetPx = maxOffsetPx,
                maxStretch = spec.maxStretch,
                areaMode = spec.areaMode,
            )
        }
        val swell = if (motionOff) 1f else 1f + (spec.pressSwellScale - 1f) * press

        withTransform({
            translate(left = dx, top = dy)
            if (stretch.angleDegrees != 0f) {
                rotate(degrees = stretch.angleDegrees, pivot = center)
            }
            scale(
                scaleX = stretch.scaleAlong * swell,
                scaleY = stretch.scalePerp * swell,
                pivot = center,
            )
            if (stretch.angleDegrees != 0f) {
                rotate(degrees = -stretch.angleDegrees, pivot = center)
            }
        }) {
            this@drawWithContent.drawContent()

            val highlightFactor = press.coerceIn(0f, 1f)
            if (highlightFactor > 0.004f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                if (luminousOverlayColor != Color.Unspecified && luminousOverlayColor.alpha > 0f) {
                    drawOutline(
                        outline = outline,
                        color = luminousOverlayColor.copy(alpha = luminousOverlayColor.alpha * highlightFactor),
                    )
                }
                if (luminousRimColor != Color.Unspecified && luminousRimColor.alpha > 0f) {
                    drawOutline(
                        outline = outline,
                        color = luminousRimColor.copy(alpha = luminousRimColor.alpha * highlightFactor),
                        style = rimStroke,
                    )
                }
            }
        }
    }
}

/**
 * 前景内容层变换：仅跟随位移 `(dx, dy)` 与微弱等比微胀，不承接方向性拉伸压扁，
 * 保证文字与矢量图标边缘在 360° 拖拽中始终锐利不畸变。
 */
fun Modifier.jellyContentTransform(
    state: JellyTouchState,
    spec: JellyTouchSpec,
): Modifier = composed {
    val motionOff = !CadenceMotion.isMotionEnabled(rememberEffectiveMotionSpeed())
    this.graphicsLayer {
        if (motionOff) return@graphicsLayer
        val dx = state.offsetX.value
        val dy = state.offsetY.value
        val press = state.pressProgress.value.coerceIn(0f, 1.4f)
        val uniformScale = 1f + (spec.pressSwellScale - 1f) * 0.85f * press
        translationX = dx
        translationY = dy
        scaleX = uniformScale
        scaleY = uniformScale
    }
}

/**
 * 便捷单层果冻修饰符（供无前景分离需求的简单图形控件直接复用）。
 */
fun Modifier.jellyTouch(
    spec: JellyTouchSpec,
    shape: Shape,
    luminousOverlayColor: Color,
    luminousRimColor: Color = Color.Unspecified,
    enabled: Boolean = true,
    hapticOnPress: Boolean = false,
    hapticOnClick: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val state = rememberJellyTouchState()
    this
        .zIndex(if (state.isElevated) 16f else 0f)
        .jellyTouchInput(
            state = state,
            spec = spec,
            enabled = enabled,
            hapticOnPress = hapticOnPress,
            hapticOnClick = hapticOnClick,
            onClick = onClick,
        )
        .jellySurfaceTransform(
            state = state,
            spec = spec,
            shape = shape,
            luminousOverlayColor = luminousOverlayColor,
            luminousRimColor = luminousRimColor,
        )
}

/**
 * 背景与前景解耦的通用果冻交互容器：
 * - [surfaceModifier] 绘制阴影、渐变背景与高光描边，承接 100% 360° 果冻形变与光学提亮；
 * - [content] 仅跟随平滑位移与轻微等比缩放，保证文字与图标锐利无畸变。
 */
@Composable
fun JellyInteractive(
    spec: JellyTouchSpec,
    shape: Shape,
    luminousOverlayColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    surfaceModifier: Modifier = Modifier,
    luminousRimColor: Color = Color.Unspecified,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    enabled: Boolean = true,
    hapticOnPress: Boolean = false,
    hapticOnClick: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberJellyTouchState()

    Box(
        modifier = modifier
            .zIndex(if (state.isElevated) 16f else 0f)
            .jellyTouchInput(
            state = state,
            spec = spec,
            enabled = enabled,
            hapticOnPress = hapticOnPress,
            hapticOnClick = hapticOnClick,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .jellySurfaceTransform(
                    state = state,
                    spec = spec,
                    shape = shape,
                    luminousOverlayColor = luminousOverlayColor,
                    luminousRimColor = luminousRimColor,
                )
                .then(surfaceModifier),
        )
        Box(
            modifier = Modifier
                .jellyContentTransform(state = state, spec = spec)
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}
