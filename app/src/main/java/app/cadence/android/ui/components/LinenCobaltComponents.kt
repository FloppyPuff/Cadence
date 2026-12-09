package app.cadence.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import app.cadence.android.ui.motion.ContainerMotionTokens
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.ui.draw.dropShadow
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
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpOffset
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
            val topHairlineColor = if (colors.isDark) Color(0x12FFFFFF) else Color(0x0D000000)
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
                            val hairlineHeight = 0.5.dp.toPx()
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
                color = colors.secondary,
                style = LinenCobaltTypography.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp),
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
                    Spacer(Modifier.width(10.dp))
                }
                trailingContent()
            }
        }
        Spacer(Modifier.height(9.dp))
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
        color = colors.secondary,
        style = LinenCobaltTypography.caption,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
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
                width = if (colors.isDark) 0.75.dp else 0.6.dp,
                color = colors.hairline.copy(alpha = if (colors.isDark) 0.55f else 0.58f),
                shape = LinenCobaltRadius.CardShape,
            ),
        content = content,
    )
}

@Composable
fun LinenInsetDivider(modifier: Modifier = Modifier) {
    val dividerColor = LocalLinenColors.current.hairline.copy(alpha = 0.72f)
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(0.6.dp)
            .drawBehind {
                val startX = LinenCobaltSpacing.insetDividerStart.toPx()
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
    val dividerColor = LocalLinenColors.current.hairline.copy(alpha = 0.72f)
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(0.6.dp)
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
    pressedScale: Float = 0.96f,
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
 * 轻量按压高亮：在 drawBehind 绘制一层低透明度反馈色，替代 indication = null 时的零视觉反馈。
 */
@Composable
fun Modifier.linenPressHighlight(
    interactionSource: InteractionSource,
    color: Color = LocalLinenColors.current.ink,
    maxAlpha: Float = if (LocalLinenColors.current.isDark) 0.06f else 0.045f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val alphaState = animateFloatAsState(
        targetValue = if (isPressed) maxAlpha else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 60 else 160),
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
    val (targetBg, targetFg) = when (tone) {
        LinenPillTone.DANGER -> colors.dangerSoft to colors.danger
        LinenPillTone.COBALT -> colors.cobaltSoft to colors.cobalt
        LinenPillTone.NEUTRAL -> colors.well to colors.secondary
    }
    val bgState = animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 200),
        label = "linenPillBg",
    )
    val fg by animateColorAsState(
        targetValue = targetFg,
        animationSpec = tween(durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 200),
        label = "linenPillFg",
    )

    Box(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier.linenPressScale(interactionSource, pressedScale = 0.94f)
                } else {
                    Modifier
                }
            )
            .clip(LinenCobaltRadius.PillShape)
            .drawBehind { drawRect(bgState.value) }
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
            .padding(horizontal = 8.5.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS)) togetherWith
                        fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
                } else {
                    (fadeIn(tween(180, easing = LinenMotion.EmphasizedEasing)) +
                        slideInVertically(tween(180, easing = LinenMotion.EmphasizedEasing)) { it / 3 }) togetherWith
                        (fadeOut(tween(120, easing = LinenMotion.EmphasizedEasing)) +
                            slideOutVertically(tween(120, easing = LinenMotion.EmphasizedEasing)) { -it / 3 })
                }
            },
            label = "linenPillText",
        ) { value ->
            Text(
                text = value,
                color = fg,
                style = LinenCobaltTypography.countPill.copy(fontSize = 12.sp),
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
    val animMs = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 220
    val bgState = animateColorAsState(
        targetValue = if (isSuccess) colors.successSoft else colors.cobaltSoft,
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "statusBadgeBg",
    )
    val fg by animateColorAsState(
        targetValue = if (isSuccess) colors.success else colors.cobalt,
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "statusBadgeFg",
    )

    Row(
        modifier = modifier
            .drawBehind {
                val r = size.height / 2f
                drawRoundRect(
                    color = bgState.value,
                    cornerRadius = CornerRadius(r, r),
                )
            }
            .padding(horizontal = 9.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = isSuccess,
            enter = if (reducedMotion) {
                fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
            } else {
                expandHorizontally(tween(200, easing = LinenMotion.EmphasizedEasing)) +
                    fadeIn(tween(180)) +
                    scaleIn(initialScale = 0.4f, animationSpec = LinenMotion.PopSpring)
            },
            exit = if (reducedMotion) {
                fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
            } else {
                fadeOut(tween(120)) +
                    scaleOut(targetScale = 0.4f, animationSpec = tween(120)) +
                    shrinkHorizontally(tween(180, easing = LinenMotion.EmphasizedEasing))
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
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
                style = LinenCobaltTypography.countPill.copy(fontFamily = LinenUiFont, fontSize = 12.sp),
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
    private val isDark: Boolean,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        LinenRowPressNode(interactionSource, isDark)
}

private class LinenRowPressNode(
    private val interactionSource: InteractionSource,
    private val isDark: Boolean,
) : Modifier.Node(), DrawModifierNode {
    private val maxAlpha = if (isDark) 0.06f else 0.04f
    private val tintColor = if (isDark) Color.White else Color.Black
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
                            anim.animateTo(maxAlpha, tween(50)) {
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
        drawContent()
        if (currentAlpha > 0.001f) {
            drawRect(tintColor.copy(alpha = currentAlpha))
        }
    }
}

private val LightRowPressIndication = LinenRowPressIndication(isDark = false)
private val DarkRowPressIndication = LinenRowPressIndication(isDark = true)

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
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = if (colors.isDark) DarkRowPressIndication else LightRowPressIndication,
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
        Box(
            modifier = Modifier
                .size(LinenCobaltSpacing.iconSlot)
                .background(colors.well, androidx.compose.foundation.shape.RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                leadingIcon != null -> leadingIcon()
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.size(17.5.dp),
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
        if (trailingText != null) {
            Spacer(Modifier.width(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trailingDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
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
                tint = colors.tertiary.copy(alpha = 0.75f),
                modifier = Modifier.size(16.dp),
            )
        } else if (showChevron) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.tertiary,
                modifier = Modifier.size(18.dp),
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
                        modifier = Modifier.size(20.dp),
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
                    .linenPressScale(rowInteraction, pressedScale = 0.96f)
                    .drawBehind {
                        val r = size.height / 2f
                        drawRoundRect(
                            color = capsuleBgState.value,
                            cornerRadius = CornerRadius(r, r),
                        )
                    }
                    .padding(
                        start = if (capsuleValue != null) 10.dp else 7.dp,
                        end = 7.dp,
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
                                LinenCobaltTypography.mono.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            } else {
                                LinenCobaltTypography.rowSub.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            },
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(3.dp))
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = arrowTint,
                    modifier = Modifier
                        .size(16.dp)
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
            .defaultMinSize(minHeight = 52.dp)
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
            modifier = Modifier
                .size(LinenCobaltSpacing.iconSlot)
                .background(colors.well, androidx.compose.foundation.shape.RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(17.5.dp),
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
    val animMs = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 220

    val thumbOffsetState = animateFloatAsState(
        targetValue = if (checked) 18f else 0f,
        animationSpec = if (reducedMotion) tween(0) else LinenMotion.SwitchThumbSpring,
        label = "switchThumbX",
    )
    // 按下时滑块向轨道内侧轻度拉长 3.5dp，放手弹回，带来原生旗舰级物理阻尼手感
    val thumbStretchState = animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 3.5f else 0f,
        animationSpec = LinenMotion.PressSpring,
        label = "switchThumbStretch",
    )
    val checkedProgressState = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "switchCheckedProgress",
    )
    val thumbColorState = animateColorAsState(
        targetValue = when {
            checked -> colors.onCobalt
            colors.isDark -> colors.secondary
            else -> Color.White
        },
        animationSpec = tween(durationMillis = animMs, easing = LinenMotion.EmphasizedEasing),
        label = "switchThumbColor",
    )
    val drawUncheckedRim = !colors.isDark && !checked

    Spacer(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .drawBehind {
                val trackRadius = size.height / 2f
                val progress = checkedProgressState.value.coerceIn(0f, 1f)
                // 开启轨道采用与主按钮一致的纵向微渐变，关闭态平滑过渡回 well
                val trackTop = lerpColor(colors.well, colors.primaryGradientTop, progress)
                val trackBottom = lerpColor(colors.well, colors.primaryGradientBottom, progress)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(trackTop, trackBottom)),
                    cornerRadius = CornerRadius(trackRadius, trackRadius),
                )
                val borderStroke = 0.85.dp.toPx()
                val halfBorder = borderStroke / 2f
                val innerRadius = (trackRadius - halfBorder).coerceAtLeast(0f)
                val rimTop = lerpColor(colors.hairline, colors.primaryRimTop, progress)
                val rimBottom = lerpColor(colors.hairline, colors.primaryRimBottom, progress)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(rimTop, rimBottom)),
                    topLeft = Offset(halfBorder, halfBorder),
                    size = Size(size.width - borderStroke, size.height - borderStroke),
                    cornerRadius = CornerRadius(innerRadius, innerRadius),
                    style = Stroke(width = borderStroke),
                )

                val padPx = 3.dp.toPx()
                val thumbDiameter = 20.dp.toPx()
                val thumbRadius = thumbDiameter / 2f
                val maxTravelPx = 18.dp.toPx()
                val offsetPx = thumbOffsetState.value.dp.toPx().coerceIn(0f, maxTravelPx)
                val stretchPx = thumbStretchState.value.dp.toPx()
                val travelRatio = (offsetPx / maxTravelPx).coerceIn(0f, 1f)
                // 靠近左端向右伸展，靠近右端向左伸展，确保始终不越出轨道边距
                val thumbLeft = (padPx + offsetPx - stretchPx * travelRatio)
                    .coerceIn(padPx, size.width - padPx - thumbDiameter - stretchPx)
                val thumbWidth = thumbDiameter + stretchPx
                val thumbTop = (size.height - thumbDiameter) / 2f

                // 白色圆形滑块轻微立体投影（双层偏移柔影，零离屏模糊开销）
                val outerShadowOffset = 1.6.dp.toPx()
                val outerExpand = 0.8.dp.toPx()
                drawRoundRect(
                    color = colors.switchThumbShadowColor.copy(alpha = colors.switchThumbShadowAlpha * 0.42f),
                    topLeft = Offset(thumbLeft - outerExpand / 2f, thumbTop + outerShadowOffset),
                    size = Size(thumbWidth + outerExpand, thumbDiameter),
                    cornerRadius = CornerRadius(thumbRadius, thumbRadius),
                )
                val innerShadowOffset = 0.8.dp.toPx()
                drawRoundRect(
                    color = colors.switchThumbShadowColor.copy(alpha = colors.switchThumbShadowAlpha * 0.65f),
                    topLeft = Offset(thumbLeft, thumbTop + innerShadowOffset),
                    size = Size(thumbWidth, thumbDiameter),
                    cornerRadius = CornerRadius(thumbRadius, thumbRadius),
                )

                drawRoundRect(
                    color = thumbColorState.value,
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbWidth, thumbDiameter),
                    cornerRadius = CornerRadius(thumbRadius, thumbRadius),
                )
                if (drawUncheckedRim) {
                    val rimStroke = 0.5.dp.toPx()
                    val halfRim = rimStroke / 2f
                    drawRoundRect(
                        color = colors.neutralBtnBorder.copy(alpha = 0.85f),
                        topLeft = Offset(thumbLeft + halfRim, thumbTop + halfRim),
                        size = Size(thumbWidth - rimStroke, thumbDiameter - rimStroke),
                        cornerRadius = CornerRadius(
                            (thumbRadius - halfRim).coerceAtLeast(0f),
                            (thumbRadius - halfRim).coerceAtLeast(0f),
                        ),
                        style = Stroke(width = rimStroke),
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

    val thumbBg = if (colors.isDark) Color(0xFF2E323D) else Color.White
    val thumbBorder = if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.ink.copy(alpha = 0.08f)
    val trackBorder = if (colors.isDark) colors.hairline.copy(alpha = 0.5f) else colors.ink.copy(alpha = 0.04f)
    val count = options.size

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(colors.well, CircleShape)
            .border(0.6.dp, trackBorder, CircleShape)
            .padding(3.dp),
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
                        val spread = (maxEdge - minEdge).coerceIn(0f, max(1f, count - 1f))
                        val stretchFactor = (spread / 0.35f).coerceIn(0f, 1f)
                        val thumbH = size.height * (1f - 0.10f * stretchFactor)
                        val thumbTop = (size.height - thumbH) / 2f
                        val thumbLeft = minEdge * slotWidthPx
                        val thumbW = ((maxEdge - minEdge) * slotWidthPx + slotWidthPx).coerceAtLeast(thumbH)
                        val radius = thumbH / 2f

                        drawRoundRect(
                            color = thumbBg.copy(alpha = thumbBg.alpha * alpha),
                            topLeft = Offset(thumbLeft, thumbTop),
                            size = Size(thumbW, thumbH),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                        val strokePx = 0.6.dp.toPx()
                        val halfStroke = strokePx / 2f
                        drawRoundRect(
                            color = thumbBorder.copy(alpha = thumbBorder.alpha * alpha),
                            topLeft = Offset(thumbLeft + halfStroke, thumbTop + halfStroke),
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
                        durationMillis = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 220,
                        easing = LinenMotion.EmphasizedEasing,
                    ),
                    label = "segTextColor$index",
                )
                val reducedThumbModifier = if (reducedMotion && selected) {
                    Modifier
                        .background(thumbBg, CircleShape)
                        .border(0.6.dp, thumbBorder, CircleShape)
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(reducedThumbModifier)
                        .linenPressScale(slotInteraction, pressedScale = 0.95f)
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
                        fontSize = if (options.size >= 5) 13.sp else 13.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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
        selected -> colors.cobalt
        idleOnPaper -> colors.card
        else -> colors.well
    }
    val fg = if (selected) colors.onCobalt else colors.text

    Box(
        modifier = modifier
            .height(34.dp)
            .clip(LinenCobaltRadius.PillShape)
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontFamily = LinenUiFont,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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

private val TAB_BAR_HEIGHT = 54.dp
private val TAB_BAR_PADDING = 5.dp
private val TAB_COLLAPSED_WIDTH = 56.dp
private val TAB_EXPANDED_WIDTH = 112.dp
private val TAB_SLOT_GAP = 2.dp

/**
 * 方案 B：横向展开极简液态胶囊悬浮导航栏（零抖动总宽恒定 + 120Hz 零重组）：
 * - 未选中槽位 `56.dp` 仅居中显示 `21.dp` 统一线宽空心图标；选中槽位平滑横向展开至 `112.dp` 显示实心图标 + 横排文字；
 * - 自定义权重归一化 `Layout` 保证所有槽位宽度之和在任意动画帧严格恒定（3 Tab 总宽恒 `238.dp`），连续快点零抖动；
 * - 底层独立液态玻璃滑块在 `drawBehind` 实时追踪，支持点击飞跃、全栏跟手拖拽、高阻尼越界橡皮筋与速度驱动果冻形变。
 */
@Composable
fun LinenFloatingTabBar(
    items: List<LinenTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    swipePositionProvider: (() -> Float)? = null,
    isSwipeActive: Boolean = false,
    barWidth: Dp? = null,
    onBarTopPositioned: ((Float) -> Unit)? = null,
) {
    if (items.isEmpty()) return

    val tabCount = items.size
    val maxIndex = (tabCount - 1).coerceAtLeast(0)
    val clampedSelected = selectedIndex.coerceIn(0, maxIndex)
    val effectiveBarWidth = barWidth ?: (
        TAB_COLLAPSED_WIDTH * (tabCount - 1) +
            TAB_EXPANDED_WIDTH +
            TAB_SLOT_GAP * (tabCount - 1) +
            TAB_BAR_PADDING * 2
        )

    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val motionProfile = ContainerMotionTokens.profileFor(rememberEffectiveMotionSpeed())
    val reducedMotion = !motionProfile.isContainerTransformEnabled
    val tabExpandSpring by rememberUpdatedState(motionProfile.tabExpandSpring)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentSelectedIndex by rememberUpdatedState(clampedSelected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnBarTopPositioned by rememberUpdatedState(onBarTopPositioned)

    var isDragging by remember { mutableStateOf(false) }
    var dragVisualIndex by remember { mutableIntStateOf(clampedSelected) }
    var rowWidthPx by remember(effectiveBarWidth) {
        mutableFloatStateOf(with(density) { (effectiveBarWidth - TAB_BAR_PADDING * 2).toPx() })
    }

    val visualSelectedIndex = if (isDragging) dragVisualIndex else clampedSelected

    // 零重组液态滑块与各槽位展开权重（均保存在 Animatable 中，仅在 Layout 测量与 drawBehind/graphicsLayer 消费）
    val expandWeights = remember(tabCount) {
        List(tabCount) { idx -> Animatable(if (idx == clampedSelected) 1f else 0f) }
    }
    val rawWeightsBuf = remember(tabCount) { FloatArray(tabCount) }
    val normWeightsBuf = remember(tabCount) { FloatArray(tabCount) }

    val capsulePos = remember { Animatable(clampedSelected.toFloat()) }
    val overscrollNorm = remember { Animatable(0f) }
    val dragBoost = remember { Animatable(0f) }
    val velocityStretch = remember { Animatable(0f) }

    // 驱动各槽位在 56.dp <-> 112.dp 之间平滑横向展开/收起（随全局动画速度档位联动）
    LaunchedEffect(visualSelectedIndex, reducedMotion) {
        val springSpec = tabExpandSpring
        for (i in 0 until tabCount) {
            val target = if (i == visualSelectedIndex) 1f else 0f
            launch {
                if (reducedMotion) {
                    expandWeights[i].snapTo(target)
                } else {
                    expandWeights[i].animateTo(target, springSpec)
                }
            }
        }
    }

    // 非拖拽态切换 Tab 时驱动底层液态胶囊追随与速度微果冻拉伸（随全局动画速度档位联动）
    LaunchedEffect(clampedSelected, reducedMotion) {
        if (isDragging) return@LaunchedEffect
        dragVisualIndex = clampedSelected
        val target = clampedSelected.toFloat()
        val leapDist = abs(target - capsulePos.value)
        if (reducedMotion || leapDist < 0.01f) {
            capsulePos.snapTo(target)
            overscrollNorm.snapTo(0f)
            velocityStretch.snapTo(0f)
        } else {
            val springSpec = tabExpandSpring
            val impulse = (leapDist * 0.65f).coerceIn(0.38f, 1f)
            launch {
                velocityStretch.snapTo(impulse)
                velocityStretch.animateTo(0f, springSpec)
            }
            capsulePos.animateTo(target, springSpec)
        }
    }

    val capsuleBgBrush = remember(colors.tabCapsuleTop, colors.tabCapsuleBottom) {
        Brush.verticalGradient(listOf(colors.tabCapsuleTop, colors.tabCapsuleBottom))
    }
    val capsuleGlowColor = colors.tabCapsuleGlow
    val capsuleRimBrush = remember(colors.tabCapsuleRimTop, colors.tabCapsuleRimBottom) {
        Brush.verticalGradient(listOf(colors.tabCapsuleRimTop, colors.tabCapsuleRimBottom))
    }

    val outerShadowModifier = Modifier.dropShadow(
        shape = CircleShape,
        shadow = Shadow(
            radius = 24.dp,
            color = colors.floatingShadowColor,
            offset = DpOffset(0.dp, 8.dp),
            alpha = colors.floatingShadowAlpha,
        ),
    )
    val outerSurfaceBrush = remember(colors.tabBarSurfaceTop, colors.tabBarSurfaceBottom) {
        Brush.verticalGradient(listOf(colors.tabBarSurfaceTop, colors.tabBarSurfaceBottom))
    }
    val outerRimBrush = remember(colors.tabBarRimTop, colors.tabBarRimBottom) {
        Brush.verticalGradient(listOf(colors.tabBarRimTop, colors.tabBarRimBottom))
    }
    val bottomPaper = colors.paper
    val bottomScrimFadeEndPx = with(density) { 27.dp.toPx() }
    val bottomScrimBrush = remember(bottomPaper, bottomScrimFadeEndPx) {
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, bottomPaper),
            startY = 0f,
            endY = bottomScrimFadeEndPx,
        )
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val fadeH = bottomScrimFadeEndPx.coerceAtMost(size.height)
                    drawRect(
                        brush = bottomScrimBrush,
                        size = Size(size.width, fadeH),
                    )
                    if (size.height > fadeH) {
                        drawRect(
                            color = bottomPaper,
                            topLeft = Offset(0f, fadeH),
                            size = Size(size.width, size.height - fadeH),
                        )
                    }
                }
                .navigationBarsPadding()
                .height(38.dp),
        )
        Box(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin, top = 8.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(effectiveBarWidth)
                    .height(TAB_BAR_HEIGHT)
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            currentOnBarTopPositioned?.invoke(coords.boundsInRoot().top)
                        }
                    }
                    .then(outerShadowModifier)
                    .background(outerSurfaceBrush, CircleShape)
                    .border(0.8.dp, outerRimBrush, CircleShape)
                    .pointerInput(density, haptics, tabCount, reducedMotion) {
                        if (tabCount <= 1) return@pointerInput
                        val touchSlop = viewConfiguration.touchSlop
                        val collapsedStepPx = with(density) { (TAB_COLLAPSED_WIDTH + TAB_SLOT_GAP).toPx() }
                        val quickFlingVelocityPx = with(density) { 280.dp.toPx() }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            var dragStarted = false
                            var rawProgress = currentSelectedIndex.toFloat()
                            var liveTargetIndex = currentSelectedIndex
                            var resolvedTargetIndex = currentSelectedIndex

                            if (!reducedMotion) {
                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    dragBoost.animateTo(0.55f, LinenMotion.JellyPressSpring)
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.changedToUpIgnoreConsumed()) {
                                        tracker.addPosition(change.uptimeMillis, change.position)
                                        if (dragStarted) {
                                            val velocityX = tracker.calculateVelocity().x
                                            val clampedPos = rawProgress.coerceIn(0f, maxIndex.toFloat())
                                            val finalIndex = when {
                                                velocityX > quickFlingVelocityPx ->
                                                    ceil(clampedPos).toInt().coerceIn(0, maxIndex)
                                                velocityX < -quickFlingVelocityPx ->
                                                    kotlin.math.floor(clampedPos).toInt().coerceIn(0, maxIndex)
                                                else ->
                                                    clampedPos.roundToInt().coerceIn(0, maxIndex)
                                            }
                                            dragVisualIndex = finalIndex
                                            resolvedTargetIndex = finalIndex
                                            if (finalIndex != currentSelectedIndex) {
                                                haptics.tick()
                                                currentOnSelect(finalIndex)
                                            }
                                        }
                                        break
                                    }
                                    if (!change.pressed) break

                                    val totalDx = change.position.x - down.position.x
                                    val totalDy = change.position.y - down.position.y
                                    if (!dragStarted) {
                                        if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                            dragStarted = true
                                            isDragging = true
                                            rawProgress = currentSelectedIndex.toFloat()
                                            liveTargetIndex = currentSelectedIndex
                                            dragVisualIndex = currentSelectedIndex
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            if (!reducedMotion) {
                                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                    dragBoost.animateTo(1f, LinenMotion.JellyPressSpring)
                                                }
                                            }
                                        } else if (abs(totalDy) > touchSlop) {
                                            break
                                        }
                                    } else {
                                        val deltaX = change.positionChange().x
                                        change.consume()
                                        tracker.addPosition(change.uptimeMillis, change.position)
                                        // 以展开胶囊横向步进（56dp + 2dp = 58dp）映射，使胶囊精准跟手
                                        val effectiveStepPx = collapsedStepPx.coerceAtLeast(1f)
                                        rawProgress += deltaX / effectiveStepPx

                                        val clampedPos = rawProgress.coerceIn(0f, maxIndex.toFloat())
                                        // 边界高阻尼 tanh 橡皮筋越界（damping = 2.6f）
                                        val edgeOver = when {
                                            rawProgress < 0f -> -JellyPhysics.rubberBand(-rawProgress, 1f, 2.6f)
                                            rawProgress > maxIndex -> JellyPhysics.rubberBand(rawProgress - maxIndex, 1f, 2.6f)
                                            else -> 0f
                                        }
                                        val instVelNorm = (abs(deltaX) / (effectiveStepPx * 0.25f)).coerceIn(0f, 1f)
                                        val targetStretch = max(instVelNorm, abs(edgeOver) * 0.65f).coerceIn(0f, 1f)

                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            capsulePos.snapTo(clampedPos)
                                            overscrollNorm.snapTo(edgeOver)
                                            val smoothed = velocityStretch.value * 0.58f + targetStretch * 0.42f
                                            velocityStretch.snapTo(smoothed)
                                        }

                                        val crossedIndex = when {
                                            clampedPos >= liveTargetIndex + 0.50f ->
                                                (liveTargetIndex + 1).coerceAtMost(maxIndex)
                                            clampedPos <= liveTargetIndex - 0.50f ->
                                                (liveTargetIndex - 1).coerceAtLeast(0)
                                            else -> liveTargetIndex
                                        }
                                        if (crossedIndex != liveTargetIndex) {
                                            liveTargetIndex = crossedIndex
                                            resolvedTargetIndex = crossedIndex
                                            dragVisualIndex = crossedIndex
                                            if (crossedIndex != currentSelectedIndex) {
                                                haptics.tick()
                                                currentOnSelect(crossedIndex)
                                            }
                                        }
                                    }
                                }
                            } finally {
                                val wasDragging = dragStarted
                                isDragging = false
                                val springSpec = tabExpandSpring
                                scope.launch {
                                    overscrollNorm.animateTo(0f, springSpec)
                                }
                                scope.launch {
                                    velocityStretch.animateTo(0f, springSpec)
                                }
                                scope.launch {
                                    dragBoost.animateTo(0f, springSpec)
                                }
                                if (wasDragging) {
                                    val settleTarget = resolvedTargetIndex.toFloat()
                                    scope.launch {
                                        capsulePos.animateTo(settleTarget, springSpec)
                                    }
                                }
                            }
                        }
                    }
                    .padding(TAB_BAR_PADDING),
            ) {
                Layout(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { size -> rowWidthPx = size.width.toFloat() }
                        .drawBehind {
                            if (!reducedMotion) {
                                val gapPx = TAB_SLOT_GAP.toPx()
                                val totalGapPx = gapPx * (tabCount - 1)
                                val collapsedPx = TAB_COLLAPSED_WIDTH.toPx()
                                val expandedPx = (size.width - totalGapPx - collapsedPx * (tabCount - 1))
                                    .coerceAtLeast(size.height)
                                val stepPx = collapsedPx + gapPx

                                val liveSwipe = if (isSwipeActive && !isDragging) {
                                    swipePositionProvider?.invoke()?.coerceIn(0f, maxIndex.toFloat())
                                } else {
                                    null
                                }
                                val pos = liveSwipe ?: capsulePos.value
                                val over = if (liveSwipe != null) 0f else overscrollNorm.value
                                val boost = if (liveSwipe != null) 0f else dragBoost.value.coerceIn(0f, 1.2f)

                                val stretchInput = if (liveSwipe != null) {
                                    (abs(liveSwipe - liveSwipe.roundToInt()) * 2f).coerceIn(0f, 1f) * 0.65f
                                } else {
                                    val distGap = abs(clampedSelected.toFloat() - pos).coerceIn(0f, 1f) * 0.55f
                                    max(velocityStretch.value, distGap).coerceIn(0f, 1f)
                                }
                                // 速度驱动微幅果冻形变：scaleX 最高 1.045f，scaleY 微压至 0.97f（细腻克制）
                                val (velScaleX, velScaleY) = JellyPhysics.computeTabVelocityStretch(
                                    velocityNormalized = stretchInput,
                                    maxStretchX = 0.045f,
                                    maxCompressY = 0.03f,
                                )
                                val dragSwell = 1f + 0.015f * boost
                                val edgeStretchX = 1f + abs(over) * 0.02f
                                val finalScaleX = (velScaleX * dragSwell * edgeStretchX).coerceAtMost(1.06f)
                                val finalScaleY = (velScaleY * dragSwell).coerceIn(0.96f, 1.02f)

                                val pillW = (expandedPx * finalScaleX).coerceAtLeast(size.height)
                                val pillH = (size.height * finalScaleY).coerceAtMost(size.height * 1.04f)
                                val overscrollPx = over * 4.dp.toPx()
                                val centerX = pos * stepPx + expandedPx / 2f + overscrollPx
                                val pillLeft = centerX - pillW / 2f
                                val pillTop = (size.height - pillH) / 2f
                                val radius = pillH / 2f

                                // 1. 冰蓝 / 深靛蓝微渐变液态胶囊底
                                drawRoundRect(
                                    brush = capsuleBgBrush,
                                    topLeft = Offset(pillLeft, pillTop),
                                    size = Size(pillW, pillH),
                                    cornerRadius = CornerRadius(radius, radius),
                                )
                                // 2. 拖拽期柔和透亮高光
                                val glowAlpha = boost.coerceIn(0f, 1f)
                                if (glowAlpha > 0.005f) {
                                    drawRoundRect(
                                        color = capsuleGlowColor.copy(alpha = capsuleGlowColor.alpha * glowAlpha),
                                        topLeft = Offset(pillLeft, pillTop),
                                        size = Size(pillW, pillH),
                                        cornerRadius = CornerRadius(radius, radius),
                                    )
                                }
                                // 3. 0.8dp 顶部受光渐隐高光描边（同心圆角）
                                val rimStroke = 0.8.dp.toPx()
                                val halfRim = rimStroke / 2f
                                drawRoundRect(
                                    brush = capsuleRimBrush,
                                    topLeft = Offset(pillLeft + halfRim, pillTop + halfRim),
                                    size = Size(
                                        (pillW - rimStroke).coerceAtLeast(0f),
                                        (pillH - rimStroke).coerceAtLeast(0f),
                                    ),
                                    cornerRadius = CornerRadius(
                                        (radius - halfRim).coerceAtLeast(0f),
                                        (radius - halfRim).coerceAtLeast(0f),
                                    ),
                                    style = Stroke(width = rimStroke),
                                )
                            }
                        },
                    content = {
                        items.forEachIndexed { index, item ->
                            val selected = index == visualSelectedIndex
                            val tabInteraction = remember { MutableInteractionSource() }
                            val iconBounce = remember { Animatable(1f) }
                            var wasSelected by remember { mutableStateOf(selected) }
                            LaunchedEffect(selected) {
                                if (selected && !wasSelected && !reducedMotion) {
                                    iconBounce.snapTo(0.92f)
                                    iconBounce.animateTo(1f, animationSpec = LinenMotion.IconBounceSpring)
                                }
                                wasSelected = selected
                            }
                            val iconRotationState = animateFloatAsState(
                                targetValue = if (selected && !reducedMotion) item.rotateDegreesOnSelect else 0f,
                                animationSpec = LinenMotion.IconBounceSpring,
                                label = "tabIconRotate$index",
                            )
                            val colorDuration = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 220
                            val contentColor by animateColorAsState(
                                targetValue = if (selected) colors.tabSelectedFg else colors.tabUnselectedFg,
                                animationSpec = tween(durationMillis = colorDuration, easing = LinenMotion.EmphasizedEasing),
                                label = "tabContentColor$index",
                            )
                            val reducedBgModifier = if (reducedMotion && selected) {
                                Modifier
                                    .background(capsuleBgBrush, CircleShape)
                                    .border(0.8.dp, capsuleRimBrush, CircleShape)
                            } else {
                                Modifier
                            }

                            ExpandableTabSlotContent(
                                item = item,
                                selected = selected,
                                contentColor = contentColor,
                                reducedMotion = reducedMotion,
                                expandProgressProvider = {
                                    if (reducedMotion) {
                                        if (selected) 1f else 0f
                                    } else {
                                        var sum = 0f
                                        for (k in 0 until tabCount) {
                                            sum += expandWeights[k].value.coerceAtLeast(0f)
                                        }
                                        if (sum <= 0.0001f) {
                                            if (index == 0) 1f else 0f
                                        } else {
                                            (expandWeights[index].value.coerceAtLeast(0f) / sum).coerceIn(0f, 1f)
                                        }
                                    }
                                },
                                iconBounceProvider = { iconBounce.value },
                                iconRotationProvider = { iconRotationState.value },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .then(reducedBgModifier)
                                    .linenPressScale(tabInteraction, pressedScale = 0.95f)
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = item.label
                                        role = Role.Tab
                                        this.selected = selected
                                    }
                                    .clickable(
                                        interactionSource = tabInteraction,
                                        indication = null,
                                        role = Role.Tab,
                                    ) {
                                        if (index != clampedSelected) {
                                            haptics.tick()
                                            onSelect(index)
                                        }
                                    },
                            )
                        }
                    },
                ) { measurables, constraints ->
                    // 在 Layout 测量阶段读取 Animatable 并做总宽守恒归一化，确保外框零抖动、零重组
                    for (i in 0 until tabCount) {
                        rawWeightsBuf[i] = expandWeights[i].value
                    }
                    JellyPhysics.normalizeExpandWeights(rawWeightsBuf, normWeightsBuf)

                    val gapPx = TAB_SLOT_GAP.roundToPx()
                    val totalGapPx = gapPx * (tabCount - 1)
                    val usableWidthPx = (constraints.maxWidth - totalGapPx).coerceAtLeast(0)
                    val collapsedPx = TAB_COLLAPSED_WIDTH.toPx()
                    val extraExpandPx = (usableWidthPx - collapsedPx * tabCount).coerceAtLeast(0f)

                    val widths = IntArray(tabCount)
                    var allocated = 0
                    for (i in 0 until tabCount) {
                        val w = (collapsedPx + extraExpandPx * normWeightsBuf[i]).roundToInt()
                        widths[i] = w
                        allocated += w
                    }
                    // 吸收 1px 舍入余数，保证总宽严丝合缝贴合外层圆角
                    val remainder = usableWidthPx - allocated
                    if (remainder != 0 && tabCount > 0) {
                        widths[visualSelectedIndex.coerceIn(0, tabCount - 1)] += remainder
                    }

                    val slotHeight = constraints.maxHeight
                    val placeables = measurables.mapIndexed { idx, measurable ->
                        measurable.measure(Constraints.fixed(widths[idx].coerceAtLeast(0), slotHeight))
                    }
                    layout(constraints.maxWidth, slotHeight) {
                        var x = 0
                        for (i in placeables.indices) {
                            placeables[i].placeRelative(x, 0)
                            x += placeables[i].width + gapPx
                        }
                    }
                }
            }
        }
    }
}

/**
 * 方案 B 单 Tab 内部精密布局：
 * - 未选中态（progress = 0）：`21.dp` 空心图标严格水平垂直居中；
 * - 选中态（progress = 1）：`20.dp` 实心图标 + `6.dp` 间距 + `13.sp SemiBold` 文字整体居中；
 * - 文字以无界宽度独立测量（`maxLines = 1, softWrap = false`），配合展开度 `> 45%` 快速淡入，杜绝折行与生硬裁切。
 */
@Composable
private fun ExpandableTabSlotContent(
    item: LinenTabItem,
    selected: Boolean,
    contentColor: Color,
    reducedMotion: Boolean,
    expandProgressProvider: () -> Float,
    iconBounceProvider: () -> Float,
    iconRotationProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        content = {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        val p = expandProgressProvider()
                        // 收起态 21.dp（1.05x），展开态 20.dp（1.0x），叠加选中微弹
                        val sizeScale = lerp(1.05f, 1.0f, p) * iconBounceProvider()
                        scaleX = sizeScale
                        scaleY = sizeScale
                        if (item.rotateDegreesOnSelect != 0f) {
                            rotationZ = iconRotationProvider()
                        }
                    },
            )
            Text(
                text = item.label,
                color = contentColor,
                fontFamily = LinenUiFont,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.graphicsLayer {
                    val p = expandProgressProvider()
                    val a = if (reducedMotion) {
                        if (selected) 1f else 0f
                    } else {
                        JellyPhysics.computeExpandTextAlpha(p)
                    }
                    alpha = a
                    translationX = if (reducedMotion) 0f else (1f - a) * (-4.dp.toPx())
                },
            )
        },
    ) { measurables, constraints ->
        val slotW = constraints.maxWidth
        val slotH = constraints.maxHeight
        val iconPlaceable = measurables[0].measure(Constraints())
        // 文字以无上限宽度测量，绝不因槽位收窄触发折行或省略号闪烁
        val textPlaceable = measurables[1].measure(Constraints())
        val gapPx = 6.dp.toPx()

        val p = expandProgressProvider()
        val collapsedIconX = (slotW - iconPlaceable.width) / 2f
        val expandedGroupW = iconPlaceable.width + gapPx + textPlaceable.width
        val expandedIconX = (slotW - expandedGroupW) / 2f
        val iconX = lerp(collapsedIconX, expandedIconX, p)
        val iconY = (slotH - iconPlaceable.height) / 2
        val textX = iconX + iconPlaceable.width + gapPx
        val textY = (slotH - textPlaceable.height) / 2

        layout(slotW, slotH) {
            iconPlaceable.placeRelative(iconX.roundToInt(), iconY)
            if (p > 0.35f || (reducedMotion && selected)) {
                textPlaceable.placeRelative(textX.roundToInt(), textY)
            }
        }
    }
}

/**
 * 顶栏统一圆形图标按钮（360° 10dp 自由磁吸 + 14% 严格面积守恒果冻形变 + 0.8dp 顶部受光高光描边）：
 * 背景层与前景矢量图标完全解耦，拖拽形变时图标保持锐利无畸变。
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
    val bgBrush = if (isAccent) {
        Brush.verticalGradient(listOf(colors.tonalAccentTop, colors.tonalAccentBottom))
    } else {
        Brush.verticalGradient(listOf(colors.floatingSurfaceTop, colors.floatingSurfaceBottom))
    }
    val rimBrush = if (isAccent) {
        Brush.verticalGradient(
            listOf(
                colors.tonalAccentBorder,
                colors.tonalAccentBorder.copy(alpha = colors.tonalAccentBorder.alpha * 0.55f),
            ),
        )
    } else {
        Brush.verticalGradient(listOf(colors.floatingRimTop, colors.floatingRimBottom))
    }
    val fg = if (isAccent) colors.cobalt else colors.ink

    val surfaceModifier = Modifier
        .dropShadow(
            shape = CircleShape,
            shadow = Shadow(
                radius = 12.dp,
                color = if (isAccent) colors.primaryGlowColor else colors.floatingShadowColor,
                offset = DpOffset(0.dp, 3.dp),
                alpha = if (isAccent) {
                    if (colors.isDark) 0.18f else 0.12f
                } else {
                    colors.floatingShadowAlpha * 0.72f
                },
            ),
        )
        .clip(CircleShape)
        .background(bgBrush)
        .border(0.8.dp, rimBrush, CircleShape)

    JellyInteractive(
        spec = JellyTouchSpec.Circular,
        shape = CircleShape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.size(36.dp),
        surfaceModifier = surfaceModifier,
        hapticOnPress = true,
        hapticOnClick = true,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun LinenBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinenTopBarIconButton(
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = "返回",
        onClick = onClick,
        modifier = modifier,
    )
}
