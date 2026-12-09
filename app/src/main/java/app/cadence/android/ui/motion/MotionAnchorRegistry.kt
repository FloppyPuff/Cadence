package app.cadence.android.ui.motion

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * 未被祖先裁切的根坐标矩形（真实完整几何）：
 * `LayoutCoordinates.boundsInRoot()` 默认走 `localBoundingBoxOf(clipBounds = true)`，
 * 位于 `Modifier.verticalScroll` 内的卡片一旦越出可视区，拿到的就是被滚动视口截断的半截矩形。
 * 起飞矩形、静默滚动增量与归位平移必须使用完整几何，否则越界部分会丢失、滚动幅度严重偏小。
 */
internal fun LayoutCoordinates.unclippedBoundsInRoot(): Rect {
    if (!isAttached) return Rect.Zero
    return findRootCoordinates().localBoundingBoxOf(this, clipBounds = false)
}

/**
 * 源槽位锚点快照：包含静止槽位坐标、圆角、表面底衬色、所属滚动视口裁切框及硬件渲染层句柄（用于起飞防闪白交接）。
 */
data class MotionAnchorSnapshot(
    val key: String,
    val boundsInRoot: Rect,
    val cornerRadiusDp: Float,
    val surfaceColor: Color,
    val accentColor: Color,
    val graphicsLayer: GraphicsLayer?,
    val viewportClipRect: Rect? = null,
    val respectBottomOccludingBar: Boolean = false,
    val isDashedCard: Boolean = false,
    val bottomOccludingInsetPx: Float = 0f,
    /** 最新 LayoutCoordinates 引用：解冻 / 起飞时可实时补采，避免切页/滚动后滞留旧坐标 */
    val coordinates: LayoutCoordinates? = null,
    /** 滚动视口实时提供器：仅在无景深缩放态（起飞采样 / 解冻刷新）调用，飞行期严禁读缩放值 */
    val viewportProvider: (() -> Rect?)? = null,
)

/**
 * 零重组锚点坐标注册表：
 * - 坐标存储于纯 `HashMap`（非 Snapshot State），列表滚动或网格重排更新坐标时绝不触发任何重组；
 * - 隐藏态彻底收敛为**单一数据源**（[hiddenKeyProvider]），严格由当前飞行容器内实际渲染的
 *   `activeTransition.anchorKey` 实时派生，杜绝高频连点抢占时独立 `hiddenKey` 失步导致错误行变空白；
 * - 过渡期（母页景深缩放 `1.0f -> 0.95f`）全面冻结锚点坐标、滚动视口裁切框与悬浮底栏上沿更新，杜绝视差漂移。
 */
@Stable
class MotionAnchorRegistry {
    private val anchors = HashMap<String, MotionAnchorSnapshot>()

    /** 底部悬浮 Tab 栏在静止态（progress == 0f）的顶部 Y 坐标（根窗口像素），用于防底栏穿模交集裁切 */
    private var bottomOccludingTopPx: Float? = null

    /** 单一隐藏态数据源提供器：由根级容器控制器绑定并在绘制阶段实时读取 */
    internal var hiddenKeyProvider: () -> String? by mutableStateOf({ null })

    /** 坐标冻结门控：母页处于景深缩放（`progress > 0f`）期间冻结边界更新，防止 0.95x 偏移坐标污染静止槽位 */
    internal var freezeUpdatesProvider: () -> Boolean by mutableStateOf({ false })

    fun bindHiddenKeyProvider(provider: () -> String?) {
        hiddenKeyProvider = provider
    }

    fun bindFreezeUpdatesProvider(provider: () -> Boolean) {
        freezeUpdatesProvider = provider
    }

    fun isHidden(key: String): Boolean = hiddenKeyProvider() == key

    val isUpdatesFrozen: Boolean
        get() = freezeUpdatesProvider()

    /**
     * 更新底部悬浮底栏上沿安全 Y 坐标：严格仅在静止态（`!isUpdatesFrozen`）写入，
     * 防止底层画布景深缩放 `0.95f` 期间把缩偏后的底栏位置写入注册表。
     */
    fun updateBottomOccludingTopPx(topPx: Float?) {
        if (isUpdatesFrozen) return
        if (topPx == null || topPx > 1f) {
            bottomOccludingTopPx = topPx
        }
    }

    fun getBottomOccludingTopPx(): Float? = bottomOccludingTopPx

    fun registerOrUpdate(
        key: String,
        boundsInRoot: Rect,
        cornerRadiusDp: Float,
        surfaceColor: Color,
        accentColor: Color,
        graphicsLayer: GraphicsLayer?,
        viewportClipRect: Rect? = null,
        respectBottomOccludingBar: Boolean = false,
        isDashedCard: Boolean = false,
        bottomOccludingInsetPx: Float = 0f,
        coordinates: LayoutCoordinates? = null,
        viewportProvider: (() -> Rect?)? = null,
    ) {
        val existing = anchors[key]
        // 过渡期（母页处于景深缩放）仅保留静止期已采集的精准 boundsInRoot 与 viewportClipRect，绝不写入缩偏坐标
        val effectiveBounds = if (isUpdatesFrozen && existing != null && existing.boundsInRoot.width > 1f) {
            existing.boundsInRoot
        } else {
            boundsInRoot
        }
        val effectiveViewportClip = if (isUpdatesFrozen && existing != null) {
            existing.viewportClipRect
        } else {
            viewportClipRect
        }
        anchors[key] = MotionAnchorSnapshot(
            key = key,
            boundsInRoot = effectiveBounds,
            cornerRadiusDp = cornerRadiusDp,
            surfaceColor = surfaceColor,
            accentColor = accentColor,
            graphicsLayer = graphicsLayer,
            viewportClipRect = effectiveViewportClip,
            respectBottomOccludingBar = respectBottomOccludingBar,
            isDashedCard = isDashedCard,
            bottomOccludingInsetPx = bottomOccludingInsetPx,
            coordinates = coordinates ?: existing?.coordinates,
            viewportProvider = viewportProvider ?: existing?.viewportProvider,
        )
    }

    fun unregister(key: String) {
        anchors.remove(key)
    }

    fun snapshot(key: String): MotionAnchorSnapshot? = anchors[key]

    /**
     * 校验目标锚点当前是否仍在视口内且尺寸有效，并返回与所属滚动视口 / 悬浮底栏安全区求交后的可见矩形：
     * - 若课程被删除、修改节次/周次、滚出屏幕或完全被悬浮底栏遮挡，返回 `null` 触发安全原位微缩淡出兜底，
     *   彻底杜绝飞向空槽、`(0, 0)` 或收起末帧戳穿盖住底部 Tab 栏。
     */
    fun resolveValidBounds(key: String, rootSize: Size): Rect? {
        val snap = anchors[key] ?: return null
        val rect = snap.boundsInRoot
        if (rect.width <= 1f || rect.height <= 1f) return null
        if (rootSize.width > 0f && rootSize.height > 0f) {
            val intersectsViewport =
                rect.right > 0f &&
                    rect.left < rootSize.width &&
                    rect.bottom > 0f &&
                    rect.top < rootSize.height
            if (!intersectsViewport) return null
        }
        val occludingTop = if (snap.respectBottomOccludingBar) bottomOccludingTopPx else null
        val bottomInset = if (snap.respectBottomOccludingBar) snap.bottomOccludingInsetPx else 0f
        return if (snap.viewportClipRect != null || occludingTop != null) {
            ContainerMotionTokens.clipAnchorToVisibleBounds(
                rawBounds = rect,
                viewportClipRect = snap.viewportClipRect,
                bottomOccludingTopPx = occludingTop,
                bottomInsetPx = bottomInset,
            )
        } else {
            rect
        }
    }

    /**
     * 起飞前实时补采（仅在无景深缩放态调用：currentEntry == null && flightProgress <= 0.001f）：
     * - 读取最新 LayoutCoordinates 与实时 viewport，写回静止缓存后再返回**未裁切**起飞矩形；
     * - 即使 Pager 尾段 freeze 仍为 true，此刻母页处于 1.0f 原始比例，写入安全；
     * - 杜绝切页/滚动后 onGloballyPositioned 不再回调导致的屏幕外旧坐标。
     */
    fun prepareAnchorForOpen(key: String, rootSize: Size): Rect? {
        val snap = anchors[key] ?: return null
        val coords = snap.coordinates?.takeIf { it.isAttached }
        val liveBounds = coords?.unclippedBoundsInRoot()
        val liveViewport = snap.viewportProvider?.invoke()
        if (liveBounds == null && liveViewport == null) {
            return resolveOpenBounds(key, rootSize)
        }
        anchors[key] = snap.copy(
            boundsInRoot = liveBounds ?: snap.boundsInRoot,
            viewportClipRect = liveViewport ?: snap.viewportClipRect,
        )
        return resolveOpenBounds(key, rootSize)
    }

    /**
     * 起飞与归位统一使用的未裁切几何：只要锚点仍有有效可见交集（未删除、未完全离屏、未被底栏完全遮挡），
     * 就返回完整原始矩形——起飞不压扁、半途打断不硬切、收起落位不错位。
     * 裁切只作为「目标仍越出安全视口」时的绘制期兜底，由 Host 在收起阶段平滑施加。
     */
    fun resolveOpenBounds(key: String, rootSize: Size): Rect? {
        val snap = anchors[key] ?: return null
        // 复用裁剪校验做失效判定（删除 / 完全离屏 / 完全被底栏遮挡），但返回未裁切原始矩形
        if (resolveValidBounds(key, rootSize) == null) return null
        return snap.boundsInRoot
    }

    /**
     * 静默滚动安全视口（严格在起飞前 1.0f 无缩放态采样）：
     * 滚动视口与悬浮底栏安全上沿求交，作为幕后滚动与收起期平滑裁切的目标安全区。
     * 注意：滚动容器自身的底边位于悬浮底栏**后方**，绝不能直接拿来当安全底边；
     * 需要避让底栏的锚点若尚未上报 bar top，宁可放弃本次静默滚动，也不做幅度不足的误导性滚动。
     */
    fun deriveRevealSafeViewport(key: String): Rect? {
        val snap = anchors[key] ?: return null
        val viewport = snap.viewportClipRect ?: return null
        val barTop = bottomOccludingTopPx
        if (snap.respectBottomOccludingBar && (barTop == null || barTop <= 1f)) return null
        val bottom = if (snap.respectBottomOccludingBar && barTop != null) {
            minOf(viewport.bottom, barTop - snap.bottomOccludingInsetPx)
        } else {
            viewport.bottom
        }
        if (viewport.right - viewport.left <= 1f || bottom - viewport.top <= 1f) return null
        return Rect(left = viewport.left, top = viewport.top, right = viewport.right, bottom = bottom)
    }

    /**
     * 飞行容器垂直视觉防穿模掩膜边界（与滚动安全区解耦）：
     * - 上沿取滚动视口真实顶边（表头下沿），下沿取悬浮底栏真实上沿 `bottomOccludingTopPx`（**不再扣 5dp**），
     *   水平保持全宽，专供低进度阶段的平滑裁切，杜绝卡片压在清晰的 Tab 栏上；
     * - 需要避让底栏但 bar top 尚未上报时返回 `null`（不裁切），避免误用位于底栏后方的滚动容器底边。
     */
    fun deriveOverlayMaskBounds(key: String): Rect? {
        val snap = anchors[key] ?: return null
        val viewport = snap.viewportClipRect ?: return null
        val barTop = bottomOccludingTopPx
        if (snap.respectBottomOccludingBar && (barTop == null || barTop <= 1f)) return null
        val bottom = if (snap.respectBottomOccludingBar && barTop != null) {
            minOf(viewport.bottom, barTop)
        } else {
            viewport.bottom
        }
        if (viewport.right - viewport.left <= 1f || bottom - viewport.top <= 1f) return null
        return Rect(left = viewport.left, top = viewport.top, right = viewport.right, bottom = bottom)
    }

    /**
     * 静默滚动完成后按实际生效增量精确平移锚点（返回路径的唯一几何来源）：
     * - 绕过冻结校验直接写入（母页仍处于 0.95f 景深缩放，实时坐标不可用，只能做数学平移）；
     * - 同一滚动容器（`viewportProvider` 引用相同）的所有锚点一并平移，
     *   确保收起末段 0.35f 提前释放触摸后的高频连点仍从滚动后的新槽位起飞。
     */
    fun applySilentRevealShift(key: String, actualDeltaPx: Float) {
        if (actualDeltaPx == 0f) return
        val source = anchors[key] ?: return
        val provider = source.viewportProvider
        val snapshotEntries = anchors.entries.toList()
        for ((anchorKey, snap) in snapshotEntries) {
            val sameScrollContainer = if (provider != null && snap.viewportProvider != null) {
                snap.viewportProvider === provider
            } else {
                anchorKey == key
            }
            if (!sameScrollContainer) continue
            anchors[anchorKey] = snap.copy(
                boundsInRoot = snap.boundsInRoot.translate(0f, -actualDeltaPx),
            )
        }
    }

    /** 最新实时 bounds（未 clip、未被滚动视口截断），供起飞时计算 initialRawTopOffsetPx */
    fun liveBounds(key: String): Rect? {
        val snap = anchors[key] ?: return null
        return snap.coordinates?.takeIf { it.isAttached }?.unclippedBoundsInRoot()
    }

    /**
     * 解冻瞬间主动刷新所有已挂载锚点：切页/纵向滚动停稳后不依赖 onGloballyPositioned 再次回调，
     * 直接从最新 LayoutCoordinates / viewportProvider 补采无缩放坐标。
     * 严格只在 `!isUpdatesFrozen` 时执行，绝不写入 0.95f 景深缩放坐标。
     */
    fun refreshAllFromCoordinates() {
        if (isUpdatesFrozen) return
        val entries = anchors.entries.toList()
        for ((key, snap) in entries) {
            val coords = snap.coordinates?.takeIf { it.isAttached } ?: continue
            val liveBounds = coords.unclippedBoundsInRoot()
            val liveViewport = snap.viewportProvider?.invoke()
            anchors[key] = snap.copy(
                boundsInRoot = liveBounds,
                viewportClipRect = liveViewport ?: snap.viewportClipRect,
            )
        }
    }
}

val LocalMotionAnchorRegistry = staticCompositionLocalOf<MotionAnchorRegistry?> { null }

/**
 * 锚点采集与起飞防闪白修饰符：
 * - **层级约束**：必须挂在未受 `jellyTouch` / 按压缩放影响的基准槽位外层，确保采集到静止真实边界；
 * - **起飞防闪白**：在非隐藏态将本槽位渲染记录到轻量硬件 `GraphicsLayer`（零同步 Bitmap 拷贝）；
 *   起飞瞬间按单一数据源隐身，由顶层飞行容器唯一接管绘制，杜绝双影与闪白；
 * - **防底栏穿模**：可传入 `viewportClipProvider`（所属滚动容器的静止可视区边界）与 `respectBottomOccludingBar`，
 *   仅在静止态写入注册表，确保底部卡片平滑隐入底栏上方可视区。
 */
fun Modifier.motionAnchor(
    key: String,
    cornerRadiusDp: Float = 16f,
    surfaceColor: Color = Color.Transparent,
    accentColor: Color = Color.Transparent,
    captureSnapshot: Boolean = true,
    viewportClipProvider: (() -> Rect?)? = null,
    respectBottomOccludingBar: Boolean = false,
    isDashedCard: Boolean = false,
    bottomOccludingInsetDp: Float = ContainerMotionTokens.BOTTOM_BAR_SHADOW_SAFETY_DP,
): Modifier = composed {
    val registry = LocalMotionAnchorRegistry.current ?: return@composed this
    val density = LocalDensity.current
    val bottomOccludingInsetPx = with(density) { bottomOccludingInsetDp.dp.toPx() }
    val snapshotLayer = if (captureSnapshot) rememberGraphicsLayer() else null
    var lastBounds = remember(key) { Rect.Zero }
    // 始终保留最新坐标引用：冻结期也更新引用（不读缩放后的 bounds），解冻/起飞时可实时补采
    var lastCoordinates: LayoutCoordinates? = null

    DisposableEffect(registry, key) {
        onDispose {
            registry.unregister(key)
        }
    }

    this
        .onGloballyPositioned { coords ->
            if (!coords.isAttached) return@onGloballyPositioned
            lastCoordinates = coords
            if (!registry.isUpdatesFrozen) {
                val bounds = coords.unclippedBoundsInRoot()
                lastBounds = bounds
                registry.registerOrUpdate(
                    key = key,
                    boundsInRoot = bounds,
                    cornerRadiusDp = cornerRadiusDp,
                    surfaceColor = surfaceColor,
                    accentColor = accentColor,
                    graphicsLayer = snapshotLayer,
                    viewportClipRect = viewportClipProvider?.invoke(),
                    respectBottomOccludingBar = respectBottomOccludingBar,
                    isDashedCard = isDashedCard,
                    bottomOccludingInsetPx = bottomOccludingInsetPx,
                    coordinates = coords,
                    viewportProvider = viewportClipProvider,
                )
            }
        }
        .drawWithContent {
            val isHidden = registry.isHidden(key)
            if (snapshotLayer != null) {
                if (!isHidden) {
                    snapshotLayer.alpha = 1f
                    snapshotLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(snapshotLayer)
                }
            } else if (!isHidden) {
                drawContent()
            }
            if (!registry.isUpdatesFrozen) {
                // 解冻后必须从实时坐标重采，绝不把冻结期遗留的 lastBounds（切页/滚动前屏幕外旧坐标）写回
                val liveBounds = lastCoordinates?.takeIf { it.isAttached }?.unclippedBoundsInRoot()
                if (liveBounds != null) lastBounds = liveBounds
                if (lastBounds.width > 1f && lastBounds.height > 1f) {
                    registry.registerOrUpdate(
                        key = key,
                        boundsInRoot = lastBounds,
                        cornerRadiusDp = cornerRadiusDp,
                        surfaceColor = surfaceColor,
                        accentColor = accentColor,
                        graphicsLayer = snapshotLayer,
                        viewportClipRect = viewportClipProvider?.invoke(),
                        respectBottomOccludingBar = respectBottomOccludingBar,
                        isDashedCard = isDashedCard,
                        bottomOccludingInsetPx = bottomOccludingInsetPx,
                        coordinates = lastCoordinates,
                        viewportProvider = viewportClipProvider,
                    )
                }
            }
        }
}
