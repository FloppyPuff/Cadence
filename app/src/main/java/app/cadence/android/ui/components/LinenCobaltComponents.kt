package app.cadence.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import app.cadence.android.ui.motion.LocalMotionAnchorRegistry
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import kotlinx.coroutines.Job
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.LocalLinenTypography
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tanh

private val COLLAPSED_BAR_HEIGHT = 44.dp
private val TOP_BAR_BACKDROP_HEIGHT = 48.dp
private val HEADER_COLLAPSE_DISTANCE = 44.dp
// 停在顶栏折叠距离的这两个比例之间时，滚动结束后自动吸附到 0 或折叠位
private const val HEADER_SNAP_LOWER_FRACTION = 0.05f
private const val HEADER_SNAP_UPPER_FRACTION = 0.95f
// 触底判定范围：滚动位置进入「最大值 - 该距离」即视为到达底部
private val BOTTOM_ARRIVAL_ZONE = 8.dp

/**
 * 页面被滚动（拖拽或惯性）撞到顶部/底部的那一刻各给一次轻触感。
 *
 * 两端共用同一个嵌套滚动连接，避免出现「只有到顶有反馈」这类半截实现。
 * 只认「滚动消费把位置带进边界范围」的那一帧，所以以下情况保持静默：
 * - 页面起始就在顶部/底部、手指继续下拉/上推；
 * - 内容高度变化（折叠展开行、切换 2×1 ↔ 2×2）把位置夹到边界 —— 不经过滚动消费，不会有回调；
 * - 内容不足一屏（maxValue = 0）—— 没有可滚动的边界可言。
 *
 * 顶部范围取吸附下界，与 [LinenCollapsingTopBar] 的回弹衔接：停在范围之上的由吸附动画
 * 落回顶部时给触感，两段之间不留空档。
 *
 * 必须写在 verticalScroll 之前，作为滚动容器的嵌套滚动父节点才能收到回调。
 */
@Composable
fun Modifier.linenEdgeArrivalHaptics(scrollState: ScrollState): Modifier {
    val haptics = LocalLinenHaptics.current
    val density = LocalDensity.current
    val topZonePx = with(density) {
        (HEADER_COLLAPSE_DISTANCE * HEADER_SNAP_LOWER_FRACTION).toPx()
    }
    val bottomZonePx = with(density) { BOTTOM_ARRIVAL_ZONE.toPx() }

    val connection = remember(scrollState, haptics, topZonePx, bottomZonePx) {
        object : NestedScrollConnection {
            // 本轮嵌套滚动开始前的位置，用来判断这一帧是否恰好跨进边界
            private var valueBeforeScroll = 0

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                valueBeforeScroll = scrollState.value
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val current = scrollState.value

                // 到顶：向下数值方向跨过顶部范围（手指下滑）
                if (valueBeforeScroll >= topZonePx && current < topZonePx) {
                    haptics.tick()
                    return Offset.Zero
                }

                // 到底：滚动位置向上跨过「最大值 - 触底范围」。
                // 要求 maxValue 明显大于两端判定范围，避免极短内容里底部条件长期成立而误触
                val maxValue = scrollState.maxValue
                val bottomZoneStart = maxValue - bottomZonePx
                if (maxValue > 2 * bottomZonePx && bottomZoneStart > topZonePx &&
                    valueBeforeScroll < bottomZoneStart && current >= bottomZoneStart
                ) {
                    haptics.tick()
                }
                return Offset.Zero
            }
        }
    }
    return this.nestedScroll(connection)
}

@Composable
fun LinenCollapsingTopBar(
    title: String,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    suppressTitle: Boolean = false,
    onBoundsChanged: ((Rect) -> Unit)? = null,
    onCoordinatesChanged: ((LayoutCoordinates) -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentOnBoundsChanged by rememberUpdatedState(onBoundsChanged)
    val currentOnCoordinatesChanged by rememberUpdatedState(onCoordinatesChanged)
    val titleToastAlphaState = animateFloatAsState(
        targetValue = if (suppressTitle) 0f else 1f,
        animationSpec = if (reducedMotion) {
            snap()
        } else if (suppressTitle) {
            CadenceMotion.Effects.exitSpec(
                preset = effectiveSpeed,
                spatial = CadenceMotion.Spatial.Compact,
                ratio = 0.36f,
            )
        } else {
            CadenceMotion.Effects.enterSpec(
                preset = effectiveSpeed,
                spatial = CadenceMotion.Spatial.Compact,
                ratio = 0.42f,
                delayMillis = 55,
            )
        },
        label = "topBarTitleToastAlpha",
    )
    val titleToastScaleState = animateFloatAsState(
        targetValue = if (suppressTitle && !motionOff) 0.96f else 1f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.spatialSpec(CadenceMotion.Spatial.Compact, effectiveSpeed)
        },
        label = "topBarTitleToastScale",
    )
    val titleToastOffsetPxState = animateFloatAsState(
        targetValue = if (suppressTitle && !motionOff) with(density) { (-4).dp.toPx() } else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.pixelSpec(CadenceMotion.Spatial.Compact, effectiveSpeed)
        },
        label = "topBarTitleToastOffsetY",
    )
    val topBarSurfaceColor = colors.paper
    val collapsePx = with(density) { HEADER_COLLAPSE_DISTANCE.toPx() }
    val expandedTopPx = with(density) { 16.dp.toPx() }
    val collapsedTopPx = with(density) { 10.5.dp.toPx() }

    LaunchedEffect(scrollState, collapsePx, motionOff, effectiveSpeed, haptics) {
        snapshotFlow { scrollState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { inProgress ->
                if (!inProgress && !motionOff && scrollState.maxValue >= collapsePx) {
                    val fraction = scrollState.value / collapsePx
                    if (fraction in HEADER_SNAP_LOWER_FRACTION..HEADER_SNAP_UPPER_FRACTION) {
                        val target = if (fraction >= 0.5f) collapsePx.roundToInt() else 0
                        try {
                            scrollState.animateScrollTo(
                                value = target,
                                animationSpec = CadenceMotion.spatialSpec(
                                    token = CadenceMotion.Spatial.Compact,
                                    preset = effectiveSpeed,
                                ),
                            )
                        } catch (e: CancellationException) {
                            // 用户触摸打断吸附时，mutate 以 CancellationException 子类结束
                            // （本版本的 MutationInterruptedException 是 internal，不能直接引用）。
                            // ensureActive 区分两种情况：真实协程取消 → 重新抛出让 LaunchedEffect
                            // 正常终止；仅被打断 → 吞掉并继续监听，下一次手势仍可吸附。
                            currentCoroutineContext().ensureActive()
                            return@collect
                        }
                        // 回弹落回顶部才算「滑到顶」；吸到折叠位不给触感
                        if (target == 0) {
                            haptics.tick()
                        }
                    }
                }
            }
    }

    val compactReached by remember(scrollState, collapsePx) {
        derivedStateOf { scrollState.value >= collapsePx }
    }
    val reducedCompactAlphaState = animateFloatAsState(
        targetValue = if (compactReached) 1f else 0f,
        animationSpec = tween(durationMillis = CadenceMotion.REDUCED_MOTION_FADE_MS),
        label = "reducedHeaderAlpha",
    )
    val showBackdrop by remember(scrollState, collapsePx, reducedMotion) {
        derivedStateOf {
            if (reducedMotion) {
                compactReached || reducedCompactAlphaState.value > 0.01f
            } else {
                scrollState.value > collapsePx * 0.14f
            }
        }
    }
    val canTapToTop by remember(scrollState, collapsePx, reducedMotion) {
        derivedStateOf {
            if (reducedMotion) {
                scrollState.value >= collapsePx
            } else {
                scrollState.value >= collapsePx * 0.45f
            }
        }
    }
    val onBarClick: () -> Unit = remember(haptics, scope, motionOff, effectiveSpeed, scrollState) {
        {
            haptics.tick()
            scope.launch {
                if (motionOff) {
                    scrollState.scrollTo(0)
                } else {
                    scrollState.animateScrollTo(
                        value = 0,
                        animationSpec = CadenceMotion.spatialSpec(
                            token = CadenceMotion.Spatial.Surface,
                            preset = effectiveSpeed,
                        ),
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                // 只读上报坐标引用与 bounds；是否写入视口由调用方按静止态冻结门控决定
                if (coords.isAttached) {
                    currentOnCoordinatesChanged?.invoke(coords)
                    currentOnBoundsChanged?.invoke(coords.boundsInRoot())
                }
            },
    ) {
        if (showBackdrop) {
            val topHairlineColor = colors.hairline
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val currentAlpha = if (reducedMotion) {
                            reducedCompactAlphaState.value
                        } else {
                            val p = (scrollState.value / collapsePx).coerceIn(0f, 1f)
                            ((p - 0.14f) / 0.86f).coerceIn(0f, 1f)
                        }
                        if (currentAlpha > 0.005f) {
                            drawRect(topBarSurfaceColor.copy(alpha = topBarSurfaceColor.alpha * currentAlpha))
                            val hairlineHeight = LinenCobaltStroke.hairline.toPx()
                            drawRect(
                                color = topHairlineColor.copy(alpha = topHairlineColor.alpha * currentAlpha),
                                topLeft = Offset(0f, size.height - hairlineHeight),
                                size = Size(size.width, hairlineHeight),
                            )
                        }
                    }
                    .statusBarsPadding()
                    .height(TOP_BAR_BACKDROP_HEIGHT),
            )
            if (canTapToTop) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(TOP_BAR_BACKDROP_HEIGHT)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onBarClick,
                        ),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = LinenCobaltSpacing.margin),
            ) {
                if (reducedMotion) {
                    if (!compactReached) {
                        Text(
                            text = title,
                            color = colors.ink,
                            style = LinenCobaltTypography.largeTitle,
                            maxLines = 1,
                            modifier = Modifier.graphicsLayer {
                                translationY = expandedTopPx - scrollState.value.toFloat()
                                alpha = titleToastAlphaState.value
                            },
                        )
                    }
                    if (showBackdrop) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(COLLAPSED_BAR_HEIGHT)
                                .graphicsLayer {
                                    alpha = reducedCompactAlphaState.value * titleToastAlphaState.value
                                },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = title,
                                color = colors.ink,
                                style = LinenCobaltTypography.largeTitle.copy(
                                    fontSize = 19.sp,
                                    lineHeight = 23.sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    Text(
                        text = title,
                        color = colors.ink,
                        style = LinenCobaltTypography.largeTitle,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            val p = (scrollState.value / collapsePx).coerceIn(0f, 1f)
                            val titleScale = lerp(1f, 19f / 29f, p)
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = titleScale * titleToastScaleState.value
                            scaleY = titleScale * titleToastScaleState.value
                            translationY = lerp(expandedTopPx, collapsedTopPx, p) + titleToastOffsetPxState.value
                            alpha = titleToastAlphaState.value
                        },
                    )
                }
            }
        }
    }
}

/**
 * 统一二级页顶栏：返回/自定义导航图标 + 标题/副标题 + 右侧操作区；
 * 背景固定 paper，底部 hairline 由 [showDivider] 驱动平滑淡入淡出（160ms / 110ms）。
 */
@Composable
fun LinenSecondaryTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    showDivider: Boolean = false,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val dividerAlpha by animateFloatAsState(
        targetValue = if (showDivider) 1f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else if (showDivider) {
            tween(durationMillis = 160)
        } else {
            tween(durationMillis = 110)
        },
        label = "secondaryTopBarDivider",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(4f)
            .drawBehind {
                drawRect(colors.paper)
                if (dividerAlpha > 0.005f) {
                    val lineH = LinenCobaltStroke.hairline.toPx()
                    drawRect(
                        color = colors.hairline.copy(alpha = colors.hairline.alpha * dividerAlpha),
                        topLeft = Offset(0f, size.height - lineH),
                        size = Size(size.width, lineH),
                    )
                }
            }
            .statusBarsPadding()
            .padding(horizontal = LinenCobaltSpacing.margin, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navigationIcon != null) {
            navigationIcon()
        } else {
            LinenBackButton(onClick = onBack)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.ink,
                style = LinenCobaltTypography.sectionHead,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = colors.secondary,
                    style = LinenCobaltTypography.rowSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (actions != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

@Composable
fun LinenRuledSectionHead(
    title: String,
    modifier: Modifier = Modifier,
    leadingBadge: (@Composable () -> Unit)? = null,
    countText: String? = null,
    urgentPill: Boolean = false,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = colors.tertiary,
                style = LinenCobaltTypography.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 2.dp),
            )
            if (leadingBadge != null) {
                Spacer(Modifier.width(8.dp))
                leadingBadge()
            }
            Spacer(Modifier.weight(1f))
            if (countText != null) {
                LinenPill(
                    text = countText,
                    tone = if (urgentPill) LinenPillTone.COBALT else LinenPillTone.NEUTRAL,
                )
            }
            if (trailingContent != null) {
                if (countText != null) {
                    Spacer(Modifier.width(8.dp))
                }
                trailingContent()
            }
        }
        Spacer(Modifier.height(LinenCobaltSpacing.headToCard))
    }
}

@Composable
fun LinenFormCaption(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    Text(
        text = text,
        color = colors.tertiary,
        style = LinenCobaltTypography.caption,
        modifier = modifier.padding(start = 2.dp, bottom = 8.dp),
    )
}

@Composable
fun LinenGroupedCard(
    modifier: Modifier = Modifier,
    clipContent: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .linenBentoCardSurface(
                shape = LinenCobaltRadius.CardShape,
                elevation = 14.dp,
                clipContent = clipContent,
            ),
        content = content,
    )
}

@Deprecated("连体卡片已采用无横线留白体系")
@Composable
fun LinenInsetDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = LinenCobaltSpacing.insetDividerStart,
) {
    val dividerColor = LocalLinenColors.current.cardDivider
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(LinenCobaltStroke.hairline)
            .drawBehind {
                val startX = startIndent.toPx()
                val width = (size.width - startX).coerceAtLeast(0f)
                if (width > 0f) {
                    drawRect(
                        color = dividerColor,
                        topLeft = Offset(startX, 0f),
                        size = Size(width, size.height),
                    )
                }
            },
    )
}

@Deprecated("连体卡片已采用无横线留白体系")
@Composable
fun LinenFullDivider(modifier: Modifier = Modifier) {
    val dividerColor = LocalLinenColors.current.cardDivider
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(LinenCobaltStroke.hairline)
            .drawBehind { drawRect(dividerColor) },
    )
}

/**
 * 触感按压缩放：读取仅发生在 graphicsLayer 绘制阶段，零重组零重排。
 * 减弱动态效果时保持 1f 不缩放。
 */
@Composable
fun Modifier.linenPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.985f,
    enabled: Boolean = true,
    suppressPressed: Boolean = false,
    externalPressed: Boolean = false,
): Modifier {
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    if (!enabled || reducedMotion) return this
    val registry = app.cadence.android.ui.motion.LocalMotionAnchorRegistry.current
    val pressDownSpring = remember(effectiveSpeed) {
        CadenceMotion.interactivePressDown(effectiveSpeed)
    }
    val releaseSpring = remember(effectiveSpeed) {
        CadenceMotion.interactiveRelease(effectiveSpeed)
    }
    val reboundSpring = remember(effectiveSpeed) {
        CadenceMotion.menuAnchorRebound(effectiveSpeed)
    }
    val isPressed by interactionSource.collectIsPressedAsState()
    val visuallyPressed = (isPressed || externalPressed) && !suppressPressed
    val scaleState = animateFloatAsState(
        targetValue = if (visuallyPressed) pressedScale else 1f,
        animationSpec = when {
            visuallyPressed -> pressDownSpring
            suppressPressed -> reboundSpring
            else -> releaseSpring
        },
        label = "linenPressScale",
    )
    return this.graphicsLayer {
        // 抓拍源快照当帧禁用按压缩放，防止把按压缩小的内容录入离屏层
        val s = if (registry?.isCapturingSource == true) 1f else scaleState.value
        scaleX = s
        scaleY = s
    }
}

private val PressHighlightShape = ContinuousRoundedCornerShape(18.dp)
private val PressHighlightInsetHorizontal = 6.dp
private val PressHighlightInsetVertical = 2.dp

private class PressHighlightOutlineCache {
    private var cachedShape: Shape? = null
    private var cachedSize: Size = Size.Zero
    private var cachedLayoutDirection: LayoutDirection = LayoutDirection.Ltr
    private var cachedDensity: Float = 0f
    private var cachedOutline: Outline? = null

    fun resolve(
        shape: Shape,
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val existing = cachedOutline
        if (
            existing != null &&
            cachedShape == shape &&
            cachedSize == size &&
            cachedLayoutDirection == layoutDirection &&
            cachedDensity == density.density
        ) {
            return existing
        }
        val created = shape.createOutline(size, layoutDirection, density)
        cachedShape = shape
        cachedSize = size
        cachedLayoutDirection = layoutDirection
        cachedDensity = density.density
        cachedOutline = created
        return created
    }
}

private fun DrawScope.drawInsetPressHighlight(
    color: Color,
    alpha: Float,
    cache: PressHighlightOutlineCache,
) {
    if (alpha <= 0.001f) return
    val insetH = PressHighlightInsetHorizontal.toPx()
    val insetV = PressHighlightInsetVertical.toPx()
    val width = size.width - insetH * 2f
    val height = size.height - insetV * 2f
    if (width <= 0.5f || height <= 0.5f) return
    val outline = cache.resolve(
        shape = PressHighlightShape,
        size = Size(width, height),
        layoutDirection = layoutDirection,
        density = Density(density, fontScale),
    )
    withTransform({ translate(insetH, insetV) }) {
        drawOutline(outline = outline, color = color.copy(alpha = alpha))
    }
}

/**
 * 轻量按压反馈：在 drawBehind 绘制内缩 6dp/2dp 的 18dp 连续圆角同心高亮。
 */
@Composable
fun Modifier.linenPressHighlight(
    interactionSource: InteractionSource,
    color: Color = LocalLinenColors.current.bgPressed,
    maxAlpha: Float = 0.85f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val registry = LocalMotionAnchorRegistry.current
    val outlineCache = remember { PressHighlightOutlineCache() }
    val alphaState = animateFloatAsState(
        targetValue = if (isPressed) maxAlpha else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 50 else 140),
        label = "linenPressHighlight",
    )
    return this.drawBehind {
        // 抓拍源快照及转场期间绝不把按压灰层绘入记录层/可见尾帧
        if (registry?.isCapturingSource == true || registry?.isRecordingSourceContent == true) {
            return@drawBehind
        }
        drawInsetPressHighlight(
            color = color,
            alpha = alphaState.value,
            cache = outlineCache,
        )
    }
}

enum class LinenPillTone {
    NEUTRAL,
    COBALT,
    SUCCESS,
    DANGER,
}

@Composable
fun LinenPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: LinenPillTone = LinenPillTone.NEUTRAL,
    containerColor: Color? = null,
    borderColor: Color? = null,
    contentColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val (toneBg, toneBorder, toneFg) = when (tone) {
        LinenPillTone.DANGER -> Triple(colors.dangerSoft, colors.dangerBorder, colors.danger)
        LinenPillTone.SUCCESS -> Triple(colors.successSoft, colors.successBorder, colors.success)
        LinenPillTone.COBALT -> Triple(colors.cobaltSoft, colors.cobaltRest, colors.cobalt)
        LinenPillTone.NEUTRAL -> Triple(
            colors.well,
            Color.Transparent,
            colors.secondary,
        )
    }
    // 允许调用方按「所在表面」而非 App 全局明暗主题覆盖配色（如桌面壁纸预览上的切换钮）
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = reducedMotion
    val pillColorSpec = if (reducedMotion) {
        snap<Color>()
    } else {
        CadenceMotion.Effects.colorSpec(
            preset = effectiveSpeed,
            spatial = CadenceMotion.Spatial.Micro,
            ratio = 0.45f,
        )
    }
    val targetBg = containerColor ?: toneBg
    val targetBorder = borderColor ?: toneBorder
    val targetFg = contentColor ?: toneFg
    val bgState = animateColorAsState(
        targetValue = targetBg,
        animationSpec = pillColorSpec,
        label = "linenPillBg",
    )
    val borderState = animateColorAsState(
        targetValue = targetBorder,
        animationSpec = pillColorSpec,
        label = "linenPillBorder",
    )
    val fg by animateColorAsState(
        targetValue = targetFg,
        animationSpec = pillColorSpec,
        label = "linenPillFg",
    )

    if (onClick != null) {
        JellyInteractive(
            spec = JellyTouchSpec.CardAction,
            shape = CircleShape,
            luminousOverlayColor = Color.Transparent,
            luminousRimColor = Color.Transparent,
            onClick = onClick,
            modifier = modifier,
            surfaceModifier = Modifier
                .clip(CircleShape)
                .drawBehind { drawRect(bgState.value) }
                .border(LinenCobaltStroke.hairline, borderState.value, CircleShape),
            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
            hapticOnPress = false,
            hapticOnClick = false,
        ) {
            LinenPillAnimatedText(
                text = text,
                color = fg,
                motionOff = motionOff,
                effectiveSpeed = effectiveSpeed,
            )
        }
    } else {
        Box(
            modifier = modifier
                .clip(LinenCobaltRadius.BadgeShape)
                .drawBehind { drawRect(bgState.value) }
                .border(LinenCobaltStroke.hairline, borderState.value, LinenCobaltRadius.BadgeShape)
                .padding(horizontal = 9.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            LinenPillAnimatedText(
                text = text,
                color = fg,
                motionOff = motionOff,
                effectiveSpeed = effectiveSpeed,
            )
        }
    }
}

@Composable
private fun LinenPillAnimatedText(
    text: String,
    color: Color,
    motionOff: Boolean,
    effectiveSpeed: MotionSpeedPreset,
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            if (motionOff) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val slideSpec = CadenceMotion.spatialSpecIntOffset(
                    CadenceMotion.Spatial.Micro,
                    effectiveSpeed,
                )
                (fadeIn(
                    CadenceMotion.Effects.enterSpec(
                        preset = effectiveSpeed,
                        spatial = CadenceMotion.Spatial.Micro,
                        ratio = 0.45f,
                    ),
                ) + slideInVertically(slideSpec) { it / 3 }) togetherWith
                    (fadeOut(
                        CadenceMotion.Effects.exitSpec(
                            preset = effectiveSpeed,
                            spatial = CadenceMotion.Spatial.Micro,
                            ratio = 0.36f,
                        ),
                    ) + slideOutVertically(slideSpec) { -it / 3 })
            }
        },
        label = "linenPillText",
    ) { value ->
        Text(
            text = value,
            color = color,
            style = LinenCobaltTypography.countPill.copy(fontSize = 11.5.sp),
            maxLines = 1,
        )
    }
}

enum class LinenStatusBadgeTone {
    /** 当前/激活身份：无框、单钴蓝圆点 + 钴蓝文字 */
    ACTIVE,
    /** 真正的成功完成态：无边框柔绿软底胶囊，仅保留柔底 + 绿色文字 */
    SUCCESS,
    /** 中性计数/待处理：无框纯次级文字 */
    NEUTRAL,
}

@Composable
fun LinenStatusBadge(
    text: String,
    tone: LinenStatusBadgeTone = LinenStatusBadgeTone.NEUTRAL,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = reducedMotion
    val badgeColorSpec = if (reducedMotion) {
        snap<Color>()
    } else {
        CadenceMotion.Effects.colorSpec(
            preset = effectiveSpeed,
            spatial = CadenceMotion.Spatial.Micro,
            ratio = 0.45f,
        )
    }
    val targetBg = when (tone) {
        LinenStatusBadgeTone.ACTIVE, LinenStatusBadgeTone.NEUTRAL -> Color.Transparent
        LinenStatusBadgeTone.SUCCESS -> colors.successSoft
    }
    val targetFg = when (tone) {
        LinenStatusBadgeTone.ACTIVE -> colors.cobalt
        LinenStatusBadgeTone.SUCCESS -> colors.success
        LinenStatusBadgeTone.NEUTRAL -> colors.secondary
    }
    val bgState = animateColorAsState(
        targetValue = targetBg,
        animationSpec = badgeColorSpec,
        label = "statusBadgeBg",
    )
    val fg by animateColorAsState(
        targetValue = targetFg,
        animationSpec = badgeColorSpec,
        label = "statusBadgeFg",
    )

    Row(
        modifier = modifier
            .clip(LinenCobaltRadius.BadgeShape)
            .drawBehind {
                val bg = bgState.value
                if (bg.alpha > 0.001f) {
                    drawRect(bg)
                }
            }
            .then(
                if (tone == LinenStatusBadgeTone.SUCCESS) {
                    Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                } else {
                    Modifier.padding(vertical = 2.dp)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tone == LinenStatusBadgeTone.ACTIVE) {
            Box(
                modifier = Modifier
                    .size(4.5.dp)
                    .background(fg, CircleShape),
            )
            Spacer(Modifier.width(5.dp))
        }
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                if (motionOff) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(
                        CadenceMotion.Effects.enterSpec(
                            preset = effectiveSpeed,
                            spatial = CadenceMotion.Spatial.Micro,
                            ratio = 0.45f,
                        ),
                    ) togetherWith fadeOut(
                        CadenceMotion.Effects.exitSpec(
                            preset = effectiveSpeed,
                            spatial = CadenceMotion.Spatial.Micro,
                            ratio = 0.35f,
                        ),
                    )
                }
            },
            label = "statusBadgeText",
        ) { labelText ->
            Text(
                text = labelText,
                color = fg,
                style = LinenCobaltTypography.countPill.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = if (tone == LinenStatusBadgeTone.ACTIVE) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Medium
                    },
                ),
                maxLines = 1,
            )
        }
    }
}

/**
 * 列表行极浅克制按压高亮 Indication：
 * - 替代偏暗的默认 Material Ripple 灰块，浅色采用 `Black 4%`、深色采用 `White 6%`；
 * - 严格遵循外层卡片圆角裁切，且在松手触发页面展开瞬间立即归零释放，杜绝落位时残留灰色矩形。
 */
private data class LinenRowPressIndication(
    private val tintColor: Color,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        LinenRowPressNode(interactionSource, tintColor)
}

private class LinenRowPressNode(
    private val interactionSource: InteractionSource,
    private val tintColor: Color,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private val maxAlpha = 0.85f
    private val outlineCache = PressHighlightOutlineCache()
    private var alphaAnim: Animatable<Float, AnimationVector1D>? = null
    private var animJob: Job? = null
    private var currentAlpha = 0f

    override fun onAttach() {
        coroutineScope.launch {
            var pressCount = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        pressCount++
                        val anim = alphaAnim ?: Animatable(0f).also { alphaAnim = it }
                        animJob?.cancel()
                        animJob = coroutineScope.launch {
                            anim.animateTo(maxAlpha, tween(45)) {
                                currentAlpha = value
                                invalidateDraw()
                            }
                        }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        pressCount = (pressCount - 1).coerceAtLeast(0)
                        if (pressCount == 0) {
                            animJob?.cancel()
                            currentAlpha = 0f
                            alphaAnim?.snapTo(0f)
                            invalidateDraw()
                        }
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val registry = currentValueOf(LocalMotionAnchorRegistry)
        // 抓拍源快照的帧强制清空按压灰层，避免灰色 state layer 被烤进 sourceLayer 后在返程末段闪灰
        if (registry?.isCapturingSource == true || registry?.isRecordingSourceContent == true) {
            currentAlpha = 0f
            drawContent()
            return
        }
        drawInsetPressHighlight(
            color = tintColor,
            alpha = currentAlpha,
            cache = outlineCache,
        )
        drawContent()
    }
}

@Composable
fun LinenListRow(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingText: String? = null,
    trailingMono: Boolean = false,
    trailingStatusColor: Color? = null,
    trailingDotColor: Color? = null,
    showChevron: Boolean = true,
    isExternalLink: Boolean = false,
    minHeight: Dp = LinenCobaltSpacing.rowHeight,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val rowPressIndication = remember(colors.bgPressed) { LinenRowPressIndication(colors.bgPressed) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = minHeight)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = rowPressIndication,
                        role = Role.Button,
                    ) {
                        // 可点击行统一在组件内给轻触感
                        haptics.tick()
                        onClick()
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null || icon != null) {
            Box(
                modifier = Modifier.size(LinenCobaltSpacing.iconSlot),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    leadingIcon != null -> leadingIcon()
                    icon != null -> Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(LinenCobaltSpacing.iconTextGap))
        }
        Text(
            text = label,
            color = colors.ink,
            style = LinenCobaltTypography.rowLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailingText != null) {
            Spacer(Modifier.width(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trailingDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(trailingDotColor, CircleShape),
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = trailingText,
                    color = trailingStatusColor ?: colors.tertiary,
                    style = if (trailingMono) {
                        LinenCobaltTypography.mono.copy(fontSize = 13.sp)
                    } else {
                        LinenCobaltTypography.rowSub.copy(
                            fontSize = 13.sp,
                            fontWeight = if (trailingStatusColor != null) FontWeight.Medium else FontWeight.Normal,
                        )
                    },
                    maxLines = 1,
                )
            }
        }
        if (isExternalLink) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = colors.tertiary,
                modifier = Modifier.size(15.dp),
            )
        } else if (showChevron) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = CadenceLineIcons.ChevronRight,
                contentDescription = null,
                tint = colors.tertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Suppress("DEPRECATION")
@Composable
fun LinenExpandableRow(
    label: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingText: String? = null,
    trailingMono: Boolean = false,
    trailingPillText: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = reducedMotion
    val expandColorSpec = if (reducedMotion) {
        snap<Color>()
    } else {
        CadenceMotion.Effects.colorSpec(
            preset = effectiveSpeed,
            spatial = CadenceMotion.Spatial.Surface,
            ratio = 0.42f,
        )
    }
    val rotationState = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.angleSpec(
                token = if (expanded) CadenceMotion.Spatial.Surface else CadenceMotion.Spatial.ContainerExit,
                preset = effectiveSpeed,
            )
        },
        label = "expandChevron",
    )
    val capsuleBgState = animateColorAsState(
        targetValue = if (expanded) colors.cobaltSoft else colors.well,
        animationSpec = expandColorSpec,
        label = "expandPillBg",
    )
    val capsuleFg by animateColorAsState(
        targetValue = if (expanded) colors.cobalt else colors.text,
        animationSpec = expandColorSpec,
        label = "expandPillFg",
    )
    val arrowTint by animateColorAsState(
        targetValue = if (expanded) colors.cobalt else colors.secondary,
        animationSpec = expandColorSpec,
        label = "expandArrowTint",
    )
    val leadingTint by animateColorAsState(
        targetValue = if (expanded) colors.cobalt else colors.secondary,
        animationSpec = expandColorSpec,
        label = "expandLeadingTint",
    )
    val rowInteraction = remember { MutableInteractionSource() }
    val capsuleValue = trailingPillText ?: trailingText

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .linenPressHighlight(rowInteraction)
                .clickable(
                    interactionSource = rowInteraction,
                    indication = null,
                    role = Role.Button,
                ) {
                    haptics.tick()
                    onToggle()
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(LinenCobaltSpacing.iconSlot),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    leadingIcon != null -> leadingIcon()
                    icon != null -> Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = leadingTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(LinenCobaltSpacing.iconTextGap))
            Text(
                text = label,
                color = colors.ink,
                style = LinenCobaltTypography.rowLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier
                    .linenPressScale(rowInteraction, pressedScale = 0.985f)
                    .clip(LinenCobaltRadius.BadgeShape)
                    .drawBehind { drawRect(capsuleBgState.value) }
                    .padding(
                        start = if (capsuleValue != null) 8.dp else 6.dp,
                        end = 6.dp,
                        top = 4.dp,
                        bottom = 4.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (capsuleValue != null) {
                    AnimatedContent(
                        targetState = capsuleValue,
                        transitionSpec = {
                            if (motionOff) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                val slideSpec = CadenceMotion.spatialSpecIntOffset(
                                    CadenceMotion.Spatial.Micro,
                                    effectiveSpeed,
                                )
                                (fadeIn(
                                    CadenceMotion.Effects.enterSpec(
                                        preset = effectiveSpeed,
                                        spatial = CadenceMotion.Spatial.Micro,
                                        ratio = 0.45f,
                                    ),
                                ) + slideInVertically(slideSpec) { it / 4 }) togetherWith
                                    (fadeOut(
                                        CadenceMotion.Effects.exitSpec(
                                            preset = effectiveSpeed,
                                            spatial = CadenceMotion.Spatial.Micro,
                                            ratio = 0.36f,
                                        ),
                                    ) + slideOutVertically(slideSpec) { -it / 4 })
                            }
                        },
                        label = "expandCapsuleValue",
                    ) { textValue ->
                        Text(
                            text = textValue,
                            color = capsuleFg,
                            style = if (trailingMono) {
                                LinenCobaltTypography.mono.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            } else {
                                LinenCobaltTypography.rowSub.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            },
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(3.dp))
                }
                Icon(
                    imageVector = CadenceLineIcons.ChevronDown,
                    contentDescription = null,
                    tint = arrowTint,
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer { rotationZ = rotationState.value },
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (motionOff) {
                EnterTransition.None
            } else {
                expandVertically(
                    CadenceMotion.spatialSpecIntSize(CadenceMotion.Spatial.Surface, effectiveSpeed),
                ) + fadeIn(
                    CadenceMotion.Effects.enterSpec(
                        preset = effectiveSpeed,
                        spatial = CadenceMotion.Spatial.Surface,
                        ratio = 0.42f,
                        delayMillis = 60,
                    ),
                )
            },
            exit = if (motionOff) {
                ExitTransition.None
            } else {
                fadeOut(
                    CadenceMotion.Effects.exitSpec(
                        preset = effectiveSpeed,
                        spatial = CadenceMotion.Spatial.ContainerExit,
                        ratio = 0.35f,
                    ),
                ) + shrinkVertically(
                    CadenceMotion.spatialSpecIntSize(CadenceMotion.Spatial.ContainerExit, effectiveSpeed),
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.drawer),
            ) {
                LinenFullDivider()
                content()
            }
        }
    }
}

@Composable
fun LinenStaggeredItem(
    visible: Boolean,
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = reducedMotion
    val density = LocalDensity.current
    val enterOffsetPx = with(density) { 8.dp.toPx() }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else if (visible) {
            CadenceMotion.Effects.enterSpec(
                preset = effectiveSpeed,
                spatial = CadenceMotion.Spatial.Micro,
                ratio = 0.45f,
                delayMillis = 90 + index * CadenceMotion.STAGGER_STEP_MS,
            )
        } else {
            CadenceMotion.Effects.exitSpec(
                preset = effectiveSpeed,
                spatial = CadenceMotion.Spatial.Micro,
                ratio = 0.35f,
            )
        },
        label = "staggerAlpha$index",
    )
    val translationY by animateFloatAsState(
        targetValue = if (visible || motionOff) 0f else enterOffsetPx,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.pixelSpec(CadenceMotion.Spatial.Micro, effectiveSpeed)
        },
        label = "staggerOffset$index",
    )

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            this.translationY = translationY
        },
    ) {
        content()
    }
}

@Composable
fun LinenSwitchRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = LinenCobaltSpacing.rowHeight,
    hapticOnToggle: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = minHeight)
            .linenPressHighlight(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
            ) {
                if (hapticOnToggle) {
                    haptics.click()
                }
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(LinenCobaltSpacing.iconSlot),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(LinenCobaltSpacing.iconTextGap))
        Text(
            text = label,
            color = colors.ink,
            style = LinenCobaltTypography.rowLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        LinenCompactSwitch(
            checked = checked,
            isPressed = isPressed,
        )
    }
}

@Composable
private fun LinenCompactSwitch(
    checked: Boolean,
    isPressed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionEnabled = !reducedMotion
    val thumbSpec = remember(effectiveSpeed, reducedMotion) {
        if (reducedMotion) {
            snap<Float>()
        } else {
            CadenceMotion.spatialSpec(CadenceMotion.Spatial.Micro, effectiveSpeed)
        }
    }

    val thumbOffsetState = animateFloatAsState(
        targetValue = if (checked) 18f else 0f,
        animationSpec = thumbSpec,
        label = "switchThumbX",
    )
    val thumbStretchState = animateFloatAsState(
        targetValue = if (isPressed && motionEnabled) 2.5f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else if (isPressed) {
            CadenceMotion.interactivePressDownSpec(effectiveSpeed)
        } else {
            CadenceMotion.interactiveReleaseSpec(effectiveSpeed)
        },
        label = "switchThumbStretch",
    )
    val checkedProgressState = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.Effects.enterSpec(
                preset = effectiveSpeed,
                spatial = CadenceMotion.Spatial.Micro,
                ratio = 0.48f,
            )
        },
        label = "switchCheckedProgress",
    )
    val thumbColorState = animateColorAsState(
        targetValue = if (checked) colors.switchOnThumb else colors.switchOffThumb,
        animationSpec = if (reducedMotion) {
            snap<Color>()
        } else {
            CadenceMotion.Effects.colorSpec(
                preset = effectiveSpeed,
                spatial = CadenceMotion.Spatial.Micro,
                ratio = 0.48f,
            )
        },
        label = "switchThumbColor",
    )
    val onTrackColor = colors.switchOnTrack
    val offTrackColor = colors.switchOffTrack

    Spacer(
        modifier = modifier
            .size(width = 42.dp, height = 24.dp)
            .drawBehind {
                val trackRadius = size.height / 2f
                val progress = checkedProgressState.value.coerceIn(0f, 1f)
                val trackColor = lerpColor(offTrackColor, onTrackColor, progress)
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(trackRadius, trackRadius),
                )

                val padPx = 3.dp.toPx()
                val thumbDiameter = 18.dp.toPx()
                val thumbRadius = thumbDiameter / 2f
                val maxTravelPx = 18.dp.toPx()
                val offsetPx = thumbOffsetState.value.dp.toPx().coerceIn(0f, maxTravelPx)
                val stretchPx = thumbStretchState.value.dp.toPx()
                val travelRatio = (offsetPx / maxTravelPx).coerceIn(0f, 1f)
                val thumbLeft = (padPx + offsetPx - stretchPx * travelRatio)
                    .coerceIn(padPx, size.width - padPx - thumbDiameter - stretchPx)
                val thumbWidth = thumbDiameter + stretchPx
                val thumbTop = (size.height - thumbDiameter) / 2f

                // 浅色滑块补极轻冷调微影；深色零阴影纯光滑块
                if (!colors.isDark) {
                    drawRoundRect(
                        color = colors.shadowTint.copy(alpha = 0.08f),
                        topLeft = Offset(thumbLeft, thumbTop + 0.8.dp.toPx()),
                        size = Size(thumbWidth, thumbDiameter),
                        cornerRadius = CornerRadius(thumbRadius, thumbRadius),
                    )
                }
                drawRoundRect(
                    color = thumbColorState.value,
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbWidth, thumbDiameter),
                    cornerRadius = CornerRadius(thumbRadius, thumbRadius),
                )
            },
    )
}

private data class SegmentedSpringSpecs(
    val mainSpring: SpringSpec<Float>,
    val edgeFrontSpring: SpringSpec<Float>,
    val edgeBackSpring: SpringSpec<Float>,
    val pressSpring: SpringSpec<Float>,
)

private fun segmentedSpringSpecs(preset: MotionSpeedPreset): SegmentedSpringSpecs {
    fun spec(damping: Float, stiffness: Float): SpringSpec<Float> = spring(
        dampingRatio = damping,
        stiffness = stiffness,
        visibilityThreshold = CadenceMotion.NORMALIZED_VISIBILITY,
    )
    return when (preset) {
        MotionSpeedPreset.SNAPPY -> SegmentedSpringSpecs(
            mainSpring = spec(0.72f, 560f),
            edgeFrontSpring = spec(0.74f, 700f),
            edgeBackSpring = spec(0.74f, 460f),
            pressSpring = spec(0.70f, 860f),
        )
        MotionSpeedPreset.SMOOTH -> SegmentedSpringSpecs(
            mainSpring = spec(0.68f, 420f),
            edgeFrontSpring = spec(0.70f, 520f),
            edgeBackSpring = spec(0.70f, 340f),
            pressSpring = spec(0.65f, 650f),
        )
        MotionSpeedPreset.ELEGANT -> SegmentedSpringSpecs(
            mainSpring = spec(0.70f, 300f),
            edgeFrontSpring = spec(0.71f, 370f),
            edgeBackSpring = spec(0.71f, 240f),
            pressSpring = spec(0.67f, 460f),
        )
    }
}

private data class SegmentedTextLayouts(
    val medium: TextLayoutResult,
    val semibold: TextLayoutResult,
)

private class SegmentedGestureState(initialTarget: Int) {
    var isGestureActive: Boolean = false
    var lastAnimatedTarget: Int = initialTarget
}

@Composable
fun LinenSegmentedPillRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val count = options.size
    val maxIndex = (count - 1).coerceAtLeast(0)
    val hasValidSelection = selectedIndex in options.indices
    val safeSelectedIndex = selectedIndex.coerceIn(0, maxIndex)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestHaptics by rememberUpdatedState(haptics)
    val springSpecs = remember(effectiveSpeed) { segmentedSpringSpecs(effectiveSpeed) }

    var wasUnselected by remember(count) { mutableStateOf(!hasValidSelection) }
    val gestureState = remember(count) { SegmentedGestureState(safeSelectedIndex) }
    val indicatorProgress = remember(count) { Animatable(safeSelectedIndex.toFloat()) }
    val leftEdge = remember(count) { Animatable(safeSelectedIndex - 0.5f) }
    val rightEdge = remember(count) { Animatable(safeSelectedIndex + 0.5f) }
    val pressScale = remember(count) { Animatable(1f) }
    var isDragging by remember(count) { mutableStateOf(false) }
    var dragProgressValue by remember(count) { mutableFloatStateOf(0f) }
    var dragLeftEdgeValue by remember(count) { mutableFloatStateOf(0f) }
    var dragRightEdgeValue by remember(count) { mutableFloatStateOf(0f) }
    val positionJob = remember(count) { arrayOfNulls<Job>(1) }
    val leftJob = remember(count) { arrayOfNulls<Job>(1) }
    val rightJob = remember(count) { arrayOfNulls<Job>(1) }
    val pressJob = remember(count) { arrayOfNulls<Job>(1) }

    fun cancelMotion() {
        positionJob[0]?.cancel()
        leftJob[0]?.cancel()
        rightJob[0]?.cancel()
    }

    fun settleSelection(
        targetIndex: Int,
        initialVelocitySlots: Float,
        directionHint: Float,
    ) {
        gestureState.lastAnimatedTarget = targetIndex
        cancelMotion()
        if (reducedMotion) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                indicatorProgress.snapTo(targetIndex.toFloat())
                leftEdge.snapTo(targetIndex - 0.5f)
                rightEdge.snapTo(targetIndex + 0.5f)
            }
            return
        }
        val target = targetIndex.toFloat()
        val currentCenter = indicatorProgress.value
        val direction = when {
            directionHint > 0.02f -> 1f
            directionHint < -0.02f -> -1f
            target > currentCenter -> 1f
            target < currentCenter -> -1f
            else -> 1f
        }
        val leftSpring = if (direction > 0f) springSpecs.edgeBackSpring else springSpecs.edgeFrontSpring
        val rightSpring = if (direction > 0f) springSpecs.edgeFrontSpring else springSpecs.edgeBackSpring
        val velocity = initialVelocitySlots.coerceIn(-14f, 14f)
        positionJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            indicatorProgress.animateTo(
                targetValue = target,
                animationSpec = springSpecs.mainSpring,
                initialVelocity = velocity,
            )
        }
        leftJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            leftEdge.animateTo(
                targetValue = target - 0.5f,
                animationSpec = leftSpring,
                initialVelocity = velocity,
            )
        }
        rightJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            rightEdge.animateTo(
                targetValue = target + 0.5f,
                animationSpec = rightSpring,
                initialVelocity = velocity,
            )
        }
    }

    LaunchedEffect(selectedIndex, count, hasValidSelection, reducedMotion, effectiveSpeed) {
        if (hasValidSelection) {
            val target = selectedIndex.toFloat()
            if (wasUnselected) {
                wasUnselected = false
                gestureState.lastAnimatedTarget = selectedIndex
                cancelMotion()
                pressJob[0]?.cancel()
                indicatorProgress.snapTo(target)
                leftEdge.snapTo(target - 0.5f)
                rightEdge.snapTo(target + 0.5f)
                pressScale.snapTo(1f)
            } else if (!gestureState.isGestureActive && gestureState.lastAnimatedTarget != selectedIndex) {
                latestHaptics.segmentTick()
                settleSelection(selectedIndex, 0f, 0f)
            }
        } else {
            wasUnselected = true
        }
    }

    val highlightAlphaState = animateFloatAsState(
        targetValue = if (hasValidSelection) 1f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.Effects.enterSpec(
                preset = effectiveSpeed,
                spatial = CadenceMotion.Spatial.Compact,
                ratio = 0.42f,
            )
        },
        label = "segPillAlpha",
    )

    val trackBrush = if (colors.isDark) {
        SolidColor(colors.recessedTrack)
    } else {
        SolidColor(colors.well)
    }
    val thumbBrush = if (colors.isDark) {
        SolidColor(colors.segmentedThumbBg)
    } else {
        SolidColor(Color.White)
    }
    val thumbBorderBrush = if (colors.isDark) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.08f),
            0.45f to Color.Transparent,
            1f to Color.Transparent,
        )
    } else {
        null
    }
    val selectedFg = colors.ink
    val unselectedFg = colors.secondary
    val textMeasurer = rememberTextMeasurer()
    val typography = LocalLinenTypography.current
    val displayFontFamily = DisplayFontFamily
    val labelFontSize = if (count >= 5) 12.5.sp else 13.sp
    val mediumStyle = remember(labelFontSize, typography, displayFontFamily) {
        typography.rowSub.copy(
            fontFamily = displayFontFamily,
            fontSize = labelFontSize,
            fontWeight = FontWeight.Medium,
        )
    }
    val semiboldStyle = remember(labelFontSize, typography, displayFontFamily) {
        typography.rowSub.copy(
            fontFamily = displayFontFamily,
            fontSize = labelFontSize,
            fontWeight = FontWeight.SemiBold,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(trackBrush, CircleShape)
            .pointerInput(count, isRtl, effectiveSpeed, reducedMotion) {
                if (count <= 1) return@pointerInput
                val touchSlop = viewConfiguration.touchSlop
                val trackPadPx = 3.5.dp.toPx()
                val maxOverscrollPx = 8.dp.toPx()
                val rtlSign = if (isRtl) -1f else 1f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id
                    gestureState.isGestureActive = true
                    val contentWidth = (size.width - trackPadPx * 2f).coerceAtLeast(1f)
                    val slotWidthPx = (contentWidth / count).coerceAtLeast(1f)
                    val maxOverscrollSlots = maxOverscrollPx / slotWidthPx
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    var dragging = false
                    var completedCleanly = false
                    var cancelledByScroll = false
                    var dragStartX = down.position.x
                    var dragStartProgress = indicatorProgress.value.coerceIn(0f, maxIndex.toFloat())
                    var lastVisualProgress = dragStartProgress
                    var lastPreviewIndex = dragStartProgress.roundToInt().coerceIn(0, maxIndex)
                    var dragVelocitySlots = 0f
                    var lastMoveX = down.position.x
                    var lastMoveTime = down.uptimeMillis
                    var lastVisualLeftEdge = dragStartProgress - 0.5f
                    var lastVisualRightEdge = dragStartProgress + 0.5f

                    if (!reducedMotion) {
                        pressJob[0]?.cancel()
                        pressJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            pressScale.animateTo(0.97f, springSpecs.pressSpring)
                        }
                    }
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } > 1) {
                                // 多指参与：立即中止当前单指手势并平滑回弹
                                cancelledByScroll = true
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            if (!change.pressed) {
                                completedCleanly = true
                                if (dragging) change.consume()
                                break
                            }
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (!dragging) {
                                if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                                    // 纵向滚动优先，不抢占列表滚动
                                    cancelledByScroll = true
                                    break
                                }
                                if (abs(dx) > touchSlop && abs(dx) >= abs(dy)) {
                                    dragging = true
                                    dragStartX = change.position.x
                                    dragStartProgress = indicatorProgress.value.coerceIn(0f, maxIndex.toFloat())
                                    lastVisualProgress = dragStartProgress
                                    lastPreviewIndex = dragStartProgress.roundToInt().coerceIn(0, maxIndex)
                                    lastMoveX = change.position.x
                                    lastMoveTime = change.uptimeMillis
                                    dragVelocitySlots = 0f
                                    cancelMotion()
                                    dragProgressValue = dragStartProgress
                                    lastVisualLeftEdge = dragStartProgress - 0.5f
                                    lastVisualRightEdge = dragStartProgress + 0.5f
                                    dragLeftEdgeValue = lastVisualLeftEdge
                                    dragRightEdgeValue = lastVisualRightEdge
                                    isDragging = true
                                    if (!reducedMotion) {
                                        pressJob[0]?.cancel()
                                        pressJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            pressScale.animateTo(1.035f, springSpecs.pressSpring)
                                        }
                                    }
                                    change.consume()
                                }
                            }
                            if (dragging) {
                                change.consume()
                                val dt = (change.uptimeMillis - lastMoveTime).coerceAtLeast(1L)
                                val rawVelocity = ((change.position.x - lastMoveX) * 1000f / dt) /
                                    slotWidthPx * rtlSign
                                dragVelocitySlots += (rawVelocity - dragVelocitySlots) * 0.35f
                                lastMoveX = change.position.x
                                lastMoveTime = change.uptimeMillis

                                val deltaSlots = (change.position.x - dragStartX) / slotWidthPx * rtlSign
                                val rawProgress = dragStartProgress + deltaSlots
                                val maxIndexFloat = maxIndex.toFloat()
                                val clamped = rawProgress.coerceIn(0f, maxIndexFloat)
                                val visualProgress = when {
                                    rawProgress < 0f -> -(maxOverscrollSlots * tanh(-rawProgress / maxOverscrollSlots))
                                    rawProgress > maxIndexFloat -> maxIndexFloat +
                                        maxOverscrollSlots * tanh((rawProgress - maxIndexFloat) / maxOverscrollSlots)
                                    else -> rawProgress
                                }
                                lastVisualProgress = visualProgress

                                val overscrollOffset = visualProgress - clamped
                                val velocityStretch = (abs(dragVelocitySlots) * 0.025f).coerceIn(0f, 0.12f)
                                val overscrollStretch = (abs(overscrollOffset) / maxOverscrollSlots * 0.06f)
                                    .coerceIn(0f, 0.06f)
                                val leftStretch = velocityStretch * 0.5f +
                                    if (overscrollOffset < 0f) overscrollStretch else 0f
                                val rightStretch = velocityStretch * 0.5f +
                                    if (overscrollOffset > 0f) overscrollStretch else 0f
                                // 拖拽期直接写绘制状态，彻底消除每帧 Coroutine 调度开销
                                lastVisualLeftEdge = visualProgress - 0.5f - leftStretch
                                lastVisualRightEdge = visualProgress + 0.5f + rightStretch
                                dragProgressValue = visualProgress
                                dragLeftEdgeValue = lastVisualLeftEdge
                                dragRightEdgeValue = lastVisualRightEdge

                                val previewIndex = visualProgress.roundToInt().coerceIn(0, maxIndex)
                                if (previewIndex != lastPreviewIndex) {
                                    lastPreviewIndex = previewIndex
                                    latestHaptics.segmentTick()
                                }
                            }
                        }
                    } finally {
                        if (dragging) {
                            // 同步落盘到动画源后再退出拖拽态，避免松手首帧回跳
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                indicatorProgress.snapTo(lastVisualProgress)
                                leftEdge.snapTo(lastVisualLeftEdge)
                                rightEdge.snapTo(lastVisualRightEdge)
                            }
                            isDragging = false
                            val vxPx = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                            val normalizedVelocity = (vxPx / slotWidthPx * rtlSign).coerceIn(-14f, 14f)
                            val targetIndex = if (completedCleanly) {
                                val projected = lastVisualProgress + normalizedVelocity * 0.16f
                                projected.roundToInt().coerceIn(0, maxIndex)
                            } else {
                                latestSelectedIndex.coerceIn(0, maxIndex)
                            }
                            if (completedCleanly && targetIndex != lastPreviewIndex) {
                                latestHaptics.segmentTick()
                            }
                            settleSelection(
                                targetIndex = targetIndex,
                                initialVelocitySlots = if (completedCleanly) normalizedVelocity else 0f,
                                directionHint = if (completedCleanly) normalizedVelocity else 0f,
                            )
                            if (completedCleanly && targetIndex != latestSelectedIndex) {
                                latestOnSelect(targetIndex)
                            }
                        } else if (completedCleanly && !cancelledByScroll) {
                            val contentX = down.position.x - trackPadPx
                            val visualIndex = floor(contentX / slotWidthPx).toInt().coerceIn(0, count - 1)
                            val logicalIndex = if (isRtl) count - 1 - visualIndex else visualIndex
                            if (logicalIndex != latestSelectedIndex) {
                                latestHaptics.segmentTick()
                                settleSelection(
                                    targetIndex = logicalIndex,
                                    initialVelocitySlots = 0f,
                                    directionHint = if (logicalIndex > latestSelectedIndex) 1f else -1f,
                                )
                                latestOnSelect(logicalIndex)
                            }
                        }
                        if (!reducedMotion) {
                            pressJob[0]?.cancel()
                            pressJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                pressScale.animateTo(1f, springSpecs.pressSpring)
                            }
                        } else {
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                pressScale.snapTo(1f)
                            }
                        }
                        gestureState.isGestureActive = false
                    }
                }
            },
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val trackPadPx = with(density) { 3.5.dp.toPx() }
        val contentWidthPx = (totalWidthPx - trackPadPx * 2f).coerceAtLeast(1f)
        val slotWidthPx = contentWidthPx / count
        val labelPadPx = with(density) { if (count >= 5) 2.dp.toPx() else 8.dp.toPx() }
        val maxLabelWidth = (slotWidthPx - labelPadPx * 2f).toInt().coerceAtLeast(1)
        val labelLayouts = remember(
            options,
            maxLabelWidth,
            layoutDirection,
            mediumStyle,
            semiboldStyle,
            textMeasurer,
        ) {
            options.map { label ->
                val medium = textMeasurer.measure(
                    text = label,
                    style = mediumStyle,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxLabelWidth),
                    layoutDirection = layoutDirection,
                )
                val semibold = textMeasurer.measure(
                    text = label,
                    style = semiboldStyle,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxLabelWidth),
                    layoutDirection = layoutDirection,
                )
                SegmentedTextLayouts(medium, semibold)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = highlightAlphaState.value
                    val trackPad = 3.5.dp.toPx()
                    val contentW = (size.width - trackPad * 2f).coerceAtLeast(1f)
                    val contentH = (size.height - trackPad * 2f).coerceAtLeast(1f)
                    val slotW = contentW / count
                    val progress = if (isDragging) dragProgressValue else indicatorProgress.value
                    val leftEdgeVisual = if (isDragging) dragLeftEdgeValue else leftEdge.value
                    val rightEdgeVisual = if (isDragging) dragRightEdgeValue else rightEdge.value

                    if (alpha > 0.005f && count > 0) {
                        val widthSlots = (rightEdgeVisual - leftEdgeVisual).coerceIn(0.86f, 1.16f)
                        val stretchExtra = (widthSlots - 1f).coerceAtLeast(0f)
                        val squashY = (1f - stretchExtra * 0.55f).coerceIn(0.93f, 1f)
                        val press = if (reducedMotion) 1f else pressScale.value.coerceIn(0.9f, 1.08f)
                        val maxCenterIndex = (count - 1).toFloat()
                        val visualProgress = if (isRtl) maxCenterIndex - progress else progress
                        val centerX = trackPad + (visualProgress + 0.5f) * slotW
                        val thumbW = (widthSlots * slotW * press).coerceAtLeast(contentH * 0.5f)
                        val thumbH = (contentH * squashY * press).coerceAtMost(size.height)
                        val thumbLeft = centerX - thumbW / 2f
                        val thumbTop = (size.height - thumbH) / 2f
                        val radius = thumbH / 2f
                        val lift = (
                            (press - 1f).coerceAtLeast(0f) * 0.7f + stretchExtra * 0.25f
                            ).coerceIn(0f, 0.35f)

                        // 浅色无框纯白悬浮滑块：极轻冷调弥散投影，抓起/拉伸时略微增强
                        if (!colors.isDark) {
                            val shadowColor = colors.shadowTint
                            drawRoundRect(
                                color = shadowColor.copy(alpha = (0.055f + lift * 0.045f) * alpha),
                                topLeft = Offset(
                                    thumbLeft - 0.5.dp.toPx(),
                                    thumbTop + (1.5.dp + 1.2.dp * lift).toPx(),
                                ),
                                size = Size(thumbW + 1.dp.toPx(), thumbH + 0.5.dp.toPx()),
                                cornerRadius = CornerRadius(radius, radius),
                            )
                            drawRoundRect(
                                color = shadowColor.copy(alpha = (0.03f + lift * 0.025f) * alpha),
                                topLeft = Offset(
                                    thumbLeft - 1.5.dp.toPx(),
                                    thumbTop + (2.5.dp + 1.6.dp * lift).toPx(),
                                ),
                                size = Size(thumbW + 3.dp.toPx(), thumbH + 1.5.dp.toPx()),
                                cornerRadius = CornerRadius(radius + 1.dp.toPx(), radius + 1.dp.toPx()),
                            )
                        }
                        drawRoundRect(
                            brush = thumbBrush,
                            alpha = alpha,
                            topLeft = Offset(thumbLeft, thumbTop),
                            size = Size(thumbW, thumbH),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                        if (thumbBorderBrush != null) {
                            val strokePx = 0.75.dp.toPx()
                            val halfStroke = strokePx / 2f
                            drawRoundRect(
                                brush = thumbBorderBrush,
                                alpha = alpha,
                                topLeft = Offset(thumbLeft + halfStroke, thumbTop + halfStroke),
                                size = Size(
                                    (thumbW - strokePx).coerceAtLeast(0f),
                                    (thumbH - strokePx).coerceAtLeast(0f),
                                ),
                                cornerRadius = CornerRadius(
                                    (radius - halfStroke).coerceAtLeast(0f),
                                    (radius - halfStroke).coerceAtLeast(0f),
                                ),
                                style = Stroke(width = strokePx),
                            )
                        }
                    }

                    // 文字高光与滑块实时同步：按重合度连续混色并交叉过渡字重
                    val textProgress = progress.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
                    for (index in 0 until count) {
                        val layouts = labelLayouts[index]
                        val fraction = (1f - abs(textProgress - index)).coerceIn(0f, 1f)
                        val visualSlot = if (isRtl) count - 1 - index else index
                        val slotLeft = trackPad + visualSlot * slotW
                        val medium = layouts.medium
                        val semibold = layouts.semibold
                        if (fraction <= 0.001f) {
                            drawText(
                                textLayoutResult = medium,
                                color = unselectedFg,
                                topLeft = Offset(
                                    slotLeft + (slotW - medium.size.width) / 2f,
                                    trackPad + (contentH - medium.size.height) / 2f,
                                ),
                            )
                        } else if (fraction >= 0.999f) {
                            drawText(
                                textLayoutResult = semibold,
                                color = selectedFg,
                                topLeft = Offset(
                                    slotLeft + (slotW - semibold.size.width) / 2f,
                                    trackPad + (contentH - semibold.size.height) / 2f,
                                ),
                            )
                        } else {
                            drawText(
                                textLayoutResult = medium,
                                color = unselectedFg,
                                topLeft = Offset(
                                    slotLeft + (slotW - medium.size.width) / 2f,
                                    trackPad + (contentH - medium.size.height) / 2f,
                                ),
                            )
                            drawText(
                                textLayoutResult = semibold,
                                color = selectedFg.copy(alpha = fraction),
                                topLeft = Offset(
                                    slotLeft + (slotW - semibold.size.width) / 2f,
                                    trackPad + (contentH - semibold.size.height) / 2f,
                                ),
                            )
                        }
                    }
                },
        ) {}
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            role = Role.RadioButton
                            selected = index == selectedIndex
                            contentDescription = label
                            onClick(label = label) {
                                if (index != latestSelectedIndex) {
                                    latestHaptics.segmentTick()
                                    latestOnSelect(index)
                                }
                                true
                            }
                        },
                )
            }
        }
    }
}

@Composable
fun LinenFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    idleOnPaper: Boolean = false,
) {
    val colors = LocalLinenColors.current
    val bg = when {
        selected -> colors.cobaltFill
        idleOnPaper -> colors.card
        else -> colors.well
    }
    val fg = if (selected) colors.onCobalt else colors.ink

    Box(
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontFamily = DisplayFontFamily,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            style = LinenCobaltTypography.rowSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


@Immutable
data class LinenTabItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    /** 落定微表情的旋转起始幅度（如设置齿轮传 `32f` → 从 -24° 柔和转回 0°），默认 `0f` 不旋转 */
    val rotateDegreesOnSelect: Float = 0f,
)

/**
 * 悬浮 Tab 栏纯数学计算核（相邻 progress / 跨格 jump 两套进度源，保证每帧总宽恒等、
 * 胶囊像素级对齐、无残字裁切与零漂移拖拽映射）。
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
 * 底部纯画布色渐隐遮罩：上缘柔和渐隐，底栏区域严格不透明，彻底遮挡胶囊下方与左右穿帮。
 */
@Composable
fun LinenBottomDockScrim(
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val scrimBrush = remember(colors.paper) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to colors.paper.copy(alpha = 0f),
                0.30f to colors.paper.copy(alpha = 0.50f),
                0.63f to colors.paper,
                1.00f to colors.paper,
            ),
        )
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
                .background(colors.paper)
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

private val TabBarLabelStyle: TextStyle
    @Composable
    @ReadOnlyComposable
    get() = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
    )

private const val DOCK_MAX_HORIZONTAL_SHIFT_DP = 7f
private const val DOCK_MAX_VERTICAL_FOLLOW_DP = 3.5f
private const val DOCK_VERTICAL_DAMPING_DP = 48f
private const val DOCK_MAX_HORIZONTAL_STRETCH = 0.022f
private const val DOCK_RELEASE_DAMPING = 0.62f
private const val DOCK_RELEASE_BASE_RESPONSE = 0.26f

/**
 * 极简紧凑型悬浮 Tab 栏（液态弹簧 + 双层蒙版反色 + 恒定总宽槽位数学模型）：
 * - 外层为「方案 A：统一悬浮玻璃底托」：顶光实体卵石胶囊（深色暗玻璃微渐变 / 浅色柔白悬浮胶囊 + 柔和投影），
 *   内边距 `4dp`、总高 `60dp`；
 * - 固定几何：`compact = 58dp`、`expanded = 114dp`、内边距 `4dp`；任意 progress 下槽宽总和恒定；
 * - Layer 1 仅绘制未选中线框图标；Layer 2 绘制抬升顶光磨砂胶囊；Layer 3 用同一胶囊路径裁剪实心图标与标签，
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
    val defaultSelectedDp = 114.dp
    val defaultUnselectedDp = 58.dp
    val innerPadDp = if (colors.isDark) 4.dp else 5.dp
    val defaultInnerWidthDp = defaultSelectedDp + defaultUnselectedDp * (count - 1)
    val innerWidthDp = barWidth?.let { (it - innerPadDp * 2).coerceAtLeast(180.dp) } ?: defaultInnerWidthDp
    val outerWidthDp = innerWidthDp + innerPadDp * 2

    val innerPadPx = with(density) { innerPadDp.toPx() }
    val totalInnerWidthPx = with(density) { innerWidthDp.toPx() }
    val widthScale = (totalInnerWidthPx / with(density) { defaultInnerWidthDp.toPx() }).coerceAtLeast(0.5f)
    val selectedWidthPx = with(density) { defaultSelectedDp.toPx() } * widthScale
    val unselectedWidthPx = if (count > 1) {
        ((totalInnerWidthPx - selectedWidthPx) / (count - 1)).coerceAtLeast(1f)
    } else {
        totalInnerWidthPx
    }

    val iconBoxDp = 21.dp
    val iconBoxPx = with(density) { iconBoxDp.toPx() }
    val iconLabelGapPx = with(density) { 6.dp.toPx() }
    val labelSlideMaxPx = with(density) { 5.dp.toPx() }
    val labelCoverageFadePx = with(density) { FloatingTabBarMath.LABEL_COVERAGE_FADE_DP.dp.toPx() }
    val flingThresholdPxPerSec = with(density) { 400.dp.toPx() }
    val tapVerticalTolerancePx = with(density) { 24.dp.toPx() }
    val tapHorizontalTolerancePx = with(density) { 8.dp.toPx() }

    val currentOnBarTopPositioned by rememberUpdatedState(onBarTopPositioned)
    val latestSelected by rememberUpdatedState(clampedSelected)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnSelectWithSource by rememberUpdatedState(onSelectWithSource)
    val latestOnDragTabChanged by rememberUpdatedState(onDragTabChanged)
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

    // 单一物理进度源 + 直跳专用进度：所有逐帧读取都留在 layout / draw / graphicsLayer 阶段
    val progress = remember { Animatable(clampedSelected.toFloat()) }
    val jumpProgress = remember { Animatable(0f) }
    val pillScale = remember { Animatable(1f) }
    val delightScale = remember { Animatable(1f) }
    val delightRotation = remember { Animatable(0f) }
    val delightLift = remember { Animatable(0f) }

    var isDragging by remember { mutableStateOf(false) }
    var dragOverrideActive by remember { mutableStateOf(false) }
    var dragProgressOverride by remember { mutableFloatStateOf(0f) }
    var isJumping by remember { mutableStateOf(false) }
    var jumpFromIndex by remember { mutableIntStateOf(clampedSelected) }
    var jumpToIndex by remember { mutableIntStateOf(clampedSelected) }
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
            isJumping -> lerp(jumpFromIndex.toFloat(), jumpToIndex.toFloat(), jumpProgress.value)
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
        return when {
            isJumping -> jumpProgress.velocity * (jumpToIndex - jumpFromIndex).toFloat()
            latestSwipeActive -> 0f
            else -> progress.velocity
        }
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
            isJumping = false
            activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                progress.snapTo(clampedTarget.toFloat())
                jumpProgress.snapTo(0f)
                pillScale.snapTo(1f)
            }
            return
        }

        val visualP = currentVisualProgress().coerceIn(0f, maxIndex.toFloat())
        val nearest = visualP.roundToInt().coerceIn(0, maxIndex)
        val startVelocity = (if (initialVelocity != 0f) initialVelocity else inheritedVelocity)
            .coerceIn(-12f, 12f)

        val wasJumping = isJumping
        val useJump = abs(clampedTarget - nearest) > 1 && abs(visualP - nearest) < 0.08f

        // 跨两格直跳：先同步切换 jump 状态，确保页面切换与胶囊起飞落在同一帧；
        // 不等待下一帧 LaunchedEffect，也不在起跳前插入 suspend snap。
        if (useJump) {
            jumpFromIndex = nearest
            jumpToIndex = clampedTarget
            isJumping = true
        }

        activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (wasJumping) {
                // 跳跃途中被再次点击：先把当前视觉位置固化进 progress，再由单弹簧接管
                progress.snapTo(visualP)
                isJumping = false
                jumpProgress.snapTo(0f)
            }
            if (useJump) {
                if (jumpProgress.value != 0f) {
                    jumpProgress.snapTo(0f)
                }
                isJumping = true
                val mappedVelocity = (startVelocity / (clampedTarget - nearest).toFloat())
                    .coerceIn(-4f, 4f)
                jumpProgress.animateTo(1f, latestBarSpring, initialVelocity = mappedVelocity)
                progress.snapTo(clampedTarget.toFloat())
                isJumping = false
                jumpProgress.snapTo(0f)
                if (runDelight) runIconDelight(clampedTarget)
            } else {
                progress.animateTo(
                    targetValue = clampedTarget.toFloat(),
                    animationSpec = latestBarSpring,
                    initialVelocity = startVelocity,
                )
                if (runDelight) runIconDelight(clampedTarget)
            }
        }
    }

    fun selectTab(index: Int, fromDragRelease: Boolean = false) {
        val target = index.coerceIn(0, maxIndex)
        val visual = currentVisualProgress().coerceIn(0f, maxIndex.toFloat())
        if (isJumping && target == jumpToIndex) {
            // 直跳途中再次点击目标端：让当前跳跃自然完成，不打断成中间项展开
            animateScaleTo(1f)
            return
        }
        val isSwitch = target != latestSelected
        if (target == latestSelected && !isJumping) {
            if (abs(visual - target) < 0.01f) return
            if (activeTransitionJob?.isActive == true) return
        }
        latestHaptics.tick()
        animateToTarget(target, runDelight = isSwitch)
        dispatchSelect(target, fromDragRelease)
    }

    // 外部 Pager 程序化/手势切页同步：先对齐手势末尾视觉位置，再交给单弹簧落位
    LaunchedEffect(clampedSelected, isDragging, isSwipeActive) {
        if (isDragging || isSwipeActive) return@LaunchedEffect
        val pagerEndPos = latestSwipeProvider?.invoke()?.coerceIn(0f, maxIndex.toFloat())
        if (!isJumping && activeTransitionJob?.isActive != true) {
            if (pagerEndPos != null && abs(progress.value - pagerEndPos) > 0.001f) {
                progress.snapTo(pagerEndPos)
            }
        }
        if (clampedSelected != lastAnimatedTarget && activeTransitionJob?.isActive != true) {
            animateToTarget(clampedSelected, runDelight = true)
        } else if (!isJumping && activeTransitionJob?.isActive != true &&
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

    // 100% 由当前配色 Token 驱动：深色暗玻璃底托 + 防眩光柔白激活囊；浅色纯白浮托 + 碳黑顶光激活囊
    val activePillBrush = Brush.verticalGradient(
        listOf(colors.anchorGradTop, colors.anchorGradBottom),
    )
    val activePillBorderBrush = if (colors.isDark) {
        null
    } else {
        ObsidianTopLightBorderBrush
    }
    val activePillContent = colors.tabSelectedFg
    val inactivePillContent = colors.tabUnselectedFg

    // 所有 provider 仅在 Layout / Draw / graphicsLayer 阶段读取，动画全程不触发三页树重组
    val progressProvider: () -> Float = { currentVisualProgress() }
    val jumpingProvider: () -> Boolean = { isJumping }
    val jumpTProvider: () -> Float = { jumpProgress.value }
    val jumpFromProvider: () -> Int = { jumpFromIndex }
    val jumpToProvider: () -> Int = { jumpToIndex }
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
                isJumping -> abs(jumpProgress.velocity) *
                    abs(jumpToIndex - jumpFromIndex).toFloat() *
                    unselectedWidthPx / density.density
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
                    if (colors.isDark) {
                        Modifier
                            .shadow(
                                elevation = 16.dp,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.34f),
                                spotColor = Color.Black.copy(alpha = 0.44f),
                            )
                            .background(colors.tabBarSurfaceTop.copy(alpha = 0.94f), CircleShape)
                            .border(
                                width = 0.5.dp,
                                brush = Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = 0.07f),
                                    0.45f to Color.Transparent,
                                    1f to Color.Transparent,
                                ),
                                shape = CircleShape,
                            )
                    } else {
                        val lightDockBorder = colors.floatingIslandLightBorder
                        val dockAmbientAlpha = if (colors.lightCardHasShadow) 0.07f else 0.09f
                        val dockSpotAlpha = if (colors.lightCardHasShadow) 0.09f else 0.12f
                        Modifier
                            .shadow(
                                elevation = 16.dp,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = colors.shadowTint.copy(alpha = dockAmbientAlpha),
                                spotColor = colors.shadowTint.copy(alpha = dockSpotAlpha),
                            )
                            .background(colors.tabBarSurfaceTop, CircleShape)
                            .then(
                                if (lightDockBorder != Color.Transparent) {
                                    Modifier.border(0.75.dp, lightDockBorder, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                    },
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
                                    val wasJumping = isJumping
                                    isJumping = false
                                    if (wasJumping) {
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            jumpProgress.snapTo(0f)
                                        }
                                    }
                                    dragStartProgress = startVisual
                                    dragStartVisualIndex = startVisual.roundToInt().coerceIn(0, maxIndex)
                                    dragStartX = change.position.x
                                    lastDragProgress = startVisual
                                    dragProgressOverride = startVisual
                                    dragOverrideActive = true
                                    isDragging = true
                                    lastPreviewIndex = dragStartVisualIndex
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

                                    val previewIndex = nextProgress.coerceIn(0f, maxIndex.toFloat()).roundToInt()
                                    if (previewIndex != lastPreviewIndex) {
                                        lastPreviewIndex = previewIndex
                                        lastAnimatedTarget = previewIndex
                                        latestHaptics.tick()
                                        val liveCb = latestOnDragTabChanged
                                        if (liveCb != null) {
                                            liveCb(previewIndex)
                                        } else {
                                            dispatchSelect(previewIndex, fromDragRelease = true)
                                        }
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
                                isDragging = false
                                latestOnDragStateChanged?.invoke(false)
                                dragVelocityDpPerSec = 0f
                                animateScaleTo(1f)
                                releaseDock()
                                activeTransitionJob?.cancel()
                                activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    progress.snapTo(lastDragProgress)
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
                                lastAnimatedTarget = finalTarget
                                if (finalTarget != lastPreviewIndex || finalTarget != latestSelected) {
                                    dispatchSelect(finalTarget, fromDragRelease = true)
                                }
                            } else if (completedCleanly) {
                                animateScaleTo(1f)
                                releaseDock()
                                val inVertical = lastPos.y >= -tapVerticalTolerancePx &&
                                    lastPos.y <= size.height + tapVerticalTolerancePx
                                val inHorizontal = lastPos.x >= -tapHorizontalTolerancePx &&
                                    lastPos.x <= size.width + tapHorizontalTolerancePx
                                if (!verticallyMoved && inVertical && inHorizontal) {
                                    val jumping = isJumping
                                    val jumpT = jumpProgress.value
                                    val from = jumpFromIndex
                                    val to = jumpToIndex
                                    val p = currentVisualProgress().coerceIn(0f, maxIndex.toFloat())
                                    val expansions = FloatArray(count) { i ->
                                        if (jumping) {
                                            FloatingTabBarMath.jumpExpansion(jumpT, from, to, i)
                                        } else {
                                            FloatingTabBarMath.adjacentExpansion(p, i)
                                        }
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
            Box(modifier = Modifier.fillMaxSize()) {
                TabBarInactiveLayer(
                    items = items,
                    selectedIndex = clampedSelected,
                    selectedWidthPx = selectedWidthPx,
                    unselectedWidthPx = unselectedWidthPx,
                    innerPadPx = innerPadPx,
                    iconBoxDp = iconBoxDp,
                    iconBoxPx = iconBoxPx,
                    iconLabelGapPx = iconLabelGapPx,
                    unselectedColor = inactivePillContent,
                    progressProvider = progressProvider,
                    jumpingProvider = jumpingProvider,
                    jumpTProvider = jumpTProvider,
                    jumpFromProvider = jumpFromProvider,
                    jumpToProvider = jumpToProvider,
                    onTabClick = { index -> selectTab(index) },
                    modifier = Modifier.fillMaxSize(),
                )
                TabBarActiveLayer(
                    items = items,
                    selectedWidthPx = selectedWidthPx,
                    unselectedWidthPx = unselectedWidthPx,
                    innerPadPx = innerPadPx,
                    iconBoxDp = iconBoxDp,
                    iconBoxPx = iconBoxPx,
                    iconLabelGapPx = iconLabelGapPx,
                    labelSlideMaxPx = labelSlideMaxPx,
                    labelCoverageFadePx = labelCoverageFadePx,
                    activeColor = activePillContent,
                    pillBrush = activePillBrush,
                    pillBorderBrush = activePillBorderBrush,
                    progressProvider = progressProvider,
                    jumpingProvider = jumpingProvider,
                    jumpTProvider = jumpTProvider,
                    jumpFromProvider = jumpFromProvider,
                    jumpToProvider = jumpToProvider,
                    stretchProvider = stretchProvider,
                    pillScaleProvider = pillScaleProvider,
                    delightIndexProvider = delightIndexProvider,
                    delightScaleProvider = delightScaleProvider,
                    delightRotationProvider = delightRotationProvider,
                    delightLiftProvider = delightLiftProvider,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * Layer 1：只绘制未选中线性图标。胶囊盖在它上面，因此胶囊内部绝不会残留深灰线框。
 */
@Composable
private fun TabBarInactiveLayer(
    items: List<LinenTabItem>,
    selectedIndex: Int,
    selectedWidthPx: Float,
    unselectedWidthPx: Float,
    innerPadPx: Float,
    iconBoxDp: Dp,
    iconBoxPx: Float,
    iconLabelGapPx: Float,
    unselectedColor: Color,
    progressProvider: () -> Float,
    jumpingProvider: () -> Boolean,
    jumpTProvider: () -> Float,
    jumpFromProvider: () -> Int,
    jumpToProvider: () -> Int,
    onTabClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = items.size
    Layout(
        modifier = modifier,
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
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = unselectedColor,
                    modifier = Modifier.size(iconBoxDp),
                )
                // 仅为与 Layer 3 完全共享「图标 + 标签」组宽而测量，不参与绘制
                Text(
                    text = item.label,
                    color = Color.Transparent,
                    style = TabBarLabelStyle,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        },
    ) { measurables, constraints ->
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight
        val iconPx = iconBoxPx.roundToInt().coerceAtLeast(1)
        val iconConstraints = Constraints.fixed(iconPx, iconPx)
        val labelConstraints = Constraints(
            minWidth = 0,
            maxWidth = Constraints.Infinity,
            minHeight = 0,
            maxHeight = totalH,
        )

        // 语义热区向上下各扩 innerPad，达到与 60dp 外轨一致的 ≥48dp 可点高度
        val semanticHeight = (totalH + innerPadPx * 2f).roundToInt()
        val semanticTop = -innerPadPx.roundToInt()
        val semanticPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
        val iconPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
        val labelPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)

        for (i in 0 until count) {
            val base = i * 3
            val staticSlotW = if (i == selectedIndex) {
                selectedWidthPx.roundToInt()
            } else {
                unselectedWidthPx.roundToInt()
            }.coerceAtLeast(1)
            semanticPlaceables.add(
                measurables[base].measure(Constraints.fixed(staticSlotW, semanticHeight)),
            )
            iconPlaceables.add(measurables[base + 1].measure(iconConstraints))
            labelPlaceables.add(measurables[base + 2].measure(labelConstraints))
        }

        layout(totalW, totalH) {
            val jumping = jumpingProvider()
            val jumpT = jumpTProvider()
            val from = jumpFromProvider()
            val to = jumpToProvider()
            val p = progressProvider().coerceIn(0f, (count - 1).toFloat())

            var staticCursorX = 0
            var cursorX = 0f
            for (i in 0 until count) {
                val sem = semanticPlaceables[i]
                sem.placeRelative(staticCursorX, semanticTop)
                staticCursorX += sem.width

                val weight = if (jumping) {
                    FloatingTabBarMath.jumpExpansion(jumpT, from, to, i)
                } else {
                    FloatingTabBarMath.adjacentExpansion(p, i)
                }
                val slotW = FloatingTabBarMath.slotWidth(weight, unselectedWidthPx, selectedWidthPx)
                val slotLeft = cursorX
                cursorX += slotW

                val icon = iconPlaceables[i]
                val labelW = labelPlaceables[i].width.toFloat()
                val groupW = iconBoxPx + iconLabelGapPx + labelW
                val groupLeft = (slotW - groupW) / 2f
                val iconLeftCollapsed = (slotW - iconBoxPx) / 2f
                val iconLeft = slotLeft + lerp(iconLeftCollapsed, groupLeft, weight)
                val iconTop = ((totalH - icon.height) / 2f).roundToInt()
                icon.place(iconLeft.roundToInt(), iconTop)
            }
        }
    }
}

/**
 * Layer 2 + 3：先绘制实心液态胶囊，再把「实心图标 + 标签」裁剪到同一胶囊路径内。
 * 胶囊与前景在同一个 drawWithContent 中计算路径与变换，像素级零错位。
 */
@Composable
private fun TabBarActiveLayer(
    items: List<LinenTabItem>,
    selectedWidthPx: Float,
    unselectedWidthPx: Float,
    innerPadPx: Float,
    iconBoxDp: Dp,
    iconBoxPx: Float,
    iconLabelGapPx: Float,
    labelSlideMaxPx: Float,
    labelCoverageFadePx: Float,
    activeColor: Color,
    pillBrush: Brush,
    pillBorderBrush: Brush?,
    progressProvider: () -> Float,
    jumpingProvider: () -> Boolean,
    jumpTProvider: () -> Float,
    jumpFromProvider: () -> Int,
    jumpToProvider: () -> Int,
    stretchProvider: () -> Float,
    pillScaleProvider: () -> Float,
    delightIndexProvider: () -> Int,
    delightScaleProvider: () -> Float,
    delightRotationProvider: () -> Float,
    delightLiftProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val count = items.size
    val capsulePath = remember { Path() }

    Layout(
        modifier = modifier
            .clearAndSetSemantics { }
            .drawWithContent {
                val contentScope = this
                val jumping = jumpingProvider()
                val jumpT = jumpTProvider()
                val clampedProgress = progressProvider().coerceIn(0f, (count - 1).toFloat())
                val maxWeight = if (jumping) {
                    FloatingTabBarMath.maxJumpWeight(jumpT)
                } else {
                    FloatingTabBarMath.maxAdjacentWeight(clampedProgress, count)
                }
                val capsuleWidth = selectedWidthPx *
                    FloatingTabBarMath.capsuleBreathFactor(maxWeight)
                val pillCenter = if (jumping) {
                    FloatingTabBarMath.jumpPillCenter(
                        jumpProgress = jumpT,
                        fromIndex = jumpFromProvider(),
                        toIndex = jumpToProvider(),
                        selectedWidthPx = selectedWidthPx,
                        unselectedWidthPx = unselectedWidthPx,
                    )
                } else {
                    FloatingTabBarMath.adjacentPillCenter(
                        progress = progressProvider(),
                        selectedWidthPx = selectedWidthPx,
                        unselectedWidthPx = unselectedWidthPx,
                    )
                }
                val stretchX = stretchProvider().coerceAtLeast(0.01f)
                val pressScale = pillScaleProvider().coerceAtLeast(0.01f)
                val scaleX = (stretchX * pressScale).coerceAtLeast(0.01f)
                val scaleY = (FloatingTabBarMath.capsuleSquish(stretchX) * pressScale)
                    .coerceAtLeast(0.01f)

                val halfWidth = capsuleWidth * scaleX / 2f
                val minCenter = (halfWidth - innerPadPx).coerceAtMost(size.width / 2f)
                val maxCenter = (size.width - halfWidth + innerPadPx).coerceAtLeast(size.width / 2f)
                val centerX = pillCenter.coerceIn(minCenter, maxCenter)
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
                        drawPath(
                            path = capsulePath,
                            brush = pillBorderBrush,
                            style = Stroke(width = 0.75.dp.toPx()),
                        )
                    }
                    clipPath(capsulePath) {
                        contentScope.drawContent()
                    }
                }
            },
        content = {
            items.forEach { item ->
                Icon(
                    imageVector = item.selectedIcon,
                    contentDescription = null,
                    tint = activeColor,
                    modifier = Modifier.size(iconBoxDp),
                )
                Text(
                    text = item.label,
                    color = activeColor,
                    style = TabBarLabelStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            }
        },
    ) { measurables, constraints ->
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight
        val iconPx = iconBoxPx.roundToInt().coerceAtLeast(1)
        val iconConstraints = Constraints.fixed(iconPx, iconPx)
        val labelConstraints = Constraints(
            minWidth = 0,
            maxWidth = Constraints.Infinity,
            minHeight = 0,
            maxHeight = totalH,
        )

        val iconPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
        val labelPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)

        for (i in 0 until count) {
            val base = i * 2
            iconPlaceables.add(measurables[base].measure(iconConstraints))
            labelPlaceables.add(measurables[base + 1].measure(labelConstraints))
        }

        layout(totalW, totalH) {
            val jumping = jumpingProvider()
            val jumpT = jumpTProvider()
            val from = jumpFromProvider()
            val to = jumpToProvider()
            val p = progressProvider().coerceIn(0f, (count - 1).toFloat())
            val pillCenter = if (jumping) {
                FloatingTabBarMath.jumpPillCenter(
                    jumpProgress = jumpT,
                    fromIndex = from,
                    toIndex = to,
                    selectedWidthPx = selectedWidthPx,
                    unselectedWidthPx = unselectedWidthPx,
                )
            } else {
                FloatingTabBarMath.adjacentPillCenter(
                    progress = progressProvider(),
                    selectedWidthPx = selectedWidthPx,
                    unselectedWidthPx = unselectedWidthPx,
                )
            }
            val maxWeight = if (jumping) {
                FloatingTabBarMath.maxJumpWeight(jumpT)
            } else {
                FloatingTabBarMath.maxAdjacentWeight(p, count)
            }
            val capsuleWidth = selectedWidthPx *
                FloatingTabBarMath.capsuleBreathFactor(maxWeight)
            val pillLeft = pillCenter - capsuleWidth / 2f
            val pillRight = pillCenter + capsuleWidth / 2f
            val delightTarget = delightIndexProvider()

            var cursorX = 0f
            for (i in 0 until count) {
                val weight = if (jumping) {
                    FloatingTabBarMath.jumpExpansion(jumpT, from, to, i)
                } else {
                    FloatingTabBarMath.adjacentExpansion(p, i)
                }
                val slotW = FloatingTabBarMath.slotWidth(weight, unselectedWidthPx, selectedWidthPx)
                val slotLeft = cursorX
                cursorX += slotW

                val icon = iconPlaceables[i]
                val label = labelPlaceables[i]
                val groupW = iconBoxPx + iconLabelGapPx + label.width.toFloat()
                val groupLeft = (slotW - groupW) / 2f
                val iconLeftCollapsed = (slotW - iconBoxPx) / 2f
                val iconLeft = slotLeft + lerp(iconLeftCollapsed, groupLeft, weight)
                val iconTop = ((totalH - icon.height) / 2f).roundToInt()
                val labelX = slotLeft + groupLeft + iconBoxPx + iconLabelGapPx
                val labelY = ((totalH - label.height) / 2f).roundToInt()
                val labelAlpha = FloatingTabBarMath.labelAlpha(weight) *
                    FloatingTabBarMath.labelCoverage(
                        labelLeft = labelX,
                        labelRight = labelX + label.width,
                        pillLeft = pillLeft,
                        pillRight = pillRight,
                        fadePx = labelCoverageFadePx,
                    )

                icon.placeWithLayer(iconLeft.roundToInt(), iconTop) {
                    if (i == delightTarget) {
                        val iconScale = delightScaleProvider().coerceAtLeast(0.01f)
                        scaleX = iconScale
                        scaleY = iconScale
                        rotationZ = delightRotationProvider()
                        translationY = delightLiftProvider()
                    }
                }
                label.placeWithLayer(labelX.roundToInt(), labelY) {
                    alpha = labelAlpha
                    translationX = (1f - labelAlpha) * labelSlideMaxPx
                    val labelScale = 0.94f + 0.06f * labelAlpha
                    scaleX = labelScale
                    scaleY = labelScale
                }
            }
        }
    }
}

/**
 * 顶栏多按钮聚合胶囊条目：供 [LinenTopBarActionCluster] 的单手势三槽位精准命中使用。
 */
data class LinenTopBarClusterAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
)

/**
 * 顶栏多按钮聚合胶囊（整颗胶囊一个物理整体跟手位移/拉伸）：
 * - 外层静态布局容器承载 motionAnchor（保持容器转场起飞源坐标稳定）；
 * - 单个 [JellyTouchState]（TopBarCapsule）驱动表面层 `jellySurfaceTransform` 与内容层 `jellyContentTransform`；
 * - 单手势 Main pass 命中三个 38dp 槽位，整颗胶囊统一位移/回弹，槽位仅保留独立圆形按压高亮、触感与语义；
 * - 全部按压高亮透明度只在 `drawBehind` 读取，零逐帧重组。
 */
@Composable
fun LinenTopBarActionCluster(
    actions: List<LinenTopBarClusterAction>,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionOff = rememberReducedMotion()
    val spec = JellyTouchSpec.TopBarCapsule
    val shape = CircleShape
    val state = rememberJellyTouchState()

    val pressSpring = remember(effectiveSpeed) {
        CadenceMotion.interactivePressDown(effectiveSpeed)
    }
    val reboundSpring = remember(effectiveSpeed) {
        CadenceMotion.jellyRebound(effectiveSpeed)
    }
    val offsetReboundSpring = remember(effectiveSpeed) {
        spring<Offset>(
            dampingRatio = CadenceMotion.JELLY_REBOUND_DAMPING,
            stiffness = CadenceMotion.responseToStiffness(
                CadenceMotion.effectiveResponse(
                    CadenceMotion.JELLY_REBOUND_BASE_RESPONSE,
                    effectiveSpeed,
                ),
            ),
            visibilityThreshold = Offset(0.5f, 0.5f),
        )
    }

    val slotSize = 38.dp
    val hPad = 4.dp
    val vPad = 2.dp
    val slotGap = 2.dp
    val clusterHeight = slotSize + vPad * 2
    val maxOffsetPx = with(density) { spec.maxOffset.toPx() }
    val dampingPx = with(density) { spec.dampingFactor.toPx() }
    val slotSizePx = with(density) { slotSize.toPx() }
    val hPadPx = with(density) { hPad.toPx() }
    val gapPx = with(density) { slotGap.toPx() }
    val horizontalTolerancePx = with(density) { 12.dp.toPx() }
    val verticalTolerancePx = with(density) { 24.dp.toPx() }
    val actionCount = actions.size
    val latestActions by rememberUpdatedState(actions)
    val latestHaptics by rememberUpdatedState(haptics)

    val pressedIndexState = remember { mutableIntStateOf(-1) }
    val highlightAlpha = remember { Animatable(0f) }
    val highlightJob = remember { arrayOfNulls<Job>(1) }

    Box(
        modifier = Modifier
            .height(clusterHeight)
            .then(modifier)
            .zIndex(if (state.isElevated) 16f else 0f)
            .pointerInput(
                actionCount,
                spec,
                motionOff,
                pressSpring,
                reboundSpring,
                offsetReboundSpring,
                maxOffsetPx,
                dampingPx,
                slotSizePx,
                hPadPx,
                gapPx,
                horizontalTolerancePx,
                verticalTolerancePx,
            ) {
                val touchSlop = viewConfiguration.touchSlop
                var gestureGen = 0

                fun cancelHighlight() {
                    highlightJob[0]?.cancel()
                    highlightJob[0] = null
                }

                fun animateHighlightTo(target: Float) {
                    cancelHighlight()
                    highlightJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        if (motionOff) {
                            highlightAlpha.snapTo(target)
                        } else {
                            highlightAlpha.animateTo(
                                targetValue = target,
                                animationSpec = tween(
                                    durationMillis = if (target > 0.5f) 60 else 110,
                                ),
                            )
                        }
                    }
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val count = latestActions.size
                    if (count == 0) return@awaitEachGesture
                    var downSlot = 0
                    var bestDist = Float.MAX_VALUE
                    for (i in 0 until count) {
                        val center = hPadPx + slotSizePx / 2f + i * (slotSizePx + gapPx)
                        val dist = abs(down.position.x - center)
                        if (dist < bestDist) {
                            bestDist = dist
                            downSlot = i
                        }
                    }
                    gestureGen++
                    val gen = gestureGen
                    pressedIndexState.intValue = downSlot
                    cancelHighlight()
                    highlightJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        if (motionOff) {
                            highlightAlpha.snapTo(1f)
                        } else {
                            highlightAlpha.snapTo(0f)
                            highlightAlpha.animateTo(1f, tween(durationMillis = 60))
                        }
                    }
                    val slotCenterX = hPadPx + slotSizePx / 2f + downSlot * (slotSizePx + gapPx)
                    val clusterCenterY = size.height / 2f
                    var withinPressedSlot = true

                    fun isWithinSlot(pos: Offset): Boolean =
                        abs(pos.x - slotCenterX) <= slotSizePx / 2f + horizontalTolerancePx &&
                            abs(pos.y - clusterCenterY) <= verticalTolerancePx

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    var hasDragged = false
                    var dragMoveSamples = 0
                    var lastRawDx = 0f
                    var lastRawDy = 0f

                    state.onPressStart(scope, motionOff, pressSpring)
                    latestHaptics.tick()

                    var cancelledByGesture = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (event.changes.count { it.pressed } > 1) {
                                cancelledByGesture = true
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            if (change.isConsumed) {
                                cancelledByGesture = true
                                break
                            }
                            if (change.changedToUpIgnoreConsumed()) {
                                if (!cancelledByGesture && isWithinSlot(change.position)) {
                                    latestActions.getOrNull(downSlot)?.let { action ->
                                        latestHaptics.click()
                                        action.onClick()
                                    }
                                }
                                break
                            }
                            if (!change.pressed) break

                            val rawDx = change.position.x - down.position.x
                            val rawDy = change.position.y - down.position.y
                            lastRawDx = rawDx
                            lastRawDy = rawDy
                            val dragDist = hypot(rawDx.toDouble(), rawDy.toDouble())
                            if (dragDist > touchSlop * 0.25f) {
                                hasDragged = true
                                dragMoveSamples++
                            }
                            val nowWithin = isWithinSlot(change.position)
                            if (nowWithin != withinPressedSlot) {
                                withinPressedSlot = nowWithin
                                animateHighlightTo(if (nowWithin) 1f else 0f)
                            }
                            if (dragDist > touchSlop * 0.4f) {
                                change.consume()
                            }
                            val dx = JellyPhysics.rubberBand(rawDx, maxOffsetPx, dampingPx)
                            val dy = JellyPhysics.rubberBand(rawDy, maxOffsetPx, dampingPx)
                            state.onDragSnap(dx, dy, motionOff)
                        }
                    } finally {
                        val releaseVelocity: Offset
                        if (!motionOff && hasDragged && dragMoveSamples >= 2 && !cancelledByGesture) {
                            val rawVelocity = velocityTracker.calculateVelocity()
                            val maxOffsetForVel = maxOffsetPx.coerceAtLeast(1f)
                            val maxClampedPxPerSec = maxOffsetForVel * 12f
                            val releaseVx = if (rawVelocity.x.isFinite()) {
                                (rawVelocity.x * JellyPhysics.rubberBandDerivative(
                                    lastRawDx,
                                    maxOffsetForVel,
                                    dampingPx,
                                )).coerceIn(-maxClampedPxPerSec, maxClampedPxPerSec)
                            } else {
                                0f
                            }
                            val releaseVy = if (rawVelocity.y.isFinite()) {
                                (rawVelocity.y * JellyPhysics.rubberBandDerivative(
                                    lastRawDy,
                                    maxOffsetForVel,
                                    dampingPx,
                                )).coerceIn(-maxClampedPxPerSec, maxClampedPxPerSec)
                            } else {
                                0f
                            }
                            releaseVelocity = Offset(releaseVx, releaseVy)
                        } else {
                            releaseVelocity = Offset.Zero
                        }
                        state.onRelease(
                            scope = scope,
                            motionOff = motionOff,
                            reboundSpring = reboundSpring,
                            offsetReboundSpring = offsetReboundSpring,
                            initialVelocity = releaseVelocity,
                        )
                        if (cancelledByGesture) {
                            cancelHighlight()
                            pressedIndexState.intValue = -1
                            highlightJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                highlightAlpha.snapTo(0f)
                            }
                        } else {
                            cancelHighlight()
                            highlightJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                if (motionOff) {
                                    highlightAlpha.snapTo(0f)
                                } else {
                                    highlightAlpha.animateTo(0f, tween(durationMillis = 110))
                                }
                                if (gestureGen == gen && pressedIndexState.intValue == downSlot) {
                                    pressedIndexState.intValue = -1
                                }
                            }
                        }
                    }
                }
            },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .jellySurfaceTransform(
                    state = state,
                    spec = spec,
                    shape = shape,
                    luminousOverlayColor = Color.Transparent,
                    luminousRimColor = Color.Transparent,
                )
                .then(Modifier.linenPebbleSurface(CircleShape, LinenPebbleTone.SECONDARY)),
        )
        Row(
            modifier = Modifier
                .jellyContentTransform(state, spec)
                .padding(horizontal = hPad, vertical = vPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(slotGap),
        ) {
            actions.forEachIndexed { index, action ->
                Box(
                    modifier = Modifier
                        .size(slotSize)
                        .semantics {
                            role = Role.Button
                            contentDescription = action.contentDescription
                            onClick(label = action.contentDescription) {
                                latestHaptics.click()
                                action.onClick()
                                true
                            }
                        }
                        .drawBehind {
                            if (pressedIndexState.intValue == index) {
                                val alpha = highlightAlpha.value.coerceIn(0f, 1f)
                                if (alpha > 0.001f) {
                                    drawCircle(
                                        color = colors.bgPressed.copy(alpha = 0.7f * alpha),
                                        radius = size.minDimension / 2f,
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        tint = if (colors.isDark) Color(0xFFEDEDEF) else colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * 顶栏正圆形图标按钮：
 * - 默认统一 `42dp × 42dp` 正圆（与右侧 `42dp` 文字胶囊严格同高同基线），聚合胶囊子按钮可覆写 `38dp`；
 * - 浅色模式采用无框纯白悬浮岛 + 柔和冷调投影，深色模式采用无硬框冷灰浮岛；
 * - `surfaceVisible = false` 供聚合胶囊内的子按钮复用点击与按压，但不再画第二层圆底。
 */
@Composable
fun LinenTopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false,
    surfaceVisible: Boolean = true,
    buttonSize: androidx.compose.ui.unit.Dp = 42.dp,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp,
) {
    val colors = LocalLinenColors.current
    val shape = CircleShape
    val fg = when {
        isAccent -> colors.cobalt
        colors.isDark -> Color(0xFFEDEDEF)
        else -> colors.ink
    }

    val surfaceModifier = if (surfaceVisible) {
        Modifier.linenPebbleSurface(
            shape = shape,
            tone = if (isAccent) LinenPebbleTone.ACCENT else LinenPebbleTone.SECONDARY,
        )
    } else {
        Modifier
    }

    JellyInteractive(
        spec = JellyTouchSpec.Circular,
        shape = shape,
        luminousOverlayColor = if (isAccent) colors.cobalt.copy(alpha = 0.08f) else colors.bgPressed.copy(alpha = 0.7f),
        luminousRimColor = if (isAccent) colors.cobaltRest else Color.Transparent,
        onClick = onClick,
        modifier = modifier.size(buttonSize),
        surfaceModifier = surfaceModifier,
        hapticOnPress = true,
        hapticOnClick = true,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun LinenBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinenTopBarIconButton(
        icon = CadenceLineIcons.ArrowBack,
        contentDescription = "返回",
        onClick = onClick,
        modifier = modifier,
    )
}
