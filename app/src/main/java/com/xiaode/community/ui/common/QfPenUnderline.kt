package com.xiaode.community.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * ══════════════════════════════════════════════════════════════
 * QF_PEN_UNDERLINE: 「画笔感」下划线 —— 1:1 移植 UnderlinePenView.java
 * ══════════════════════════════════════════════════════════════
 *
 * 源码出处：清风社区 UnderlinePenView.java
 *
 * 源码注释原话：
 *   「画笔感」下划线：一条略微倾斜、两端方头、由左往右"画出来"的粗条。
 *
 * ── 要点（逐条照搬）──
 *   · 不用 scaleX 压扁，而是控制「已画出长度」，端点始终完整粗细
 *   · STROKE + BUTT 端帽 → 两端是方头直角，没有任何圆角
 *   · 粗细 7dp（源码注释：3→4→5dp 都被嫌细）
 *   · 倾斜：左低右高，落差约为长度的 12%（约 7°）
 *   · 渐变色：左淡右浓的橙色 0x26FF8A00 → 0x80FF8A00 → 0xFFFF8A00
 *
 * ── 为什么要控制「已画出长度」而不是 scaleX ──
 *   源码注释：「不再用 scaleX 压扁，而是用 setProgress(0~1) 控制"已画出长度"，
 *   端点始终完整粗细」。用 scaleX 会把笔画横向压扁，两端变尖，失去「笔」的感觉。
 */

/** 笔画粗细（源码 STROKE_DP = 7f） */
private const val PEN_STROKE_DP = 7f
/** 倾斜落差比例（源码 SLANT_RATIO = 0.12f，约 7°） */
private const val PEN_SLANT_RATIO = 0.12f
/** 上下留白（源码 PAD_PX = 2f） */
private const val PEN_PAD_DP = 2f

/** 渐变色（源码 gradientColors，左淡右浓） */
private val PEN_COLORS = listOf(
    Color(0x26FF8A00),
    Color(0x80FF8A00),
    Color(0xFFFF8A00),
)

/**
 * 画笔感下划线（固定宽度）
 *
 * @param progress 画出进度，0 = 还没画，1 = 全画完
 * @param width    下划线宽度
 * @param height   绘制区域高度（需 > 笔画粗细）
 */
@Composable
fun QfPenUnderline(
    progress: Float,
    width: Dp,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
) {
    Canvas(modifier.size(width, height)) {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0f) return@Canvas

        val pad = PEN_PAD_DP.dp.toPx()
        val strokeW = PEN_STROKE_DP.dp.toPx()

        val left = pad
        val right = size.width - pad
        val fullLen = right - left
        if (fullLen <= 0f) return@Canvas

        // 左低右高：右端比左端高 fullLen × SLANT_RATIO
        val slant = fullLen * PEN_SLANT_RATIO
        val bottomY = size.height - pad
        val yLeft = bottomY
        val yRight = bottomY - slant

        // 按进度截断（只画前 p 部分，端点保持完整粗细）
        val drawRight = left + fullLen * p
        val yAtRight = yLeft + (yRight - yLeft) * p

        val path = Path().apply {
            moveTo(left, yLeft)
            lineTo(drawRight, yAtRight)
        }

        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                colors = PEN_COLORS,
                startX = left,
                endX = right,
            ),
            style = Stroke(width = strokeW, cap = StrokeCap.Butt),
        )
    }
}

/**
 * 进入时自动「画出来」的下划线
 *
 * 用法：放在 tab 文字下方即可
 */
@Composable
fun QfPenUnderlineAnimated(
    play: Boolean,
    width: Dp,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    durationMs: Int = 320,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(play) {
        if (play) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMs, easing = QfEase.ENTER),
            )
        } else {
            progress.snapTo(0f)
        }
    }
    QfPenUnderline(
        progress = if (play) progress.value else 0f,
        width = width,
        modifier = modifier,
        height = height,
    )
}