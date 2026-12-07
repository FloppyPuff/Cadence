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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * 源槽位锚点快照：包含静止槽位坐标、圆角、表面底衬色以及硬件渲染层句柄（用于起飞防闪白交接）。
 */
data class MotionAnchorSnapshot(
    val key: String,
    val boundsInRoot: Rect,
    val cornerRadiusDp: Float,
    val surfaceColor: Color,
    val accentColor: Color,
    val graphicsLayer: GraphicsLayer?,
)

/**
 * 零重组锚点坐标注册表：
 * - 坐标存储于纯 `HashMap`（非 Snapshot State），列表滚动或网格重排更新坐标时绝不触发任何重组；
 * - 隐藏态彻底收敛为**单一数据源**（[hiddenKeyProvider]），严格由当前飞行容器内实际渲染的
 *   `activeTransition.anchorKey` 实时派生，杜绝高频连点抢占时独立 `hiddenKey` 失步导致错误行变空白。
 */
@Stable
class MotionAnchorRegistry {
    private val anchors = HashMap<String, MotionAnchorSnapshot>()

    /** 单一隐藏态数据源提供器：由 [ContainerTransformController] 绑定并在绘制阶段实时读取 */
    internal var hiddenKeyProvider: () -> String? by mutableStateOf({ null })

    fun bindHiddenKeyProvider(provider: () -> String?) {
        hiddenKeyProvider = provider
    }

    fun isHidden(key: String): Boolean = hiddenKeyProvider() == key

    fun registerOrUpdate(
        key: String,
        boundsInRoot: Rect,
        cornerRadiusDp: Float,
        surfaceColor: Color,
        accentColor: Color,
        graphicsLayer: GraphicsLayer?,
    ) {
        anchors[key] = MotionAnchorSnapshot(
            key = key,
            boundsInRoot = boundsInRoot,
            cornerRadiusDp = cornerRadiusDp,
            surfaceColor = surfaceColor,
            accentColor = accentColor,
            graphicsLayer = graphicsLayer,
        )
    }

    fun unregister(key: String) {
        anchors.remove(key)
    }

    fun snapshot(key: String): MotionAnchorSnapshot? = anchors[key]

    /**
     * 校验目标锚点当前是否仍在视口内且尺寸有效：
     * 若课程被删除、修改节次/周次或滚出屏幕导致锚点已注销/漂移出界，返回 `null` 触发安全原位微缩淡出兜底，
     * 彻底杜绝飞向空槽或 `(0, 0)`。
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
        return rect
    }
}

val LocalMotionAnchorRegistry = staticCompositionLocalOf<MotionAnchorRegistry?> { null }

/**
 * 锚点采集与起飞防闪白修饰符：
 * - **层级约束**：必须挂在未受 `jellyTouch` / 按压缩放影响的基准槽位外层，确保采集到静止真实边界；
 * - **起飞防闪白**：在非隐藏态将本槽位渲染记录到轻量硬件 `GraphicsLayer`（零同步 Bitmap 拷贝）；
 *   起飞瞬间按单一数据源隐身，由顶层飞行容器唯一接管绘制，杜绝双影与闪白。
 */
fun Modifier.motionAnchor(
    key: String,
    cornerRadiusDp: Float = 16f,
    surfaceColor: Color = Color.Transparent,
    accentColor: Color = Color.Transparent,
    captureSnapshot: Boolean = true,
): Modifier = composed {
    val registry = LocalMotionAnchorRegistry.current ?: return@composed this
    val snapshotLayer = if (captureSnapshot) rememberGraphicsLayer() else null
    var lastBounds = remember(key) { Rect.Zero }

    DisposableEffect(registry, key) {
        onDispose {
            registry.unregister(key)
        }
    }

    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                val bounds = coords.boundsInRoot()
                lastBounds = bounds
                registry.registerOrUpdate(
                    key = key,
                    boundsInRoot = bounds,
                    cornerRadiusDp = cornerRadiusDp,
                    surfaceColor = surfaceColor,
                    accentColor = accentColor,
                    graphicsLayer = snapshotLayer,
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
            if (lastBounds.width > 1f && lastBounds.height > 1f) {
                registry.registerOrUpdate(
                    key = key,
                    boundsInRoot = lastBounds,
                    cornerRadiusDp = cornerRadiusDp,
                    surfaceColor = surfaceColor,
                    accentColor = accentColor,
                    graphicsLayer = snapshotLayer,
                )
            }
        }
}
