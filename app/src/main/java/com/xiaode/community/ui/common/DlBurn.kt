package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.sin

/**
 * DL_BURN_V339: 焚毁动效
 *
 * 用户要求：「配上焚毁动效」
 *
 * 效果：一条橙黄火线从左往右扫过，扫过的地方变焦黑并飘出灰烬粒子，
 *      扫完后内容消失。整段 620ms。
 */

/** 焚毁进度 0f -> 1f，供外部驱动 */
@Composable
fun rememberBurnProgress(trigger: Boolean): Float {
    val p = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger) {
            p.snapTo(0f)
            p.animateTo(1f, tween(620, easing = LinearEasing))
        }
    }
    return p.value
}

/**
 * 焚毁遮罩：盖在要被焚毁的内容上。
 * progress 从 0 到 1 时，火线扫过整个宽度。
 */
@Composable
fun BurnOverlay(progress: Float, modifier: Modifier = Modifier) {
    if (progress <= 0f || progress >= 1f) return

    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        // 灰烬粒子的固定随机位置（固定 seed 保证每帧一致，不会乱跳）
        val particles = remember(w, h) {
            val rnd = java.util.Random(20260101L)
            List(26) {
                Triple(
                    rnd.nextFloat(),
                    rnd.nextFloat(),
                    0.5f + rnd.nextFloat()
                )
            }
        }

        Canvas(Modifier.fillMaxSize()) {
            val edge = w * progress

            // 1. 已扫过的区域盖焦黑
            if (edge > 0f) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF101010), Color(0xFF1C1208)),
                        startX = 0f,
                        endX = edge,
                    ),
                    size = Size(edge, h),
                )
            }

            if (edge >= w) return@Canvas

            // 2. 火线：橙黄渐变竖条
            val flameW = 16f
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0x00FF6A00),
                        Color(0xCCFF6A00),
                        Color(0xFFFFD050),
                        Color(0x00FFFFFF),
                    ),
                    startX = edge - flameW,
                    endX = edge + flameW,
                ),
                topLeft = Offset(edge - flameW, 0f),
                size = Size(flameW * 2f, h),
            )

            // 3. 火舌锯齿
            val teeth = 14
            for (i in 0 until teeth) {
                val y = h * i / teeth
                val jitter = (sin(i.toFloat() * 3.7f + progress * 40f) * 5f)
                drawRect(
                    color = Color(0xFFFF8A3D),
                    topLeft = Offset(edge + jitter, y),
                    size = Size(10f, h / teeth * 0.6f),
                )
            }

            // 4. 灰烬粒子
            particles.forEach { (px, py, pk) ->
                val pxScreen = w * px
                if (pxScreen < edge) {
                    val drift = (edge - pxScreen) * 0.18f * pk
                    val rise = -drift * 0.9f
                    val alpha = (1f - (edge - pxScreen) / w).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color(0xFFFFB060).copy(alpha = alpha * 0.75f),
                        radius = 1.4f * pk,
                        center = Offset(pxScreen + drift * 0.3f, h * py + rise),
                    )
                }
            }
        }
    }
}

/**
 * DL_DELETE_DIALOG_V339: 删除方式选择
 *
 * 用户要求：「下载好了的文件可选择删除（包括本地记录删除，文件删除和两个都要）」
 */
@Composable
fun DlDeleteDialog(
    fileName: String,
    onDismiss: () -> Unit,
    onDeleteRecord: () -> Unit,
    onDeleteFile: () -> Unit,
    onDeleteBoth: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(wpCardBg())
                .padding(20.dp),
        ) {
            Text("删除", fontSize = 16.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B1F23))
            Spacer(Modifier.height(4.dp))
            Text(fileName, fontSize = 11.5.sp, color = Color(0xFF9CA3AF), maxLines = 1)

            Spacer(Modifier.height(16.dp))

            DelOption(
                title = "只删记录",
                desc = "文件还留在手机里，列表里不再显示",
                color = Color(0xFF6B7280),
                onClick = onDeleteRecord,
            )
            Spacer(Modifier.height(9.dp))
            DelOption(
                title = "只删文件",
                desc = "释放存储空间，记录保留但标记为已删除",
                color = Color(0xFF6B7280),
                onClick = onDeleteFile,
            )
            Spacer(Modifier.height(9.dp))
            DelOption(
                title = "记录和文件都删",
                desc = "彻底清除，无法恢复",
                color = Color(0xFFEF4444),
                onClick = onDeleteBoth,
                danger = true,
            )

            Spacer(Modifier.height(16.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(Color(0xFFF7F8FA))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center,
            ) {
                Text("取消", fontSize = 14.sp, color = Color(0xFF6B7280))
            }
        }
    }
}

@Composable
private fun DelOption(
    title: String,
    desc: String,
    color: Color,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (danger) Color(0xFFFFF1F2) else Color(0xFFF8F9FB))
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = color)
        Spacer(Modifier.height(2.dp))
        Text(desc, fontSize = 10.5.sp, color = Color(0xFF9CA3AF))
    }
}