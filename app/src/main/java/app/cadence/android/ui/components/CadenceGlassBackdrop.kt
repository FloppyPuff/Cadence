package app.cadence.android.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import app.cadence.android.ui.theme.shadowCompatibleShape
import kotlin.math.roundToInt

/** 滚动期全屏源层离屏重录的最小间隔（约 60Hz，跳过 120Hz 隔帧）；静止态不受限。 */
internal const val GLASS_SOURCE_SCROLL_MIN_INTERVAL_NANOS: Long = 12_000_000L

/**
 * 玻璃面本地离屏模糊层采样倍率：高斯大半径下 `0.25×` 与 `0.5×` 观感几乎一致，
 * 但每个玻璃面每帧的 RenderEffect 模糊像素量再降约 75%，直接降低 GPU 模糊开销。
 */
internal const val GLASS_SURFACE_RECORD_DOWNSCALE: Float = 0.25f

/** 全局实时背景模糊总开关（默认开启，API 31+ 走硬件 RenderEffect；低版本或关闭态平滑回退纯色材质）。 */
val LocalGlassBlurEnabled = staticCompositionLocalOf { true }

/** 当前作用域内可供兄弟浮层采样的硬件背景模糊源（严禁子孙节点递归自采）。 */
val LocalGlassBackdrop = compositionLocalOf<CadenceGlassBackdropState?> { null }

/**
 * 3-Tab 主壳活跃滚动状态上报器：
 * 让底部悬浮胶囊 Dock 在任意 Tab（今日 / 课表 / 设置）纵向滚动时，以纯绘制阶段 Snapshot 读取实现 120Hz 实时重录与模糊，零重组。
 */
@Stable
class MainGlassScrollTracker {
    private val states = mutableStateListOf<ScrollState?>(null, null, null)

    fun register(tabIndex: Int, scrollState: ScrollState) {
        if (tabIndex in 0..2 && states[tabIndex] !== scrollState) {
            states[tabIndex] = scrollState
        }
    }

    fun readScrollValue(tabIndex: Int): Int {
        return if (tabIndex in 0..2) states[tabIndex]?.value ?: 0 else 0
    }

    fun isScrolling(tabIndex: Int): Boolean {
        return if (tabIndex in 0..2) states[tabIndex]?.isScrollInProgress == true else false
    }
}

val LocalMainGlassScrollTracker = compositionLocalOf<MainGlassScrollTracker?> { null }

/**
 * 液态毛玻璃预设档位：
 * - [blurRadiusDp] 为全分辨率等效高斯标准差（`sigma`，内部按 `0.25×` 离屏录制并等比缩放模糊半径，兼顾奶油级柔化与 120Hz 性能）；
 * - 顶栏与底栏禁用左上白色反光斑（避免浅色暖纸底左上角发白），仅悬浮圆角胶囊/弹窗保留镜面光晕。
 */
enum class CadenceGlassPreset(
    val blurRadiusDp: Dp,
    val overscanDp: Dp,
    val lightTopAlpha: Float,
    val lightBottomAlpha: Float,
    val darkTopAlpha: Float,
    val darkBottomAlpha: Float,
    val lightSheenAlpha: Float,
    val darkSheenAlpha: Float,
    val drawSpecularRim: Boolean,
    val drawTopRim: Boolean = false,
) {
    /**
     * 底部悬浮胶囊 Dock：奶油级高透液态玻璃，彩色课卡滑过底栏时柔和晕染溢色。
     * 路线 B 极简深墨：外轮廓由 `tabDockBorder` 主题色显式描边（浅色带色温浅灰 / 深色 White 9%），
     * 不再叠加预设白色镜面高光，避免纯白底融底与深色过曝。
     */
    FLOATING_DOCK(
        blurRadiusDp = 16.dp,
        overscanDp = 16.dp,
        lightTopAlpha = 0.42f,
        lightBottomAlpha = 0.34f,
        darkTopAlpha = 0.40f,
        darkBottomAlpha = 0.48f,
        lightSheenAlpha = 0.24f,
        darkSheenAlpha = 0.10f,
        drawSpecularRim = false,
    ),
    /** 悬浮回正胶囊（回到今日 / 回到本周）：轻盈通透液态胶囊。 */
    FLOATING_CAPSULE(
        blurRadiusDp = 14.dp,
        overscanDp = 14.dp,
        lightTopAlpha = 0.48f,
        lightBottomAlpha = 0.40f,
        darkTopAlpha = 0.42f,
        darkBottomAlpha = 0.50f,
        lightSheenAlpha = 0.22f,
        darkSheenAlpha = 0.10f,
        drawSpecularRim = true,
    ),
    /** 顶部圆钮 / 聚合操作胶囊：细腻卵石玻璃质感。 */
    PEBBLE_BUTTON(
        blurRadiusDp = 14.dp,
        overscanDp = 14.dp,
        lightTopAlpha = 0.50f,
        lightBottomAlpha = 0.42f,
        darkTopAlpha = 0.44f,
        darkBottomAlpha = 0.52f,
        lightSheenAlpha = 0.22f,
        darkSheenAlpha = 0.09f,
        drawSpecularRim = true,
    ),
    /** 顶部吸顶/悬浮栏：无白晕、奶油虚化托底，确保星期与标题字清晰锐利而底层课程化作柔和色雾。 */
    TOP_BAR(
        blurRadiusDp = 15.dp,
        overscanDp = 15.dp,
        lightTopAlpha = 0.56f,
        lightBottomAlpha = 0.42f,
        darkTopAlpha = 0.56f,
        darkBottomAlpha = 0.44f,
        lightSheenAlpha = 0f,
        darkSheenAlpha = 0f,
        drawSpecularRim = false,
    ),
    /** 详情/编辑页底部常驻操作栏：无白晕、无生硬白线，仅内容滑入后呈现细腻毛玻璃。 */
    BOTTOM_BAR(
        blurRadiusDp = 15.dp,
        overscanDp = 15.dp,
        lightTopAlpha = 0.44f,
        lightBottomAlpha = 0.58f,
        darkTopAlpha = 0.44f,
        darkBottomAlpha = 0.58f,
        lightSheenAlpha = 0f,
        darkSheenAlpha = 0f,
        drawSpecularRim = false,
        drawTopRim = false,
    ),
    /** 底部抽屉面板：强高斯模糊 + 清晰顶部高光边，兼顾透色层次与表单可读性。 */
    SHEET(
        blurRadiusDp = 18.dp,
        overscanDp = 18.dp,
        lightTopAlpha = 0.56f,
        lightBottomAlpha = 0.68f,
        darkTopAlpha = 0.54f,
        darkBottomAlpha = 0.66f,
        lightSheenAlpha = 0.16f,
        darkSheenAlpha = 0.08f,
        drawSpecularRim = false,
        drawTopRim = true,
    ),
    /** 模态对话框卡片：饱满磨砂玻璃 + 45° 镜面微描边。 */
    DIALOG(
        blurRadiusDp = 18.dp,
        overscanDp = 18.dp,
        lightTopAlpha = 0.62f,
        lightBottomAlpha = 0.72f,
        darkTopAlpha = 0.58f,
        darkBottomAlpha = 0.70f,
        lightSheenAlpha = 0.20f,
        darkSheenAlpha = 0.09f,
        drawSpecularRim = true,
    ),
    /** 悬浮提示 Toast 胶囊：高反差反色磨砂玻璃。 */
    TOAST(
        blurRadiusDp = 14.dp,
        overscanDp = 14.dp,
        lightTopAlpha = 0.72f,
        lightBottomAlpha = 0.64f,
        darkTopAlpha = 0.76f,
        darkBottomAlpha = 0.68f,
        lightSheenAlpha = 0.18f,
        darkSheenAlpha = 0.10f,
        drawSpecularRim = true,
    ),
}

/**
 * 半分辨率离屏模糊层的纯几何参数：
 * - [paddedWidthPx] / [paddedHeightPx] 为含邻域过采样的逻辑像素尺寸；
 * - [halfWidthPx] / [halfHeightPx] 为 `downscale` 后的录制层整数像素尺寸。
 */
internal data class GlassBlurLayerGeometry(
    val paddedWidthPx: Float,
    val paddedHeightPx: Float,
    val halfWidthPx: Int,
    val halfHeightPx: Int,
)

/** 计算半分辨率离屏模糊层的录制尺寸（供 `cadenceGlassSurface` / `cadenceGlassScrim` 共用，纯函数可单测）。 */
internal fun computeGlassBlurLayerGeometry(
    widthPx: Float,
    heightPx: Float,
    overscanPx: Float,
    downscale: Float,
    minHalfPx: Int,
): GlassBlurLayerGeometry {
    val safeWidth = widthPx.coerceAtLeast(0f)
    val safeHeight = heightPx.coerceAtLeast(0f)
    val safeOverscan = overscanPx.coerceAtLeast(0f)
    val paddedWidthPx = (safeWidth + safeOverscan * 2f).coerceAtLeast(2f)
    val paddedHeightPx = (safeHeight + safeOverscan * 2f).coerceAtLeast(2f)
    val minHalf = minHalfPx.coerceAtLeast(1)
    val halfWidthPx = (paddedWidthPx * downscale).roundToInt().coerceAtLeast(minHalf)
    val halfHeightPx = (paddedHeightPx * downscale).roundToInt().coerceAtLeast(minHalf)
    return GlassBlurLayerGeometry(
        paddedWidthPx = paddedWidthPx,
        paddedHeightPx = paddedHeightPx,
        halfWidthPx = halfWidthPx,
        halfHeightPx = halfHeightPx,
    )
}

/**
 * 滚动期的源层录制节流判定：仅在底层明确滚动时把全屏离屏重录降到约 60Hz（跳过 120Hz 隔帧），
 * 静止 / 惯性刚结束的下一帧必须强制刷新一次，保证毛玻璃与长按上下文截帧拿到最终画面。
 */
internal fun shouldThrottleGlassSourceRecord(
    activeScrolling: Boolean,
    lastRecordNanos: Long,
    nowNanos: Long,
    minIntervalNanos: Long,
): Boolean {
    if (!activeScrolling) return false
    if (lastRecordNanos <= 0L || minIntervalNanos <= 0L) return false
    val elapsed = nowNanos - lastRecordNanos
    return elapsed in 0 until minIntervalNanos
}

/** 半分辨率模糊半径换算：按 `downscale` 等比缩小，并钳制在 [minPx]..[maxPx] 安全区间。 */
internal fun glassHalfResBlurRadiusPx(
    blurRadiusPx: Float,
    downscale: Float,
    minPx: Float,
    maxPx: Float,
): Float {
    if (!blurRadiusPx.isFinite() || !downscale.isFinite()) return minPx
    val minBound = minPx.coerceAtLeast(0.5f)
    val maxBound = maxPx.coerceAtLeast(minBound)
    val scaled = blurRadiusPx * downscale
    if (scaled.isNaN()) return minBound
    return scaled.coerceIn(minBound, maxBound)
}

/**
 * 兄弟层硬件模糊背景源状态：
 * - [sourceLayer] 记录被模糊的滚动内容层；
 * - [invalidationProvider] 在绘制期读取底层滚动/翻页 Snapshot 值，确保滚动每帧同步失效重录源层与毛玻璃层（零重组）；
 * - [isRecordingSource] 重入防呆锁：若误将采样节点挂进源层子树，直接跳过采样防止 Android 17 / Vulkan 自引用崩溃；
 * - [isPaused] 在全屏二级页覆盖期暂停子层录制，零后台空转开销。
 */
@Stable
class CadenceGlassBackdropState(
    val sourceLayer: GraphicsLayer,
) {
    var sourcePositionInRoot: Offset = Offset.Zero
        internal set
    var sourceCoords: LayoutCoordinates? = null
        internal set
    var hasRecordedContent: Boolean = false
        internal set
    var isRecordingSource: Boolean = false
        internal set
    var isPaused: Boolean by mutableStateOf(false)
    var invalidationProvider: () -> Int = { 0 }
    /** 底层滚动状态提供器：用于在 120Hz 连续滚动期对全屏源层录制做隔帧节流（绘制期读取，零重组）。 */
    var activeScrollProvider: (() -> Boolean)? = null
    internal var lastRecordNanos: Long = 0L
        private set

    fun recordAndDraw(scope: ContentDrawScope) {
        if (isRecordingSource) {
            scope.drawContent()
            return
        }
        isRecordingSource = true
        try {
            with(scope) {
                sourceLayer.record {
                    scope.drawContent()
                }
            }
            hasRecordedContent = true
            lastRecordNanos = System.nanoTime()
        } finally {
            isRecordingSource = false
        }
        scope.drawLayer(sourceLayer)
    }
}

@Composable
fun rememberCadenceGlassBackdropState(
    externalLayer: GraphicsLayer? = null,
): CadenceGlassBackdropState {
    val ownedLayer = if (externalLayer == null) rememberGraphicsLayer() else null
    val activeLayer = externalLayer ?: ownedLayer!!
    return remember(activeLayer) { CadenceGlassBackdropState(activeLayer) }
}

/**
 * 将当前容器标记为硬件模糊背景源（仅挂在被遮挡的底层内容容器上，供同级兄弟浮层采样）。
 * 当未启用模糊或硬件不支持时直接透传绘制，零额外离屏录制。
 */
fun Modifier.cadenceGlassSource(
    state: CadenceGlassBackdropState,
): Modifier = composed {
    val blurEnabled = LocalGlassBlurEnabled.current
    val reducedMotion = rememberReducedMotion()
    val shouldRecord = blurEnabled && !reducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                state.sourceCoords = coords
                state.sourcePositionInRoot = coords.positionInRoot()
            }
        }
        .then(
            if (shouldRecord) {
                Modifier.drawWithCache {
                    onDrawWithContent {
                        // 在绘制期读取滚动/翻页 Snapshot 键，确保子滚动容器滑动时本源层逐帧重录（零重组）
                        state.invalidationProvider()
                        val scrolling = state.activeScrollProvider?.invoke() == true
                        if (state.isPaused) {
                            drawContent()
                        } else if (
                            state.hasRecordedContent &&
                            shouldThrottleGlassSourceRecord(
                                activeScrolling = scrolling,
                                lastRecordNanos = state.lastRecordNanos,
                                nowNanos = System.nanoTime(),
                                minIntervalNanos = GLASS_SOURCE_SCROLL_MIN_INTERVAL_NANOS,
                            )
                        ) {
                            // 跳过本帧离屏重录，直接绘内容到屏幕，毛玻璃沿用上一帧源层（肉眼无差）
                            drawContent()
                        } else {
                            state.recordAndDraw(this)
                        }
                    }
                }
            } else {
                Modifier
            },
        )
}

/**
 * 缓存每个玻璃浮层的硬件 `RenderEffect`（高斯模糊 + Vibrancy 饱和度增益单通链式执行，零每帧分配）。
 */
private class GlassRenderEffectCache {
    private var lastRadiusPx: Float = -1f
    private var lastDark: Boolean? = null
    private var cached: RenderEffect? = null

    fun resolve(radiusPx: Float, isDark: Boolean): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radiusPx < 0.5f) return null
        val existing = cached
        if (existing != null && lastRadiusPx == radiusPx && lastDark == isDark) {
            return existing
        }
        val created = createHardwareGlassEffect(radiusPx, isDark)
        lastRadiusPx = radiusPx
        lastDark = isDark
        cached = created
        return created
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun createHardwareGlassEffect(
    radiusPx: Float,
    isDark: Boolean,
): RenderEffect {
    val blur = AndroidRenderEffect.createBlurEffect(
        radiusPx,
        radiusPx,
        Shader.TileMode.CLAMP,
    )
    // 高饱和 Vibrancy 提色矩阵：浅色 1.42x 让暖纸与莫兰迪课卡色彩透出磨砂玻璃，深色 1.52x 避免暗底发闷
    val matrix = ColorMatrix().apply {
        setSaturation(if (isDark) 1.52f else 1.42f)
    }
    val vibrancy = AndroidRenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(matrix),
        blur,
    )
    return vibrancy.asComposeRenderEffect()
}

/**
 * 实时液态毛玻璃表面修饰符（双轨引擎实时轨道）：
 * - Android 12+ 且开启背景模糊且处于非减弱动态效果态时，从同级兄弟 [backdrop] 采样局部区域（含 `overscanDp` 邻域过采样防黑边），
 *   经硬件 GPU 链式高斯模糊 + Vibrancy 渲染，叠加中性毛玻璃底染、左上柔光与 45° 镜面高光描边；
 * - 低版本、关闭开关、无兄弟源或处于录制重入态时，自动零开销回退至纯平/轻半透兜底表面。
 */
fun Modifier.cadenceGlassSurface(
    shape: Shape,
    preset: CadenceGlassPreset,
    backdrop: CadenceGlassBackdropState? = null,
    elevation: Dp = 0.dp,
    tintColor: Color? = null,
    extraOffsetProvider: () -> Offset = { Offset.Zero },
    activeAlphaProvider: () -> Float = { 1f },
    shadowAmbientColor: Color? = null,
    shadowSpotColor: Color? = null,
): Modifier = composed {
    val colors = LocalLinenColors.current
    val blurEnabled = LocalGlassBlurEnabled.current
    val reducedMotion = rememberReducedMotion()
    val resolvedBackdrop = backdrop ?: LocalGlassBackdrop.current
    val hardwareReady = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        blurEnabled &&
        !reducedMotion &&
        resolvedBackdrop != null &&
        !resolvedBackdrop.isPaused

    val isDark = colors.isDark
    val localBlurLayer = if (hardwareReady) rememberGraphicsLayer() else null
    val effectCache = remember { GlassRenderEffectCache() }
    val targetPosHolder = remember { arrayOf(Offset.Zero) }
    val targetCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }

    val baseTint = tintColor ?: when (preset) {
        CadenceGlassPreset.TOP_BAR,
        CadenceGlassPreset.BOTTOM_BAR,
        CadenceGlassPreset.SHEET,
        -> colors.paper
        CadenceGlassPreset.DIALOG -> colors.card
        CadenceGlassPreset.TOAST -> if (isDark) Color(0xFFF6F7FB) else Color(0xFF14161D)
        CadenceGlassPreset.FLOATING_DOCK -> colors.tabBarSurfaceTop
        CadenceGlassPreset.FLOATING_CAPSULE -> colors.elevatedIslandTop
        CadenceGlassPreset.PEBBLE_BUTTON -> colors.floatingIslandTop
    }

    val topAlpha = if (hardwareReady) {
        if (isDark) preset.darkTopAlpha else preset.lightTopAlpha
    } else {
        when (preset) {
            CadenceGlassPreset.TOP_BAR,
            CadenceGlassPreset.BOTTOM_BAR,
            CadenceGlassPreset.SHEET,
            CadenceGlassPreset.DIALOG,
            -> 1f
            else -> if (isDark) 0.94f else 0.98f
        }
    }
    val bottomAlpha = if (hardwareReady) {
        if (isDark) preset.darkBottomAlpha else preset.lightBottomAlpha
    } else {
        topAlpha
    }

    val fillBrush = remember(baseTint, topAlpha, bottomAlpha) {
        Brush.verticalGradient(
            listOf(
                baseTint.copy(alpha = topAlpha),
                baseTint.copy(alpha = bottomAlpha),
            ),
        )
    }
    val sheenStart = Color.White.copy(alpha = if (isDark) preset.darkSheenAlpha else preset.lightSheenAlpha)
    val outerContour = if (!isDark && preset.drawSpecularRim) {
        colors.shadowTint.copy(alpha = if (hardwareReady) 0.085f else 0.065f)
    } else {
        null
    }
    val shadowShape = shape.shadowCompatibleShape()

    var mod: Modifier = this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            targetCoordsHolder[0] = coords
            targetPosHolder[0] = coords.positionInRoot()
        }
    }

    if (elevation > 0.dp) {
        val ambient = shadowAmbientColor
            ?: if (isDark) Color.Black.copy(alpha = 0.30f) else colors.shadowTint.copy(alpha = 0.08f)
        val spot = shadowSpotColor
            ?: if (isDark) Color.Black.copy(alpha = 0.42f) else colors.shadowTint.copy(alpha = 0.12f)
        mod = mod.shadow(
            elevation = elevation,
            shape = shadowShape,
            clip = false,
            ambientColor = ambient,
            spotColor = spot,
        )
    }

    if (outerContour != null) {
        mod = mod.drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val stroke = Stroke(width = 0.55.dp.toPx())
            onDrawBehind {
                val a = activeAlphaProvider().coerceIn(0f, 1f)
                if (a > 0.01f) {
                    drawOutline(
                        outline = outline,
                        color = outerContour.copy(alpha = outerContour.alpha * a),
                        style = stroke,
                    )
                }
            }
        }
    }

    mod
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val blurPx = preset.blurRadiusDp.toPx()
            val overscanPx = preset.overscanDp.toPx()
            val sheenBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to sheenStart,
                    0.46f to Color.Transparent,
                    1.00f to Color.Transparent,
                ),
                start = Offset.Zero,
                end = Offset(size.width * 0.85f, size.height),
            )
            val rimStroke = Stroke(width = (if (isDark) 0.75f else 0.9f).dp.toPx())
            val rimBrush = if (isDark) {
                Brush.linearGradient(
                    0.00f to Color.White.copy(alpha = 0.30f),
                    0.28f to Color.White.copy(alpha = 0.10f),
                    0.55f to Color.White.copy(alpha = 0.03f),
                    1.00f to Color.White.copy(alpha = 0.14f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            } else {
                Brush.linearGradient(
                    0.00f to Color.White.copy(alpha = 0.88f),
                    0.35f to Color.White.copy(alpha = 0.34f),
                    0.65f to Color.White.copy(alpha = 0.12f),
                    1.00f to Color.White.copy(alpha = 0.48f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            }

            onDrawBehind {
                val intensity = activeAlphaProvider().coerceIn(0f, 1f)
                if (intensity <= 0.005f) return@onDrawBehind

                val bd = resolvedBackdrop
                if (
                    localBlurLayer != null &&
                    bd != null &&
                    bd.hasRecordedContent &&
                    !bd.isRecordingSource &&
                    !bd.isPaused &&
                    size.width >= 2f &&
                    size.height >= 2f
                ) {
                    // 与源层共享同一滚动/翻页 Snapshot 键：底层滑动每帧同步触发本玻璃层实时重绘模糊
                    bd.invalidationProvider()
                    val downscale = GLASS_SURFACE_RECORD_DOWNSCALE
                    val halfBlurPx = glassHalfResBlurRadiusPx(
                        blurRadiusPx = blurPx,
                        downscale = downscale,
                        minPx = 4f,
                        maxPx = 44f,
                    )
                    val effect = effectCache.resolve(halfBlurPx, isDark)
                    if (effect != null) {
                        val geometry = computeGlassBlurLayerGeometry(
                            widthPx = size.width,
                            heightPx = size.height,
                            overscanPx = overscanPx,
                            downscale = downscale,
                            minHalfPx = 2,
                        )
                        val paddedWidthPx = geometry.paddedWidthPx
                        val paddedHeightPx = geometry.paddedHeightPx
                        val halfW = geometry.halfWidthPx
                        val halfH = geometry.halfHeightPx
                        val extra = extraOffsetProvider()
                        val srcCoords = bd.sourceCoords
                        val dstCoords = targetCoordsHolder[0]
                        val relPos = if (
                            srcCoords != null &&
                            dstCoords != null &&
                            srcCoords.isAttached &&
                            dstCoords.isAttached
                        ) {
                            srcCoords.localPositionOf(dstCoords, Offset.Zero)
                        } else {
                            targetPosHolder[0] - bd.sourcePositionInRoot
                        }
                        val relX = relPos.x + extra.x
                        val relY = relPos.y + extra.y

                        localBlurLayer.clip = true
                        localBlurLayer.renderEffect = effect
                        localBlurLayer.alpha = intensity
                        localBlurLayer.record(size = IntSize(halfW, halfH)) {
                            // 关键：先铺 100% 不透明画布色托底，彻底阻断下方锐利未模糊兄弟层透过透明像素串出
                            drawRect(colors.paper)
                            scale(scaleX = downscale, scaleY = downscale, pivot = Offset.Zero) {
                                translate(left = -(relX - overscanPx), top = -(relY - overscanPx)) {
                                    drawLayer(bd.sourceLayer)
                                }
                            }
                        }
                        translate(left = -overscanPx, top = -overscanPx) {
                            scale(
                                scaleX = paddedWidthPx / halfW.toFloat(),
                                scaleY = paddedHeightPx / halfH.toFloat(),
                                pivot = Offset.Zero,
                            ) {
                                drawLayer(localBlurLayer)
                            }
                        }
                    }
                }

                // 叠加中性毛玻璃底染与左上微光漫反射
                drawRect(brush = fillBrush, alpha = intensity)
                if (hardwareReady && (preset.lightSheenAlpha > 0f || preset.darkSheenAlpha > 0f)) {
                    drawRect(brush = sheenBrush, alpha = intensity)
                }
                if (preset.drawSpecularRim) {
                    drawOutline(
                        outline = outline,
                        brush = rimBrush,
                        alpha = intensity,
                        style = rimStroke,
                    )
                } else if (preset.drawTopRim) {
                    val topRimColor = if (isDark) {
                        Color.White.copy(alpha = 0.22f * intensity)
                    } else {
                        Color.White.copy(alpha = 0.82f * intensity)
                    }
                    drawLine(
                        color = topRimColor,
                        start = Offset(0f, 0.5.dp.toPx()),
                        end = Offset(size.width, 0.5.dp.toPx()),
                        strokeWidth = 0.9.dp.toPx(),
                    )
                }
            }
        }
}

/**
 * 全屏模态遮罩的实时硬件背景模糊（供 [LinenModalDialog] / [LinenModalBottomSheet] 底层使用）：
 * - 采用 `0.5×` 半分辨率离屏 `GraphicsLayer` 录制（像素量减少 75%）+ 等比缩小模糊半径，再平滑放大回满屏，
 *   确保抽屉拖拽与弹窗弹簧动画全程稳锁 120Hz；
 * - 模糊与压暗不透明度同步跟随 [activeAlphaProvider]，进出场无任何硬切或闪烁；
 * - 低版本、关闭开关或减弱动态效果时自动回退纯色压暗遮罩。
 */
fun Modifier.cadenceGlassScrim(
    backdrop: CadenceGlassBackdropState? = null,
    blurRadiusDp: Dp = 20.dp,
    scrimColor: Color = Color.Black,
    scrimMaxAlpha: Float = 0.24f,
    fallbackScrimMaxAlpha: Float = 0.34f,
    activeAlphaProvider: () -> Float = { 1f },
): Modifier = composed {
    val colors = LocalLinenColors.current
    val blurEnabled = LocalGlassBlurEnabled.current
    val reducedMotion = rememberReducedMotion()
    val resolvedBackdrop = backdrop ?: LocalGlassBackdrop.current
    val hardwareReady = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        blurEnabled &&
        !reducedMotion &&
        resolvedBackdrop != null &&
        !resolvedBackdrop.isPaused

    val isDark = colors.isDark
    val halfResBlurLayer = if (hardwareReady) rememberGraphicsLayer() else null
    val effectCache = remember { GlassRenderEffectCache() }
    val targetCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val targetPosHolder = remember { arrayOf(Offset.Zero) }

    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                targetCoordsHolder[0] = coords
                targetPosHolder[0] = coords.positionInRoot()
            }
        }
        .drawWithCache {
            val downscale = 0.5f
            val halfBlurPx = glassHalfResBlurRadiusPx(
                blurRadiusPx = blurRadiusDp.toPx(),
                downscale = downscale,
                minPx = 1f,
                maxPx = Float.MAX_VALUE,
            )
            onDrawBehind {
                val intensity = activeAlphaProvider().coerceIn(0f, 1f)
                if (intensity <= 0.004f) return@onDrawBehind

                val bd = resolvedBackdrop
                var drewBlur = false
                if (
                    halfResBlurLayer != null &&
                    bd != null &&
                    bd.hasRecordedContent &&
                    !bd.isRecordingSource &&
                    !bd.isPaused &&
                    size.width >= 4f &&
                    size.height >= 4f
                ) {
                    val effect = effectCache.resolve(halfBlurPx, isDark)
                    if (effect != null) {
                        val geometry = computeGlassBlurLayerGeometry(
                            widthPx = size.width,
                            heightPx = size.height,
                            overscanPx = 0f,
                            downscale = downscale,
                            minHalfPx = 1,
                        )
                        val halfW = geometry.halfWidthPx
                        val halfH = geometry.halfHeightPx
                        val srcCoords = bd.sourceCoords
                        val dstCoords = targetCoordsHolder[0]
                        val relPos = if (
                            srcCoords != null &&
                            dstCoords != null &&
                            srcCoords.isAttached &&
                            dstCoords.isAttached
                        ) {
                            srcCoords.localPositionOf(dstCoords, Offset.Zero)
                        } else {
                            targetPosHolder[0] - bd.sourcePositionInRoot
                        }
                        bd.invalidationProvider()
                        halfResBlurLayer.clip = true
                        halfResBlurLayer.renderEffect = effect
                        halfResBlurLayer.alpha = intensity
                        halfResBlurLayer.record(size = IntSize(halfW, halfH)) {
                            drawRect(colors.paper)
                            scale(scaleX = downscale, scaleY = downscale, pivot = Offset.Zero) {
                                translate(left = -relPos.x, top = -relPos.y) {
                                    drawLayer(bd.sourceLayer)
                                }
                            }
                        }
                        scale(
                            scaleX = size.width / halfW.toFloat(),
                            scaleY = size.height / halfH.toFloat(),
                            pivot = Offset.Zero,
                        ) {
                            drawLayer(halfResBlurLayer)
                        }
                        drewBlur = true
                    }
                }
                val dimAlpha = (if (drewBlur) scrimMaxAlpha else fallbackScrimMaxAlpha) * intensity
                if (dimAlpha > 0.002f) {
                    drawRect(scrimColor.copy(alpha = dimAlpha))
                }
            }
        }
}
