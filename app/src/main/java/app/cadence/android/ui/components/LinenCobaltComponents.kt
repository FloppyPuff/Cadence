package app.cadence.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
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
import androidx.compose.ui.draw.drawWithContent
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
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
import app.cadence.android.ui.theme.CadenceMotion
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
import kotlinx.coroutines.coroutineScope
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
import kotlin.math.sqrt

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
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    if (!enabled || !CadenceMotion.isMotionEnabled(effectiveSpeed)) return this
    val pressSpring = remember(effectiveSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, effectiveSpeed)
    }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = pressSpring,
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
    containerColor: Color? = null,
    borderColor: Color? = null,
    contentColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val (toneBg, toneBorder, toneFg) = when (tone) {
        LinenPillTone.DANGER -> Triple(colors.dangerSoft, colors.dangerBorder, colors.danger)
        LinenPillTone.SUCCESS -> Triple(colors.successSoft, colors.successBorder, colors.success)
        LinenPillTone.COBALT -> Triple(colors.cobaltSoft, colors.cobaltRest, colors.cobalt)
        LinenPillTone.NEUTRAL -> Triple(colors.well, colors.hairline, colors.secondary)
    }
    // 允许调用方按「所在表面」而非 App 全局明暗主题覆盖配色（如桌面壁纸预览上的切换钮）
    val targetBg = containerColor ?: toneBg
    val targetBorder = borderColor ?: toneBorder
    val targetFg = contentColor ?: toneFg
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
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionEnabled = CadenceMotion.isMotionEnabled(effectiveSpeed)
    val animMs = if (motionEnabled) {
        CadenceMotion.effectsEnterMs(effectiveSpeed, baseMs = 190)
    } else {
        LinenMotion.REDUCED_MOTION_FADE_MS
    }
    val thumbSpring = remember(effectiveSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, effectiveSpeed)
    }

    val thumbOffsetState = animateFloatAsState(
        targetValue = if (checked) 18f else 0f,
        animationSpec = if (motionEnabled) thumbSpring else tween(0),
        label = "switchThumbX",
    )
    val thumbStretchState = animateFloatAsState(
        targetValue = if (isPressed && motionEnabled) 2.5f else 0f,
        animationSpec = if (motionEnabled) thumbSpring else tween(0),
        label = "switchThumbStretch",
    )
    val checkedProgressState = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = animMs, easing = CadenceMotion.EffectsEnterEasing),
        label = "switchCheckedProgress",
    )
    val thumbColorState = animateColorAsState(
        targetValue = if (checked) colors.onCobalt else colors.switchOffThumb,
        animationSpec = tween(durationMillis = animMs, easing = CadenceMotion.EffectsEnterEasing),
        label = "switchThumbColor",
    )
    val drawUncheckedRim = !colors.isDark && !checked
    // 深色近白强调色（极简墨灰）下，开关开启轨道降亮为温润浅灰白，缓解多排同开的眩光
    val onTrackColor = remember(colors.isDark, colors.cobaltFill) {
        if (colors.isDark && colors.cobaltFill.luminance() >= 0.70f) {
            lerpColor(colors.cobaltFill, Color(0xFFC9C9CE), 0.30f)
        } else {
            colors.cobaltFill
        }
    }
    val density = LocalDensity.current
    val borderStrokeObj = remember(density) { Stroke(width = with(density) { LinenCobaltStroke.control.toPx() }) }
    val uncheckedRimStrokeObj = remember(density) { Stroke(width = with(density) { LinenCobaltStroke.hairline.toPx() }) }

    Spacer(
        modifier = modifier
            .size(width = 42.dp, height = 24.dp)
            .drawBehind {
                val trackRadius = size.height / 2f
                val progress = checkedProgressState.value.coerceIn(0f, 1f)
                val trackColor = lerpColor(colors.well, onTrackColor, progress)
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
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val motionProfile = ContainerMotionTokens.profileFor(effectiveSpeed)
    val reducedMotion = !motionProfile.isContainerTransformEnabled
    val hasValidSelection = selectedIndex in options.indices
    val maxIndex = (options.size - 1).coerceAtLeast(0)
    val compactSpring = remember(effectiveSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Compact, effectiveSpeed)
    }
    val snapSpec = tween<Float>(0)

    var lastValidIndex by remember(options.size) {
        mutableIntStateOf(selectedIndex.coerceIn(0, maxIndex))
    }
    var snapPosition by remember(options.size) { mutableStateOf(false) }
    var wasUnselected by remember(options.size) { mutableStateOf(!hasValidSelection) }

    if (hasValidSelection) {
        if (wasUnselected) {
            snapPosition = true
            lastValidIndex = selectedIndex
        } else if (selectedIndex != lastValidIndex) {
            snapPosition = false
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
    val progressSpec = if (reducedMotion || snapPosition) snapSpec else compactSpring

    val leftProgressState = animateFloatAsState(
        targetValue = targetPos,
        animationSpec = progressSpec,
        label = "segPillLeft",
    )
    val rightProgressState = animateFloatAsState(
        targetValue = targetPos,
        animationSpec = progressSpec,
        label = "segPillRight",
    )
    val highlightAlphaState = animateFloatAsState(
        targetValue = if (hasValidSelection) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(LinenMotion.REDUCED_MOTION_FADE_MS)
        } else {
            tween(
                durationMillis = CadenceMotion.effectsEnterMs(effectiveSpeed),
                easing = CadenceMotion.EffectsEnterEasing,
            )
        },
        label = "segPillAlpha",
    )

    val trackBrush = if (colors.isDark) {
        Brush.verticalGradient(
            listOf(
                lerpColor(colors.paper, Color.Black, 0.18f),
                lerpColor(colors.paper, Color.Black, 0.10f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(colors.well, lerpColor(colors.well, Color.Black, 0.045f)),
        )
    }
    val trackBorderBrush = if (colors.isDark) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.02f)))
    } else {
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.05f), Color.Black.copy(alpha = 0.02f)))
    }
    val thumbBrush = if (colors.isDark) {
        Brush.verticalGradient(
            listOf(
                lerpColor(colors.card, Color.White, 0.11f),
                lerpColor(colors.card, Color.White, 0.045f),
            ),
        )
    } else {
        Brush.verticalGradient(listOf(colors.card, lerpColor(colors.card, colors.well, 0.55f)))
    }
    val thumbBorderBrush = if (colors.isDark) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.18f),
            1f to Color.White.copy(alpha = 0.02f),
        )
    } else {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.85f),
            1f to Color.Black.copy(alpha = 0.04f),
        )
    }
    val count = options.size
    val selectedFg = if (colors.isDark) Color(0xFFF4F4F6) else colors.ink
    val unselectedFg = if (colors.isDark) Color(0xFF8C8C92) else colors.secondary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(trackBrush, CircleShape)
            .border(0.75.dp, trackBorderBrush, CircleShape)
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
                            brush = thumbBrush,
                            alpha = alpha,
                            topLeft = Offset(thumbLeft, 0f),
                            size = Size(thumbW, thumbH),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                        val strokePx = 0.75.dp.toPx()
                        val halfStroke = strokePx / 2f
                        drawRoundRect(
                            brush = thumbBorderBrush,
                            alpha = alpha,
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
                    targetValue = if (selected) selectedFg else unselectedFg,
                    animationSpec = if (reducedMotion) {
                        tween(LinenMotion.REDUCED_MOTION_FADE_MS)
                    } else {
                        tween(
                            durationMillis = CadenceMotion.effectsEnterMs(effectiveSpeed),
                            easing = CadenceMotion.EffectsEnterEasing,
                        )
                    },
                    label = "segTextColor$index",
                )
                val reducedThumbModifier = if (reducedMotion && selected) {
                    Modifier
                        .background(thumbBrush, LinenCobaltRadius.BadgeShape)
                        .border(0.75.dp, thumbBorderBrush, LinenCobaltRadius.BadgeShape)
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

    /**
     * 手指相对位移映射：从拖拽起始视觉进度出发 1:1 跟手，
     * 越过 [0, maxIndex] 后按 0.25x 做橡皮筋抵抗，绝不产生按下即跳位。
     */
    fun dragProgressFromDelta(
        startProgress: Float,
        deltaXPx: Float,
        unselectedWidthPx: Float,
        maxIndex: Int,
    ): Float {
        if (maxIndex <= 0 || unselectedWidthPx <= 0f) return 0f
        val raw = startProgress + deltaXPx / unselectedWidthPx
        return rubberBand(raw, 0f, maxIndex.toFloat(), 0.25f)
    }

    /** 线性橡皮筋：越界部分只保留 [resistance] 比例 */
    fun rubberBand(
        value: Float,
        minValue: Float,
        maxValue: Float,
        resistance: Float,
    ): Float {
        val factor = resistance.coerceIn(0f, 1f)
        return when {
            value < minValue -> minValue - (minValue - value) * factor
            value > maxValue -> maxValue + (value - maxValue) * factor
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

private val TabBarLabelStyle = TextStyle(
    fontFamily = LinenUiFont,
    fontSize = 13.5.sp,
    fontWeight = FontWeight.SemiBold,
)

/**
 * 极简紧凑型悬浮 Tab 栏（液态弹簧 + 双层蒙版反色 + 恒定总宽槽位数学模型）：
 * - 外层为「方案 A：统一悬浮玻璃底托」：顶光实体卵石胶囊（深色暗玻璃微渐变 / 浅色柔白悬浮胶囊 + 柔和投影），
 *   内边距 `4dp`、总高 `60dp`；
 * - 固定几何：`compact = 58dp`、`expanded = 114dp`、内边距 `4dp`；任意 progress 下槽宽总和恒定；
 * - Layer 1 仅绘制未选中线框图标；Layer 2 绘制抬升顶光磨砂胶囊；Layer 3 用同一胶囊路径裁剪实心图标与标签，
 *   胶囊内部绝不会残留深灰线框或半透明灰字；
 * - 单一 `Animatable<Float>` 驱动 progress，速度拉伸、纵向压扁、按压缩放、图标落定微表情全部在
 *   Layout / Draw / graphicsLayer 阶段读取，动画全程零重组；
 * - 四档速度弹簧：迅捷 / 丝滑（默认） / 优雅 / 关闭直接 snap；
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
    val motionOff = reducedMotion || effectiveMotionSpeed == MotionSpeedPreset.OFF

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

    // 单一物理进度源 + 直跳专用进度：所有逐帧读取都留在 layout / draw / graphicsLayer 阶段
    val progress = remember { Animatable(clampedSelected.toFloat()) }
    val jumpProgress = remember { Animatable(0f) }
    val pillScale = remember { Animatable(1f) }
    val delightScale = remember { Animatable(1f) }
    val delightRotation = remember { Animatable(0f) }
    val delightLift = remember { Animatable(0f) }

    var isDragging by remember { mutableStateOf(false) }
    var isJumping by remember { mutableStateOf(false) }
    var jumpFromIndex by remember { mutableIntStateOf(clampedSelected) }
    var jumpToIndex by remember { mutableIntStateOf(clampedSelected) }
    var lastAnimatedTarget by remember { mutableIntStateOf(clampedSelected) }
    var activeTransitionJob by remember { mutableStateOf<Job?>(null) }
    var activeScaleJob by remember { mutableStateOf<Job?>(null) }
    var delightJob by remember { mutableStateOf<Job?>(null) }
    var delightIndex by remember { mutableIntStateOf(-1) }
    var dragVelocityDpPerSec by remember { mutableFloatStateOf(0f) }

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
            else -> progress.value
        }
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

    // 方案 A：全暗玻璃底托 + 抬升磨砂灰选中胶囊（由主题 Dock 底色派生，三套暗色主题一致）
    val activePillBrush = if (colors.isDark) {
        Brush.verticalGradient(
            listOf(
                lerpColor(colors.tabBarSurfaceTop, Color.White, 0.10f),
                lerpColor(colors.tabBarSurfaceTop, Color.White, 0.035f),
            ),
        )
    } else {
        Brush.verticalGradient(listOf(Color(0xFFEFEFF3), Color(0xFFE7E7EC)))
    }
    val activePillBorderBrush = if (colors.isDark) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.22f),
            1f to Color.White.copy(alpha = 0.03f),
        )
    } else {
        // 浅色底托为白色：选中胶囊改用冷浅灰 + 中性微描边，确保边界清晰不融底
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.04f),
            1f to Color.Black.copy(alpha = 0.08f),
        )
    }
    val activePillContent = if (colors.isDark) Color(0xFFF4F4F6) else colors.ink
    val inactivePillContent = if (colors.isDark) Color(0xFF8C8C92) else colors.tabUnselectedFg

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
                .drawBehind {
                    // 柔和悬浮投影：仅绘制期，不参与布局与 onBarTopPositioned
                    val shadowColor = if (colors.isDark) Color.Black else Color(0xFF969CA8)
                    val baseAlpha = if (colors.isDark) 0.26f else 0.10f
                    for (i in 1..3) {
                        val expand = i * 3.5.dp.toPx()
                        drawRoundRect(
                            color = shadowColor.copy(alpha = baseAlpha / (i + 2)),
                            topLeft = Offset(-expand, 2.dp.toPx() + expand * 0.35f),
                            size = Size(size.width + expand * 2f, size.height + expand * 1.2f),
                            cornerRadius = CornerRadius(size.height / 2f + expand, size.height / 2f + expand),
                        )
                    }
                }
                .linenPebbleSurface(shape = CircleShape, tone = LinenPebbleTone.ELEVATED)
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

                        // 按下即蓄力：胶囊轻微 0.96 缩放，松手回弹
                        animateScaleTo(0.96f)
                        dragVelocityDpPerSec = 0f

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
                                val dy = change.position.y - downPos.y
                                if (!dragging && abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                                    // 纵向滚动优先：不再把这一手势误判成 Tab 点击
                                    verticallyMoved = true
                                }
                                if (!dragging && abs(dx) > touchSlop) {
                                    dragging = true
                                    isDragging = true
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
                                    lastPreviewIndex = dragStartVisualIndex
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
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        progress.snapTo(nextProgress)
                                    }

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
                                activeTransitionJob?.cancel()
                                activeTransitionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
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
    pillBorderBrush: Brush,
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
                    drawPath(
                        path = capsulePath,
                        brush = pillBorderBrush,
                        style = Stroke(width = 0.75.dp.toPx()),
                    )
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
 * 顶栏无投影正圆形图标按钮：
 * - `38dp`（可覆写）正圆 + 顶光实体卵石材质（深色柔灰 / 浅色柔白微渐变 + 0.75dp 顶亮底隐渐变边），完全零阴影；
 * - `surfaceVisible = false` 供聚合胶囊内的子按钮复用点击与按压，但不再画第二层圆底；
 * - 深色模式图标统一温润高白 `#EDEDEF`，配合 `1.8dp` 圆头线性图标笔触；
 * - 搭配 `0.985f` 清脆微缩与按压缩放反馈。
 */
@Composable
fun LinenTopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false,
    surfaceVisible: Boolean = true,
    buttonSize: androidx.compose.ui.unit.Dp = 38.dp,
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
