package com.xiaode.community.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * ══════════════════════════════════════════════════════════════
 * QF_LIKE_EFFECT: 点赞动效 —— 1:1 移植清风社区
 * ══════════════════════════════════════════════════════════════
 *
 * 源码出处：
 *   · Anim.java       → playLikePop / playLikePopSoft
 *   · EmojiBurst.java → 粒子发射器
 *
 * ── 数值（逐字照抄）──
 *   点赞弹跳：1.0 → 1.6 → 1.0，480ms
 *   取消赞：  1.0 → 0.78 → 1.0，400ms
 *   按压：    0.88 / 变暗 0.72 / 下 130ms 上 300ms
 *
 *   粒子：COUNT = 12 颗
 *        SIZE  = 20dp
 *        寿命  650 ~ 950ms
 *        飞行  46 ~ 104dp
 *        淡入  占寿命的 14%
 *
 * ── 源码关键注释（EmojiBurst）──
 *   「点一下赞，表情包以点赞图标为圆心朝四周飞出并逐渐透明。」
 *   「只在「点赞」时发射，取消赞不发射。」
 *   「点击瞬间就给「弹一下」的反馈（不等网络，手感即时）。」
 */

/** 粒子数量（源码 COUNT = 12） */
private const val BURST_COUNT = 12
/** 粒子基准直径（源码 SIZE_DP = 20f） */
private const val BURST_SIZE_DP = 20f
/** 寿命范围（源码 LIFE_MIN / LIFE_MAX） */
private const val BURST_LIFE_MIN = 650
private const val BURST_LIFE_MAX = 950
/** 飞行距离范围（源码 DIST_MIN_DP / DIST_MAX_DP） */
private const val BURST_DIST_MIN = 46f
private const val BURST_DIST_MAX = 104f
/** 淡入占比（源码 FADE_IN_PART = 0.14f） */
private const val BURST_FADE_IN_PART = 0.14f

/** 粒子颜色（与点赞红一致） */
private val QF_LIKE_BURST_COLOR = Color(0xFFE53935)

/**
 * 点赞按钮 + 粒子特效
 *
 * @param liked        当前是否已赞
 * @param boxSize      点击区域边长
 * @param onToggle     点击回调（传应变成的状态）
 * @param iconContent  图标内容（收到 liked，自行决定画什么）
 */
@Composable
fun QfLikeButton(
    liked: Boolean,
    boxSize: Dp = 36.dp,
    onToggle: (Boolean) -> Unit,
    iconContent: @Composable (Boolean) -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()

    // 按压反馈（源码 attachPressFeedback）
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) 130 else 300,
            easing = if (pressed) QfEase.STANDARD else QfEase.OVERSHOOT,
        ),
        label = "likePress",
    )

    // 弹跳
    var popTrigger by remember { mutableIntStateOf(0) }
    val popScale = remember { Animatable(1f) }
    // 粒子
    var burstTrigger by remember { mutableIntStateOf(0) }
    var showBurst by remember { mutableStateOf(false) }

    LaunchedEffect(popTrigger) {
        if (popTrigger > 0) {
            popScale.snapTo(1f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = QfAnim.LIKE_MS
                    1f at 0
                    QfAnim.LIKE_PEAK at QfAnim.LIKE_MS / 2
                    1f at QfAnim.LIKE_MS
                },
            )
        }
    }

    Box(
        Modifier
            .size(boxSize)
            .graphicsLayer {
                scaleX = pressScale * popScale.value
                scaleY = pressScale * popScale.value
            }
            .clickable(
                interactionSource = src,
                indication = null,
            ) {
                val next = !liked
                popTrigger++
                // 只在「点赞」时发射（源码原话）
                if (!liked) {
                    burstTrigger++
                    showBurst = true
                }
                onToggle(next)
            },
        contentAlignment = Alignment.Center,
    ) {
        iconContent(liked)

        if (showBurst) {
            QfLikeBurst(
                trigger = burstTrigger,
                onFinished = { showBurst = false },
            )
        }
    }
}

/**
 * 点赞粒子层（源码 EmojiBurst）
 *
 * 12 颗小圆点从中心四散飞出，边飞边淡出。
 * 画布比飞行距离大一圈，保证粒子不会被裁掉。
 */
@Composable
private fun QfLikeBurst(trigger: Int, onFinished: () -> Unit) {
    val progress = remember(trigger) { Animatable(0f) }

    // 每颗粒子的随机参数（trigger 做种子，重放有变化）
    val seeds = remember(trigger) {
        val rnd = Random(trigger * 7919 + 13)
        List(BURST_COUNT) {
            val angle = rnd.nextFloat() * 360f
            val dist = BURST_DIST_MIN + rnd.nextFloat() * (BURST_DIST_MAX - BURST_DIST_MIN)
            val life = BURST_LIFE_MIN + rnd.nextInt(BURST_LIFE_MAX - BURST_LIFE_MIN)
            Triple(angle, dist, life)
        }
    }
    val maxLife = seeds.maxOf { it.third }

    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = maxLife, easing = QfEase.SOFT),
        )
        onFinished()
    }

    // 画布边长 = 最远飞行距离 × 2 + 粒子直径
    val canvasSize = (BURST_DIST_MAX * 2 + BURST_SIZE_DP).dp

    Canvas(Modifier.size(canvasSize)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val p = progress.value
        val dpPx = size.width / (BURST_DIST_MAX * 2 + BURST_SIZE_DP)  // 每 dp 对应多少 px
        // 注意：上面这样算是因为画布边长恰好等于这个 dp 值

        seeds.forEach { (angleDeg, distDp, life) ->
            // 该粒子自己的进度
            val mine = (p * maxLife / life).coerceIn(0f, 1f)
            if (mine >= 1f) return@forEach

            // 淡入 → 淡出
            val alpha = if (mine < BURST_FADE_IN_PART) {
                mine / BURST_FADE_IN_PART
            } else {
                1f - (mine - BURST_FADE_IN_PART) / (1f - BURST_FADE_IN_PART)
            }

            val rad = Math.toRadians(angleDeg.toDouble())
            val distPx = distDp * mine * dpPx
            val pos = Offset(
                center.x + (cos(rad) * distPx).toFloat(),
                center.y + (sin(rad) * distPx).toFloat(),
            )

            drawCircle(
                color = QF_LIKE_BURST_COLOR.copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = (BURST_SIZE_DP / 2.6f) * dpPx,
                center = pos,
            )
        }
    }
}