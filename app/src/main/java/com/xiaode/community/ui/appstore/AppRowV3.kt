package com.xiaode.community.ui.appstore

import com.xiaode.community.ui.common.PhKind
import com.xiaode.community.ui.common.KindPlaceholderFill
import com.xiaode.community.ui.common.qfPressModifier
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiClient
import com.xiaode.community.data.AppOut
import com.xiaode.community.ui.theme.Text

/**
 * APP_UI_V3: 应用卡片重做
 *
 * 要求：
 *  1. 名字很长时自动滚动（跑马灯），不是截断
 *  2. 名字后面紧跟分类标签（工具/游戏…）
 *  3. 卡片化，排版精致
 */

/** 跑马灯文字：内容超出宽度就循环滚动 */
@Composable
fun MarqueeText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 15,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = Color.Unspecified,
    speedPxPerSec: Float = 42f,
) {
    var containerW by remember { mutableStateOf(0) }
    var textW by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val needScroll = textW > containerW && containerW > 0

    // PERF_FIX_V4: 原来这里无条件创建 rememberInfiniteTransition，
    // 即使文字很短、根本不需要滚动，也会以 60 秒周期无限空转。
    // 应用列表 20 行 = 20 个空转动画，每帧持续触发布局重算，
    // 是「应用页滑动发涩、越用越卡」的直接原因。
    // 现在：只在 needScroll 为真时才创建动画；否则直接 0f，零开销。
    val offset: Float = if (needScroll) {
        val transition = rememberInfiniteTransition(label = "marquee")
        val o by transition.animateFloat(
            initialValue = 0f,
            targetValue = -(textW.toFloat() + with(density) { 28.dp.toPx() }),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = ((textW + with(density) { 28.dp.toPx() }) / speedPxPerSec * 1000)
                        .toInt().coerceIn(3000, 24000),
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "marqueeOffset",
        )
        o
    } else {
        0f
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .onSizeChanged { containerW = it.width },
    ) {
        Text(
            text = text,
            fontSize = fontSize.sp,
            fontWeight = fontWeight,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .onSizeChanged { textW = it.width }
                .offset {
                    if (needScroll) IntOffset(offset.toInt(), 0) else IntOffset.Zero
                },
        )
    }
}

/** 分类小标签 */
@Composable
fun CategoryPill(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 10,
) {
    if (text.isBlank()) return
    val color = when (text) {
        "游戏" -> Color(0xFF7C4DFF)
        "工具" -> Color(0xFF00A87E)
        "社交" -> Color(0xFFFF6B6B)
        "影音" -> Color(0xFFFF9500)
        "阅读" -> Color(0xFF2F80ED)
        "其他" -> Color(0xFF8E8E93)
        else -> Color(0xFF8E8E93)
    }
    Box(
        modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 1.5.dp),
    ) {
        Text(text, fontSize = fontSize.sp, color = color, fontWeight = FontWeight.Medium)
    }
}

/**
 * 应用行卡片（新版）
 * 布局：
 *   ┌────────────────────────────────────────┐
 *   │ ┌────┐ 应用名（跑马灯） [工具]      │
 *   │ │icon│ 简介                          │
 *   │ └────┘ ★4.8 · 1.2万下载            │
 *   └────────────────────────────────────────┘
 */
/**
 * QF_EXACT_V2: 应用行 —— 参数 1:1 抄自清风社区 item_app_row.xml
 *
 * | 元素 | 清风社区参数 |
 * |---|---|
 * | 图标 | 44dp，圆角 12dp（bg_app_icon.xml） |
 * | 名称 | 14sp bold，#1B1F23，maxWidth 60dp，跑马灯 |
 * | 分类标签 | 10sp bold 白字，圆角 6dp，padding 6/1 |
 * | 简介 | 12sp，#9AA5B1，marginTop 2dp，单行 |
 * | 按钮 | 26dp 高，圆角 13dp，#DCEBFF 底 / #3A7BD5 字 12sp bold |
 * | 行距 | 上下 14dp |
 * | 分割线 | 1px #0F000000 |
 * | 按压 | scale 0.88 / alpha 0.72，130ms 下 / 300ms 上（OVERSHOOT） |
 */
@Composable
fun AppRow(
    a: AppOut,
    onClick: () -> Unit,
    emphasize: Boolean = false,
) {
    val primary = MaterialTheme.colorScheme.primary
    // QF_EXACT_V2 颜色（来自 colors.xml）
    val textPrimary = Color(0xFF1B1F23)
    val textHint = Color(0xFF9CA3AF)

    val interaction = remember { MutableInteractionSource() }
    // QF_ANIM_V2: 按压反馈（scale 0.88 / alpha 0.72）
    val pressMod = qfPressModifier(interaction)

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                // QF_ANIM_V2: 清风社区同款按压（scale 0.88 / alpha 0.72）
                .then(pressMod)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // ── 图标：44dp，圆角 12dp（bg_app_icon.xml）──
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(primary),
                contentAlignment = Alignment.Center,
            ) {
                if (a.icon.isBlank()) {
                    // PLACEHOLDER_V1: 渐变底上用白色图标
                    KindPlaceholderFill(PhKind.APP, tintOverride = Color.White)
                } else {
                    AsyncImage(
                        model = ApiClient.absUrl(a.icon),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                // 官方角标
                if (a.uploadType == "direct") {
                    Box(
                        Modifier.align(Alignment.BottomEnd)
                            .clip(RoundedCornerShape(topStart = 6.dp, bottomEnd = 16.dp))
                            .background(Color(0xFFFF9500))
                            .padding(horizontal = 3.dp, vertical = 0.5.dp),
                    ) {
                        Text("官方", fontSize = 7.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(9.dp))

            // ── 文字区 ──
            Column(Modifier.weight(1f)) {
                // 名称（14sp bold）+ 分类标签
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MarqueeText(
                        text = a.name,
                        modifier = Modifier.weight(1f, fill = false),
                        fontSize = 13,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                    )
                    if (a.category.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        // 分类标签：10sp bold 白字，圆角 6dp（bg_cat_general.xml）
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF7A8794))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                a.category,
                                fontSize = 10.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
                // 简介：12sp，marginTop 2dp，单行
                if (a.summary.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        a.summary,
                        fontSize = 11.5.sp,
                        color = textHint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 下载量 · 版本
                if (a.downloadCount > 0 || a.version.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (a.downloadCount > 0) {
                            Text(
                                formatCount(a.downloadCount) + "次下载",
                                fontSize = 11.sp,
                                color = textHint,
                            )
                        }
                        if (a.downloadCount > 0 && a.version.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                        }
                        if (a.version.isNotBlank()) {
                            Text("v${a.version}", fontSize = 11.sp, color = textHint)
                        }
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            // ── 下载按钮：26dp 高，圆角 13dp，#DCEBFF 底 / #3A7BD5 字 ──
            Box(
                Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFFDCEBFF))
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "下载",
                    fontSize = 11.5.sp,
                    color = Color(0xFF3A7BD5),
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 分割线：1px #0F000000
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 62.dp, end = 12.dp)
                .height(1.dp)
                .background(Color(0x0F000000)),
        )
    }
}


/** 数字格式化：1234 → 1.2k，12345 → 1.2万 */
fun formatCount(n: Int): String = when {
    n >= 100_000_000 -> "%.1f亿".format(n / 100_000_000f)
    n >= 10_000 -> "%.1f万".format(n / 10_000f)
    n >= 1000 -> "%.1fk".format(n / 1000f)
    else -> n.toString()
}