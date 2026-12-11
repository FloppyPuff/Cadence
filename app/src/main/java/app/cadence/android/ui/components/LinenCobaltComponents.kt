package app.cadence.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import app.cadence.android.ui.motion.ContainerMotionTokens
import app.cadence.android.ui.motion.MotionSpeedPreset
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentOnBoundsChanged by rememberUpdatedState(onBoundsChanged)
    val currentOnCoordinatesChanged by rememberUpdatedState(onCoordinatesChanged)
    val titleToastAlphaState = animateFloatAsState(
        targetValue = if (suppressTitle) 0f else 1f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = LinenMotion.REDUCED_MOTION_FADE_MS)
        } else {
            tween(
                durationMillis = if (suppressTitle) 150 else 220,
                delayMillis = if (suppressTitle) 0 else 55,
                easing = LinenMotion.EmphasizedEasing,
            )
        },
        label = "topBarTitleToastAlpha",
    )
    val titleToastScaleState = animateFloatAsState(
        targetValue = if (suppressTitle && !reducedMotion) 0.96f else 1f,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            tween(
                durationMillis = if (suppressTitle) 150 else 220,
                delayMillis = if (suppressTitle) 0 else 55,
                easing = LinenMotion.EmphasizedEasing,
            )
        },
        label = "topBarTitleToastScale",
    )
    val titleToastOffsetPxState = animateFloatAsState(
        targetValue = if (suppressTitle && !reducedMotion) with(density) { (-4).dp.toPx() } else 0f,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            tween(
                durationMillis = if (suppressTitle) 150 else 220,
                delayMillis = if (suppressTitle) 0 else 55,
                easing = LinenMotion.EmphasizedEasing,
            )
        },
        label = "topBarTitleToastOffsetY",
    )
    val topBarSurfaceColor = colors.paper
    val collapsePx = with(density) { HEADER_COLLAPSE_DISTANCE.toPx() }
    val expandedTopPx = with(density) { 16.dp.toPx() }
    val collapsedTopPx = with(density) { 10.5.dp.toPx() }

    LaunchedEffect(scrollState, collapsePx, reducedMotion, haptics) {
        snapshotFlow { scrollState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { inProgress ->
                if (!inProgress && !reducedMotion && scrollState.maxValue >= collapsePx) {
                    val fraction = scrollState.value / collapsePx
                    if (fraction in HEADER_SNAP_LOWER_FRACTION..HEADER_SNAP_UPPER_FRACTION) {
                        val target = if (fraction >= 0.5f) collapsePx.roundToInt() else 0
                        try {
                            scrollState.animateScrollTo(
                                value = target,
                                animationSpec = tween(
                                    durationMillis = 200,
                                    easing = LinenMotion.EmphasizedEasing,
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
        animationSpec = tween(durationMillis = LinenMotion.REDUCED_MOTION_FADE_MS),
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
    val onBarClick: () -> Unit = remember(haptics, scope, reducedMotion, scrollState) {
        {
            haptics.tick()
            scope.launch {
                if (reducedMotion) {
                    scrollState.scrollTo(0)
                } else {
                    scrollState.animateScrollTo(
                        value = 0,
                        animationSpec = tween(
                            durationMillis = 280,
                            easing = LinenMotion.EmphasizedEasing,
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
    val colors = LocalLinenColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (clipContent) {
                    Modifier
                        .clip(LinenCobaltRadius.CardShape)
                        .background(colors.card)
                } else {
                    Modifier.background(colors.card, LinenCobaltRadius.CardShape)
                },
            )
            .border(
                width = LinenCobaltStroke.hairline,
                color = colors.hairline,
                shape = LinenCobaltRadius.CardShape,
            ),
        content = content,
    )
}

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
): Modifier {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion || !enabled) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = LinenMotion.PressSpring,
        label = "linenPressScale",
    )
    return this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * 轻量按压反馈：在 drawBehind 绘制 bgPressed 瞬时加深底色。
 */
@Composable
fun Modifier.linenPressHighlight(
    interactionSource: InteractionSource,
    color: Color = LocalLinenColors.current.bgPressed,
    maxAlpha: Float = 0.85f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val alphaState = animateFloatAsState(
        targetValue = if (isPressed) maxAlpha else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 50 else 140),
        label = "linenPressHighlight",
    )
    return this.drawBehind {
        val a = alphaState.value
        if (a > 0.002f) {
            drawRect(color.copy(alpha = a))
        }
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
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val (targetBg, targetBorder, targetFg) = when (tone) {
        LinenPillTone.DANGER -> Triple(colors.dangerSoft, colors.dangerBorder, colors.danger)
        LinenPillTone.SUCCESS -> Triple(colors.successSoft, colors.successBorder, colors.success)
        LinenPillTone.COBALT -> Triple(colors.cobaltSoft, colors.cobaltRest, colors.cobalt)
        LinenPillTone.NEUTRAL -> Triple(colors.well, colors.hairline, colors.secondary)
    }
    val bgState = animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180),
        label = "linenPillBg",
    )
    val borderState = animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180),
        label = "linenPillBorder",
    )
    val fg by animateColorAsState(
        targetValue = targetFg,
        animationSpec = tween(durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180),
        label = "linenPillFg",
    )

    Box(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier.linenPressScale(interactionSource, pressedScale = 0.985f)
                } else {
                    Modifier
                }
            )
            .clip(LinenCobaltRadius.BadgeShape)
            .drawBehind { drawRect(bgState.value) }
            .border(LinenCobaltStroke.hairline, borderState.value, LinenCobaltRadius.BadgeShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS)) togetherWith
                        fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
                } else {
                    (fadeIn(tween(160, easing = LinenMotion.EmphasizedEasing)) +
                        slideInVertically(tween(160, easing = LinenMotion.EmphasizedEasing)) { it / 3 }) togetherWith
                        (fadeOut(tween(110, easing = LinenMotion.EmphasizedEasing)) +
                            slideOutVertically(tween(110, easing = LinenMotion.EmphasizedEasing)) { -it / 3 })
                }
            },
            label = "linenPillText",
        ) { value ->
            Text(
                text = value,
                color = fg,
                style = LinenCobaltTypography.countPill.copy(fontSize = 11.5.sp),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun LinenStatusBadge(
    text: String,
    isSuccess: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val animMs = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180
    val bgState = animateColorAsState(
        targetValue = if (isSuccess) colors.successSoft else colors.cobaltSoft,
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "statusBadgeBg",
    )
    val borderState = animateColorAsState(
        targetValue = if (isSuccess) colors.successBorder else colors.cobaltRest,
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "statusBadgeBorder",
    )
    val fg by animateColorAsState(
        targetValue = if (isSuccess) colors.success else colors.cobalt,
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "statusBadgeFg",
    )

    Row(
        modifier = modifier
            .clip(LinenCobaltRadius.BadgeShape)
            .drawBehind { drawRect(bgState.value) }
            .border(LinenCobaltStroke.hairline, borderState.value, LinenCobaltRadius.BadgeShape)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = isSuccess,
            enter = if (reducedMotion) {
                fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
            } else {
                expandHorizontally(tween(180, easing = LinenMotion.EmphasizedEasing)) +
                    fadeIn(tween(160)) +
                    scaleIn(initialScale = 0.4f, animationSpec = LinenMotion.PopSpring)
            },
            exit = if (reducedMotion) {
                fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
            } else {
                fadeOut(tween(110)) +
                    scaleOut(targetScale = 0.4f, animationSpec = tween(110)) +
                    shrinkHorizontally(tween(160, easing = LinenMotion.EmphasizedEasing))
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .background(fg, CircleShape),
                )
                Spacer(Modifier.width(5.dp))
            }
        }
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                fadeIn(tween(animMs)) togetherWith fadeOut(tween(animMs / 2))
            },
            label = "statusBadgeText",
        ) { labelText ->
            Text(
                text = labelText,
                color = fg,
                style = LinenCobaltTypography.countPill.copy(fontFamily = LinenUiFont, fontSize = 11.5.sp),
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
) : Modifier.Node(), DrawModifierNode {
    private val maxAlpha = 0.85f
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
        if (currentAlpha > 0.001f) {
            drawRect(tintColor.copy(alpha = currentAlpha))
        }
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
    val colorDuration = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 220
    val rotationState = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else if (expanded) LinenMotion.PANEL_EXPAND_MS else LinenMotion.PANEL_COLLAPSE_MS,
            easing = LinenMotion.EmphasizedEasing,
        ),
        label = "expandChevron",
    )
    val capsuleBgState = animateColorAsState(
        targetValue = if (expanded) colors.cobaltSoft else colors.well,
        animationSpec = tween(durationMillis = colorDuration, easing = LinenMotion.EmphasizedEasing),
        label = "expandPillBg",
    )
    val capsuleFg by animateColorAsState(
        targetValue = if (expanded) colors.cobalt else colors.text,
        animationSpec = tween(durationMillis = colorDuration, easing = LinenMotion.EmphasizedEasing),
        label = "expandPillFg",
    )
    val arrowTint by animateColorAsState(
        targetValue = if (expanded) colors.cobalt else colors.secondary,
        animationSpec = tween(durationMillis = colorDuration, easing = LinenMotion.EmphasizedEasing),
        label = "expandArrowTint",
    )
    val leadingTint by animateColorAsState(
        targetValue = if (expanded) colors.cobalt else colors.secondary,
        animationSpec = tween(durationMillis = colorDuration, easing = LinenMotion.EmphasizedEasing),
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
                    .border(LinenCobaltStroke.hairline, colors.hairline, LinenCobaltRadius.BadgeShape)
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
                            if (reducedMotion) {
                                fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS)) togetherWith
                                    fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
                            } else {
                                (fadeIn(tween(180, easing = LinenMotion.EmphasizedEasing)) +
                                    slideInVertically(tween(180, easing = LinenMotion.EmphasizedEasing)) { it / 4 }) togetherWith
                                    (fadeOut(tween(110, easing = LinenMotion.EmphasizedEasing)) +
                                        slideOutVertically(tween(110, easing = LinenMotion.EmphasizedEasing)) { -it / 4 })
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
            enter = if (reducedMotion) {
                fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
            } else {
                expandVertically(tween(LinenMotion.PANEL_EXPAND_MS, easing = LinenMotion.EmphasizedEasing)) +
                    fadeIn(tween(200, delayMillis = 120, easing = LinenMotion.EmphasizedEasing))
            },
            exit = if (reducedMotion) {
                fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
            } else {
                fadeOut(tween(100, easing = LinenMotion.EmphasizedEasing)) +
                    shrinkVertically(tween(LinenMotion.PANEL_COLLAPSE_MS, easing = LinenMotion.EmphasizedEasing))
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
    val density = LocalDensity.current
    val enterOffsetPx = with(density) { 8.dp.toPx() }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = when {
            reducedMotion -> tween(LinenMotion.REDUCED_MOTION_FADE_MS)
            visible -> tween(
                durationMillis = 180,
                delayMillis = 140 + index * LinenMotion.STAGGER_STEP_MS,
                easing = LinenMotion.EmphasizedEasing,
            )
            else -> tween(
                durationMillis = 95,
                easing = LinenMotion.EmphasizedEasing,
            )
        },
        label = "staggerAlpha$index",
    )
    val translationY by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 0f else enterOffsetPx,
        animationSpec = when {
            reducedMotion -> tween(0)
            visible -> tween(
                durationMillis = 200,
                delayMillis = 140 + index * LinenMotion.STAGGER_STEP_MS,
                easing = LinenMotion.EmphasizedEasing,
            )
            else -> tween(
                durationMillis = 95,
                easing = LinenMotion.EmphasizedEasing,
            )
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
    val animMs = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 190

    val thumbOffsetState = animateFloatAsState(
        targetValue = if (checked) 18f else 0f,
        animationSpec = if (reducedMotion) tween(0) else LinenMotion.SwitchThumbSpring,
        label = "switchThumbX",
    )
    val thumbStretchState = animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 2.5f else 0f,
        animationSpec = LinenMotion.PressSpring,
        label = "switchThumbStretch",
    )
    val checkedProgressState = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "switchCheckedProgress",
    )
    val thumbColorState = animateColorAsState(
        targetValue = if (checked) colors.onCobalt else colors.switchOffThumb,
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "switchThumbColor",
    )
    val drawUncheckedRim = !colors.isDark && !checked
    val density = LocalDensity.current
    val borderStrokeObj = remember(density) { Stroke(width = with(density) { LinenCobaltStroke.control.toPx() }) }
    val uncheckedRimStrokeObj = remember(density) { Stroke(width = with(density) { LinenCobaltStroke.hairline.toPx() }) }

    Spacer(
        modifier = modifier
            .size(width = 42.dp, height = 24.dp)
            .drawBehind {
                val trackRadius = size.height / 2f
                val progress = checkedProgressState.value.coerceIn(0f, 1f)
                val trackColor = lerpColor(colors.well, colors.cobaltFill, progress)
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(trackRadius, trackRadius),
                )
                val borderStroke = borderStrokeObj.width
                val halfBorder = borderStroke / 2f
                val innerRadius = (trackRadius - halfBorder).coerceAtLeast(0f)
                val borderAlpha = (1f - progress).coerceIn(0f, 1f)
                if (borderAlpha > 0.01f) {
                    drawRoundRect(
                        color = colors.borderControl.copy(alpha = colors.borderControl.alpha * borderAlpha),
                        topLeft = Offset(halfBorder, halfBorder),
                        size = Size(size.width - borderStroke, size.height - borderStroke),
                        cornerRadius = CornerRadius(innerRadius, innerRadius),
                        style = borderStrokeObj,
                    )
                }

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

                // 零阴影纯光滑块
                drawRoundRect(
                    color = thumbColorState.value,
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbWidth, thumbDiameter),
                    cornerRadius = CornerRadius(thumbRadius, thumbRadius),
                )
                if (drawUncheckedRim) {
                    val rimStroke = uncheckedRimStrokeObj.width
                    val halfRim = rimStroke / 2f
                    drawRoundRect(
                        color = colors.borderControl,
                        topLeft = Offset(thumbLeft + halfRim, thumbTop + halfRim),
                        size = Size(thumbWidth - rimStroke, thumbDiameter - rimStroke),
                        cornerRadius = CornerRadius(
                            (thumbRadius - halfRim).coerceAtLeast(0f),
                            (thumbRadius - halfRim).coerceAtLeast(0f),
                        ),
                        style = uncheckedRimStrokeObj,
                    )
                }
            },
    )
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
    val motionProfile = ContainerMotionTokens.profileFor(rememberEffectiveMotionSpeed())
    val reducedMotion = !motionProfile.isContainerTransformEnabled
    val hasValidSelection = selectedIndex in options.indices
    val maxIndex = (options.size - 1).coerceAtLeast(0)

    var lastValidIndex by remember(options.size) {
        mutableIntStateOf(selectedIndex.coerceIn(0, maxIndex))
    }
    var movingRight by remember(options.size) { mutableStateOf(true) }
    var snapPosition by remember(options.size) { mutableStateOf(false) }
    var wasUnselected by remember(options.size) { mutableStateOf(!hasValidSelection) }

    if (hasValidSelection) {
        if (wasUnselected) {
            snapPosition = true
            lastValidIndex = selectedIndex
        } else if (selectedIndex != lastValidIndex) {
            snapPosition = false
            movingRight = selectedIndex > lastValidIndex
            lastValidIndex = selectedIndex
        } else {
            snapPosition = false
        }
        wasUnselected = false
    } else {
        snapPosition = false
        wasUnselected = true
    }

    val targetPos = lastValidIndex.toFloat()
    val leadSpec = tween<Float>(
        durationMillis = if (reducedMotion || snapPosition) 0 else motionProfile.segmentedLeadMs,
        easing = LinenMotion.EmphasizedEasing,
    )
    val trailSpec = tween<Float>(
        durationMillis = if (reducedMotion || snapPosition) 0 else motionProfile.segmentedTrailMs,
        easing = LinenMotion.EmphasizedEasing,
    )

    val leftProgressState = animateFloatAsState(
        targetValue = targetPos,
        animationSpec = if (movingRight) trailSpec else leadSpec,
        label = "segPillLeft",
    )
    val rightProgressState = animateFloatAsState(
        targetValue = targetPos,
        animationSpec = if (movingRight) leadSpec else trailSpec,
        label = "segPillRight",
    )
    val highlightAlphaState = animateFloatAsState(
        targetValue = if (hasValidSelection) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180,
            easing = LinenMotion.EmphasizedEasing,
        ),
        label = "segPillAlpha",
    )

    val thumbBg = colors.segmentedThumbBg
    val thumbBorder = colors.borderControl
    val trackBorder = colors.hairline
    val count = options.size

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(colors.well, CircleShape)
            .border(LinenCobaltStroke.hairline, trackBorder, CircleShape)
            .padding(3.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = highlightAlphaState.value
                    if (!reducedMotion && alpha > 0.005f && count > 0) {
                        val slotWidthPx = size.width / count
                        val lp = leftProgressState.value
                        val rp = rightProgressState.value
                        val minEdge = min(lp, rp)
                        val maxEdge = max(lp, rp)
                        val thumbH = size.height
                        val thumbLeft = minEdge * slotWidthPx
                        val thumbW = ((maxEdge - minEdge) * slotWidthPx + slotWidthPx).coerceAtLeast(thumbH)
                        val radius = thumbH / 2f

                        drawRoundRect(
                            color = thumbBg.copy(alpha = thumbBg.alpha * alpha),
                            topLeft = Offset(thumbLeft, 0f),
                            size = Size(thumbW, thumbH),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                        val strokePx = LinenCobaltStroke.control.toPx()
                        val halfStroke = strokePx / 2f
                        drawRoundRect(
                            color = thumbBorder.copy(alpha = thumbBorder.alpha * alpha),
                            topLeft = Offset(thumbLeft + halfStroke, halfStroke),
                            size = Size((thumbW - strokePx).coerceAtLeast(0f), (thumbH - strokePx).coerceAtLeast(0f)),
                            cornerRadius = CornerRadius(
                                (radius - halfStroke).coerceAtLeast(0f),
                                (radius - halfStroke).coerceAtLeast(0f),
                            ),
                            style = Stroke(width = strokePx),
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val slotInteraction = remember { MutableInteractionSource() }
                val fgColor by animateColorAsState(
                    targetValue = if (selected) colors.ink else colors.secondary,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180,
                        easing = LinenMotion.EmphasizedEasing,
                    ),
                    label = "segTextColor$index",
                )
                val reducedThumbModifier = if (reducedMotion && selected) {
                    Modifier
                        .background(thumbBg, LinenCobaltRadius.BadgeShape)
                        .border(LinenCobaltStroke.control, thumbBorder, LinenCobaltRadius.BadgeShape)
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(reducedThumbModifier)
                        .linenPressScale(slotInteraction, pressedScale = 0.985f)
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = null,
                            role = Role.RadioButton,
                        ) {
                            if (index != selectedIndex) {
                                haptics.tick()
                                onSelect(index)
                            }
                        }
                        .padding(horizontal = if (options.size >= 5) 2.dp else 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = fgColor,
                        fontFamily = LinenUiFont,
                        fontSize = if (options.size >= 5) 12.5.sp else 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        style = LinenCobaltTypography.rowSub,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
    val borderColor = if (selected) colors.cobaltFill else colors.borderControl

    Box(
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(bg)
            .border(LinenCobaltStroke.control, borderColor, CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontFamily = LinenUiFont,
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
    /** 选中时图标轻转角度（如设置齿轮可传 `32f`），默认 `0f` 不旋转 */
    val rotateDegreesOnSelect: Float = 0f,
)

/**
 * 悬浮 Tab 栏纯数学计算核（单一进度源，保证每帧总宽恒等、胶囊像素级对齐、无残字裁切与零漂移拖拽映射）。
 */
internal object FloatingTabBarMath {
    /** 文字延迟渐显阈值：槽位展开度低于 58% 时文字完全不可见，彻底杜绝半截残字 */
    const val LABEL_REVEAL_THRESHOLD = 0.58f
    private const val LABEL_REVEAL_SPAN = 1f - LABEL_REVEAL_THRESHOLD

    /** 模式 A（拖拽 / 相邻切页）下第 [index] 项的展开系数 e[i] ∈ [0, 1] */
    fun adjacentExpansion(progress: Float, index: Int): Float {
        return (1f - abs(progress - index.toFloat())).coerceIn(0f, 1f)
    }

    /** 模式 B（非相邻跨页直跳 0 ↔ 2）下第 [index] 项的展开系数 e[i] ∈ [0, 1]，中间项恒为 0f */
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

    /** 任意展开系数对应的实时槽宽：w[i] = wUnselected + (wSelected - wUnselected) * e[i] */
    fun slotWidth(
        expansion: Float,
        unselectedWidthPx: Float,
        selectedWidthPx: Float,
    ): Float = unselectedWidthPx + (selectedWidthPx - unselectedWidthPx) * expansion.coerceIn(0f, 1f)

    /** 模式 A 底层指示胶囊左偏移：progress * wUnselected */
    fun adjacentPillOffsetX(
        progress: Float,
        unselectedWidthPx: Float,
        maxIndex: Int,
    ): Float = progress.coerceIn(0f, maxIndex.toFloat()) * unselectedWidthPx

    /** 模式 B 底层指示胶囊左偏移：lerp(fromIndex * wUnselected, toIndex * wUnselected, jumpProgress) */
    fun jumpPillOffsetX(
        jumpProgress: Float,
        fromIndex: Int,
        toIndex: Int,
        unselectedWidthPx: Float,
    ): Float = lerp(
        fromIndex * unselectedWidthPx,
        toIndex * unselectedWidthPx,
        jumpProgress.coerceIn(0f, 1f),
    )

    /** 文字延迟阈值透明度曲线（e <= 0.58 严格为 0，随后套用 FastOutSlowIn 平滑淡入） */
    fun labelAlpha(expansion: Float): Float {
        val raw = ((expansion - LABEL_REVEAL_THRESHOLD) / LABEL_REVEAL_SPAN).coerceIn(0f, 1f)
        if (raw <= 0f) return 0f
        if (raw >= 1f) return 1f
        return FastOutSlowInEasing.transform(raw)
    }

    /** 1:1 绝对坐标拖拽进度映射（仅依赖固定常量，彻底杜绝坐标系漂移与抖动） */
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

    /** 基于当前各槽位真实展开系数解析点击命中的 Tab 索引 */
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
 * 极简紧凑型悬浮 Tab 栏（单一进度源 + 固定总宽自定义 Layout + 零延迟跟手拖拽切页）：
 * - 固定几何常数：`wUnselected = 58dp`、`wSelected = 114dp`、内边距 `5dp`（总宽恒定 `240dp × 58dp`）；
 * - 模式 A（拖拽 / 相邻切页）：由单一 `progress ∈ [0, 2]` 同步驱动槽宽、图标位、双图标淡切、文字渐显与底层指示胶囊；
 * - 模式 B（点击非相邻直跳 `0 ↔ 2`）：由单一 `jumpProgress ∈ [0, 1]` 同步驱动，中间项展开度恒为 `0f`，绝不闪出残字；
 * - 文本始终以完整宽度测量，配合 `e > 0.58` 延迟阈值与 `4dp` 轻位移渐显，彻底消灭水平裁切残字；
 * - 拖拽采用 1:1 绝对坐标映射 + `Animatable.snapTo()` 零延迟跟手、`VelocityTracker` 速度吸附（`±400 dp/s`）、跨档触感反馈与动画速度档位联动；
 * - 后方叠放 `104dp` 纯画布色渐变遮罩（上缘柔和渐隐，底栏区域严格 100% 不透明）彻底杜绝底部穿帮。
 */
@Composable
fun LinenBottomDockScrim(
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    // 底部 104dp 纯画布色渐变遮罩：上缘柔和渐隐，底栏下方（约 63% 起）严格 100% 不透明，杜绝胶囊下方与左右穿帮（不拦截触摸）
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
 * 带悬浮底栏的一级页面滚动区底部留白（今日 / 课表 / 设置统一入口）：
 * - 高度 = 渐隐遮罩 [LinenCobaltSpacing.bottomScrollClearance] + 导航栏安全区，确保末项完整滑出至底栏与遮罩之上；
 * - 收敛到单一组件，避免各页面散落 `navigationBarsPadding().height(...)` 硬编码。
 */
@Composable
fun LinenBottomDockContentSpacer(modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier
            .navigationBarsPadding()
            .height(LinenCobaltSpacing.bottomScrollClearance),
    )
}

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
    val motionOff = reducedMotion || effectiveMotionSpeed == MotionSpeedPreset.OFF

    // 干脆无过冲弹簧曲线（严格联动「设置 → 动画速度」四档配置）
    val snapSpringSpec: SpringSpec<Float> = remember(effectiveMotionSpeed) {
        when (effectiveMotionSpeed) {
            MotionSpeedPreset.ELEGANT -> spring(dampingRatio = 0.86f, stiffness = 360f, visibilityThreshold = 0.001f)
            MotionSpeedPreset.SNAPPY -> spring(dampingRatio = 0.85f, stiffness = 760f, visibilityThreshold = 0.001f)
            else -> spring(dampingRatio = 0.85f, stiffness = 520f, visibilityThreshold = 0.001f)
        }
    }
    val pillScaleSpringSpec: SpringSpec<Float> = remember(effectiveMotionSpeed) {
        when (effectiveMotionSpeed) {
            MotionSpeedPreset.ELEGANT -> spring(dampingRatio = 0.85f, stiffness = 380f, visibilityThreshold = 0.001f)
            MotionSpeedPreset.SNAPPY -> spring(dampingRatio = 0.84f, stiffness = 760f, visibilityThreshold = 0.001f)
            else -> spring(dampingRatio = 0.85f, stiffness = 540f, visibilityThreshold = 0.001f)
        }
    }

    // 固定几何常数：总内轨宽恒等于 wSelected + (count - 1) * wUnselected，彻底消灭外框跳动
    val defaultSelectedDp = 114.dp
    val defaultUnselectedDp = 58.dp
    val innerPadDp = 4.dp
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

    val iconBoxDp = 22.dp
    val iconBoxPx = with(density) { iconBoxDp.toPx() }
    val iconSelectedVisualPx = with(density) { 21.dp.toPx() }
    val iconLabelGapPx = with(density) { 6.dp.toPx() }
    val labelSlideMaxPx = with(density) { 4.dp.toPx() }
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
    val latestSnapSpring by rememberUpdatedState(snapSpringSpec)
    val latestScaleSpring by rememberUpdatedState(pillScaleSpringSpec)

    // 单一进度源状态（仅在 layout 放置阶段与 drawBehind 绘制阶段读取，动画全程 0 重组、0 重测）
    val progress = remember { Animatable(clampedSelected.toFloat()) }
    val jumpProgress = remember { Animatable(0f) }
    val pillScale = remember { Animatable(1f) }

    var isDragging by remember { mutableStateOf(false) }
    var isJumping by remember { mutableStateOf(false) }
    var jumpFromIndex by remember { mutableIntStateOf(clampedSelected) }
    var jumpToIndex by remember { mutableIntStateOf(clampedSelected) }
    var lastAnimatedTarget by remember { mutableIntStateOf(clampedSelected) }
    var activeTransitionJob by remember { mutableStateOf<Job?>(null) }
    var activeScaleJob by remember { mutableStateOf<Job?>(null) }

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
            isJumping -> lerp(jumpFromIndex.toFloat(), jumpToIndex.toFloat(), jumpProgress.value)
            !isDragging && latestSwipeActive && latestSwipeProvider != null ->
                latestSwipeProvider!!.invoke().coerceIn(0f, maxIndex.toFloat())
            else -> progress.value.coerceIn(0f, maxIndex.toFloat())
        }
    }

    fun currentExpansions(): FloatArray {
        return if (isJumping) {
            FloatArray(count) { i ->
                FloatingTabBarMath.jumpExpansion(jumpProgress.value, jumpFromIndex, jumpToIndex, i)
            }
        } else {
            val p = currentVisualProgress()
            FloatArray(count) { i ->
                FloatingTabBarMath.adjacentExpansion(p, i)
            }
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
                pillScale.animateTo(targetScale, latestScaleSpring)
            }
        }
    }

    fun animateToTarget(target: Int) {
        val clampedTarget = target.coerceIn(0, maxIndex)
        activeTransitionJob?.cancel()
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

        val visualP = currentVisualProgress()
        val nearest = visualP.roundToInt().coerceIn(0, maxIndex)
        val shouldUseJumpMode = if (isJumping) {
            // 跨页飞行中途若再次点击两端之一，沿模式 B 平滑续飞或折返，中间项始终保持收起
            (clampedTarget == jumpFromIndex || clampedTarget == jumpToIndex) &&
                abs(jumpToIndex - jumpFromIndex) > 1
        } else {
            abs(clampedTarget - nearest) > 1 && abs(visualP - nearest) < 0.35f
        }

        if (shouldUseJumpMode) {
            if (isJumping && clampedTarget == jumpFromIndex) {
                activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    jumpProgress.animateTo(0f, latestSnapSpring)
                    progress.snapTo(jumpFromIndex.toFloat())
                    isJumping = false
                    jumpProgress.snapTo(0f)
                }
            } else if (isJumping && clampedTarget == jumpToIndex) {
                activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    jumpProgress.animateTo(1f, latestSnapSpring)
                    progress.snapTo(jumpToIndex.toFloat())
                    isJumping = false
                    jumpProgress.snapTo(0f)
                }
            } else {
                jumpFromIndex = nearest
                jumpToIndex = clampedTarget
                activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    jumpProgress.snapTo(0f)
                    isJumping = true
                    jumpProgress.animateTo(1f, latestSnapSpring)
                    progress.snapTo(clampedTarget.toFloat())
                    isJumping = false
                    jumpProgress.snapTo(0f)
                }
            }
        } else {
            activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                if (isJumping) {
                    progress.snapTo(visualP.coerceIn(0f, maxIndex.toFloat()))
                    isJumping = false
                    jumpProgress.snapTo(0f)
                }
                progress.animateTo(clampedTarget.toFloat(), latestSnapSpring)
            }
        }
    }

    // 外部程序化切页（例如「查看课表」FAB、DeepLink、手势滑稳 Pager）同步到底栏；
    // 拖拽期或已由底栏主动发起同目标动画时跳过，杜绝双向打架。
    LaunchedEffect(clampedSelected, isDragging, isSwipeActive) {
        if (isDragging || isSwipeActive) return@LaunchedEffect
        if (clampedSelected != lastAnimatedTarget) {
            animateToTarget(clampedSelected)
        } else if (!isJumping && activeTransitionJob?.isActive != true && abs(progress.value - clampedSelected) > 0.001f) {
            if (latestMotionOff) {
                progress.snapTo(clampedSelected.toFloat())
            } else {
                progress.animateTo(clampedSelected.toFloat(), latestSnapSpring)
            }
        }
    }

    // 外部 Pager 手势滑结束瞬间，将 progress 对齐到最终落位，消除视觉跳变
    LaunchedEffect(isSwipeActive) {
        if (!isSwipeActive && !isDragging && !isJumping && activeTransitionJob?.isActive != true) {
            val endPos = latestSwipeProvider?.invoke()?.coerceIn(0f, maxIndex.toFloat())
            if (endPos != null) {
                progress.snapTo(endPos)
            }
            if (abs(progress.value - latestSelected) > 0.001f) {
                if (latestMotionOff) {
                    progress.snapTo(latestSelected.toFloat())
                } else {
                    progress.animateTo(latestSelected.toFloat(), latestSnapSpring)
                }
            }
            lastAnimatedTarget = latestSelected
        }
    }

    // C 方案「无界渐隐」：选中项为紧致墨黑胶囊丸，不再绘制外层托盘与外框
    val activePillBg = colors.invertedBg

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (showBottomScrim) {
            // 屏幕底端纯画布色渐变遮罩（默认位于悬浮底栏后方；当调用方在页面内自行置于 FAB 之下时可关闭）
            LinenBottomDockScrim(modifier = Modifier.align(Alignment.BottomCenter))
        }

        // 居中紧凑型零投影悬浮胶囊底栏（统一在此容器上处理点击与跟手拖拽手势）
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = LinenCobaltSpacing.floatingDockBottomMargin)
                .width(outerWidthDp)
                .height(LinenCobaltSpacing.bottomNavHeight)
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
                        var lastPos = downPos
                        val dragStartSelected = latestSelected
                        var lastDragProgress = currentVisualProgress()
                        var lastPreviewIndex = lastDragProgress.roundToInt().coerceIn(0, maxIndex)

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                lastPos = change.position
                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                if (!change.pressed) {
                                    completedCleanly = true
                                    break
                                }

                                val dx = change.position.x - downPos.x
                                if (!dragging && abs(dx) > touchSlop) {
                                    dragging = true
                                    isDragging = true
                                    latestOnDragStateChanged?.invoke(true)
                                    activeTransitionJob?.cancel()
                                    val startVisual = currentVisualProgress()
                                    lastPreviewIndex = startVisual.roundToInt().coerceIn(0, maxIndex)
                                    isJumping = false
                                    animateScaleTo(1.03f)
                                    change.consume()
                                }

                                if (dragging) {
                                    change.consume()
                                    val touchXInTrack = change.position.x - innerPadPx
                                    val nextProgress = FloatingTabBarMath.computeDragProgress(
                                        touchXInTrackPx = touchXInTrack,
                                        selectedWidthPx = selectedWidthPx,
                                        unselectedWidthPx = unselectedWidthPx,
                                        maxIndex = maxIndex,
                                    )
                                    lastDragProgress = nextProgress
                                    // UNDISPATCHED 同步 snapTo：当前触摸事件帧内零延迟跟手，绝无动画滞后
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        progress.snapTo(nextProgress)
                                    }
                                    val previewIndex = nextProgress.roundToInt().coerceIn(0, maxIndex)
                                    if (previewIndex != lastPreviewIndex) {
                                        lastPreviewIndex = previewIndex
                                        lastAnimatedTarget = previewIndex
                                        latestHaptics.click()
                                        // 滑动跨过分界线无需松手，立即实时切换页面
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
                                    dragStartSelected
                                }
                                if (completedCleanly && finalTarget != lastPreviewIndex) {
                                    latestHaptics.click()
                                }
                                isDragging = false
                                latestOnDragStateChanged?.invoke(false)
                                lastAnimatedTarget = finalTarget
                                animateScaleTo(1f)
                                activeTransitionJob?.cancel()
                                activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    if (latestMotionOff) {
                                        progress.snapTo(finalTarget.toFloat())
                                    } else {
                                        progress.animateTo(finalTarget.toFloat(), latestSnapSpring)
                                    }
                                }
                                // 仅当松手惯性进档或异常取消导致目标变化时补切一次，避免重复切同一页
                                if (finalTarget != lastPreviewIndex || finalTarget != latestSelected) {
                                    dispatchSelect(finalTarget, fromDragRelease = true)
                                }
                            } else if (completedCleanly) {
                                // 短按点击：根据当前槽位真实数学边界精准命中目标 Tab
                                val inVertical = lastPos.y >= -tapVerticalTolerancePx &&
                                    lastPos.y <= size.height + tapVerticalTolerancePx
                                val inHorizontal = lastPos.x >= -tapHorizontalTolerancePx &&
                                    lastPos.x <= size.width + tapHorizontalTolerancePx
                                if (inVertical && inHorizontal) {
                                    val hitIndex = FloatingTabBarMath.resolveTapIndex(
                                        touchXInTrackPx = lastPos.x - innerPadPx,
                                        expansions = currentExpansions(),
                                        unselectedWidthPx = unselectedWidthPx,
                                        selectedWidthPx = selectedWidthPx,
                                    )
                                    if (hitIndex != lastAnimatedTarget || hitIndex != latestSelected) {
                                        latestHaptics.tick()
                                        animateToTarget(hitIndex)
                                        dispatchSelect(hitIndex, fromDragRelease = false)
                                    }
                                }
                            }
                        }
                    }
                }
                .padding(innerPadDp),
        ) {
            Layout(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        // 底层滑动指示胶囊：与槽位共享同一进度源，任意帧下像素级严丝合缝
                        val pillLeft = if (isJumping) {
                            FloatingTabBarMath.jumpPillOffsetX(
                                jumpProgress = jumpProgress.value,
                                fromIndex = jumpFromIndex,
                                toIndex = jumpToIndex,
                                unselectedWidthPx = unselectedWidthPx,
                            )
                        } else {
                            val p = when {
                                isDragging -> progress.value
                                isSwipeActive && swipePositionProvider != null -> swipePositionProvider()
                                else -> progress.value
                            }
                            FloatingTabBarMath.adjacentPillOffsetX(
                                progress = p,
                                unselectedWidthPx = unselectedWidthPx,
                                maxIndex = maxIndex,
                            )
                        }.coerceIn(0f, (size.width - selectedWidthPx).coerceAtLeast(0f))

                        val pillW = selectedWidthPx.coerceAtMost(size.width)
                        val pillH = size.height
                        val pillR = pillH / 2f
                        val scaleFactor = pillScale.value
                        val pivot = Offset(pillLeft + pillW / 2f, pillH / 2f)

                        scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = pivot) {
                            drawRoundRect(
                                color = activePillBg,
                                topLeft = Offset(pillLeft, 0f),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillR, pillR),
                            )
                        }
                    },
                content = {
                    // 每个 Tab 固定产出 6 个直接子节点：语义槽 / 线性图标 / 实心纸色图标 / 实心墨底图标 /
                    // 纸色标签 / 墨底标签。两套实心内容按展开度交叉淡化，保证墨丸内外都有足够对比度。
                    items.forEachIndexed { index, item ->
                        Box(
                            modifier = Modifier.semantics(mergeDescendants = true) {
                                contentDescription = item.label
                                role = Role.Tab
                                this.selected = index == clampedSelected
                                onClick(label = item.label) {
                                    if (index != lastAnimatedTarget || index != clampedSelected) {
                                        haptics.tick()
                                        animateToTarget(index)
                                        dispatchSelect(index, fromDragRelease = false)
                                    }
                                    true
                                }
                            },
                        )
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = colors.tabUnselectedFg,
                            modifier = Modifier.size(iconBoxDp),
                        )
                        Icon(
                            imageVector = item.selectedIcon,
                            contentDescription = null,
                            tint = colors.secondary,
                            modifier = Modifier.size(iconBoxDp),
                        )
                        Icon(
                            imageVector = item.selectedIcon,
                            contentDescription = null,
                            tint = colors.invertedInk,
                            modifier = Modifier.size(iconBoxDp),
                        )
                        Text(
                            text = item.label,
                            color = colors.secondary,
                            fontFamily = LinenUiFont,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = item.label,
                            color = colors.invertedInk,
                            fontFamily = LinenUiFont,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                },
            ) { measurables, constraints ->
                val totalW = constraints.maxWidth
                val totalH = constraints.maxHeight
                val iconFixedPx = iconBoxPx.roundToInt().coerceAtLeast(1)
                val iconConstraints = Constraints.fixed(iconFixedPx, iconFixedPx)
                val labelConstraints = Constraints(
                    minWidth = 0,
                    maxWidth = Constraints.Infinity,
                    minHeight = 0,
                    maxHeight = totalH,
                )

                val semanticPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
                val outlinePlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
                val filledPaperPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
                val filledInkPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
                val labelPaperPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)
                val labelInkPlaceables = ArrayList<androidx.compose.ui.layout.Placeable>(count)

                for (i in 0 until count) {
                    val base = i * 6
                    val staticSlotW = if (i == clampedSelected) {
                        selectedWidthPx.roundToInt()
                    } else {
                        unselectedWidthPx.roundToInt()
                    }.coerceAtLeast(1)
                    semanticPlaceables.add(
                        measurables[base].measure(Constraints.fixed(staticSlotW, totalH)),
                    )
                    outlinePlaceables.add(measurables[base + 1].measure(iconConstraints))
                    filledPaperPlaceables.add(measurables[base + 2].measure(iconConstraints))
                    filledInkPlaceables.add(measurables[base + 3].measure(iconConstraints))
                    labelPaperPlaceables.add(measurables[base + 4].measure(labelConstraints))
                    labelInkPlaceables.add(measurables[base + 5].measure(labelConstraints))
                }

                // 仅在 layout placement 阶段读取进度值，动画每帧零重组、零重测
                layout(totalW, totalH) {
                    val jumping = isJumping
                    val jumpT = if (jumping) jumpProgress.value else 0f
                    val adjP = if (jumping) {
                        0f
                    } else if (isDragging) {
                        progress.value
                    } else if (isSwipeActive && swipePositionProvider != null) {
                        swipePositionProvider()
                    } else {
                        progress.value
                    }

                    var staticCursorX = 0
                    var cursorX = 0f
                    val selectedIconScale = iconSelectedVisualPx / iconBoxPx

                    for (i in 0 until count) {
                        // 静止语义槽（仅用于 TalkBack 焦点框）
                        val sem = semanticPlaceables[i]
                        sem.placeRelative(staticCursorX, 0)
                        staticCursorX += sem.width

                        val e = if (jumping) {
                            FloatingTabBarMath.jumpExpansion(jumpT, jumpFromIndex, jumpToIndex, i)
                        } else {
                            FloatingTabBarMath.adjacentExpansion(adjP, i)
                        }

                        val slotW = FloatingTabBarMath.slotWidth(e, unselectedWidthPx, selectedWidthPx)
                        val slotLeft = cursorX
                        cursorX += slotW

                        val outline = outlinePlaceables[i]
                        val filledPaper = filledPaperPlaceables[i]
                        val filledInk = filledInkPlaceables[i]
                        val labelPaper = labelPaperPlaceables[i]
                        val labelInk = labelInkPlaceables[i]

                        // 图标水平坐标：从「未选中槽正居中」平滑插值到「选中图文组合居中的左侧」
                        val iconLeftCollapsed = (slotW - outline.width) / 2f
                        val groupW = iconSelectedVisualPx + iconLabelGapPx + labelPaper.width
                        val groupLeft = (slotW - groupW) / 2f
                        val iconCenterExpanded = groupLeft + iconSelectedVisualPx / 2f
                        val iconLeftExpanded = iconCenterExpanded - outline.width / 2f

                        val iconX = (slotLeft + lerp(iconLeftCollapsed, iconLeftExpanded, e)).roundToInt()
                        val iconY = ((totalH - outline.height) / 2f).roundToInt()
                        val iconScale = lerp(1f, selectedIconScale, e)
                        val iconRot = items[i].rotateDegreesOnSelect * e

                        // 双图标原地平滑 Crossfade（二次曲线确保中点不发虚，端点严格为 0/1）
                        val outlineAlpha = (1f - e * e).coerceIn(0f, 1f)
                        val filledAlpha = (1f - (1f - e) * (1f - e)).coerceIn(0f, 1f)
                        // 墨丸覆盖权重：展开度越过 0.55 后，实心内容由「纸面安全色」淡入为「墨底反色」，
                        // 墨丸尚在半途时不会出现白字落在纸面上的低对比。
                        val inkWeight = ((e - 0.55f) / 0.45f).coerceIn(0f, 1f)
                        val paperWeight = 1f - inkWeight

                        outline.placeWithLayer(iconX, iconY) {
                            alpha = outlineAlpha
                            scaleX = iconScale
                            scaleY = iconScale
                            if (iconRot != 0f) rotationZ = iconRot
                        }
                        filledPaper.placeWithLayer(iconX, iconY) {
                            alpha = filledAlpha * paperWeight
                            scaleX = iconScale
                            scaleY = iconScale
                            if (iconRot != 0f) rotationZ = iconRot
                        }
                        filledInk.placeWithLayer(iconX, iconY) {
                            alpha = filledAlpha * inkWeight
                            scaleX = iconScale
                            scaleY = iconScale
                            if (iconRot != 0f) rotationZ = iconRot
                        }

                        // 文本完整测量不裁切：延迟阈值曲线 + 4dp 轻位移渐显；纸色/墨底两套颜色交叉淡化
                        val lblAlpha = FloatingTabBarMath.labelAlpha(e)
                        val lblSlideX = (1f - lblAlpha) * labelSlideMaxPx
                        val labelX = (slotLeft + groupLeft + iconSelectedVisualPx + iconLabelGapPx).roundToInt()
                        val labelY = ((totalH - labelPaper.height) / 2f).roundToInt()

                        labelPaper.placeWithLayer(labelX, labelY) {
                            alpha = lblAlpha * paperWeight
                            translationX = lblSlideX
                        }
                        labelInk.placeWithLayer(labelX, labelY) {
                            alpha = lblAlpha * inkWeight
                            translationX = lblSlideX
                        }
                    }
                }
            }
        }
    }
}

/**
 * 顶栏无投影正圆形图标按钮：
 * - `38dp` 正圆（`CircleShape`）+ `bgSubtle` 底 + `0.75dp borderControl` 超细描边，完全零阴影；
 * - 搭配 `0.985f` 清脆微缩与 `bgPressed` 按压反馈。
 */
@Composable
fun LinenTopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false,
) {
    val colors = LocalLinenColors.current
    val shape = CircleShape
    val bgColor = if (isAccent) colors.cobaltSoft else colors.well
    val borderColor = if (isAccent) colors.cobaltRest else colors.borderControl
    val fg = if (isAccent) colors.cobalt else colors.ink

    val surfaceModifier = Modifier
        .clip(shape)
        .background(bgColor)
        .border(LinenCobaltStroke.control, borderColor, shape)

    JellyInteractive(
        spec = JellyTouchSpec.Circular,
        shape = shape,
        luminousOverlayColor = if (isAccent) colors.cobalt.copy(alpha = 0.08f) else colors.bgPressed.copy(alpha = 0.7f),
        luminousRimColor = if (isAccent) colors.cobaltRest else colors.borderControl,
        onClick = onClick,
        modifier = modifier.size(38.dp),
        surfaceModifier = surfaceModifier,
        hapticOnPress = true,
        hapticOnClick = true,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(18.dp),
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
