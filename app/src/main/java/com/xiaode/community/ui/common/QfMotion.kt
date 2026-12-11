package com.xiaode.community.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text

/**
 * MOTION_V1: 动效补充库
 *
 * 与现有 QfAnim / QfEase 参数体系保持一致，不另起炉灶。
 * 提供 4 个高频缺位动效，均为纯 Compose 无外部依赖。
 */
object QfMotion {
    /** 骨架屏流光速度 */
    const val SHIMMER_MS = 1200
    /** 列表项弹入时长 */
    const val POP_MS = 420
    /** 数字滚动时长 */
    const val COUNTER_MS = 700
}

/**
 * 1) 流光骨架屏
 * 替代静态灰块，加载时有一道柔光横向扫过，感知等待时间更短。
 */
@Composable
fun QfShimmerBox(
    modifier: Modifier = Modifier,
    corner: Int = 10,
    base: Color = Color(0xFFEDEFF2),
    highlight: Color = Color(0xFFF7F8FA),
) {
    // PERF_FIX_V3: 原来的 while(true) + Animatable 会让每个骨架块
    // 各自起一个永不停止的动画。一屏 18 个骨架 = 18 个独立动画，
    // 每帧各自重组、各自重绘，CPU/GPU 直接拉满 —— 这是「越来越卡」的主因之一。
    //
    // 改用 rememberInfiniteTransition：Compose 内部只维护**一个共享时钟**，
    // 所有骨架块在同一帧读取同一个进度值，只算一次、只重绘一次。
    val trans = androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer")
    val p by trans.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(QfMotion.SHIMMER_MS, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart,
        ),
        label = "shimmerP",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(corner.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = androidx.compose.ui.geometry.Offset(
                        x = -600f + 1800f * p, y = 0f),
                    end = androidx.compose.ui.geometry.Offset(
                        x = -200f + 1800f * p, y = 400f),
                )
            )
    )
}

/**
 * 2) 弹入：自上向下 + 轻微过冲
 * 比现有 qfEnter（560ms 统一）更快，适合二级列表、搜索结果。
 */
@Composable
fun qfPopIn(position: Int = 0, trigger: Any? = Unit): Modifier {
    val delay = (position.coerceAtMost(8)) * 40L
    var go by remember(trigger, position) { mutableStateOf(false) }
    LaunchedEffect(trigger, position) {
        go = false
        kotlinx.coroutines.delay(delay)
        go = true
    }
    val s by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (go) 1f else 0.88f,
        animationSpec = tween(QfMotion.POP_MS, easing = QfEase.OVERSHOOT),
        label = "qfPopScale",
    )
    val a by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (go) 1f else 0f,
        animationSpec = tween(QfMotion.POP_MS, easing = QfEase.ENTER_INTERP),
        label = "qfPopAlpha",
    )
    return Modifier.graphicsLayer {
        scaleX = s
        scaleY = s
        alpha = a
    }
}

/**
 * 3) 分割线生长
 * 从中间向两边展开，用于卡片内的内容分隔，比硬切换更有呼吸感。
 */
@Composable
fun QfGrowDivider(
    modifier: Modifier = Modifier,
    color: Color = Color(0x14000000),
    height: Int = 1,
    trigger: Any? = Unit,
) {
    val w = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        w.snapTo(0f)
        w.animateTo(1f, tween(520, easing = QfEase.SOFT))
    }
    Box(
        modifier
            .fillMaxWidth(w.value)
            .height(height.dp)
            .background(color)
    )
}

/**
 * 4) 数字滚动
 * 数值变化时从旧值平滑过渡到新值，用于金币 / 点赞数 / 未读数。
 */
@Composable
fun qfAnimatedCount(target: Int, trigger: Any? = Unit): Int {
    val anim = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(0) }
    LaunchedEffect(target, trigger) {
        anim.snapTo(shown.toFloat())
        anim.animateTo(target.toFloat(), tween(QfMotion.COUNTER_MS, easing = QfEase.STANDARD))
        shown = target
    }
    return anim.value.toInt()
}
/**
 * LOADING_UI_V342: 质感加载态
 * 用户反馈：原来的「系统转圈 + 加载中…」太惨淡。
 * 新设计：品牌紫环形 + 外层呼吸光晕 + 文案呼吸 + 跳动点 + 流光骨架条
 */
@Composable
fun QfLoadingView(
    modifier: Modifier = Modifier,
    text: String = "正在加载",
    showSkeleton: Boolean = true,
) {
    val brand = Color(0xFF3CC9A4)
    val glow = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        glow.animateTo(
            1f,
            androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    1400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
        )
    }
    val textAlpha = remember { Animatable(0.55f) }
    LaunchedEffect(Unit) {
        textAlpha.animateTo(
            1f,
            androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    1100, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
        )
    }
    Box(
        modifier.fillMaxWidth().padding(vertical = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(58.dp)
                        .graphicsLayer {
                            scaleX = glow.value
                            scaleY = glow.value
                            alpha = (1f - glow.value) * 0.35f + 0.08f
                        }
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(brand.copy(alpha = 0.18f)),
                )
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(34.dp),
                    color = brand,
                    strokeWidth = 2.4.dp,
                    trackColor = brand.copy(alpha = 0.12f),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text,
                    fontSize = 13.sp,
                    color = brand.copy(alpha = textAlpha.value),
                    fontWeight = FontWeight.Medium,
                )
                repeat(3) { i ->
                    val d = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(i * 160L)
                        d.animateTo(
                            1f,
                            androidx.compose.animation.core.infiniteRepeatable(
                                animation = androidx.compose.animation.core.keyframes {
                                    durationMillis = 900
                                    0f at 0
                                    1f at 300
                                    0f at 600
                                    0f at 900
                                },
                            ),
                        )
                    }
                    Text(
                        ".",
                        fontSize = 13.sp,
                        color = brand.copy(alpha = 0.4f + 0.6f * d.value),
                        modifier = Modifier.graphicsLayer {
                            translationY = -3f * d.value * density
                        },
                    )
                }
            }
            if (showSkeleton) {
                Spacer(Modifier.height(22.dp))
                Column(
                    Modifier.fillMaxWidth(0.72f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    listOf(1f, 0.86f, 0.62f).forEach { w ->
                        QfShimmerBox(
                            Modifier.fillMaxWidth(w).height(9.dp),
                            corner = 5,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
