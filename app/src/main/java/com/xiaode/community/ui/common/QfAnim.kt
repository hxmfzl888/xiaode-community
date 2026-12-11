package com.xiaode.community.ui.common

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect

/**
 * QF_ANIM_V2: 清风社区动效参数 1:1 移植
 *
 * 参数全部从清风社区源码提取：
 *  - Anim.java：
 *      入场 DY 46dp / SCALE 0.90 / DURATION 560ms / STEP 56ms / MAX_STAGGER 12
 *      按压 SCALE 0.88 / ALPHA 0.72 / 130ms 下 / 300ms 上
 *      点赞 1.0→1.6→1.0 480ms；取消赞 1.0→0.78→1.0 400ms
 *      导航 1.0→1.28→1.0 420ms
 *  - Ease.java：全部三次贝塞尔曲线
 */

// ═══════════════ 缓动曲线（Ease.java 1:1）═══════════════

object QfEase {
    /** 主曲线：Material emphasized，万能首选 */
    val STANDARD: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** 进入：较快进场、柔和收尾 */
    val ENTER: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** 退出：慢起、快速离场 */
    val EXIT: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** 温和：接近传统 ease */
    val SOFT: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

    /** 过冲：端部带一点回弹 */
    val OVERSHOOT: Easing = CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)

    /** 回弹：过冲更足 */
    val BOUNCE: Easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

    /** 收笔：强减速 */
    val PEN: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** 入场专用（Anim.ENTER_INTERP） */
    val ENTER_INTERP: Easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)
}

// ═══════════════ 动效常量（Anim.java 1:1）═══════════════

object QfAnim {
    const val STEP_MS = 56
    const val DURATION_MS = 560
    const val MAX_STAGGER = 12
    const val ENTER_DY_DP = 46f
    const val ENTER_SCALE = 0.90f
    const val ENTER_BLUR_DP = 9f

    const val PRESS_SCALE = 0.88f
    const val PRESS_ALPHA = 0.72f
    const val PRESS_DOWN_MS = 130
    const val PRESS_UP_MS = 300

    /** 点赞：1.0 → 1.6 → 1.0 */
    const val LIKE_PEAK = 1.6f
    const val LIKE_MS = 480

    /** 取消赞：1.0 → 0.78 → 1.0 */
    const val UNLIKE_TROUGH = 0.78f
    const val UNLIKE_MS = 400

    /** 导航图标弹动：1.0 → 1.28 → 1.0 */
    const val NAV_PEAK = 1.28f
    const val NAV_MS = 420
}

/**
 * QF_ENTER_EFFECT_V2: 瀑布式入场动画（非 composed 版，规避编译器 IR bug）
 *
 * 返回一个用 remember 缓存的值对象，再由 Modifier 应用。
 * 用法：
 * ```
 * val p = rememberQfEnter(i)
 * Box(Modifier.qfEnterApply(p)) { ... }
 * ```
 */
@Composable
fun rememberQfEnter(position: Int, trigger: Any? = Unit): Float {
    val delay = position.coerceAtMost(QfAnim.MAX_STAGGER) * QfAnim.STEP_MS
    var started by remember(trigger, position) { mutableStateOf(false) }

    LaunchedEffect(trigger, position) {
        started = false
        kotlinx.coroutines.delay(delay.toLong())
        started = true
    }

    val p by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(
            durationMillis = QfAnim.DURATION_MS,
            easing = QfEase.ENTER_INTERP,
        ),
        label = "qfEnter",
    )
    return p
}

/** 把入场进度应用到 Modifier */
fun Modifier.qfEnterApply(p: Float): Modifier {
    if (p >= 0.999f) return this
    val dy = QfAnim.ENTER_DY_DP * (1f - p)
    val scale = QfAnim.ENTER_SCALE + (1f - QfAnim.ENTER_SCALE) * p
    return this
        .graphicsLayer {
            translationY = dy * density
            scaleX = scale
            scaleY = scale
        }
        .alpha(p)
}

/** 便捷组合：一行搞定「入场 + 应用」 */
@Composable
fun qfEnterModifier(position: Int, trigger: Any? = Unit): Modifier {
    val p = rememberQfEnter(position, trigger)
    return Modifier.qfEnterApply(p)
}

/**
 * QF_PRESS: 按下缩小 + 变暗，抬起回弹
 *
 * 完全对齐 Anim.attachPressFeedback：
 *   按下 scale → 0.88，alpha → 0.72，130ms，STANDARD
 *   抬起 scale → 1.0，alpha → 1.0，300ms，OVERSHOOT
 *
 * 非 composed 版本：由调用方传入 interactionSource 并应用返回的 Modifier。
 */
@Composable
fun qfPressModifier(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) QfAnim.PRESS_SCALE else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) QfAnim.PRESS_DOWN_MS else QfAnim.PRESS_UP_MS,
            easing = if (pressed) QfEase.STANDARD else QfEase.OVERSHOOT,
        ),
        label = "qfPressScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) QfAnim.PRESS_ALPHA else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) QfAnim.PRESS_DOWN_MS else QfAnim.PRESS_UP_MS,
            easing = if (pressed) QfEase.STANDARD else QfEase.OVERSHOOT,
        ),
        label = "qfPressAlpha",
    )

    return Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}

/**
 * QF_CARD_SHADOW: 清风社区式柔和卡片阴影
 * SoftShadowCard：模糊 14dp / 下移 3dp / 黑色 12% / 圆角 13dp
 */
fun Modifier.qfCardShadow(cornerRadius: Int = 13): Modifier {
    return this
        .shadow(
            elevation = 2.dp,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius.dp),
            ambientColor = androidx.compose.ui.graphics.Color(0x1F000000),
            spotColor = androidx.compose.ui.graphics.Color(0x1F000000),
        )
        .shadow(
            elevation = 6.dp,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius.dp),
            ambientColor = androidx.compose.ui.graphics.Color(0x0F000000),
            spotColor = androidx.compose.ui.graphics.Color(0x0F000000),
        )
}