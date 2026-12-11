package app.cadence.android.ui.schedule

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.theme.LinenMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 「今天」表头日期徽章的一次微呼吸信号。
 * token 只在编程式跳转落到真实当前周时自增，页面侧按 token 变化触发一次弹簧强调。
 */
@Stable
internal class WeekBadgePulseState {
    var token by mutableIntStateOf(0)
        private set

    fun trigger() {
        token++
    }
}

/**
 * 周视图跨周跳转的节奏参数。
 * - 相邻周：柔和纸页弹簧，基准「优雅」档 `spring(0.90, 280f)`；
 * - 跨多周：旧周定向轻退至近乎透明（0.05）→ 静默切页 → 目标周从 18% 可见度快速淡入并长尾舒展；
 * - OFF 返回 null，直接 `scrollToPage`。
 */
internal data class WeekJumpMotionSpec(
    val exitMs: Int,
    val enterMs: Int,
    val alphaInMs: Int,
    val exitOffsetDp: Float,
    val enterOffsetDp: Float,
    val exitScale: Float,
    val enterScale: Float,
    val adjacentSpring: SpringSpec<Float>,
) {
    val exitEasing: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    val enterEasing: Easing = CubicBezierEasing(0.16f, 1f, 0.30f, 1f)

    // EaseInCubic / EaseOutCubic：只作用于 alpha，位移与缩放仍走原有长尾曲线
    val alphaExitEasing: Easing = Easing { t -> t * t * t }
    val alphaEnterEasing: Easing = Easing { t ->
        1f - (1f - t) * (1f - t) * (1f - t)
    }

    companion object {
        /** 旧周退场只压到近乎透明，避免交接瞬间出现纯白帧 */
        const val EXIT_ALPHA = 0.05f

        /** 目标周入场从 18% 可见度起步，快速拉满，消除中段白屏低谷 */
        const val ENTER_ALPHA = 0.18f

        private const val EXIT_OFFSET_DP = 28f
        private const val ENTER_OFFSET_DP = 42f
        private const val EXIT_SCALE = 0.984f
        private const val ENTER_SCALE = 0.986f

        fun forPreset(preset: MotionSpeedPreset): WeekJumpMotionSpec? = when (preset) {
            MotionSpeedPreset.ELEGANT -> WeekJumpMotionSpec(
                exitMs = 110,
                enterMs = 270,
                alphaInMs = 110,
                exitOffsetDp = EXIT_OFFSET_DP,
                enterOffsetDp = ENTER_OFFSET_DP,
                exitScale = EXIT_SCALE,
                enterScale = ENTER_SCALE,
                adjacentSpring = spring(
                    dampingRatio = 0.90f,
                    stiffness = 280f,
                    visibilityThreshold = 0.001f,
                ),
            )

            MotionSpeedPreset.SMOOTH -> WeekJumpMotionSpec(
                exitMs = 135,
                enterMs = 335,
                alphaInMs = 138,
                exitOffsetDp = EXIT_OFFSET_DP,
                enterOffsetDp = ENTER_OFFSET_DP,
                exitScale = EXIT_SCALE,
                enterScale = ENTER_SCALE,
                adjacentSpring = spring(
                    dampingRatio = 0.90f,
                    stiffness = 360f,
                    visibilityThreshold = 0.001f,
                ),
            )

            MotionSpeedPreset.SNAPPY -> WeekJumpMotionSpec(
                exitMs = 85,
                enterMs = 205,
                alphaInMs = 83,
                exitOffsetDp = EXIT_OFFSET_DP,
                enterOffsetDp = ENTER_OFFSET_DP,
                exitScale = EXIT_SCALE,
                enterScale = ENTER_SCALE,
                adjacentSpring = spring(
                    dampingRatio = 0.90f,
                    stiffness = 520f,
                    visibilityThreshold = 0.001f,
                ),
            )

            MotionSpeedPreset.OFF -> null
        }
    }
}

/**
 * 周视图编程式跳转动画控制器。
 *
 * 所有逐帧属性均保存在 [Animatable] 中，由 Pager 外层 `graphicsLayer` 在绘制阶段读取，
 * 不触发周网格与课卡的逐帧重组。跳转协程采用「新一代取消旧一代 + join 后再起飞」，
 * 任何打断路径都会在 finally 中把位移 / 缩放 / 透明度严格归位。
 */
@Stable
internal class WeekJumpAnimator(private val density: Density) {
    val translationX = Animatable(0f)
    val scale = Animatable(1f)
    val alpha = Animatable(1f)
    val badgePulse = WeekBadgePulseState()

    /** 仅在编程式跳转期间为 true，用于让顶栏数字滚轮与「 · 非本周」收放不干扰手动翻周。 */
    var isAnimatingJump by mutableStateOf(false)
        private set

    /** 乐观回本周状态：点击即隐藏 FAB，跳转完成或被拖拽打断时严格复位。 */
    var returningToCurrentWeek by mutableStateOf(false)
        private set

    private var jumpJob: Job? = null
    private var pulseJob: Job? = null
    private var generation = 0

    fun requestJump(
        scope: CoroutineScope,
        pagerState: PagerState,
        targetPage: Int,
        speed: MotionSpeedPreset,
        systemReducedMotion: Boolean,
        isReturningToCurrentWeek: Boolean,
    ) {
        val previous = jumpJob
        val gen = ++generation
        isAnimatingJump = true
        returningToCurrentWeek = isReturningToCurrentWeek
        previous?.cancel()
        jumpJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                previous?.join()
                if (gen != generation) return@launch
                pulseJob?.cancel()
                withContext(NonCancellable) { snapIdentity() }
                if (targetPage == pagerState.currentPage &&
                    pagerState.currentPageOffsetFraction == 0f
                ) {
                    return@launch
                }
                when {
                    systemReducedMotion -> runReducedFade(pagerState, targetPage)

                    speed == MotionSpeedPreset.OFF -> pagerState.scrollToPage(targetPage)

                    abs(targetPage - pagerState.currentPage) <= 1 -> {
                        val spec = WeekJumpMotionSpec.forPreset(speed) ?: return@launch
                        pagerState.animateScrollToPage(
                            page = targetPage,
                            animationSpec = spec.adjacentSpring,
                        )
                        if (isReturningToCurrentWeek && gen == generation) {
                            badgePulse.trigger()
                        }
                    }

                    else -> {
                        val spec = WeekJumpMotionSpec.forPreset(speed) ?: return@launch
                        runFoldJump(
                            scope = scope,
                            pagerState = pagerState,
                            targetPage = targetPage,
                            spec = spec,
                            isReturningToCurrentWeek = isReturningToCurrentWeek,
                            gen = gen,
                        )
                    }
                }
            } finally {
                pulseJob?.cancel()
                if (gen == generation) {
                    isAnimatingJump = false
                    returningToCurrentWeek = false
                    withContext(NonCancellable) { snapIdentity() }
                }
            }
        }
    }

    /** 用户开始拖拽 Pager 或外部请求立即停稳时调用；finally 会同步复位所有视觉属性。 */
    fun cancel() {
        isAnimatingJump = false
        returningToCurrentWeek = false
        pulseJob?.cancel()
        jumpJob?.cancel()
    }

    /** 切换课表等场景的同步复位入口：先取消并等待旧协程收尾，再把视觉属性归零。 */
    suspend fun resetNow() {
        generation++
        isAnimatingJump = false
        returningToCurrentWeek = false
        pulseJob?.cancelAndJoin()
        jumpJob?.cancelAndJoin()
        withContext(NonCancellable) { snapIdentity() }
    }

    private suspend fun runReducedFade(pagerState: PagerState, targetPage: Int) {
        alpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = LinenMotion.REDUCED_MOTION_FADE_MS,
                easing = LinenMotion.StandardEasing,
            ),
        )
        pagerState.scrollToPage(targetPage)
        alpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = LinenMotion.REDUCED_MOTION_FADE_MS,
                easing = LinenMotion.StandardEasing,
            ),
        )
    }

    private suspend fun runFoldJump(
        scope: CoroutineScope,
        pagerState: PagerState,
        targetPage: Int,
        spec: WeekJumpMotionSpec,
        isReturningToCurrentWeek: Boolean,
        gen: Int,
    ) {
        val delta = targetPage - pagerState.currentPage
        val dir = if (delta >= 0) 1f else -1f
        val exitOffsetPx = with(density) { spec.exitOffsetDp.dp.toPx() }
        val enterOffsetPx = with(density) { spec.enterOffsetDp.dp.toPx() }

        // 阶段 1：旧周轻退；位移/缩放保持原曲线，alpha 用 EaseInCubic 只在末段快速压到 0.05
        coroutineScope {
            launch {
                translationX.animateTo(
                    targetValue = -dir * exitOffsetPx,
                    animationSpec = tween(spec.exitMs, easing = spec.exitEasing),
                )
            }
            launch {
                scale.animateTo(
                    targetValue = spec.exitScale,
                    animationSpec = tween(spec.exitMs, easing = spec.exitEasing),
                )
            }
            launch {
                alpha.animateTo(
                    targetValue = WeekJumpMotionSpec.EXIT_ALPHA,
                    animationSpec = tween(spec.exitMs, easing = spec.alphaExitEasing),
                )
            }
        }

        // 旧周仅退至近乎透明即静默切页：不再先闪 target ± 1 的中间周，也不出现整帧纯白
        pagerState.scrollToPage(targetPage)

        // 阶段 2 起始状态：从 +dir*42dp / 0.986x / 18% 可见度直接接续，位移与缩放仍走原 enterMs 长尾
        translationX.snapTo(dir * enterOffsetPx)
        scale.snapTo(spec.enterScale)
        alpha.snapTo(WeekJumpMotionSpec.ENTER_ALPHA)

        if (isReturningToCurrentWeek && gen == generation) {
            pulseJob?.cancel()
            pulseJob = scope.launch {
                delay((spec.enterMs * 0.67f).roundToInt().toLong())
                if (gen == generation) badgePulse.trigger()
            }
        }

        coroutineScope {
            launch {
                translationX.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(spec.enterMs, easing = spec.enterEasing),
                )
            }
            launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(spec.enterMs, easing = spec.enterEasing),
                )
            }
            launch {
                alpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(spec.alphaInMs, easing = spec.alphaEnterEasing),
                )
            }
        }
    }

    private suspend fun snapIdentity() {
        translationX.snapTo(0f)
        scale.snapTo(1f)
        alpha.snapTo(1f)
    }
}
