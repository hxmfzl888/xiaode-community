package com.xiaode.community.ui.square

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * QF_PINNED_V1: 全站置顶跑马灯，1:1 照搬清社 PinnedTickerView。
 *
 * 清社自绘规格：
 *   · 外层白盒：填充 #FFFFFF、圆角 8dp、描边 #DEDEDE、上下内边距 8dp
 *   · 内层「全站置顶」标签：深红 #EF4949 描边（不填充）、圆角 8dp
 *       左右内边距 7dp、上下 3dp、字号 13sp、文字同为深红
 *   · 标签距外框四周 4dp
 *   · 标签与标题间距 13dp
 *   · 标题：纯黑 #000000、12.5sp
 *   · 每 3000ms 向上滚动一次，动画 420ms
 *   · 按下反馈：缩放 0.97、透明度 0.82
 *   · 外层上边距 10dp、下边距 6dp
 *   · 盒子宽度 = 屏宽 − 左右各 24dp（在父容器里水平居中）
 */
private val PINNED_RED = Color(0xFFEF4949)
private val PINNED_STROKE = Color(0xFFDEDEDE)
private val PINNED_TITLE = Color(0xFF000000)

private const val PINNED_INTERVAL_MS = 3000L
private const val PINNED_DURATION_MS = 420

@Composable
fun QfPinnedTicker(
    titles: List<String>,
    modifier: Modifier = Modifier,
    onClick: (String) -> Unit = {},
) {
    if (titles.isEmpty()) return
    var index by remember(titles.size) { mutableIntStateOf(0) }
    val anim = remember { Animatable(0f) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // 每 3 秒上滚一次：先滚出（0→1），再切到下一条并复位
    LaunchedEffect(titles.size) {
        if (titles.size <= 1) return@LaunchedEffect
        while (true) {
            delay(PINNED_INTERVAL_MS)
            anim.animateTo(1f, tween(PINNED_DURATION_MS))
            index = (index + 1) % titles.size
            anim.snapTo(0f)
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp)
            .padding(horizontal = 24.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val s = if (pressed) 0.97f else 1f
                    scaleX = s
                    scaleY = s
                    alpha = if (pressed) 0.82f else 1f
                }
                .clip(RoundedCornerShape(8.dp))
                .background(wpCardBg())
                .border(1.dp, PINNED_STROKE, RoundedCornerShape(8.dp))
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                ) { titles.getOrNull(index)?.let(onClick) }
                .padding(vertical = 8.dp)
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(4.dp))
            // 内层「全站置顶」标签：深红描边，无填充
            Box(
                Modifier
                    .height(IntrinsicSize.Min)
                    .border(1.dp, PINNED_RED, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "全站置顶",
                    fontSize = 13.sp,
                    color = PINNED_RED,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(13.dp))
            // 标题：黑字，上滚动画（滚出 + 新条滚入）
            Box(Modifier.weight(1f).height(18.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    titles[index],
                    fontSize = 12.5.sp,
                    color = PINNED_TITLE,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .graphicsLayer {
                            translationY = -anim.value * size.height
                            alpha = 1f - anim.value
                        },
                )
            }
            Spacer(Modifier.width(4.dp))
        }
    }
}
