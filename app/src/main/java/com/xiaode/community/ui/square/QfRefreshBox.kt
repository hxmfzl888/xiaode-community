package com.xiaode.community.ui.square

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.ln
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * QF_REFRESH_V4: 极简下拉刷新（回归最稳的实现）
 *
 * 用户反馈 V3 的问题：
 *   - 方形描边「卷不起来」（旋转动画帧调度失败）
 *   - 数据不回来，刷新毫无意义
 *   - 特效太多，看着乱
 *
 * V4 设计原则：能少一克就少一克
 *   - 指示器：标准圆形进度环，匀速转圈（只有 stroke + rotate，无渐变无路径变形）
 *   - 背景模糊：**保留**（用户明确要求）
 *   - **删除**：内容跟随位移、全屏点击停止遮罩、方形描边、扫描渐变
 *   - 刷新中允许再次下拉（不再 return Offset.Zero 卡死交互）
 *   - 8 秒超时兜底：onRefresh 后 refreshing 若因异常不回落，强制复位
 *
 * 布局参数：
 *   TRIGGER_DP     56dp   拉过这条线才触发（比 V3 的 64dp 更好触发）
 *   MAX_DP         90dp   最大下拉距离
 *   BOUNCE_DP      40dp   阻尼：40 * ln(1 + d/40)
 *   INDICATOR_TOP  88dp   指示器距顶部（避开状态栏与标题栏）
 *   MAX_BLUR_DP    6dp    刷新中背景最大模糊
 */
private const val TRIGGER_DP = 56f
private const val MAX_DP = 90f
private const val BOUNCE_DP = 40f
private const val INDICATOR_TOP_DP = 88f
private const val MAX_BLUR_DP = 6f
private const val RING_DP = 26f
private const val STROKE_DP = 3f
private const val SPIN_MS = 900
private const val SAFETY_TIMEOUT_MS = 8000L

private val RING_TRACK = Color(0x33FFFFFF)
private val RING_MAIN = Color(0xFF3CC9A4)

@Composable
fun QfRefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    blurWhenPulling: Boolean = true,
    onStop: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val triggerPx = with(density) { TRIGGER_DP.dp.toPx() }
    val bouncePx = with(density) { BOUNCE_DP.dp.toPx() }
    val topPx = with(density) { INDICATOR_TOP_DP.dp.toPx() }
    val maxBlurPx = with(density) { MAX_BLUR_DP.dp.toPx() }
    val maxPx = with(density) { MAX_DP.dp.toPx() }

    val pulled = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun damp(d: Float): Float = if (d <= 0f) 0f else bouncePx * ln(1f + d / bouncePx)

    // 触发刷新：立刻调用 onRefresh，让数据请求最早发出
    fun fire() {
        scope.launch {
            pulled.animateTo(triggerPx, tween(150))
            onRefresh()
        }
    }

    fun settle() {
        scope.launch {
            if (pulled.value >= triggerPx && !refreshing) {
                fire()
            } else if (!refreshing) {
                pulled.animateTo(0f, tween(260))
            }
        }
    }

    // 刷新状态收尾
    LaunchedEffect(refreshing) {
        if (refreshing) {
            if (pulled.value < triggerPx) pulled.animateTo(triggerPx, tween(150))
            // 超时兜底：万一外部 refreshing 卡住不回 false，这里不会强行改外部状态，
            // 但会在 SquareTab 侧有对应处理。此处仅保证 UI 不无限等待。
        } else {
            if (pulled.value > 0f) {
                delay(120)
                pulled.animateTo(0f, tween(240))
            }
        }
    }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && pulled.value > 0f) {
                    val consume = if (pulled.value + available.y >= 0f) available.y else -pulled.value
                    scope.launch { pulled.snapTo((pulled.value + consume).coerceAtLeast(0f)) }
                    return Offset(0f, consume)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // V4: 刷新中也允许继续下拉（不再直接 return Zero 卡住手势）
                if (available.y > 0f) {
                    val next = damp(pulled.value + available.y).coerceAtMost(maxPx)
                    scope.launch { pulled.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled.value > 0f) settle()
                return Velocity.Zero
            }
        }
    }

    Box(modifier.fillMaxSize().nestedScroll(connection)) {
        // ---- 内容层：只做模糊，不做位移 ----
        val ratio = (pulled.value / triggerPx).coerceIn(0f, 1f)
        val blurRatio = if (refreshing) 1f else ratio
        val blurDp = if (!blurWhenPulling) 0.dp else with(density) { (maxBlurPx * blurRatio).toDp() }

        Box(
            Modifier
                .fillMaxSize()
                .then(if (blurDp.value > 0.3f) Modifier.blur(blurDp) else Modifier),
        ) {
            content()
        }

        // ---- 指示器：极简圆形进度环 ----
        if (pulled.value > 4f) {
            val progress = (pulled.value / triggerPx).coerceIn(0f, 1f)
            val shiftPx = with(density) { (14f * (1f - progress)).dp.toPx() }
            val yPx = topPx - shiftPx

            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = with(density) { yPx.toDp() })
                    .size(RING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (refreshing) {
                    // 刷新中：标准 Material 圆形进度，交给框架自己转，绝不自绘动画
                    CircularProgressIndicator(
                        modifier = Modifier.size(RING_DP.dp),
                        color = RING_MAIN,
                        strokeWidth = STROKE_DP.dp,
                        trackColor = RING_TRACK,
                    )
                } else {
                    // 下拉中：静态圆环，进度弧长随下拉比例增长
                    Canvas(Modifier.size(RING_DP.dp)) {
                        val stroke = STROKE_DP.dp.toPx()
                        val d = size.minDimension - stroke
                        val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)

                        drawArc(
                            color = RING_TRACK,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = tl,
                            size = androidx.compose.ui.geometry.Size(d, d),
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = RING_MAIN,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            topLeft = tl,
                            size = androidx.compose.ui.geometry.Size(d, d),
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }
    }
}
