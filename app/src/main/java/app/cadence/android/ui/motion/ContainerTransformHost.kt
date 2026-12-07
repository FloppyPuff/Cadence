package app.cadence.android.ui.motion

import android.util.Log
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LocalLinenColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val MOTION_LOG_TAG = "CadenceMotion"

/**
 * 标识当前页面是否已托管在 [ContainerTransformHost] 中由根级 `PredictiveBackHandler` 接管常规返回；
 * 二级页在无内部子态（弹窗/内嵌子页）时据此不注册冗余 `BackHandler`，确保 `PredictiveBackHandler` 位于栈顶。
 */
val LocalContainerHandlesBack = staticCompositionLocalOf { false }

data class ContainerTransformEntry<T : Any>(
    val payload: T,
    val anchorKey: String?,
    val initialRect: Rect?,
    val initialRawTopOffsetPx: Float,
    val sourceCornerDp: Float,
    val sourceSurfaceColor: Color,
    val sourceAccentColor: Color,
    val capturedLayer: GraphicsLayer?,
)

/**
 * 全程可打断容器变形物理状态机（单一数据源 + 4 档速度联动版）：
 * - 单一连续进度 `flightProgress`（`0f` 源槽位 <-> `1f` 全屏）与 2D 预测性返回进度 `predictiveProgress` 统一驱动；
 * - 母页隐藏锚点严格且唯一地由 [hiddenAnchorKey] 从 [currentEntry] 实时派生，杜绝高频连点抢占时错误行变空白；
 * - 飞行容器实体底板在 `progress >= 0.06f` 期间严格保持 `alpha = 1f` 完全不透明，彻底隔绝底层母页穿透；
 * - 所有动画数值均在 `graphicsLayer` / `drawWithContent` 绘制阶段读取，120Hz 零重组。
 */
@Stable
class ContainerTransformController<T : Any>(
    private val scope: CoroutineScope,
    private val anchorRegistry: MotionAnchorRegistry,
    private val motionSpeedProvider: () -> MotionSpeedPreset,
) {
    private val activeProfile: MotionSpeedProfile
        get() = ContainerMotionTokens.profileFor(motionSpeedProvider())

    private val isSimpleFadeMode: Boolean
        get() = !activeProfile.isContainerTransformEnabled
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

    /**
     * 单一数据源：当前母页中唯一隐藏的锚点 Key，严格由当前飞行容器内正在渲染的 [currentEntry] 实时派生。
     * 收起期间保持底槽隐藏直至容器完全贴合原位（`progress <= 0.015f`）再瞬间交接，彻底消除最后 ~50ms 视差重影。
     */
    val hiddenAnchorKey: String?
        get() {
            if (isSimpleFadeMode) return null
            val entry = currentEntry ?: return null
            if (fallbackFadeOut) return null
            val key = entry.anchorKey ?: return null
            if (isClosing && flightProgress.value <= ContainerMotionTokens.SOURCE_REVEAL_PROGRESS_THRESHOLD) {
                return null
            }
            if (entry.initialRect == null && resolveLiveReturnRect(entry) == null) return null
            return key
        }

    /** 供底层 `MainSpaceLayer` 同步景深退场使用（预测性返回拖动时实时回弹清晰；关闭档归零零开销） */
    val effectiveDepthProgress: Float
        get() {
            if (currentEntry == null || !activeProfile.isDepthBlurEnabled) return 0f
            val base = flightProgress.value.coerceIn(0f, 1f)
            val back = predictiveProgress.value.coerceIn(0f, 1f)
            return (base * (1f - back * 0.65f)).coerceIn(0f, 1f)
        }

    /**
     * 展开与静止展示态拦截底层触摸；
     * 一旦进入收起态（`isClosing == true`），立即放行底层触摸（ColorOS / iOS 风格零延迟抢占），
     * 允许用户在返回飞行途中的任意时刻瞬间点开下一个选项或重开当前项。
     */
    val shouldBlockUnderlyingTouches: Boolean
        get() = currentEntry != null && !isClosing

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
                val profile = activeProfile
                predictiveProgress.snapTo(0f)
                if (!profile.isContainerTransformEnabled) {
                    flightProgress.animateTo(1f, tween(profile.fadeDurationMs))
                } else {
                    flightProgress.animateTo(1f, profile.boundsSpring)
                }
            }
            return
        }

        // 原子抢占切换：在替换 currentEntry 前采样新锚点，随后一步原子更新 currentEntry（单一数据源自动切换隐藏行）
        activeAnimationJob?.cancel()
        val snap = anchorKey?.let { anchorRegistry.snapshot(it) }
        val validRect = anchorKey?.let { anchorRegistry.resolveValidBounds(it, rootSize) }
        val rawTopOffset = if (snap != null && validRect != null) {
            (snap.boundsInRoot.top - validRect.top).coerceAtMost(0f)
        } else {
            0f
        }

        val entry = ContainerTransformEntry(
            payload = payload,
            anchorKey = anchorKey,
            initialRect = validRect,
            initialRawTopOffsetPx = rawTopOffset,
            sourceCornerDp = snap?.cornerRadiusDp ?: fallbackCornerDp,
            sourceSurfaceColor = snap?.surfaceColor ?: fallbackSurfaceColor,
            sourceAccentColor = snap?.accentColor ?: fallbackAccentColor,
            capturedLayer = snap?.graphicsLayer,
        )

        isClosing = false
        fallbackFadeOut = false
        commitStartRect = null
        commitStartCornerDp = null
        predictiveTouchYDeltaPx = 0f
        currentEntry = entry

        activeAnimationJob = scope.launch {
            val profile = activeProfile
            predictiveProgress.snapTo(0f)
            flightProgress.snapTo(0f)
            if (!profile.isContainerTransformEnabled) {
                flightProgress.animateTo(1f, tween(profile.fadeDurationMs))
            } else {
                flightProgress.animateTo(1f, profile.boundsSpring)
            }
        }
    }

    /**
     * 显式将当前条目的源锚点标记为失效（例如在课程详情页删除了课程，或经编辑修改了星期/节次导致原槽位迁移）：
     * 关闭详情页时安全降级为原位微缩淡出，严禁飞向空槽或 `(0, 0)`。
     */
    fun invalidateAnchor() {
        if (currentEntry != null) {
            fallbackFadeOut = true
        }
    }

    /** 常规返回（点击顶栏返回键或业务完成关闭）：平滑吸回实时源槽位，锚点失效则安全微缩淡出 */
    fun dismiss() {
        val entry = currentEntry ?: return
        if (isClosing) return
        activeAnimationJob?.cancel()
        isClosing = true

        val liveRect = if (fallbackFadeOut) null else resolveLiveReturnRect(entry)
        fallbackFadeOut = (liveRect == null)

        activeAnimationJob = scope.launch {
            val profile = activeProfile
            if (!profile.isContainerTransformEnabled) {
                flightProgress.animateTo(0f, tween(profile.fadeDurationMs))
            } else {
                flightProgress.animateTo(0f, profile.boundsSpring)
            }
            finishDismiss(entry)
        }
    }

    /** 立即关闭（例如极端切换场景） */
    fun dismissImmediate() {
        activeAnimationJob?.cancel()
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

    internal fun onPredictiveBackStart(expectedEntry: ContainerTransformEntry<T>, swipeEdge: Int) {
        if (currentEntry !== expectedEntry) return
        activeAnimationJob?.cancel()
        predictiveEdge = swipeEdge
        predictiveTouchYDeltaPx = 0f
        if (flightProgress.value < 0.96f) {
            val liveRect = resolveLiveReturnRect(expectedEntry)
            fallbackFadeOut = (liveRect == null)
        }
    }

    internal suspend fun onPredictiveBackProgress(
        expectedEntry: ContainerTransformEntry<T>,
        progress: Float,
        swipeEdge: Int,
        touchYDeltaPx: Float,
    ) {
        if (currentEntry !== expectedEntry) return
        predictiveEdge = swipeEdge
        predictiveTouchYDeltaPx = touchYDeltaPx
        predictiveProgress.snapTo(progress.coerceIn(0f, 1f))
    }

    internal fun onPredictiveBackCancel(expectedEntry: ContainerTransformEntry<T>) {
        // 严格比对引用：防止高频连点抢占新页面后，旧 PredictiveBackHandler 的 CancellationException 反向污染新页面状态
        if (currentEntry !== expectedEntry || isClosing) return
        activeAnimationJob?.cancel()
        isClosing = false
        commitStartRect = null
        commitStartCornerDp = null
        activeAnimationJob = scope.launch {
            val profile = activeProfile
            launch {
                if (!profile.isContainerTransformEnabled) {
                    predictiveProgress.snapTo(0f)
                } else {
                    predictiveProgress.animateTo(0f, profile.predictiveCancelSpring)
                }
                predictiveTouchYDeltaPx = 0f
            }
            if (flightProgress.value < 0.999f) {
                if (!profile.isContainerTransformEnabled) {
                    flightProgress.animateTo(1f, tween(profile.fadeDurationMs))
                } else {
                    flightProgress.animateTo(1f, profile.boundsSpring)
                }
            }
        }
    }

    internal fun onPredictiveBackCommit(expectedEntry: ContainerTransformEntry<T>, screenCornerDp: Float) {
        if (currentEntry !== expectedEntry || isClosing) return
        activeAnimationJob?.cancel()
        isClosing = true

        val liveRect = if (fallbackFadeOut) null else resolveLiveReturnRect(expectedEntry)
        fallbackFadeOut = (liveRect == null)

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
            sourceCornerDp = expectedEntry.sourceCornerDp,
            screenCornerDp = screenCornerDp,
            predictiveProgress = pBack,
        )

        commitStartRect = startRect
        commitStartCornerDp = startCorner

        activeAnimationJob = scope.launch {
            val profile = activeProfile
            predictiveProgress.snapTo(0f)
            predictiveTouchYDeltaPx = 0f
            flightProgress.snapTo(1f)
            if (!profile.isContainerTransformEnabled) {
                flightProgress.animateTo(0f, tween(profile.fadeDurationMs))
            } else {
                flightProgress.animateTo(0f, profile.predictiveCommitSpring)
            }
            finishDismiss(expectedEntry)
        }
    }

    internal fun resolveLiveReturnRect(entry: ContainerTransformEntry<T>): Rect? {
        val key = entry.anchorKey ?: return null
        return anchorRegistry.resolveValidBounds(key, rootSize)
    }

    internal fun resolveLiveRawTopOffsetPx(entry: ContainerTransformEntry<T>, visibleRect: Rect?): Float {
        if (visibleRect == null) return entry.initialRawTopOffsetPx
        val key = entry.anchorKey ?: return entry.initialRawTopOffsetPx
        val snap = anchorRegistry.snapshot(key) ?: return entry.initialRawTopOffsetPx
        return (snap.boundsInRoot.top - visibleRect.top).coerceAtMost(0f)
    }

    private fun finishDismiss(entry: ContainerTransformEntry<T>) {
        // 仅当仍是同一个 entry 时才清理，避免误清高频连点抢占后的新 entry
        if (currentEntry === entry) {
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
    bindToRegistry: Boolean = true,
): ContainerTransformController<T> {
    val scope = rememberCoroutineScope()
    val effectiveSpeed by rememberUpdatedState(rememberEffectiveMotionSpeed())
    val controller = remember(scope, anchorRegistry) {
        ContainerTransformController<T>(
            scope = scope,
            anchorRegistry = anchorRegistry,
            motionSpeedProvider = { effectiveSpeed },
        )
    }
    if (bindToRegistry) {
        DisposableEffect(anchorRegistry, controller) {
            anchorRegistry.bindHiddenKeyProvider { controller.hiddenAnchorKey }
            anchorRegistry.bindFreezeUpdatesProvider { controller.isVisible }
            onDispose {
                anchorRegistry.bindHiddenKeyProvider { null }
                anchorRegistry.bindFreezeUpdatesProvider { false }
            }
        }
    }
    return controller
}

/**
 * 旗舰级容器变形承载浮层（120Hz 零重组 + FillWidth 等宽微缩裁切 + 2D 预测性返回 + 4 档速度联动）：
 * - 目标页始终按全屏宽度只布局一次，每帧位移/等比缩放/圆角裁切/叠化全部在绘制阶段完成；
 * - 飞行容器实体底板在 `progress >= 0.06f` 期间严格保持 `alpha = 1f` 不透明，彻底隔绝底层母页穿透；
 * - 源快照严格等比且最大缩放 `<= 1.0f`，绝不对 7 列窄课表卡片放大拉伸产生巨型字体；
 * - 静止满屏态（`flightProgress >= 0.999f && predictiveProgress <= 0.001f`）完全释放裁切层，零常驻性能损耗。
 */
@Composable
fun <T : Any> ContainerTransformHost(
    controller: ContainerTransformController<T>,
    modifier: Modifier = Modifier,
    predictiveBackEnabled: Boolean = true,
    blockTouches: Boolean = false,
    content: @Composable (payload: T, dismiss: () -> Unit) -> Unit,
) {
    val colors = LocalLinenColors.current
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val simpleFadeMode = !ContainerMotionTokens.profileFor(effectiveSpeed).isContainerTransformEnabled
    val screenCornerDp = rememberScreenCornerRadiusDp()
    val entry = controller.currentEntry

    // 实时捕获系统预测性返回手势（当更高 Z 轴子层如课程编辑页盖在上方时，通过 predictiveBackEnabled 自动让位）
    PredictiveBackHandler(enabled = predictiveBackEnabled && controller.canHandlePredictiveBack) { backEvents ->
        val handledEntry = controller.currentEntry ?: return@PredictiveBackHandler
        var startTouchY: Float? = null
        var started = false
        var eventCount = 0
        try {
            backEvents.collect { event ->
                eventCount++
                if (!started) {
                    started = true
                    startTouchY = event.touchY
                    Log.d(MOTION_LOG_TAG, "PredictiveBack START edge=${event.swipeEdge} p=${event.progress} y=${event.touchY}")
                    controller.onPredictiveBackStart(handledEntry, event.swipeEdge)
                } else if (eventCount % 8 == 0) {
                    Log.d(MOTION_LOG_TAG, "PredictiveBack PROGRESS #$eventCount p=${event.progress} edge=${event.swipeEdge}")
                }
                val deltaY = event.touchY - (startTouchY ?: event.touchY)
                controller.onPredictiveBackProgress(
                    expectedEntry = handledEntry,
                    progress = event.progress,
                    swipeEdge = event.swipeEdge,
                    touchYDeltaPx = deltaY,
                )
            }
            Log.d(MOTION_LOG_TAG, "PredictiveBack COMMIT totalEvents=$eventCount finalP=${controller.predictiveProgress.value}")
            controller.onPredictiveBackCommit(handledEntry, screenCornerDp)
        } catch (_: CancellationException) {
            Log.d(MOTION_LOG_TAG, "PredictiveBack CANCEL totalEvents=$eventCount")
            controller.onPredictiveBackCancel(handledEntry)
        }
    }

    val clipPath = remember { Path() }
    val stableDismiss = remember(controller) { { controller.dismiss() } }
    val targetSnapshotLayer = rememberGraphicsLayer()
    var hasTargetSnapshot by remember(entry) { mutableStateOf(false) }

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
            // 一旦进入收起态且已有目标页硬件快照，立即卸载交互子树，改由 drawWithContent 直接绘制快照：
            // 此时 Z=1 彻底零 pointerInput / 零命中区，底层母页所有设置项与课表卡片 0ms 可直接点击抢占！
            val mountInteractiveContent = !controller.isClosing || !hasTargetSnapshot

            // 绘制辅助函数：在绘制阶段零分配计算当前飞行矩形与圆角
            fun computeCurrentRectAndCorner(rootW: Float, rootH: Float): Pair<Rect, Float> {
                val fullRect = Rect(0f, 0f, rootW, rootH)
                val p = controller.flightProgress.value.coerceIn(0f, 1f)
                val pBack = controller.predictiveProgress.value.coerceIn(0f, 1f)

                if (simpleFadeMode) {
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
                    .then(
                        if (blockTouches && mountInteractiveContent) {
                            Modifier.blockUnderlyingTouches { true }
                        } else {
                            Modifier
                        },
                    )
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

                        // 核心保证：有锚点时 progress >= 0.06f 容器实体底板严格保持 alpha = 1f 完全不透明，彻底隔绝底层穿透
                        val containerSurfaceAlpha = if (simpleFadeMode) {
                            p
                        } else {
                            ContainerMotionTokens.computeContainerSurfaceAlpha(p, hasValidAnchor = hasAnchor)
                        }

                        // 飞行/浮窗期间外轮廓轻柔实体边界投影，提升悬浮层次
                        val showFlightElevation = !simpleFadeMode && (pBack > 0.01f || p < 0.98f)
                        val elevFactor = if (!showFlightElevation) {
                            0f
                        } else if (pBack > 0.01f) {
                            pBack
                        } else {
                            kotlin.math.sin(p * Math.PI).toFloat()
                        }
                        if (showFlightElevation) {
                            val pad = (2.dp.toPx() * elevFactor).coerceAtLeast(0.5f)
                            drawRoundRect(
                                color = shadowColor.copy(alpha = shadowColor.alpha * elevFactor * containerSurfaceAlpha),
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
                            // 1. 实体不透明容器底板：源槽位底色 -> 目标页纸色（progress >= 0.06f 严格 100% 不透明）
                            val startSurface = if (entry.sourceSurfaceColor.alpha > 0.01f) {
                                entry.sourceSurfaceColor
                            } else {
                                pagePaperColor
                            }
                            val surfaceBlend = if (hasAnchor && !simpleFadeMode) {
                                (p / 0.22f).coerceIn(0f, 1f)
                            } else {
                                1f
                            }
                            val blendedBg = lerp(startSurface, pagePaperColor, surfaceBlend)
                            drawRect(
                                color = blendedBg.copy(alpha = containerSurfaceAlpha),
                                topLeft = curRect.topLeft,
                                size = curRect.size,
                            )

                            // 2. 目标页面内容：展开/展示态绘制交互子树；收起态直接绘制硬件快照（零触摸阻挡）
                            if (mountInteractiveContent) {
                                this@drawWithContent.drawContent()
                            } else if (!targetSnapshotLayer.isReleased) {
                                val tgtAlpha = if (simpleFadeMode || !hasAnchor) {
                                    p
                                } else {
                                    ContainerMotionTokens.computeTargetContentAlpha(p, isClosing = true) *
                                        containerSurfaceAlpha
                                }
                                if (tgtAlpha > 0.004f) {
                                    val widthRatio = ContainerMotionTokens.computeEqualWidthScale(
                                        containerWidthPx = curRect.width,
                                        rootWidthPx = size.width,
                                    )
                                    targetSnapshotLayer.alpha = tgtAlpha
                                    withTransform({
                                        translate(curRect.left, curRect.top)
                                        scale(widthRatio, widthRatio, pivot = Offset.Zero)
                                    }) {
                                        drawLayer(targetSnapshotLayer)
                                    }
                                }
                            }

                            // 3. 源卡片硬件快照交接层（近原位错峰交接 + 严格等比 <= 1.0f 防窄卡片放大成巨型字体）
                            if (!simpleFadeMode && hasAnchor && pBack <= 0.001f) {
                                val srcAlpha = ContainerMotionTokens.computeSourceContentAlpha(p, controller.isClosing) *
                                    containerSurfaceAlpha
                                val layer = entry.capturedLayer
                                if (srcAlpha > 0.004f && layer != null && !layer.isReleased) {
                                    val srcW = layer.size.width.toFloat()
                                    val srcH = layer.size.height.toFloat()
                                    if (srcW > 1f && srcH > 1f) {
                                        val snapshotScale = ContainerMotionTokens.computeSourceSnapshotScale(
                                            containerWidthPx = curRect.width,
                                            sourceWidthPx = srcW,
                                        )
                                        val liveVisibleRect = controller.resolveLiveReturnRect(entry) ?: entry.initialRect
                                        val rawTopOffset = controller.resolveLiveRawTopOffsetPx(entry, liveVisibleRect)
                                        val drawOffsetX = ((curRect.width - srcW * snapshotScale) / 2f).coerceAtLeast(0f)
                                        val drawOffsetY = rawTopOffset * snapshotScale
                                        layer.alpha = srcAlpha
                                        withTransform({
                                            translate(curRect.left + drawOffsetX, curRect.top + drawOffsetY)
                                            scale(snapshotScale, snapshotScale, pivot = Offset.Zero)
                                        }) {
                                            drawLayer(layer)
                                        }
                                    }
                                }

                                // 4. 彩色课程块主题色微柔锚点过渡（仅彩色课表卡启用，纯白今日卡片为 Transparent）
                                val accentAlpha = ContainerMotionTokens.computeSourceAccentAlpha(p, controller.isClosing) *
                                    containerSurfaceAlpha
                                if (accentAlpha > 0.004f && entry.sourceAccentColor.alpha > 0.01f) {
                                    drawRect(
                                        color = entry.sourceAccentColor.copy(
                                            alpha = entry.sourceAccentColor.alpha * accentAlpha * 0.16f,
                                        ),
                                        topLeft = curRect.topLeft,
                                        size = curRect.size,
                                    )
                                }
                            }
                        }

                        // 深色模式浮窗/飞行期顶光受光边缘（0.65dp 极淡冰白微光渐隐，拉开前景浮窗与模糊背景的 Z 轴通透层次）
                        if (colors.isDark && showFlightElevation) {
                            val rimAlpha = (elevFactor * containerSurfaceAlpha).coerceIn(0f, 1f)
                            if (rimAlpha > 0.01f) {
                                val strokePx = 0.65.dp.toPx()
                                val halfStroke = strokePx / 2f
                                val rimBrush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color(0xFFDCE8FF).copy(alpha = 0.22f * rimAlpha),
                                        0.35f to Color(0xFFFFFFFF).copy(alpha = 0.09f * rimAlpha),
                                        1.0f to Color(0xFFFFFFFF).copy(alpha = 0.04f * rimAlpha),
                                    ),
                                    startY = curRect.top,
                                    endY = curRect.bottom,
                                )
                                drawRoundRect(
                                    brush = rimBrush,
                                    topLeft = Offset(curRect.left + halfStroke, curRect.top + halfStroke),
                                    size = Size(
                                        (curRect.width - strokePx).coerceAtLeast(0f),
                                        (curRect.height - strokePx).coerceAtLeast(0f),
                                    ),
                                    cornerRadius = CornerRadius(
                                        (cornerPx - halfStroke).coerceAtLeast(0f),
                                        (cornerPx - halfStroke).coerceAtLeast(0f),
                                    ),
                                    style = Stroke(width = strokePx),
                                )
                            }
                        }
                    },
            ) {
                if (mountInteractiveContent) {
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

                                if (simpleFadeMode) {
                                    translationX = 0f
                                    translationY = 0f
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = p
                                    return@graphicsLayer
                                }

                                val (curRect, _) = computeCurrentRectAndCorner(size.width, size.height)
                                val widthRatio = ContainerMotionTokens.computeEqualWidthScale(
                                    containerWidthPx = curRect.width,
                                    rootWidthPx = size.width,
                                )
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
                            }
                            .drawWithContent {
                                // 正常展示/展开期将页面内容录进轻量硬件层，收起瞬间无闪烁接管绘制并彻底释放触摸命中
                                targetSnapshotLayer.alpha = 1f
                                targetSnapshotLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                hasTargetSnapshot = true
                                drawLayer(targetSnapshotLayer)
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
}
