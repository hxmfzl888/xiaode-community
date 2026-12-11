package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * DL_CHOOSE_V339: 下载方式选择
 *
 * 用户要求：「点击下载按钮时，应该是弹出选项"本地下载""浏览器下载"
 *            因为有的不是直链」
 *
 * 两个选项：
 *   - 本地下载：App 内下载，支持进度/断点/后台，但要求直链
 *   - 浏览器下载：交给系统浏览器，适合网盘跳转、需要 Cookie 的非直链
 */
@Composable
fun DlChooseDialog(
    fileName: String,
    url: String,
    onDismiss: () -> Unit,
    onLocal: () -> Unit,
    onBrowser: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(wpCardBg())
                .padding(20.dp),
        ) {
            Text(
                "选择下载方式",
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1B1F23),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                fileName,
                fontSize = 11.5.sp,
                color = Color(0xFF9CA3AF),
                maxLines = 1,
            )

            Spacer(Modifier.height(16.dp))

            // ---- 本地下载 ----
            DlOptionRow(
                icon = "↓",
                iconBg = Color(0xFFF3E8FF),
                iconColor = Color(0xFF3CC9A4),
                title = "本地下载",
                desc = "App 内下载，可看进度、能暂停续传",
                enabled = true,
                onClick = {
                    onDismiss()
                    onLocal()
                },
            )

            Spacer(Modifier.height(10.dp))

            // ---- 浏览器下载 ----
            DlOptionRow(
                icon = "↗",
                iconBg = Color(0xFFE8F2FF),
                iconColor = Color(0xFF3A7BD5),
                title = "浏览器下载",
                desc = "网盘、需登录的链接用这个",
                enabled = true,
                onClick = {
                    onDismiss()
                    onBrowser()
                },
            )

            Spacer(Modifier.height(14.dp))

            // 提示
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFFFF8E6))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    "本地下载遇到失败时，多半是链接不是直链，改用浏览器下载即可",
                    fontSize = 11.sp,
                    color = Color(0xFFB8860B),
                    lineHeight = 16.sp,
                )
            }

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
private fun DlOptionRow(
    icon: String,
    iconBg: Color,
    iconColor: Color,
    title: String,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFF8F9FB))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Text(icon, fontSize = 19.sp, color = iconColor, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1B1F23))
            Spacer(Modifier.height(2.dp))
            Text(desc, fontSize = 11.sp, color = Color(0xFF9CA3AF))
        }
    }
}