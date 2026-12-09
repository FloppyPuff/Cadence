package app.cadence.android.ui.motion

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LocalLinenColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 标识当前页面是否已托管在 [ContainerTransformHost] 中由根级 `PredictiveBackHandler` 接管常规返回；
 * 二级页在无内部子态（弹窗/内嵌子页）时据此不注册冗余 `BackHandler`，确保 `PredictiveBackHandler` 位于栈顶。
 */
val LocalContainerHandlesBack = staticCompositionLocalOf { false }

/**
 * 详情页底部操作栏独立进退的绘制期进度读取器：
 * 全部为 lambda 读取（`graphicsLayer` 内消费），严禁每帧触发 Composable 重组。
 */
@Stable
class ContainerFlightProgress(
    val progress: () -> Float,
    val predictiveProgress: () -> Float,
    val isPredictiveCommitClosing: () -> Boolean,
)

val LocalContainerFlightProgress = staticCompositionLocalOf<ContainerFlightProgress?> { null }

data class ContainerTransformEntry<T : Any>(
    val payload: T,
    val anchorKey: String?,
    val initialRect: Rect?,
    val sourceCornerDp: Float,
    val sourceSurfaceColor: Color,
    val sourceAccentColor: Color,
    val capturedLayer: GraphicsLayer?,
    val isDashedCard: Boolean = false,
    /** 每次 open 递增的唯一转场 id：仅用于 LaunchedEffect / 快照重置 / 协程身份校验，不参与语义判等 */
    val transitionId: Long = 0L,
    /** 归属主 Tab（0=今日 / 1=课表 / 2=设置），DeepLink 为 null */
    val ownerTab: Int? = null,
    /** 起飞前 1.0f 无缩放态采样的未裁切原始矩形：起飞 / 静默滚动实时追踪的数学基准（不可变） */
    val initialRawBounds: Rect? = null,
    /** 起飞前采样的垂直视觉防穿模掩膜边界（表头下沿 .. 悬浮底栏真实上沿，不扣 5dp） */
    val overlayMaskBounds: Rect? = null,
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
    private val silentScrollTargets: MotionSilentScrollTargets,
    private val motionSpeedProvider: () -> MotionSpeedPreset,
    private val silentRevealBreatherPx: () -> Float,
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

    /**
     * 飞行容器首帧就绪门控：未就绪前底层源槽保持可见，且 [flightProgress] 冻结在 0f 原位重合，
     * 彻底杜绝「源槽已隐 + 浮层未画」的黑洞与「源槽未隐 + 浮层已起飞」的 1 帧双影。
     */
    internal var isOverlayReady by mutableStateOf(false)
        private set

    /** 收起起点（打断衔接）：以当前实际绘制的外框进度为起点，避免映射进度瞬间跳回原始 p 造成闪缩 */
    private var closeStartRawProgress by mutableFloatStateOf(0f)
    private var closeStartMappedProgress by mutableFloatStateOf(0f)

    /** 同一条目反向重开起点：从当前绘制外框无缝回到全屏 */
    private var openStartRawProgress by mutableFloatStateOf(0f)
    private var openStartMappedProgress by mutableFloatStateOf(0f)

    private var activeAnimationJob: Job? = null

    /** 每次 open 递增；仅用于 Host 的 LaunchedEffect key / 快照重置与协程身份校验，不参与语义判等 */
    private var transitionSeq: Long = 0L

    // ===== 起飞即并发的可追踪静默滚动会话（dismiss 不取消；抢占/立即关闭先 flush 再取消）=====
    private var silentSession: SilentScrollSession? = null
    private val silentTracker = SilentScrollTracker()
    private var silentJob: Job? = null
    private val silentRevealLedger = SilentRevealLedger()

    // ===== 双轴打断起点（绘制期写入的普通字段，零重组）=====
    private var lastDrawnRect: Rect? = null
    private var lastDrawnTransitionId: Long = 0L
    internal var interruptStartRect: Rect? = null

    // ===== 景深早糊/早清的方向反转锚点 =====
    private var depthAnchorProgress = 0f
    private var depthAnchorDepth = 0f

    // ===== 预测性手势速度采样（松手提交驱动收起弹簧）=====
    private var predictiveLastProgress = 0f
    private var predictiveLastEventNanos = 0L
    private var predictiveVelocity = 0f

    /** 由 [ContainerTransformHost] 在飞行容器完成首帧布局后调用 */
    fun markOverlayReady() {
        if (currentEntry != null) {
            isOverlayReady = true
        }
    }

    /**
     * 当前应绘制的外框进度：
     * - 展开方向使用提前贴边映射；
     * - 收起方向按收起瞬间的实际绘制进度线性缩放，半途打断绝不跳变；
     * - 同一条目反向重开时从当前绘制进度连续回到 1f。
     */
    internal fun currentBoundsProgress(rawProgress: Float): Float {
        val p = rawProgress.coerceIn(0f, 1f)
        if (isClosing) {
            val startRaw = closeStartRawProgress
            if (startRaw > 0.001f) {
                return (closeStartMappedProgress * (p / startRaw).coerceIn(0f, 1f)).coerceIn(0f, 1f)
            }
            return p
        }
        val startRaw = openStartRawProgress
        if (startRaw > 0.001f && p >= startRaw) {
            val t = ((p - startRaw) / (1f - startRaw).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
            return (openStartMappedProgress + (1f - openStartMappedProgress) * t).coerceIn(0f, 1f)
        }
        return ContainerMotionTokens.computeContainerBoundsProgress(p)
    }

    private fun resetInterruptAnchors() {
        closeStartRawProgress = 0f
        closeStartMappedProgress = 0f
        openStartRawProgress = 0f
        openStartMappedProgress = 0f
    }

    /** 展开轴归一化进度（0=本次转场起点，1=全屏）；末段打断（1-start≈0）返回 1 防 NaN */
    internal fun openingAxisProgress(mappedProgress: Float): Float {
        val start = openStartMappedProgress
        if (1f - start <= 1e-4f) return 1f
        return ((mappedProgress - start) / (1f - start)).coerceIn(0f, 1f)
    }

    /** 收起轴归一化进度（0=收起起点，1=源槽位）；极早打断（start≈0）返回 1 防 NaN */
    internal fun closingAxisProgress(mappedProgress: Float): Float {
        val start = closeStartMappedProgress
        if (start <= 1e-4f) return 1f
        return (1f - mappedProgress / start).coerceIn(0f, 1f)
    }

    /**
     * 首帧门控协程在起飞前被取消时的原子清场：
     * 绝不允许残留 `currentEntry != null && flightProgress == 0f && isOverlayReady == false`
     * 的僵死 1:1 快照（会表现为无模糊真假双影）。
     */
    private fun clearAbandonedEntry() {
        flushSilentScroll()
        currentEntry = null
        isOverlayReady = false
        isClosing = false
        fallbackFadeOut = false
        commitStartRect = null
        commitStartCornerDp = null
        interruptStartRect = null
        resetDepthAnchor()
        resetPredictiveVelocity()
        resetInterruptAnchors()
    }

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
            // 首帧门控：飞行容器尚未完成首帧布局前，绝不提前隐藏底层源槽
            if (!isOverlayReady) return null
            if (fallbackFadeOut) return null
            val key = entry.anchorKey ?: return null
            if (isClosing && flightProgress.value <= ContainerMotionTokens.SOURCE_REVEAL_PROGRESS_THRESHOLD) {
                return null
            }
            if (entry.initialRect == null && resolveLiveReturnRect(entry) == null) return null
            return key
        }

    /** 供底层 `MainSpaceLayer` 同步景深退场使用（预测性返回拖动时实时回弹清晰；关闭档归零零开销） */
    /**
     * 底层景深进度（与容器边界进度解耦）：
     * - 展开早糊：`smoothstep(0, 0.55, p)`；收起早清：`smoothstep(0.18, 0.85, p)`；
     * - 方向反转用锚点归一化保持连续；收起阶段不再乘 pBack 系数（提交时锚点已记录真实有效深度）。
     */
    val effectiveDepthProgress: Float
        get() {
            if (currentEntry == null || !activeProfile.isDepthBlurEnabled) return 0f
            val p = flightProgress.value.coerceIn(0f, 1f)
            val back = predictiveProgress.value.coerceIn(0f, 1f)
            val depth = ContainerMotionTokens.computeAnchoredDepthProgress(
                progress = p,
                isClosing = isClosing,
                anchorProgress = depthAnchorProgress,
                anchorDepth = depthAnchorDepth,
            )
            val backFactor = if (isClosing) 1f else (1f - back * 0.65f)
            return (depth * backFactor).coerceIn(0f, 1f)
        }

    /** 方向翻转瞬间记录锚点：翻转到收起时记录乘过 pBack 系数的真实有效深度，防止松手瞬间反跳 */
    private fun captureDepthAnchorForFlip(flipToClosing: Boolean) {
        val p = flightProgress.value.coerceIn(0f, 1f)
        val back = predictiveProgress.value.coerceIn(0f, 1f)
        val previousDepth = ContainerMotionTokens.computeAnchoredDepthProgress(
            progress = p,
            isClosing = !flipToClosing,
            anchorProgress = depthAnchorProgress,
            anchorDepth = depthAnchorDepth,
        )
        depthAnchorProgress = p
        depthAnchorDepth = if (flipToClosing) {
            (previousDepth * (1f - back * 0.65f)).coerceIn(0f, 1f)
        } else {
            previousDepth.coerceIn(0f, 1f)
        }
    }

    private fun resetDepthAnchor() {
        depthAnchorProgress = 0f
        depthAnchorDepth = 0f
    }

    private fun resetPredictiveVelocity() {
        predictiveLastProgress = 0f
        predictiveLastEventNanos = 0L
        predictiveVelocity = 0f
    }

    /** 松手提交速度：忽略 <4ms 噪声；距最后一次有效采样超过 80ms（手指已停稳）归零 */
    private fun resolvePredictiveReleaseVelocity(): Float {
        if (predictiveLastEventNanos == 0L) return 0f
        if (System.nanoTime() - predictiveLastEventNanos > 80_000_000L) return 0f
        return predictiveVelocity.coerceIn(-8f, 0f)
    }

    /** 绘制期记录当前外框，供方向反转 / 侧滑提交时作为无跳变插值起点 */
    internal fun recordDrawnRect(transitionId: Long, rect: Rect) {
        lastDrawnTransitionId = transitionId
        lastDrawnRect = rect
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
        ownerTab: Int? = null,
    ) {
        val existing = currentEntry
        // 高频连点同一目标且正处于收起途中：语义判等只认 payload + anchorKey（不比较 transitionId），
        // 直接无缝反向拉回全屏，保留已验收的「空中接住弹回」手感。
        if (existing != null && existing.payload == payload && existing.anchorKey == anchorKey && isClosing && !fallbackFadeOut) {
            activeAnimationJob?.cancel()
            // 以当前实际绘制的外框进度为反向起点，避免从收起缩放进度瞬间跳回映射进度
            val raw = flightProgress.value.coerceIn(0f, 1f)
            openStartRawProgress = raw
            openStartMappedProgress = currentBoundsProgress(raw)
            // 深度锚点承接当前收起期深度；轴插值起点承接当前真实外框，方向反转零跳变
            captureDepthAnchorForFlip(flipToClosing = false)
            interruptStartRect = lastDrawnRect?.takeIf { lastDrawnTransitionId == existing.transitionId }
            isClosing = false
            commitStartRect = null
            commitStartCornerDp = null
            closeStartRawProgress = 0f
            closeStartMappedProgress = 0f
            resetPredictiveVelocity()
            activeAnimationJob = scope.launch {
                val profile = activeProfile
                predictiveProgress.snapTo(0f)
                // 极少数「首帧尚未就绪即被收起再反向接住」的情况：同样等待就绪，避免源槽未隐时起飞
                if (!isOverlayReady) {
                    snapshotFlow { isOverlayReady }.first { it }
                }
                if (!profile.isContainerTransformEnabled) {
                    flightProgress.animateTo(1f, tween(profile.fadeDurationMs))
                } else {
                    // 反向重开：继承当前收缩速度与展开初速中较大者，位置连续、速度无缝
                    flightProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = profile.boundsSpring,
                        initialVelocity = maxOf(flightProgress.velocity, profile.openInitialVelocity),
                    )
                }
                if (flightProgress.value > 0.98f) flightProgress.snapTo(1f)
            }
            return
        }

        // 抢占 / 上一会话仍在跑：先把已生效增量纯数学写回注册表（同列表兄弟锚点同步）并取消旧平滑滚动，
        // 之后才采样新锚点——确保拿到的是无 0.95f 缩放污染、且已同步平移的精准坐标。
        flushSilentScroll()
        // 抢占开新卡：深度从旧转场的当前有效值续接，避免背景模糊瞬间归零
        val inheritedDepth = if (currentEntry != null) effectiveDepthProgress else 0f
        resetPredictiveVelocity()
        // 原子抢占切换：在替换 currentEntry 前采样新锚点，随后一步原子更新 currentEntry（单一数据源自动切换隐藏行）
        activeAnimationJob?.cancel()
        // 无转场态下必须实时补采：切页/滚动停稳后 onGloballyPositioned 不再回调，
        // 注册表可能仍停留在屏幕外旧坐标；prepareAnchorForOpen 会写回最新无缩放坐标。
        val sampleLive = currentEntry == null && flightProgress.value <= 0.001f
        // 起飞几何一律使用未裁切原始矩形：完整卡片越过正在退场模糊的表头 / 悬浮底栏自然膨胀；
        // 被顶栏或底栏遮挡的卡片不再从「半截槽位」起飞。
        val validRect = anchorKey?.let {
            if (sampleLive) {
                anchorRegistry.prepareAnchorForOpen(it, rootSize)
            } else {
                anchorRegistry.resolveOpenBounds(it, rootSize)
            }
        }
        val snap = anchorKey?.let { anchorRegistry.snapshot(it) }
        // 禁用实时读数只在无缩放态成立；预抢占（另一 entry 收起中）直接取冻结前的静止缓存
        val rawBounds = if (sampleLive) {
            anchorKey?.let { anchorRegistry.liveBounds(it) } ?: snap?.boundsInRoot
        } else {
            snap?.boundsInRoot
        }
        // 起飞即并发：只依赖起飞前 1.0f 无缩放态采样的 raw + safeViewport 纯数值，不等待 resting；
        // 容器展开与底层列表平滑滚入并行发生，半途打断也不取消滚动。
        val silentScrollDelta = if (
            anchorKey != null && validRect != null && ownerTab != null &&
            activeProfile.isContainerTransformEnabled
        ) {
            val safeViewport = anchorRegistry.deriveRevealSafeViewport(anchorKey)
            if (safeViewport != null && rawBounds != null) {
                ContainerMotionTokens.computeSilentRevealScrollDeltaPx(
                    rawBounds = rawBounds,
                    safeViewport = safeViewport,
                    breathingMarginPx = silentRevealBreatherPx(),
                )
            } else {
                0f
            }
        } else {
            0f
        }
        val overlayMaskBounds = if (anchorKey != null && validRect != null) {
            anchorRegistry.deriveOverlayMaskBounds(anchorKey)
        } else {
            null
        }

        val entry = ContainerTransformEntry(
            payload = payload,
            anchorKey = anchorKey,
            initialRect = validRect,
            sourceCornerDp = snap?.cornerRadiusDp ?: fallbackCornerDp,
            sourceSurfaceColor = snap?.surfaceColor ?: fallbackSurfaceColor,
            sourceAccentColor = snap?.accentColor ?: fallbackAccentColor,
            capturedLayer = snap?.graphicsLayer,
            isDashedCard = snap?.isDashedCard ?: false,
            transitionId = ++transitionSeq,
            ownerTab = ownerTab,
            initialRawBounds = rawBounds,
            overlayMaskBounds = overlayMaskBounds,
        )

        isClosing = false
        fallbackFadeOut = false
        commitStartRect = null
        commitStartCornerDp = null
        predictiveTouchYDeltaPx = 0f
        resetInterruptAnchors()
        isOverlayReady = false
        // 新转场轴起点归零；深度锚点从抢占前的有效值续接（冷启动为 0）
        interruptStartRect = null
        depthAnchorProgress = 0f
        depthAnchorDepth = inheritedDepth.coerceIn(0f, 1f)
        currentEntry = entry

        if (abs(silentScrollDelta) >= 0.5f) {
            startSilentScroll(entry, silentScrollDelta)
        }

        activeAnimationJob = scope.launch {
            var animationStarted = false
            try {
                val profile = activeProfile
                predictiveProgress.snapTo(0f)
                flightProgress.snapTo(0f)
                // 首帧门控：等待飞行容器完成首帧布局后再开始位移；期间源槽可见且容器停在 0f 原位重合
                snapshotFlow { isOverlayReady }.first { it }
                animationStarted = true
                if (!profile.isContainerTransformEnabled) {
                    flightProgress.animateTo(1f, tween(profile.fadeDurationMs))
                } else {
                    // 展开正向爆发初速（v0² < stiffness，严格零过冲）
                    flightProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = profile.boundsSpring,
                        initialVelocity = profile.openInitialVelocity,
                    )
                }
                if (flightProgress.value > 0.98f) flightProgress.snapTo(1f)
            } finally {
                // 等待首帧期间被取消（Tab 切换 / 滚动 / 抢占 / 预测返回）时原子清场，
                // 绝不残留 p=0 + isOverlayReady=false 的僵死 1:1 快照
                if (MotionConcurrencyPolicy.shouldClearAbandonedEntry(
                        entryMatches = currentEntry === entry,
                        animationStarted = animationStarted,
                        isClosing = isClosing,
                        progress = flightProgress.value,
                    )
                ) {
                    clearAbandonedEntry()
                }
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
        // 以当前实际绘制的外框进度为收起起点；展开半途打断时从映射后进度线性收回，绝不闪缩
        val raw = flightProgress.value.coerceIn(0f, 1f)
        closeStartRawProgress = raw
        closeStartMappedProgress = currentBoundsProgress(raw)
        openStartRawProgress = 0f
        openStartMappedProgress = 0f
        // 深度锚点承接展开期当前值；轴插值起点承接当前真实外框（无绘制记录时回退起飞槽位）
        captureDepthAnchorForFlip(flipToClosing = true)
        interruptStartRect = lastDrawnRect?.takeIf { lastDrawnTransitionId == entry.transitionId }
            ?: entry.initialRect
        isClosing = true

        val liveRect = if (fallbackFadeOut) null else resolveLiveReturnRect(entry)
        fallbackFadeOut = (liveRect == null)

        activeAnimationJob = scope.launch {
            try {
                val profile = activeProfile
                if (!profile.isContainerTransformEnabled) {
                    flightProgress.animateTo(0f, tween(profile.fadeDurationMs))
                } else {
                    // 收起柔和起步，不继承展开正向速度
                    flightProgress.animateTo(0f, profile.closeSpring)
                }
                // 收尾对齐到绝对原位，确保源槽显形与容器清场同一帧完成，底板不再多停留数帧
                if (flightProgress.value > 0f) flightProgress.snapTo(0f)
            } finally {
                // 正常结束或被并发打断都必须按 entry 身份原子清场，绝不留孤立 currentEntry
                if (currentEntry === entry && isClosing) {
                    finishDismiss(entry)
                }
            }
        }
    }

    /** 立即关闭（例如极端切换场景）：先 flush 已生效滚动增量，再取消平滑滚动 */
    fun dismissImmediate() {
        flushSilentScroll()
        activeAnimationJob?.cancel()
        currentEntry = null
        isClosing = false
        fallbackFadeOut = false
        commitStartRect = null
        commitStartCornerDp = null
        interruptStartRect = null
        isOverlayReady = false
        resetDepthAnchor()
        resetPredictiveVelocity()
        resetInterruptAnchors()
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
        resetPredictiveVelocity()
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
        val clamped = progress.coerceIn(0f, 1f)
        // 手势进度速度采样：忽略 <4ms 噪声；提交时若已停稳 >80ms 则归零
        val now = System.nanoTime()
        if (predictiveLastEventNanos == 0L) {
            predictiveLastProgress = clamped
            predictiveLastEventNanos = now
        } else {
            val dtNanos = now - predictiveLastEventNanos
            if (dtNanos >= 4_000_000L) {
                val velocityPerSecond = (clamped - predictiveLastProgress) * 1_000_000_000f / dtNanos.toFloat()
                predictiveVelocity = velocityPerSecond.coerceIn(-8f, 8f)
                predictiveLastProgress = clamped
                predictiveLastEventNanos = now
            }
        }
        predictiveProgress.snapTo(clamped)
    }

    internal fun onPredictiveBackCancel(expectedEntry: ContainerTransformEntry<T>) {
        // 严格比对引用：防止高频连点抢占新页面后，旧 PredictiveBackHandler 的 CancellationException 反向污染新页面状态
        if (currentEntry !== expectedEntry || isClosing) return
        activeAnimationJob?.cancel()
        isClosing = false
        commitStartRect = null
        commitStartCornerDp = null
        predictiveEdge = 0
        predictiveTouchYDeltaPx = 0f
        // 取消返回后按实时锚点重新裁决降级状态，避免残留 fallbackFadeOut 让底板在回弹期半透明
        fallbackFadeOut = resolveLiveReturnRect(expectedEntry) == null
        // 注意：不清空 openStart 打断锚点，确保反向重开途中触发预测返回取消时外框仍然连续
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
            // 收尾对齐到绝对满屏，杜绝弹簧阈值提前停在中缩窗状态
            if (flightProgress.value > 0.98f) flightProgress.snapTo(1f)
        }
    }

    internal fun onPredictiveBackCommit(expectedEntry: ContainerTransformEntry<T>, screenCornerDp: Float) {
        if (currentEntry !== expectedEntry || isClosing) return
        activeAnimationJob?.cancel()
        // 先按当前实际绘制进度采样（含提前贴边映射/收起缩放），再进入收起态；
        // 深度锚点必须记下乘过 pBack 系数的真实有效深度，防止松手瞬间背景模糊反跳变糊
        val visualFlight = currentBoundsProgress(flightProgress.value.coerceIn(0f, 1f))
        captureDepthAnchorForFlip(flipToClosing = true)
        isClosing = true
        resetInterruptAnchors()

        val liveRect = if (fallbackFadeOut) null else resolveLiveReturnRect(expectedEntry)
        fallbackFadeOut = (liveRect == null)

        val pBack = predictiveProgress.value.coerceIn(0f, 1f)
        val curFlight = visualFlight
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
        // 双轴收起从松手瞬间的真实悬窗几何起算，零跳变
        interruptStartRect = startRect

        activeAnimationJob = scope.launch {
            try {
                val profile = activeProfile
                val releaseVelocity = resolvePredictiveReleaseVelocity()
                predictiveProgress.snapTo(0f)
                predictiveTouchYDeltaPx = 0f
                flightProgress.snapTo(1f)
                if (!profile.isContainerTransformEnabled) {
                    flightProgress.animateTo(0f, tween(profile.fadeDurationMs))
                } else {
                    // 保留手势实际划动速度驱动收起弹簧（停稳 >80ms 已归零）
                    flightProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = profile.predictiveCommitSpring,
                        initialVelocity = releaseVelocity,
                    )
                }
            } finally {
                if (currentEntry === expectedEntry && isClosing) {
                    finishDismiss(expectedEntry)
                }
            }
        }
    }

    internal fun resolveLiveReturnRect(entry: ContainerTransformEntry<T>): Rect? {
        val key = entry.anchorKey ?: return null
        // 展开 / 收起 / 预测性拖拽 / 空中接住重开统一实时追随静默滚动增量（纯数值读取，零缩放污染）：
        // 保持目标矩形全程连续，半途打断绝不会出现「冻结起点 -> 实时槽位」的瞬间跳变。
        val session = silentSession
        val raw = entry.initialRawBounds
        if (session != null && raw != null && session.anchorKey == key) {
            return raw.translate(0f, -session.liveDelta)
        }
        val resolved = anchorRegistry.resolveOpenBounds(key, rootSize)
        if (resolved != null) return resolved
        // 收起阶段必须严格依赖注册表裁决（null 走原位微缩淡出兜底），绝不飞向失效旧槽
        return if (isClosing) null else entry.initialRect
    }

    /**
     * 起飞同瞬间并发启动底层平滑滚动（同一 transitionId 只启动一次）：
     * 协程归属 Controller scope，`dismiss()` / 预测性返回不取消；
     * 抢占 / 立即关闭统一先 [flushSilentScroll] 再取消，保证注册表与兄弟锚点不脱节。
     */
    private fun startSilentScroll(entry: ContainerTransformEntry<T>, deltaPx: Float) {
        val tab = entry.ownerTab ?: return
        val key = entry.anchorKey ?: return
        if (!silentRevealLedger.tryClaim(entry.transitionId)) return
        val session = silentScrollTargets.beginSession(tab, key, deltaPx) ?: return
        silentSession = session
        silentTracker.reset()
        val profile = activeProfile
        silentJob = scope.launch {
            try {
                if (profile.isContainerTransformEnabled && profile.silentScrollMs > 0) {
                    session.scrollState.animateScrollTo(
                        value = session.targetValue,
                        animationSpec = tween(
                            durationMillis = profile.silentScrollMs,
                            easing = LinenMotion.EmphasizedEasing,
                        ),
                    )
                } else {
                    session.scrollState.scrollTo(session.targetValue)
                }
            } finally {
                if (silentSession === session) {
                    syncSilentScroll(session, session.liveDelta)
                    silentSession = null
                    silentTracker.reset()
                }
                releaseSilentGuardDeferred(session)
            }
        }
    }

    /** 把「实时增量 - 已写回注册表的增量」精确平移（同列表兄弟锚点同步），不触碰 entry 的起飞基准 */
    private fun syncSilentScroll(session: SilentScrollSession, liveDeltaPx: Float) {
        val pending = silentTracker.takePendingDelta(liveDeltaPx)
        if (pending == 0f) return
        anchorRegistry.applySilentRevealShift(session.anchorKey, pending)
    }

    /**
     * 抢占另一张卡 / 立即关闭：先 flush 已生效部分增量，再取消平滑滚动。
     * 顺序不可交换——新锚点必须在注册表完成平移之后才采样。
     */
    private fun flushSilentScroll() {
        val session = silentSession ?: return
        syncSilentScroll(session, session.liveDelta)
        silentSession = null
        silentTracker.reset()
        silentJob?.cancel()
        silentJob = null
        releaseSilentGuardDeferred(session)
    }

    /** 守卫按深度计数延迟一帧释放：flush 与协程 finally 双路径只调度一次，避免提前清掉新会话守卫 */
    private fun releaseSilentGuardDeferred(session: SilentScrollSession) {
        if (session.guardReleaseScheduled) return
        session.guardReleaseScheduled = true
        scope.launch {
            withFrameNanos { }
            silentScrollTargets.endSession(session.tab)
        }
    }

    private fun finishDismiss(entry: ContainerTransformEntry<T>) {
        // 仅当仍是同一个 entry 时才清理，避免误清高频连点抢占后的新 entry
        if (currentEntry === entry) {
            currentEntry = null
            isClosing = false
            fallbackFadeOut = false
            commitStartRect = null
            commitStartCornerDp = null
            interruptStartRect = null
            isOverlayReady = false
            resetDepthAnchor()
            resetPredictiveVelocity()
            resetInterruptAnchors()
        }
    }
}

@Composable
fun <T : Any> rememberContainerTransformController(
    anchorRegistry: MotionAnchorRegistry,
    silentScrollTargets: MotionSilentScrollTargets,
    bindToRegistry: Boolean = true,
): ContainerTransformController<T> {
    val scope = rememberCoroutineScope()
    val effectiveSpeed by rememberUpdatedState(rememberEffectiveMotionSpeed())
    val density = LocalDensity.current
    val breatherPx = remember(density) {
        with(density) { ContainerMotionTokens.SILENT_REVEAL_BREATHING_DP.dp.toPx() }
    }
    val controller = remember(scope, anchorRegistry, silentScrollTargets, breatherPx) {
        ContainerTransformController<T>(
            scope = scope,
            anchorRegistry = anchorRegistry,
            silentScrollTargets = silentScrollTargets,
            motionSpeedProvider = { effectiveSpeed },
            silentRevealBreatherPx = { breatherPx },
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
        try {
            backEvents.collect { event ->
                if (!started) {
                    started = true
                    startTouchY = event.touchY
                    controller.onPredictiveBackStart(handledEntry, event.swipeEdge)
                }
                val deltaY = event.touchY - (startTouchY ?: event.touchY)
                controller.onPredictiveBackProgress(
                    expectedEntry = handledEntry,
                    progress = event.progress,
                    swipeEdge = event.swipeEdge,
                    touchYDeltaPx = deltaY,
                )
            }
            controller.onPredictiveBackCommit(handledEntry, screenCornerDp)
        } catch (_: CancellationException) {
            controller.onPredictiveBackCancel(handledEntry)
        }
    }

    val clipPath = remember { Path() }
    // 收起阶段安全视口裁切窗口（复用路径，避免逐帧分配）
    val clipWindowPath = remember { Path() }
    val stableDismiss = remember(controller) { { controller.dismiss() } }
    val targetSnapshotLayer = rememberGraphicsLayer()
    var hasTargetSnapshot by remember(entry?.transitionId) { mutableStateOf(false) }
    // 下发详情页底栏进度读取器（lambda，绘制期读取，零重组）
    val flightProgressInfo = remember(controller) {
        ContainerFlightProgress(
            progress = { controller.flightProgress.value },
            predictiveProgress = { controller.predictiveProgress.value },
            isPredictiveCommitClosing = { controller.isClosing && controller.commitStartRect != null },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                controller.rootSize = Size(size.width.toFloat(), size.height.toFloat())
            },
    ) {
        if (entry != null) {
            // 首帧门控：等飞行容器完成一次布局后再允许隐藏源槽并开始位移
            LaunchedEffect(entry.transitionId) {
                withFrameNanos { }
                controller.markOverlayReady()
            }
            val pagePaperColor = colors.paper
            val shadowColor = if (colors.isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF0F172A).copy(alpha = 0.14f)
            // 一旦进入收起态且已有目标页硬件快照，立即卸载交互子树，改由 drawWithContent 直接绘制快照：
            // 此时 Z=1 彻底零 pointerInput / 零命中区，底层母页所有设置项与课表卡片 0ms 可直接点击抢占！
            val mountInteractiveContent = !controller.isClosing || !hasTargetSnapshot

            // 绘制辅助函数：在绘制阶段零分配计算当前飞行矩形、圆角与几何进度
            fun computeCurrentRectAndCorner(rootW: Float, rootH: Float): Pair<Rect, Float> {
                val fullRect = Rect(0f, 0f, rootW, rootH)
                val p = controller.flightProgress.value.coerceIn(0f, 1f)
                val pBack = controller.predictiveProgress.value.coerceIn(0f, 1f)

                if (simpleFadeMode) {
                    return fullRect to 0f
                }

                // 场景 1：正在进行 2D 预测性返回拖拽（悬窗本身保持等比 2D；与源槽的混合用轴进度，
                // 保证取消回弹 / 松手提交的交界帧与场景 3 完全同源，零闪宽闪窄）
                if (pBack > 0.001f && !controller.isClosing) {
                    val flightP = controller.currentBoundsProgress(p)
                    val blendT = controller.openingAxisProgress(flightP)
                    val backRect = ContainerMotionTokens.computePredictiveBackRect(
                        progress = pBack,
                        swipeEdge = controller.predictiveEdge,
                        touchYDeltaPx = controller.predictiveTouchYDeltaPx,
                        rootWidthPx = rootW,
                        rootHeightPx = rootH,
                    )
                    val dragStart = controller.interruptStartRect
                        ?: controller.resolveLiveReturnRect(entry)
                        ?: entry.initialRect
                    val rect = if (flightP >= 0.99f) {
                        backRect
                    } else if (dragStart != null) {
                        ContainerMotionTokens.lerpRectAxis(
                            start = dragStart,
                            end = backRect,
                            widthProgress = ContainerMotionTokens.computeAxisLeadProgress(
                                blendT,
                                ContainerMotionTokens.OPEN_WIDTH_LEAD,
                            ),
                            heightProgress = blendT,
                        )
                    } else {
                        backRect
                    }
                    val corner = ContainerMotionTokens.computeFlightCornerRadiusDp(
                        progress = flightP,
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

                // 场景 3：正常容器变形（宽高双轴非对称 + 方向反转打断起点接管）
                val rectProgress = if (controller.commitStartRect != null) {
                    p
                } else {
                    controller.currentBoundsProgress(p)
                }
                val axisT = when {
                    !controller.isClosing -> controller.openingAxisProgress(rectProgress)
                    controller.commitStartRect != null -> (1f - p).coerceIn(0f, 1f)
                    else -> controller.closingAxisProgress(rectProgress)
                }
                val startRect: Rect
                val endRect: Rect
                if (controller.isClosing) {
                    startRect = controller.interruptStartRect ?: fullRect
                    endRect = targetAnchorRect
                } else {
                    startRect = controller.interruptStartRect ?: targetAnchorRect
                    endRect = fullRect
                }
                val widthProgress = if (controller.isClosing) {
                    axisT
                } else {
                    ContainerMotionTokens.computeAxisLeadProgress(axisT, ContainerMotionTokens.OPEN_WIDTH_LEAD)
                }
                val heightProgress = if (controller.isClosing) {
                    ContainerMotionTokens.computeAxisLeadProgress(axisT, ContainerMotionTokens.CLOSE_HEIGHT_LEAD)
                } else {
                    axisT
                }
                val rect = ContainerMotionTokens.lerpRectAxis(startRect, endRect, widthProgress, heightProgress)
                val corner = ContainerMotionTokens.computeFlightCornerRadiusDp(
                    progress = rectProgress,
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
                        // 记录本帧真实外框：方向反转 / 侧滑提交时作为零跳变插值起点
                        controller.recordDrawnRect(entry.transitionId, curRect)

                        val cornerPx = (cornerDp.dp.toPx()).coerceAtMost(minOf(curRect.width, curRect.height) / 2f)
                        val hasAnchor = !controller.fallbackFadeOut &&
                            (entry.initialRect != null || controller.resolveLiveReturnRect(entry) != null)

                        // 核心保证：有锚点时只要 p >= 0.06f，或仍有目标页 / 源快照内容可见，底板严格 100% 不透明
                        val targetContentAlpha = if (simpleFadeMode || !hasAnchor) {
                            p
                        } else {
                            ContainerMotionTokens.computeTargetContentAlpha(
                                p,
                                isClosing = controller.isClosing,
                            )
                        }
                        val sourceContentAlpha = ContainerMotionTokens.computeSourceContentAlpha(
                            p,
                            isClosing = controller.isClosing,
                        )
                        val contentVisible = targetContentAlpha > 0.02f || sourceContentAlpha > 0.02f
                        val containerSurfaceAlpha = if (simpleFadeMode) {
                            p
                        } else {
                            ContainerMotionTokens.computeContainerSurfaceAlpha(
                                progress = p,
                                hasValidAnchor = hasAnchor,
                                contentVisible = contentVisible,
                            )
                        }
                        // 虚线非本周卡在 p >= 0.14f 保持实底，0.14f -> 0f 随源快照同步交回虚线框
                        val surfaceFillAlpha = if (
                            !simpleFadeMode && hasAnchor && entry.isDashedCard && controller.isClosing
                        ) {
                            ContainerMotionTokens.computeDashedSurfaceFillAlpha(p)
                        } else {
                            containerSurfaceAlpha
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
                                color = shadowColor.copy(alpha = shadowColor.alpha * elevFactor * surfaceFillAlpha),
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
                        // 低进度垂直视觉防穿模掩膜（与滚动安全区解耦）：
                        // 展开 0.05 前 / 收起 0.24 后把容器收束到「表头下沿 .. 悬浮底栏真实上沿」，
                        // 卡片视觉上严格从底栏/表头背后滑出，绝不压在清晰的 Tab 栏上；
                        // 已完整静默落位的卡片目标在掩膜内侧，天然零裁切。
                        val clipProgress = if (simpleFadeMode) {
                            1f
                        } else {
                            ContainerMotionTokens.computeOverlayVerticalClipProgress(p, controller.isClosing)
                        }
                        val overlayMask = entry.overlayMaskBounds
                        if (clipProgress < 0.999f && overlayMask != null && !controller.fallbackFadeOut) {
                            val reveal = 1f - clipProgress
                            val clipTop = overlayMask.top * reveal
                            val clipBottom = size.height + (overlayMask.bottom - size.height) * reveal
                            // 容器完全落在视觉安全区内时零裁切开销（绝大多数已落位卡片走此分支）
                            if (curRect.top < clipTop - 0.5f || curRect.bottom > clipBottom + 0.5f) {
                                clipWindowPath.rewind()
                                clipWindowPath.addRect(Rect(0f, clipTop, size.width, clipBottom))
                                clipPath.op(clipPath, clipWindowPath, PathOperation.Intersect)
                            }
                        }

                        clipPath(clipPath) {
                            // 1. 实体不透明容器底板：源卡片真实底色 -> 目标页纸色（颜色自带 alpha 一律剥除）
                            val startSurface = if (entry.sourceSurfaceColor.alpha > 0.01f) {
                                entry.sourceSurfaceColor.copy(alpha = 1f)
                            } else {
                                pagePaperColor
                            }
                            val surfaceBlend = if (hasAnchor && !simpleFadeMode) {
                                ContainerMotionTokens.computeSurfaceColorBlendProgress(
                                    progress = p,
                                    isClosing = controller.isClosing,
                                )
                            } else {
                                1f
                            }
                            val blendedBg = lerp(startSurface, pagePaperColor, surfaceBlend)
                            drawRect(
                                color = blendedBg.copy(alpha = surfaceFillAlpha),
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
                                    targetContentAlpha * containerSurfaceAlpha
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
                                val srcAlpha = sourceContentAlpha * containerSurfaceAlpha
                                val layer = entry.capturedLayer
                                if (srcAlpha > 0.004f && layer != null && !layer.isReleased) {
                                    val srcW = layer.size.width.toFloat()
                                    val srcH = layer.size.height.toFloat()
                                    if (srcW > 1f && srcH > 1f) {
                                        val snapshotScale = ContainerMotionTokens.computeSourceSnapshotScale(
                                            containerWidthPx = curRect.width,
                                            sourceWidthPx = srcW,
                                        )
                                        // 归位目标始终是完整 raw（含实时滚动平移），快照无需再对齐可见切片
                                        val drawOffsetX = ((curRect.width - srcW * snapshotScale) / 2f).coerceAtLeast(0f)
                                        val drawOffsetY = 0f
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
                            // 5. 深色模式飞行中段极细受光描边：内缩 0.375dp + 0.75dp 描边，
                            // 全部落在容器圆角裁切路径内，随视觉掩膜同步裁切，落位/全屏时 alpha 归零
                            if (colors.isDark && !simpleFadeMode) {
                                val rimAlpha = ContainerMotionTokens.computeFlightRimAlpha(p, pBack) *
                                    surfaceFillAlpha
                                if (rimAlpha > 0.002f) {
                                    val strokePx = 0.75.dp.toPx()
                                    val inset = strokePx / 2f
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = rimAlpha),
                                        topLeft = Offset(curRect.left + inset, curRect.top + inset),
                                        size = Size(
                                            (curRect.width - strokePx).coerceAtLeast(0f),
                                            (curRect.height - strokePx).coerceAtLeast(0f),
                                        ),
                                        cornerRadius = CornerRadius(
                                            (cornerPx - inset).coerceAtLeast(0f),
                                            (cornerPx - inset).coerceAtLeast(0f),
                                        ),
                                        style = Stroke(width = strokePx),
                                    )
                                }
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
                        CompositionLocalProvider(
                            LocalContainerHandlesBack provides true,
                            LocalContainerFlightProgress provides if (simpleFadeMode) null else flightProgressInfo,
                        ) {
                            content(entry.payload, stableDismiss)
                        }
                    }
                }
            }
        }
    }
}
