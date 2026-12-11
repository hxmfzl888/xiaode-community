package com.xiaode.community.ui.resource

import androidx.compose.foundation.interaction.MutableInteractionSource
import com.xiaode.community.ui.common.qfPressModifier
import com.xiaode.community.ui.common.qfEnterModifier
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiClient
import com.xiaode.community.data.ResourceOut
import com.xiaode.community.ui.common.ListDS
import com.xiaode.community.ui.common.ResTypeStyle
import com.xiaode.community.ui.common.MarqueeName
import androidx.compose.foundation.clickable
/**
 * QF_EXACT_V2: 资源卡片 —— 参数 1:1 抄自清风社区
 *
 * 样式来源：
 *  - item_app_row.xml：图标/文字/按钮布局
 *  - item_app_cat_row.xml：图标 52dp、行上下 12dp、标题 14sp bold #111
 *  - bg_app_icon.xml：圆角 16dp
 *  - bg_app_download.xml：#DCEBFF 底 圆角 15dp
 *  - colors.xml：text_hint #9AA5B1
 *
 * 按压：scale 0.88 / alpha 0.72（Anim.attachPressFeedback）
 */
@Composable
fun ResourceCard(
    r: ResourceOut,
    onClick: () -> Unit = {},
    index: Int = -1,
) {
    val textHint = Color(0xFF9CA3AF)
    val interaction = remember { MutableInteractionSource() }
    // QF_ANIM_V2: 按压反馈（scale 0.88 / alpha 0.72）
    val pressMod = qfPressModifier(interaction)

    // QF_ANIM_V2: 瀑布式入场（index >= 0 才播）
    // 注意：qfEnterModifier 是 @Composable，必须在条件外先算出来
    val enterMod = if (index >= 0) qfEnterModifier(index) else Modifier

    Column(
        Modifier
            .fillMaxWidth()
            .then(enterMod),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(pressMod)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // ── 图标 44dp 圆角 12dp ──
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ResTypeStyle.bg(r.resType)),
                contentAlignment = Alignment.Center,
            ) {
                if (r.cover.isNotBlank() && r.resType != "link") {
                    AsyncImage(
                        model = ApiClient.absUrl(r.cover),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        ResTypeStyle.icon(r.resType),
                        null,
                        tint = ResTypeStyle.fg(r.resType),
                        modifier = Modifier.size(26.dp),
                    )
                }
                // 免费角标
                if (!r.isPaid) {
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .clip(RoundedCornerShape(topEnd = 6.dp, bottomStart = 16.dp))
                            .background(Color(0xFF34C759))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            "免费", fontSize = 7.5.sp,
                            color = Color.White, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))

            // ── 文字区 ──
            Column(Modifier.weight(1f)) {
                // 名称 14sp bold #1B1F23 + 跑马灯
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MarqueeName(r.name, fontSize = 13.sp)
                    if (r.price > 0) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFFFF3E0))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                "${r.price}金币",
                                fontSize = 10.sp,
                                color = Color(0xFFE8890C),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
                // 简介 12sp #9AA5B1
                if (r.summary.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        r.summary,
                        fontSize = 11.5.sp,
                        color = textHint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 下载量 · 大小
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (r.downloadCount > 0) {
                        Text(
                            "${r.downloadCount}次下载",
                            fontSize = 11.sp,
                            color = textHint,
                        )
                    }
                    if (r.fileSize > 0) {
                        if (r.downloadCount > 0) Spacer(Modifier.width(8.dp))
                        Text(fmtSize(r.fileSize), fontSize = 11.sp, color = textHint)
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            // ── 按钮 26dp 圆角 13dp ──
            Box(
                Modifier
                    .height(26.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color(0xFFDCEBFF))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "获取",
                    fontSize = 11.5.sp,
                    color = Color(0xFF3A7BD5),
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 分割线 1px #0F000000
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 68.dp, end = 14.dp)
                .height(1.dp)
                .background(Color(0x0F000000)),
        )
    }
}



private fun fmtSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1024 -> String.format("%.2f GB", mb / 1024)
        mb >= 1 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb)
    }
}
