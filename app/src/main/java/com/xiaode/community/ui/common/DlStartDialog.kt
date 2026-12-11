package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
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
 * DL_START_DIALOG_V339: 点击下载后提示「前往下载管理」
 *
 * 用户要求：「点击下载时跳出提示前往下载管理（按钮）」
 *
 * 交互：
 *   下载已开始 -> 弹这个面板
 *   「留在本页」 关闭
 *   「前往下载管理」 跳 downloads 页面
 */
@Composable
fun DlStartDialog(
    fileName: String,
    onDismiss: () -> Unit,
    onGoManager: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(wpCardBg())
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 图标：紫色圆底 + 下载箭头
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFFF3E8FF)),
                contentAlignment = Alignment.Center,
            ) {
                Text("↓", fontSize = 26.sp, color = Color(0xFF3CC9A4), fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(14.dp))

            Text(
                "已开始下载",
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1B1F23),
            )

            Spacer(Modifier.height(6.dp))

            Text(
                fileName,
                fontSize = 12.sp,
                color = Color(0xFF9CA3AF),
                maxLines = 2,
            )

            Spacer(Modifier.height(4.dp))

            Text(
                "可前往下载管理查看进度",
                fontSize = 12.sp,
                color = Color(0xFF9CA3AF),
            )

            Spacer(Modifier.height(20.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFFF7F8FA))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("留在本页", fontSize = 14.sp, color = Color(0xFF6B7280))
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF3CC9A4))
                        .clickable { onGoManager() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("前往下载管理", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}