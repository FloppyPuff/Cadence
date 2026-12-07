package app.cadence.android.ui.motion

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 标识当前页面是否已托管在 [ContainerTransformHost] 中由根级 `PredictiveBackHandler` 接管常规返回；
 * 二级页在无内部子态（弹窗/内嵌子页）时据此让位，保留独立预览时的 `BackHandler` 兼容。
 */
val LocalContainerHandlesBack = staticCompositionLocalOf { false }

data class ContainerTransformEntry<T : Any>(
    val payload: T,
    val anchorKey: String?,
    val initialRect: Rect?,
    val sourceCornerDp: Float,
    val sourceSurfaceColor: Color,
    val sourceAccentColor: Color,
    val capturedLayer: GraphicsLayer?,
)

/**
 * 全程可打断容器变形物理状态机：
 * - 单一连续进度 `flightProgress`（`0f` 源槽位 <-> `1f` 全屏）与 2D 预测性返回进度 `predictiveProgress` 统一驱动；
 * - 支持展开半途侧滑折返、高频连点抢占新锚点、锚点失效（删除/改时段）原位微缩淡出安全兜底；
 * - 全部动画数值均在 `graphicsLayer` / `drawWithContent` 绘制阶段读取，120Hz 零重组。
 */
@Stable
class ContainerTransformController<T : Any>(
    private val scope: CoroutineScope,
    private val anchorRegistry: MotionAnchorRegistry,
    private val isReducedMotion: () -> Boolean,
) {
    var currentEntry: ContainerTransformEntry<T>? by mutableStateOf(null)
        private set

    internal val flightProgress = Animatable(0f)
    internal val predictiveProgress = Animatable(0f)
    internal var isClosing by mutableStateOf(false)
        private set

    internal var predictiveEdge by mutableIntStateOf(0)
    internal var predictiveTouchYDeltaPx by mutableFloatStateOf(0f)
    internal var commitStartRect by mutableStateOf<Rect?>(null)
    internal var commitStartCornerDp by mutableStateOf<Float?>(null)
    internal var fallbackFadeOut by mutableStateOf(false)
    internal var rootSize by mutableStateOf(Size.Zero)

    private var activeAnimationJob: Job? = null

    val isVisible: Boolean
        get() = currentEntry != null

    val activePayload: T?
        get() = currentEntry?.payload

    /** 供底层 `MainSpaceLayer` 同步景深退场使用（预测性返回拖动时实时回弹清晰） */
    val effectiveDepthProgress: Float
        get() {
            if (currentEntry == null) return 0f
            val base = flightProgress.value.coerceIn(0f, 1f)
            val back = predictiveProgress.value.coerceIn(0f, 1f)
            return (base * (1f - back * 0.65f)).coerceIn(0f, 1f)
        }

    /** 展开与高位收起拦截底层触摸；收起末段 `< 0.35f` 提前放行，支持连点抢占 */
    val shouldBlockUnderlyingTouches: Boolean
        get() {
            if (currentEntry == null) return false
            if (isClosing && flightProgress.value < ContainerMotionTokens.EARLY_DISMISS_TOUCH_THRESHOLD) {
                return false
            }
            return true
        }

    /** 预测性返回启用条件：只要存在正在展示或展开中的容器即可拦截（支持半途打断折返） */
    val canHandlePredictiveBack: Boolean
        get() = currentEntry != null && !isClosing

    fun open(
        payload: T,
        anchorKey: String?,
        fallbackCornerDp: Float = 16f,
        fallbackSurfaceColor: Color = Color.Transparent,
        fallbackAccentColor: Color = Color.Transparent,
    ) {
        val existing = currentEntry
        // 高频连点同一目标且正处于收起途中：直接无缝反向拉回全屏，零闪烁零重排
        if (existing != null && existing.payload == payload && existing.anchorKey == anchorKey && isClosing && !fallbackFadeOut) {
            activeAnimationJob?.cancel()
            isClosing = false
            commitStartRect = null
            commitStartCornerDp = null
            activeAnimationJob = scope.launch {
                predictiveProgress.snapTo(0f)
                if (isReducedMotion()) {
                    flightProgress.animateTo(1f, tween(ContainerMotionTokens.REDUCED_MOTION_FADE_MS))
                } else {
                    flightProgress.animateTo(1f, ContainerMotionTokens.BoundsSpring)
                }
            }
            return
        }

        // 高频连点切换新卡片或全新打开：立刻抢占旧飞行任务并复位旧锚点可见性
        activeAnimationJob?.cancel()
        val snap = anchorKey?.let { anchorRegistry.snapshot(it) }
        val validRect = anchorKey?.let { anchorRegistry.resolveValidBounds(it, rootSize) }
            ?: snap?.boundsInRoot?.takeIf { it.width > 1f && it.height > 1f }

        val entry = ContainerTransformEntry(
            payload = payload,
            anchorKey = anchorKey,
            initialRect = validRect,
            sourceCornerDp = snap?.cornerRadiusDp ?: fallbackCornerDp,
            sourceSurfaceColor = snap?.surfaceColor ?: fallbackSurfaceColor,
            sourceAccentColor = snap?.accentColor ?: fallbackAccentColor,
            capturedLayer = snap?.graphicsLayer,
        )

        currentEntry = entry
        isClosing = false
        fallbackFadeOut = false
        commitStartRect = null
        commitStartCornerDp = null
        predictiveTouchYDeltaPx = 0f
        anchorRegistry.activeHiddenKey = if (validRect != null) anchorKey else null

        activeAnimationJob = scope.launch {
            predictiveProgress.snapTo(0f)
            flightProgress.snapTo(0f)
            if (isReducedMotion()) {
                flightProgress.animateTo(1f, tween(ContainerMotionTokens.REDUCED_MOTION_FADE_MS))
            } else {
                flightProgress.animateTo(1f, ContainerMotionTokens.BoundsSpring)
            }
        }
    }

    /** 常规返回（点击顶栏返回键或业务完成关闭）：平滑吸回实时源槽位，锚点失效则安全微缩淡出 */
    fun dismiss() {
        val entry = currentEntry ?: return
        if (isClosing) return
        activeAnimationJob?.cancel()
        isClosing = true

        val liveRect = resolveLiveReturnRect(entry)
        fallbackFadeOut = (liveRect == null)
        anchorRegistry.activeHiddenKey = if (liveRect != null) entry.anchorKey else null

        activeAnimationJob = scope.launch {
            if (isReducedMotion()) {
                flightProgress.animateTo(0f, tween(ContainerMotionTokens.REDUCED_MOTION_FADE_MS))
            } else {
                flightProgress.animateTo(0f, ContainerMotionTokens.BoundsSpring)
            }
            finishDismiss(entry)
        }
    }

    /** 立即关闭（例如极端切换场景） */
    fun dismissImmediate() {
        activeAnimationJob?.cancel()
        val entry = currentEntry
        if (entry != null && anchorRegistry.activeHiddenKey == entry.anchorKey) {
            anchorRegistry.activeHiddenKey = null
        }
        currentEntry = null
        isClosing = false
        fallbackFadeOut = false
        commitStartRect = null
        commitStartCornerDp = null
        scope.launch {
            flightProgress.snapTo(0f)
            predictiveProgress.snapTo(0f)
        }
    }

    internal fun onPredictiveBackStart(swipeEdge: Int) {
        val entry = currentEntry ?: return
        activeAnimationJob?.cancel()
        predictiveEdge = swipeEdge
        predictiveTouchYDeltaPx = 0f
        // 若用户在展开半途即刻发起侧滑，无缝切入回位态
        if (flightProgress.value < 0.96f) {
            val liveRect = resolveLiveReturnRect(entry)
            fallbackFadeOut = (liveRect == null)
        }
    }

    internal suspend fun onPredictiveBackProgress(progress: Float, swipeEdge: Int, touchYDeltaPx: Float) {
        predictiveEdge = swipeEdge
        predictiveTouchYDeltaPx = touchYDeltaPx
        predictiveProgress.snapTo(progress.coerceIn(0f, 1f))
    }

    internal fun onPredictiveBackCancel() {
        val entry = currentEntry ?: return
        activeAnimationJob?.cancel()
        isClosing = false
        commitStartRect = null
        commitStartCornerDp = null
        activeAnimationJob = scope.launch {
            launch {
                predictiveProgress.animateTo(0f, ContainerMotionTokens.PredictiveCancelSpring)
                predictiveTouchYDeltaPx = 0f
            }
            if (flightProgress.value < 0.999f) {
                flightProgress.animateTo(1f, ContainerMotionTokens.BoundsSpring)
            }
        }
        // 确保原锚点继续保持隐藏避免双影
        if (entry.anchorKey != null && resolveLiveReturnRect(entry) != null) {
            anchorRegistry.activeHiddenKey = entry.anchorKey
        }
    }

    internal fun onPredictiveBackCommit(screenCornerDp: Float) {
        val entry = currentEntry ?: return
        activeAnimationJob?.cancel()
        isClosing = true

        val liveRect = resolveLiveReturnRect(entry)
        fallbackFadeOut = (liveRect == null)
        anchorRegistry.activeHiddenKey = if (liveRect != null) entry.anchorKey else null

        val pBack = predictiveProgress.value.coerceIn(0f, 1f)
        val curFlight = flightProgress.value.coerceIn(0f, 1f)
        val fullRect = Rect(0f, 0f, rootSize.width, rootSize.height)

        // 计算松手这一瞬间的真实悬浮窗口几何坐标与圆角，零跳变衔接吸回弹簧（含展开半途侧滑折返）
        val startRect: Rect = when {
            pBack > 0.001f -> {
                val backRect = ContainerMotionTokens.computePredictiveBackRect(
                    progress = pBack,
                    swipeEdge = predictiveEdge,
                    touchYDeltaPx = predictiveTouchYDeltaPx,
                    rootWidthPx = rootSize.width,
                    rootHeightPx = rootSize.height,
                )
                if (curFlight >= 0.99f) {
                    backRect
                } else if (liveRect != null) {
                    ContainerMotionTokens.lerpRect(liveRect, backRect, curFlight)
                } else {
                    backRect
                }
            }
            liveRect != null -> ContainerMotionTokens.lerpRect(liveRect, fullRect, curFlight)
            else -> fullRect
        }
        val startCorner = ContainerMotionTokens.computeFlightCornerRadiusDp(
            progress = curFlight,
            sourceCornerDp = entry.sourceCornerDp,
            screenCornerDp = screenCornerDp,
            predictiveProgress = pBack,
        )

        commitStartRect = startRect
        commitStartCornerDp = startCorner

        activeAnimationJob = scope.launch {
            predictiveProgress.snapTo(0f)
            predictiveTouchYDeltaPx = 0f
            flightProgress.snapTo(1f)
            if (isReducedMotion()) {
                flightProgress.animateTo(0f, tween(ContainerMotionTokens.REDUCED_MOTION_FADE_MS))
            } else {
                flightProgress.animateTo(0f, ContainerMotionTokens.PredictiveCommitSpring)
            }
            finishDismiss(entry)
        }
    }

    internal fun resolveLiveReturnRect(entry: ContainerTransformEntry<T>): Rect? {
        val key = entry.anchorKey ?: return null
        return anchorRegistry.resolveValidBounds(key, rootSize)
    }

    private fun finishDismiss(entry: ContainerTransformEntry<T>) {
        // 仅当仍是同一个 entry 时才清理，避免误清高频连点抢占后的新 entry
        if (currentEntry === entry) {
            if (anchorRegistry.activeHiddenKey == entry.anchorKey) {
                anchorRegistry.activeHiddenKey = null
            }
            currentEntry = null
            isClosing = false
            fallbackFadeOut = false
            commitStartRect = null
            commitStartCornerDp = null
        }
    }
}

@Composable
fun <T : Any> rememberContainerTransformController(
    anchorRegistry: MotionAnchorRegistry,
): ContainerTransformController<T> {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    return remember(scope, anchorRegistry) {
        ContainerTransformController(
            scope = scope,
            anchorRegistry = anchorRegistry,
            isReducedMotion = { reducedMotion },
        )
    }
}

/**
 * 旗舰级容器变形承载浮层（120Hz 零重组 + FillWidth 等宽微缩裁切 + 2D 预测性返回）：
 * - 目标页始终按全屏宽度只布局一次，每帧位移/等比缩放/圆角裁切/叠化全部在绘制阶段完成；
 * - 静止满屏态（`flightProgress >= 0.999f && predictiveProgress <= 0.001f`）完全释放裁切层，零常驻性能损耗。
 */
@Composable
fun <T : Any> ContainerTransformHost(
    controller: ContainerTransformController<T>,
    modifier: Modifier = Modifier,
    content: @Composable (payload: T, dismiss: () -> Unit) -> Unit,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val screenCornerDp = rememberScreenCornerRadiusDp()
    val entry = controller.currentEntry

    // 实时捕获系统预测性返回手势（含 progress、touchY 纵向阻尼跟手、swipeEdge 反方向微移）
    PredictiveBackHandler(enabled = controller.canHandlePredictiveBack) { backEvents ->
        var startTouchY: Float? = null
        var started = false
        try {
            backEvents.collect { event ->
                if (!started) {
                    started = true
                    startTouchY = event.touchY
                    controller.onPredictiveBackStart(event.swipeEdge)
                }
                val deltaY = event.touchY - (startTouchY ?: event.touchY)
                controller.onPredictiveBackProgress(
                    progress = event.progress,
                    swipeEdge = event.swipeEdge,
                    touchYDeltaPx = deltaY,
                )
            }
            controller.onPredictiveBackCommit(screenCornerDp)
        } catch (_: CancellationException) {
            controller.onPredictiveBackCancel()
        }
    }

    val clipPath = remember { Path() }
    val stableDismiss = remember(controller) { { controller.dismiss() } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                controller.rootSize = Size(size.width.toFloat(), size.height.toFloat())
            },
    ) {
        if (entry != null) {
            val pagePaperColor = colors.paper
            val shadowColor = if (colors.isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF0F172A).copy(alpha = 0.14f)

            // 绘制辅助函数：在绘制阶段零分配计算当前飞行矩形与圆角
            fun computeCurrentRectAndCorner(rootW: Float, rootH: Float): Pair<Rect, Float> {
                val fullRect = Rect(0f, 0f, rootW, rootH)
                val p = controller.flightProgress.value.coerceIn(0f, 1f)
                val pBack = controller.predictiveProgress.value.coerceIn(0f, 1f)

                if (reducedMotion) {
                    return fullRect to 0f
                }

                // 场景 1：正在进行 2D 预测性返回拖拽
                if (pBack > 0.001f && !controller.isClosing) {
                    val backRect = ContainerMotionTokens.computePredictiveBackRect(
                        progress = pBack,
                        swipeEdge = controller.predictiveEdge,
                        touchYDeltaPx = controller.predictiveTouchYDeltaPx,
                        rootWidthPx = rootW,
                        rootHeightPx = rootH,
                    )
                    val rect = if (p >= 0.99f) {
                        backRect
                    } else {
                        val liveAnchor = controller.resolveLiveReturnRect(entry) ?: entry.initialRect
                        if (liveAnchor != null) {
                            ContainerMotionTokens.lerpRect(liveAnchor, backRect, p)
                        } else {
                            backRect
                        }
                    }
                    val corner = ContainerMotionTokens.computeFlightCornerRadiusDp(
                        progress = p,
                        sourceCornerDp = entry.sourceCornerDp,
                        screenCornerDp = screenCornerDp,
                        predictiveProgress = pBack,
                    )
                    return rect to corner
                }

                // 场景 2：锚点失效或无锚点（如 DeepLink / 课程已删除或改时段）-> 安全居中微缩淡出
                val targetAnchorRect = if (controller.isClosing) {
                    if (controller.fallbackFadeOut) null else controller.resolveLiveReturnRect(entry)
                } else {
                    controller.resolveLiveReturnRect(entry) ?: entry.initialRect
                }

                if (targetAnchorRect == null) {
                    val scale = 0.90f + 0.10f * p
                    val w = rootW * scale
                    val h = rootH * scale
                    val l = (rootW - w) / 2f
                    val t = (rootH - h) / 2f
                    val corner = if (p >= 0.999f) screenCornerDp else (1f - p) * 28f + p * screenCornerDp
                    return Rect(l, t, l + w, t + h) to corner
                }

                // 场景 3：正常容器变形（含预测性返回松手后的无缝 commitStartRect 衔接）
                val upperRect = controller.commitStartRect ?: fullRect
                val rect = ContainerMotionTokens.lerpRect(targetAnchorRect, upperRect, p)
                val corner = ContainerMotionTokens.computeFlightCornerRadiusDp(
                    progress = p,
                    sourceCornerDp = entry.sourceCornerDp,
                    screenCornerDp = screenCornerDp,
                    predictiveProgress = 0f,
                    commitStartCornerDp = controller.commitStartCornerDp,
                )
                return rect to corner
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val p = controller.flightProgress.value.coerceIn(0f, 1f)
                        val pBack = controller.predictiveProgress.value.coerceIn(0f, 1f)
                        val isRestingFullScreen = p >= 0.999f && pBack <= 0.001f && !controller.isClosing

                        if (isRestingFullScreen) {
                            // 静止满屏态：彻底释放裁切与过渡绘制，零常驻 GPU 损耗
                            drawContent()
                            return@drawWithContent
                        }

                        val (curRect, cornerDp) = computeCurrentRectAndCorner(size.width, size.height)
                        if (curRect.width <= 0.5f || curRect.height <= 0.5f) return@drawWithContent

                        val cornerPx = (cornerDp.dp.toPx()).coerceAtMost(minOf(curRect.width, curRect.height) / 2f)
                        val hasAnchor = !controller.fallbackFadeOut &&
                            (entry.initialRect != null || controller.resolveLiveReturnRect(entry) != null)
                        val globalAlpha = if (reducedMotion || !hasAnchor) p else 1f

                        // 飞行/浮窗期间外轮廓轻柔实体边界投影，提升悬浮层次
                        if (!reducedMotion && (pBack > 0.01f || p < 0.98f)) {
                            val elevFactor = if (pBack > 0.01f) pBack else kotlin.math.sin(p * Math.PI).toFloat()
                            val pad = (2.dp.toPx() * elevFactor).coerceAtLeast(0.5f)
                            drawRoundRect(
                                color = shadowColor.copy(alpha = shadowColor.alpha * elevFactor * globalAlpha),
                                topLeft = Offset(curRect.left - pad * 0.4f, curRect.top + pad * 1.4f),
                                size = Size(curRect.width + pad * 0.8f, curRect.height + pad * 0.4f),
                                cornerRadius = CornerRadius(cornerPx + pad, cornerPx + pad),
                            )
                        }

                        clipPath.rewind()
                        clipPath.addRoundRect(
                            RoundRect(
                                rect = curRect,
                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                            ),
                        )

                        clipPath(clipPath) {
                            // 1. 容器底层面色平滑过渡：源槽位底色 -> 目标页纸色（杜绝起飞闪白）
                            val startSurface = if (entry.sourceSurfaceColor.alpha > 0.01f) {
                                entry.sourceSurfaceColor
                            } else {
                                pagePaperColor
                            }
                            val surfaceBlend = if (hasAnchor && !reducedMotion) {
                                (p / 0.35f).coerceIn(0f, 1f)
                            } else {
                                1f
                            }
                            val blendedBg = lerp(startSurface, pagePaperColor, surfaceBlend)
                            drawRect(
                                color = blendedBg.copy(alpha = blendedBg.alpha * globalAlpha),
                                topLeft = curRect.topLeft,
                                size = curRect.size,
                            )

                            // 2. 目标页面内容（由内层 graphicsLayer 做 FillWidth 等宽微缩与非对称淡入）
                            this@drawWithContent.drawContent()

                            // 3. 源卡片硬件快照交接层（0% -> 28% 快速淡出，落回前 34% -> 4% 柔和重现）
                            if (!reducedMotion && hasAnchor && pBack <= 0.001f) {
                                val srcAlpha = ContainerMotionTokens.computeSourceContentAlpha(p, controller.isClosing)
                                val layer = entry.capturedLayer
                                if (srcAlpha > 0.004f && layer != null && !layer.isReleased) {
                                    val srcW = layer.size.width.toFloat()
                                    val srcH = layer.size.height.toFloat()
                                    if (srcW > 1f && srcH > 1f) {
                                        // 与目标页保持一致的等比 FillWidth 缩放，杜绝源卡片文字纵向拉扯变形
                                        val uniformScale = curRect.width / srcW
                                        layer.alpha = srcAlpha
                                        withTransform({
                                            translate(curRect.left, curRect.top)
                                            scale(uniformScale, uniformScale, pivot = Offset.Zero)
                                        }) {
                                            drawLayer(layer)
                                        }
                                    }
                                }

                                // 4. 彩色课程块主题色微柔锚点过渡（0% -> 18% 消融）
                                val accentAlpha = ContainerMotionTokens.computeSourceAccentAlpha(p, controller.isClosing)
                                if (accentAlpha > 0.004f && entry.sourceAccentColor.alpha > 0.01f) {
                                    drawRect(
                                        color = entry.sourceAccentColor.copy(
                                            alpha = entry.sourceAccentColor.alpha * accentAlpha * 0.22f,
                                        ),
                                        topLeft = curRect.topLeft,
                                        size = curRect.size,
                                    )
                                }
                            }
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = controller.flightProgress.value.coerceIn(0f, 1f)
                            val pBack = controller.predictiveProgress.value.coerceIn(0f, 1f)
                            val isResting = p >= 0.999f && pBack <= 0.001f && !controller.isClosing

                            if (isResting) {
                                translationX = 0f
                                translationY = 0f
                                scaleX = 1f
                                scaleY = 1f
                                alpha = 1f
                                return@graphicsLayer
                            }

                            if (reducedMotion) {
                                translationX = 0f
                                translationY = 0f
                                scaleX = 1f
                                scaleY = 1f
                                alpha = p
                                return@graphicsLayer
                            }

                            val (curRect, _) = computeCurrentRectAndCorner(size.width, size.height)
                            val widthRatio = if (size.width > 1f) {
                                (curRect.width / size.width).coerceAtLeast(0.01f)
                            } else {
                                1f
                            }
                            val hasAnchor = !controller.fallbackFadeOut &&
                                (entry.initialRect != null || controller.resolveLiveReturnRect(entry) != null)

                            // 核心规格：「等宽微缩 + 纵向裁切」，确保飞行全程顶栏完整无截断
                            transformOrigin = TransformOrigin(0f, 0f)
                            translationX = curRect.left
                            translationY = curRect.top
                            scaleX = widthRatio
                            scaleY = widthRatio
                            alpha = if (hasAnchor) {
                                if (pBack > 0.001f && !controller.isClosing && p >= 0.95f) {
                                    1f
                                } else {
                                    ContainerMotionTokens.computeTargetContentAlpha(p, controller.isClosing)
                                }
                            } else {
                                p
                            }
                        },
                ) {
                    CompositionLocalProvider(LocalContainerHandlesBack provides true) {
                        content(entry.payload, stableDismiss)
                    }
                }
            }
        }
    }
}
