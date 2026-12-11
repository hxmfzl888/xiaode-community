package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * QF_MINE_V3: 「我的」页组件 —— 1:1 复刻清风社区
 *
 * 来源：view_mine_header.xml / view_mine_stats.xml / view_mine_menu_a.xml
 *
 * 结构（自上而下）：
 *    背景图容器 280dp（用户卡居中浮在图上）
 *    统计卡 3 格（marginTop -24dp 叠压在背景上）
 *    菜单组（图标 22dp + 标题 15sp bold + 右箭头 18sp，上下 14dp / 左右 20dp）
 */

// ═══════════════ 用户统计卡（view_mine_stats.xml）═══════════════
/**
 * 三格统计卡：数字 24sp bold 红色，标签 13sp 灰色
 * padding 上下 22/18dp、左右 10dp
 * 卡片背景白 + 顶部圆角 20dp（bg_mine_content_card）
 * marginTop -24dp 让它上移压住背景图
 */
@Composable
fun QfMineStatsCard(
    items: List<Triple<String, String, () -> Unit>>,
    cornerRadius: Int = 20,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .offset(y = (-24).dp)
            .clip(RoundedCornerShape(topStart = cornerRadius.dp, topEnd = cornerRadius.dp))
            .background(wpCardBg())
            .padding(horizontal = 10.dp, vertical = 0.dp)
            .padding(top = 22.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { i, (num, label, onClick) ->
            if (i > 0) {
                Box(
                    Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(Color(0xFFEFEFEF)),
                )
            }
            val src = remember { MutableInteractionSource() }
            val pressMod = qfPressModifier(src)
            Column(
                Modifier
                    .weight(1f)
                    .then(pressMod)
                    .clickable(interactionSource = src, indication = null, onClick = onClick)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    num,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF0000),
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    label,
                    fontSize = 13.sp,
                    color = Color(0xFF6B7681),
                    maxLines = 1,
                )
            }
        }
    }
}

// ═══════════════ 菜单项（view_mine_menu_a.xml）═══════════════
/**
 * 菜单项：图标 22dp + 标题 15sp bold 深色 + 右箭头 18sp 浅灰
 * 上下 14dp、左右 20dp，项间 1dp 分割线
 */
@Composable
fun QfMenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    iconTint: Color? = null,
    trailing: String? = null,
    showArrow: Boolean = true,
) {
    val src = remember { MutableInteractionSource() }
    val pressMod = qfPressModifier(src)
    Row(
        Modifier
            .fillMaxWidth()
            .then(pressMod)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconTint ?: Color(0xFF6B7681),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1B1F23),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                trailing,
                fontSize = 13.sp,
                color = Color(0xFF9CA3AF),
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
        }
        if (showArrow) {
            Text(
                "›",
                fontSize = 18.sp,
                color = Color(0xFFC7CDD4),
                maxLines = 1,
            )
        }
    }
}

/** 菜单项分割线：1dp #F9F9F9 */
@Composable
fun QfMenuDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(1.dp)
            .background(Color(0xFFF9F9F9)),
    )
}

// ═══════════════ 会员卡（view_mine_vip.xml 风格）═══════════════
/**
 * 清风会员卡：金色渐变 + 左侧文案 + 右侧「立即开通」
 */
@Composable
fun QfVipCard(
    isVip: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val src = remember { MutableInteractionSource() }
    val pressMod = qfPressModifier(src)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .then(pressMod)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF2A2418), Color(0xFF1A1710))
                )
            )
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (isVip) "小德会员" else "开通小德会员",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFD8B875),
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                if (isVip) "会员特权已生效" else "解锁专属标识与更多特权",
                fontSize = 11.5.sp,
                color = Color(0x99D8B875),
                maxLines = 1,
            )
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFD8B875))
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            Text(
                if (isVip) "查看权益" else "立即开通",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2A2418),
            )
        }
    }
}

// ═══════════════ 头像（白环 + 框）═══════════════
/**
 * 清风社区头像：56dp 头像 + 60dp 白环 + 84dp 头像框
 * 全部居中叠在 90dp 的容器里
 */
@Composable
fun QfMineAvatar(
    avatarUrl: String?,
    frameUrl: String?,
    boxSize: Dp = 90.dp,
) {
    Box(
        Modifier.size(boxSize),
        contentAlignment = Alignment.Center,
    ) {
        // 白环 60dp
        Box(
            Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(wpCardBg()),
        )
        // 头像 56dp
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color(0xFFE8EAED)),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                // FIX_AVATAR_BLANK: 必须走 absUrl 补全，否则相对路径加载失败显示空白
                coil.compose.AsyncImage(
                    model = com.xiaode.community.data.ApiClient.absUrl(avatarUrl),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            } else {
                Text("头", fontSize = 20.sp, color = Color(0xFF9CA3AF))
            }
        }
        // 头像框 84dp（无框时跳过）
        if (!frameUrl.isNullOrBlank()) {
            coil.compose.AsyncImage(
                model = com.xiaode.community.data.ApiClient.absUrl(frameUrl),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.size(84.dp),
            )
        }
    }
}