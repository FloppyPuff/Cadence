package app.cadence.android.ui.appearance

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenTopBarPrimaryButton
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.animateCadenceColorAsState
import app.cadence.android.ui.theme.cadenceFadeEnter
import app.cadence.android.ui.theme.cadenceFadeExit
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 原生壁纸级背景图裁切与实时课表预览页：
 * - 裁切框居中锁定当前手机屏幕比例（零多余比例选项、所见即所得）；
 * - 仅移动/双指缩放底层背景图，最小缩放自动铺满选区（绝不露出黑边）；
 * - 拖拽或缩小越过图片边界时带柔和阻尼，松手后通过物理弹簧自动归位贴齐图片边界。
 */
@Composable
fun BackgroundCropScreen(
    sourceUri: Uri?,
    existingFilePath: String?,
    scheduleId: Long,
    previousPath: String?,
    dimAlpha: Float,
    cardCornerDp: Int,
    cardAlpha: Float,
    fontSizeSp: Int,
    showGridLines: Boolean,
    showTeacher: Boolean,
    onCancel: () -> Unit,
    onCroppedSaved: (String) -> Unit,
    onError: (String) -> Unit,
) {
    BackHandler(onBack = onCancel)

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val screenAspect = remember(config.screenWidthDp, config.screenHeightDp) {
        (config.screenWidthDp.toFloat() / config.screenHeightDp.coerceAtLeast(1).toFloat())
            .coerceIn(0.35f, 1.5f)
    }

    var editableBitmap by remember(sourceUri, existingFilePath) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri, existingFilePath) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(sourceUri, existingFilePath) {
        isLoading = true
        val bmp = ScheduleBackgroundStore.loadEditableBitmap(
            context = context,
            sourceUri = sourceUri,
            filePath = existingFilePath,
        )
        editableBitmap = bmp
        isLoading = false
        if (bmp == null) {
            haptics.reject()
            onError("无法读取该图片，请换一张")
            onCancel()
        }
    }

    DisposableEffect(editableBitmap) {
        val current = editableBitmap
        onDispose {
            if (current != null && !current.isRecycled) {
                current.recycle()
            }
        }
    }

    val imageBitmap = remember(editableBitmap) { editableBitmap?.asImageBitmap() }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var showScheduleOverlay by remember { mutableStateOf(true) }

    // 使用 Animatable 驱动缩放与平移，确保手势零重组且松手越界时丝滑弹簧归位
    val scaleAnim = remember { Animatable(1f) }
    val panXAnim = remember { Animatable(0f) }
    val panYAnim = remember { Animatable(0f) }

    val edgePadPx = with(density) { 20.dp.toPx() }
    val cropRect = remember(viewportSize, screenAspect, edgePadPx) {
        val vpW = viewportSize.width.toFloat()
        val vpH = viewportSize.height.toFloat()
        if (vpW <= 1f || vpH <= 1f) {
            Rect.Zero
        } else {
            val availW = (vpW - edgePadPx * 2f).coerceAtLeast(100f)
            val availH = (vpH - edgePadPx * 2f).coerceAtLeast(100f)
            val boxW: Float
            val boxH: Float
            if (availW / availH > screenAspect) {
                boxH = availH * 0.94f
                boxW = (boxH * screenAspect).coerceAtMost(availW)
            } else {
                boxW = availW * 0.94f
                boxH = (boxW / screenAspect).coerceAtMost(availH)
            }
            val left = (vpW - boxW) / 2f
            val top = (vpH - boxH) / 2f
            Rect(left, top, left + boxW, top + boxH)
        }
    }

    val minCoverScale = remember(editableBitmap, viewportSize, cropRect) {
        val bmp = editableBitmap
        if (bmp == null || cropRect.isEmpty) {
            1f
        } else {
            CropMath.computeMinCoverScale(
                bitmapWidth = bmp.width,
                bitmapHeight = bmp.height,
                viewportWidth = viewportSize.width.toFloat(),
                viewportHeight = viewportSize.height.toFloat(),
                cropWidth = cropRect.width,
                cropHeight = cropRect.height,
            )
        }
    }
    val maxScale = (minCoverScale * 5f).coerceAtLeast(5f)

    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionEnabled = !rememberReducedMotion()
    val scaleSnapBackSpec = remember(effectiveSpeed) {
        CadenceMotion.spatialSpec(CadenceMotion.Spatial.Surface, effectiveSpeed)
    }
    val panSnapBackSpec = remember(effectiveSpeed) {
        CadenceMotion.pixelSpec(CadenceMotion.Spatial.Surface, effectiveSpeed)
    }
    val flingDecaySpec = remember { exponentialDecay<Float>(frictionMultiplier = 2.0f) }
    val settleJobHolder = remember { arrayOfNulls<Job>(1) }

    fun cancelActiveSettle() {
        settleJobHolder[0]?.cancel()
        settleJobHolder[0] = null
    }

    // 图片或视口就绪时，自动按最小铺满倍率居中展示（零黑边）
    LaunchedEffect(editableBitmap, minCoverScale, cropRect) {
        if (editableBitmap != null && !cropRect.isEmpty) {
            cancelActiveSettle()
            scaleAnim.snapTo(minCoverScale)
            panXAnim.snapTo(0f)
            panYAnim.snapTo(0f)
        }
    }

    suspend fun animatePanAxisWithFling(
        anim: Animatable<Float, AnimationVector1D>,
        minBound: Float,
        maxBound: Float,
        rawInitialVelocity: Float,
        scaleNeedsRebound: Boolean,
    ) {
        val safeV = if (rawInitialVelocity.isFinite()) {
            rawInitialVelocity.coerceIn(-8000f, 8000f)
        } else {
            0f
        }
        val current = anim.value
        val insideBounds = !scaleNeedsRebound && current in minBound..maxBound
        if (insideBounds && abs(safeV) >= 80f) {
            try {
                // 惯性滑行期间锁定裁剪边界，触边立即 BoundReached 截停，绝不露黑边
                anim.updateBounds(lowerBound = minBound, upperBound = maxBound)
                anim.animateDecay(
                    initialVelocity = safeV,
                    animationSpec = flingDecaySpec,
                )
            } finally {
                anim.updateBounds(lowerBound = null, upperBound = null)
            }
            val afterDecay = anim.value
            val clamped = afterDecay.coerceIn(minBound, maxBound)
            if (afterDecay != clamped) {
                anim.animateTo(clamped, panSnapBackSpec)
            }
            return
        }
        val target = current.coerceIn(minBound, maxBound)
        if (current != target) {
            // 越界回弹：仅当速度朝向目标边界时继承初速，反向速度归零防反跳
            val towardTarget = (target - current) * safeV > 0f
            val reboundVelocity = if (towardTarget) safeV.coerceIn(-4000f, 4000f) else 0f
            anim.animateTo(target, panSnapBackSpec, initialVelocity = reboundVelocity)
        }
    }

    fun settleWithinImageBounds(initialVx: Float = 0f, initialVy: Float = 0f) {
        val bmp = editableBitmap ?: return
        if (cropRect.isEmpty || viewportSize.width <= 0 || viewportSize.height <= 0) return

        cancelActiveSettle()
        val targetScale = scaleAnim.value.coerceIn(minCoverScale, maxScale)
        val scaleNeedsRebound = scaleAnim.value != targetScale
        val bounds = CropMath.computePanBounds(
            bitmapWidth = bmp.width,
            bitmapHeight = bmp.height,
            viewportWidth = viewportSize.width.toFloat(),
            viewportHeight = viewportSize.height.toFloat(),
            userScale = targetScale,
            cropLeft = cropRect.left,
            cropTop = cropRect.top,
            cropRight = cropRect.right,
            cropBottom = cropRect.bottom,
        )

        settleJobHolder[0] = scope.launch {
            if (!motionEnabled) {
                scaleAnim.snapTo(targetScale)
                panXAnim.snapTo(panXAnim.value.coerceIn(bounds.minX, bounds.maxX))
                panYAnim.snapTo(panYAnim.value.coerceIn(bounds.minY, bounds.maxY))
                return@launch
            }
            launch {
                if (scaleNeedsRebound) {
                    scaleAnim.animateTo(targetScale, scaleSnapBackSpec)
                }
            }
            launch {
                animatePanAxisWithFling(
                    anim = panXAnim,
                    minBound = bounds.minX,
                    maxBound = bounds.maxX,
                    rawInitialVelocity = initialVx,
                    scaleNeedsRebound = scaleNeedsRebound,
                )
            }
            launch {
                animatePanAxisWithFling(
                    anim = panYAnim,
                    minBound = bounds.minY,
                    maxBound = bounds.maxY,
                    rawInitialVelocity = initialVy,
                    scaleNeedsRebound = scaleNeedsRebound,
                )
            }
        }
    }

    val darkSurface = Color(0xFF18191D)
    val dockSurface = Color(0xFF1F2127)
    val dockHairline = Color.White.copy(alpha = 0.08f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(darkSurface),
    ) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dockSurface)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JellyInteractive(
                spec = JellyTouchSpec.Circular,
                shape = CircleShape,
                luminousOverlayColor = Color.Transparent,
                luminousRimColor = Color.Transparent,
                onClick = {
                    haptics.click()
                    onCancel()
                },
                modifier = Modifier.size(42.dp),
                surfaceModifier = Modifier.background(Color(0xFF262930), CircleShape),
                hapticOnPress = false,
                hapticOnClick = false,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "取消",
                    tint = Color(0xFFE2E4E9),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "裁切背景",
                color = Color(0xFFE2E4E9),
                style = LinenCobaltTypography.cardTitle,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            LinenTopBarPrimaryButton(
                text = if (isSaving) "保存中…" else "应用",
                enabled = !isSaving && editableBitmap != null,
                onClick = {
                    val bmp = editableBitmap ?: return@LinenTopBarPrimaryButton
                    if (cropRect.isEmpty || viewportSize.width <= 0 || viewportSize.height <= 0) {
                        return@LinenTopBarPrimaryButton
                    }
                    isSaving = true
                    scope.launch {
                        // 保存前强制夹紧到图片有效边界，杜绝任何黑边
                        val finalScale = scaleAnim.value.coerceIn(minCoverScale, maxScale)
                        val bounds = CropMath.computePanBounds(
                            bitmapWidth = bmp.width,
                            bitmapHeight = bmp.height,
                            viewportWidth = viewportSize.width.toFloat(),
                            viewportHeight = viewportSize.height.toFloat(),
                            userScale = finalScale,
                            cropLeft = cropRect.left,
                            cropTop = cropRect.top,
                            cropRight = cropRect.right,
                            cropBottom = cropRect.bottom,
                        )
                        val finalPanX = panXAnim.value.coerceIn(bounds.minX, bounds.maxX)
                        val finalPanY = panYAnim.value.coerceIn(bounds.minY, bounds.maxY)

                        val srcCrop = CropMath.mapViewportCropToBitmapRect(
                            bitmapWidth = bmp.width,
                            bitmapHeight = bmp.height,
                            viewportWidth = viewportSize.width.toFloat(),
                            viewportHeight = viewportSize.height.toFloat(),
                            userScale = finalScale,
                            panX = finalPanX,
                            panY = finalPanY,
                            cropLeft = cropRect.left,
                            cropTop = cropRect.top,
                            cropRight = cropRect.right,
                            cropBottom = cropRect.bottom,
                        )
                        val saved = ScheduleBackgroundStore.saveCroppedBitmap(
                            context = context,
                            source = bmp,
                            cropRect = srcCrop,
                            scheduleId = scheduleId,
                            previousPath = previousPath,
                        )
                        isSaving = false
                        if (saved != null) {
                            haptics.confirm()
                            onCroppedSaved(saved)
                        } else {
                            haptics.reject()
                            onError("保存失败，请重试")
                        }
                    }
                },
            )
        }

        // 中央纯背景交互画布（固定居中屏幕比例课表框 + 仅拖放背景图）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                .onSizeChanged { viewportSize = it }
                .pointerInput(editableBitmap, cropRect, minCoverScale, maxScale, motionEnabled, effectiveSpeed) {
                    val bmp = editableBitmap ?: return@pointerInput
                    if (cropRect.isEmpty) return@pointerInput

                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        // 任意新触摸按下瞬间立即取消进行中的惯性滑行/回弹，手指即刻定住跟手
                        cancelActiveSettle()
                        val vpW = size.width.toFloat()
                        val vpH = size.height.toFloat()

                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)

                        var activeSinglePointerId: PointerId? = firstDown.id
                        var wasMultiTouch = false
                        var hadMultiTouch = false
                        var postPinchSingleFrames = 0
                        var postPinchStartMs = 0L
                        var lastSingleMoveMs = firstDown.uptimeMillis
                        var singleFingerMoved = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val activeChanges = event.changes.filter { it.pressed }
                                if (activeChanges.isEmpty()) break

                                if (activeChanges.size >= 2) {
                                    wasMultiTouch = true
                                    hadMultiTouch = true
                                    activeSinglePointerId = null
                                    postPinchSingleFrames = 0
                                    postPinchStartMs = 0L
                                    singleFingerMoved = false
                                    velocityTracker.resetTracking()

                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val oldScale = scaleAnim.value
                                    // 允许轻微弹性缩到 0.82 * minCoverScale，松手即弹簧回位
                                    val minElasticScale = minCoverScale * 0.82f
                                    val maxElasticScale = maxScale * 1.15f
                                    val newScale = (oldScale * zoom).coerceIn(minElasticScale, maxElasticScale)
                                    val scaleRatio = newScale / oldScale

                                    val cx = centroid.x - vpW / 2f
                                    val cy = centroid.y - vpH / 2f
                                    val nextPanX = (panXAnim.value - cx) * scaleRatio + cx + pan.x
                                    val nextPanY = (panYAnim.value - cy) * scaleRatio + cy + pan.y

                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        scaleAnim.snapTo(newScale)
                                        panXAnim.snapTo(nextPanX)
                                        panYAnim.snapTo(nextPanY)
                                    }
                                    activeChanges.forEach { it.consume() }
                                } else {
                                    val change = activeChanges.first()
                                    // 双指退回单指或切换手指首帧仅重设锚点并清空速度采样，杜绝重心跳变误判高速 Fling
                                    if (wasMultiTouch || activeSinglePointerId != change.id) {
                                        wasMultiTouch = false
                                        activeSinglePointerId = change.id
                                        postPinchSingleFrames = 0
                                        postPinchStartMs = change.uptimeMillis
                                        lastSingleMoveMs = change.uptimeMillis
                                        singleFingerMoved = false
                                        velocityTracker.resetTracking()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        change.consume()
                                        continue
                                    }

                                    val delta = change.positionChange()
                                    if (delta != Offset.Zero) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        singleFingerMoved = true
                                        lastSingleMoveMs = change.uptimeMillis
                                        if (hadMultiTouch) {
                                            postPinchSingleFrames++
                                        }
                                        val bounds = CropMath.computePanBounds(
                                            bitmapWidth = bmp.width,
                                            bitmapHeight = bmp.height,
                                            viewportWidth = vpW,
                                            viewportHeight = vpH,
                                            userScale = scaleAnim.value.coerceAtLeast(minCoverScale),
                                            cropLeft = cropRect.left,
                                            cropTop = cropRect.top,
                                            cropRight = cropRect.right,
                                            cropBottom = cropRect.bottom,
                                        )
                                        // 越出图片边界时施加 0.28x 橡皮筋阻尼，提示已达边界
                                        val curX = panXAnim.value
                                        val curY = panYAnim.value
                                        val dampX = if ((curX < bounds.minX && delta.x < 0f) || (curX > bounds.maxX && delta.x > 0f)) 0.28f else 1f
                                        val dampY = if ((curY < bounds.minY && delta.y < 0f) || (curY > bounds.maxY && delta.y > 0f)) 0.28f else 1f
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            panXAnim.snapTo(curX + delta.x * dampX)
                                            panYAnim.snapTo(curY + delta.y * dampY)
                                        }
                                    }
                                }
                            }
                        } finally {
                            // 双指刚抬手时不触发 Fling；仅纯单指或双指结束后持续有效单指拖动 >= 4 帧且 >= 60ms 才允许惯性滑行
                            val allowFling = singleFingerMoved && (
                                !hadMultiTouch ||
                                    (postPinchSingleFrames >= 4 && (lastSingleMoveMs - postPinchStartMs) >= 60L)
                                )
                            val releaseVelocity = if (allowFling) {
                                velocityTracker.calculateVelocity()
                            } else {
                                Velocity.Zero
                            }
                            settleWithinImageBounds(
                                initialVx = releaseVelocity.x,
                                initialVy = releaseVelocity.y,
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading || imageBitmap == null) {
                Text(
                    text = "加载图片中…",
                    color = Color(0xFF9BA3B3),
                    style = LinenCobaltTypography.body,
                )
            } else {
                // 底层可缩放平移原图（graphicsLayer 读取 Animatable，零重组）
                Image(
                    bitmap = imageBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = scaleAnim.value
                            scaleX = s
                            scaleY = s
                            translationX = panXAnim.value
                            translationY = panYAnim.value
                        },
                )

                // 固定居中手机比例框内的实时课表叠加预览（柔和淡入淡出）
                androidx.compose.animation.AnimatedVisibility(
                    visible = !cropRect.isEmpty && showScheduleOverlay,
                    enter = cadenceFadeEnter(CadenceMotion.Spatial.Compact),
                    exit = cadenceFadeExit(CadenceMotion.Spatial.Compact),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(cropRect.left.roundToInt(), cropRect.top.roundToInt()) },
                ) {
                    val boxWdp = with(density) { cropRect.width.toDp() }
                    val boxHdp = with(density) { cropRect.height.toDp() }
                    CropLiveScheduleOverlay(
                        dimAlpha = dimAlpha,
                        cardCornerDp = cardCornerDp,
                        cardAlpha = cardAlpha,
                        fontSizeSp = fontSizeSp,
                        showGridLines = showGridLines,
                        showTeacher = showTeacher,
                        modifier = Modifier
                            .size(width = boxWdp, height = boxHdp)
                            .clipToBounds(),
                    )
                }

                // 外部暗化遮罩 + 简洁屏幕比例边框
                if (!cropRect.isEmpty) {
                    val accentColor = colors.cobalt
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val scrim = Color.Black.copy(alpha = 0.64f)
                        drawRect(scrim, Offset.Zero, Size(size.width, cropRect.top.coerceAtLeast(0f)))
                        drawRect(scrim, Offset(0f, cropRect.bottom), Size(size.width, (size.height - cropRect.bottom).coerceAtLeast(0f)))
                        drawRect(scrim, Offset(0f, cropRect.top), Size(cropRect.left.coerceAtLeast(0f), cropRect.height.coerceAtLeast(0f)))
                        drawRect(scrim, Offset(cropRect.right, cropRect.top), Size((size.width - cropRect.right).coerceAtLeast(0f), cropRect.height.coerceAtLeast(0f)))

                        drawRect(
                            color = Color.White.copy(alpha = 0.88f),
                            topLeft = cropRect.topLeft,
                            size = cropRect.size,
                            style = Stroke(width = 1.25.dp.toPx()),
                        )

                        // 四角克制 L 形构图标记（仅视觉边界提示，不可拖拽移框）
                        val arm = min(18.dp.toPx(), min(cropRect.width, cropRect.height) * 0.12f)
                        val cornerStroke = 2.75.dp.toPx()
                        drawLine(accentColor, Offset(cropRect.left, cropRect.top), Offset(cropRect.left + arm, cropRect.top), cornerStroke)
                        drawLine(accentColor, Offset(cropRect.left, cropRect.top), Offset(cropRect.left, cropRect.top + arm), cornerStroke)
                        drawLine(accentColor, Offset(cropRect.right - arm, cropRect.top), Offset(cropRect.right, cropRect.top), cornerStroke)
                        drawLine(accentColor, Offset(cropRect.right, cropRect.top), Offset(cropRect.right, cropRect.top + arm), cornerStroke)
                        drawLine(accentColor, Offset(cropRect.left, cropRect.bottom), Offset(cropRect.left + arm, cropRect.bottom), cornerStroke)
                        drawLine(accentColor, Offset(cropRect.left, cropRect.bottom - arm), Offset(cropRect.left, cropRect.bottom), cornerStroke)
                        drawLine(accentColor, Offset(cropRect.right - arm, cropRect.bottom), Offset(cropRect.right, cropRect.bottom), cornerStroke)
                        drawLine(accentColor, Offset(cropRect.right, cropRect.bottom - arm), Offset(cropRect.right, cropRect.bottom), cornerStroke)
                    }
                }
            }
        }

        // 极简单行底栏（仅保留实时课表预览开关 + 重置）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dockSurface)
                .drawBehind {
                    drawRect(dockHairline, Offset.Zero, Size(size.width, 0.75.dp.toPx()))
                }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val previewToggleBg by animateCadenceColorAsState(
                targetValue = if (showScheduleOverlay) colors.cobaltSoft else Color(0xFF22252C),
                label = "cropPreviewToggleBg",
            )
            val previewToggleIconTint by animateCadenceColorAsState(
                targetValue = if (showScheduleOverlay) colors.cobalt else Color(0xFF9BA3B3),
                label = "cropPreviewToggleIcon",
            )
            val previewToggleTextColor by animateCadenceColorAsState(
                targetValue = if (showScheduleOverlay) colors.cobalt else Color(0xFFD5D9E2),
                label = "cropPreviewToggleText",
            )
            JellyInteractive(
                spec = JellyTouchSpec.TopBarCapsule,
                shape = CircleShape,
                luminousOverlayColor = Color.Transparent,
                luminousRimColor = Color.Transparent,
                onClick = {
                    haptics.click()
                    showScheduleOverlay = !showScheduleOverlay
                },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                surfaceModifier = Modifier.background(
                    color = previewToggleBg,
                    shape = CircleShape,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
                hapticOnPress = false,
                hapticOnClick = false,
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = previewToggleIconTint,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (showScheduleOverlay) "课表预览：开" else "课表预览：关",
                        color = previewToggleTextColor,
                        fontFamily = LinenUiFont,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            JellyInteractive(
                spec = JellyTouchSpec.TopBarCapsule,
                shape = CircleShape,
                luminousOverlayColor = Color.Transparent,
                luminousRimColor = Color.Transparent,
                onClick = {
                    haptics.tick()
                    cancelActiveSettle()
                    settleJobHolder[0] = scope.launch {
                        if (!motionEnabled) {
                            scaleAnim.snapTo(minCoverScale)
                            panXAnim.snapTo(0f)
                            panYAnim.snapTo(0f)
                        } else {
                            launch { scaleAnim.animateTo(minCoverScale, scaleSnapBackSpec) }
                            launch { panXAnim.animateTo(0f, panSnapBackSpec) }
                            launch { panYAnim.animateTo(0f, panSnapBackSpec) }
                        }
                    }
                },
                modifier = Modifier.height(40.dp),
                surfaceModifier = Modifier.background(Color(0xFF22252C), CircleShape),
                contentPadding = PaddingValues(horizontal = 16.dp),
                hapticOnPress = false,
                hapticOnClick = false,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color(0xFFD5D9E2),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "重置",
                        color = Color(0xFFD5D9E2),
                        fontFamily = LinenUiFont,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun CropLiveScheduleOverlay(
    dimAlpha: Float,
    cardCornerDp: Int,
    cardAlpha: Float,
    fontSizeSp: Int,
    showGridLines: Boolean,
    showTeacher: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val cornerDp = cardCornerDp.coerceIn(4, 16).dp
    val shape = remember(cornerDp) { ContinuousRoundedCornerShape(cornerDp) }
    val gridLineColor = colors.hairline.copy(alpha = if (colors.isDark) 0.40f else 0.55f)
    val clampedDim = dimAlpha.coerceIn(0f, 0.8f)

    Box(
        modifier = modifier.drawBehind {
            if (clampedDim > 0.005f) {
                drawRect(Color.Black.copy(alpha = clampedDim))
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 模拟半透星期表头
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.paper.copy(alpha = 0.84f))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                listOf("一", "二", "三", "四", "五").forEachIndexed { idx, d ->
                    Text(
                        text = d,
                        color = if (idx == 2) colors.cobalt else colors.secondary,
                        fontFamily = LinenUiFont,
                        fontSize = 10.sp,
                        fontWeight = if (idx == 2) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }

            // 模拟网格 + 3 张莫兰迪样板课卡
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .drawBehind {
                        if (showGridLines) {
                            val stroke = 0.5.dp.toPx()
                            val rowH = size.height / 5f
                            val colW = size.width / 5f
                            for (r in 1..4) {
                                drawLine(gridLineColor, Offset(0f, r * rowH), Offset(size.width, r * rowH), stroke)
                            }
                            for (c in 1..4) {
                                drawLine(gridLineColor, Offset(c * colW, 0f), Offset(c * colW, size.height), stroke)
                            }
                        }
                    }
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    MiniOverlayCard(
                        title = "计算机网络",
                        room = "北3A203",
                        teacher = if (showTeacher) "蒋巍巍" else "",
                        hex = "#4E6AF0",
                        cardAlpha = cardAlpha,
                        fontSizeSp = (fontSizeSp - 2).coerceAtLeast(8),
                        shape = shape,
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Column(modifier = Modifier.weight(1f)) {
                    Spacer(Modifier.height(42.dp))
                    MiniOverlayCard(
                        title = "操作系统",
                        room = "北3C403",
                        teacher = if (showTeacher) "彭春" else "",
                        hex = "#0EA5A4",
                        cardAlpha = cardAlpha,
                        fontSizeSp = (fontSizeSp - 2).coerceAtLeast(8),
                        shape = shape,
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Column(modifier = Modifier.weight(1f)) {
                    Spacer(Modifier.height(16.dp))
                    MiniOverlayCard(
                        title = "体系结构",
                        room = "北2A212",
                        teacher = if (showTeacher) "王若帆" else "",
                        hex = "#D47248",
                        cardAlpha = cardAlpha,
                        fontSizeSp = (fontSizeSp - 2).coerceAtLeast(8),
                        shape = shape,
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniOverlayCard(
    title: String,
    room: String,
    teacher: String,
    hex: String,
    cardAlpha: Float,
    fontSizeSp: Int,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val colorScheme = app.cadence.android.ui.theme.LocalColorScheme.current
    val style = LinenCoursePalette.resolveCardStyle(hex, colors.isDark, cardAlpha, scheme = colorScheme)
    Box(
        modifier = modifier
            .background(style.container, shape)
            .border(0.75.dp, style.border, shape)
            .drawBehind {
                val barW = 2.dp.toPx()
                drawRoundRect(
                    color = style.accentBar,
                    topLeft = Offset(2.dp.toPx(), 4.dp.toPx()),
                    size = Size(barW, (size.height - 8.dp.toPx()).coerceAtLeast(6.dp.toPx())),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
            .padding(start = 6.dp, end = 3.dp, top = 3.dp, bottom = 3.dp),
    ) {
        Column {
            Text(
                text = title,
                color = style.titleColor,
                fontFamily = LinenUiFont,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp + 2).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = CourseCardFormatter.formatRoomCompact(room),
                color = style.subtitleColor,
                fontFamily = LinenUiFont,
                fontSize = (fontSizeSp - 1).coerceAtLeast(7).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (teacher.isNotBlank()) {
                Text(
                    text = teacher,
                    color = style.subtitleColor.copy(alpha = 0.85f),
                    fontFamily = LinenUiFont,
                    fontSize = (fontSizeSp - 1).coerceAtLeast(7).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
