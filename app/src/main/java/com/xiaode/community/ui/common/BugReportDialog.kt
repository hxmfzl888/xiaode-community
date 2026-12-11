package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xiaode.community.CrashCatcher
import com.xiaode.community.XiaodeApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * BUG_REPORT_V1: Bug 反馈
 *
 * 用户要求：「顶栏菜单旁加一个 bug 反馈按钮，点击跳转邮箱自动获取日志（没有则不用），
 *            发给 hrlzhk@qq.com」
 *
 * 实现：
 *   1. 弹窗展示诊断日志（读 CrashCatcher，没有就显示"无日志"）
 *   2. 用户可填写问题描述
 *   3. 点发送 -> 拉起系统邮件客户端，收件人预填 hrlzhk@qq.com，
 *      主题预填版本号，正文自动带上设备信息和日志
 *   4. 日志太长时提示用户如何附加
 */
@Composable
fun BugReportDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val logText = remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var desc by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        logText.value = withContext(Dispatchers.IO) {
            runCatching { CrashCatcher.readLog(ctx) }.getOrNull().orEmpty()
        }
        loading = false
    }

    val version = remember {
        runCatching {
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            "${pi.versionName} (${pi.versionCode})"
        }.getOrNull() ?: "unknown"
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(wpCardBg())
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text("反馈问题", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B1F23))
            Spacer(Modifier.height(4.dp))
            Text(
                "发送至 hrlzhk@qq.com",
                fontSize = 11.5.sp,
                color = Color(0xFF9CA3AF),
            )

            Spacer(Modifier.height(14.dp))

            // 描述输入
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                placeholder = { Text("描述你遇到的问题…", fontSize = 13.sp, color = Color(0xFFB6BEC7)) },
                modifier = Modifier.fillMaxWidth().height(96.dp),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF3CC9A4),
                    unfocusedBorderColor = Color(0xFFE4E8ED),
                ),
            )

            Spacer(Modifier.height(12.dp))

            // 日志区
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("诊断日志", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = Color(0xFF1B1F23))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (loading) "读取中…" else if (logText.value.isBlank()) "无日志" else "${logText.value.length} 字符",
                    fontSize = 11.sp,
                    color = Color(0xFF9CA3AF),
                )
            }
            Spacer(Modifier.height(6.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF7F8FA))
                    .padding(10.dp),
            ) {
                if (loading) {
                    Text("读取中…", fontSize = 11.sp, color = Color(0xFF9CA3AF))
                } else if (logText.value.isBlank()) {
                    Text(
                        "暂无崩溃日志，可直接发送问题描述",
                        fontSize = 11.sp,
                        color = Color(0xFF9CA3AF),
                    )
                } else {
                    SelectionContainer {
                        Text(
                            logText.value.takeLast(4000),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF6B7280),
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(Color(0xFFF7F8FA))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("取消", fontSize = 14.sp, color = Color(0xFF6B7280))
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(Color(0xFF3CC9A4))
                        .clickable {
                            sendBugMail(ctx, version, desc, logText.value)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("发送邮件", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

private fun sendBugMail(ctx: android.content.Context, version: String, desc: String, log: String) {
    val body = buildString {
        appendLine("【问题描述】")
        appendLine(desc.ifBlank { "（未填写）" })
        appendLine()
        appendLine("【设备信息】")
        appendLine("App 版本：$version")
        appendLine("Android：${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
        appendLine("机型：${android.os.Build.BRAND} ${android.os.Build.MODEL}")
        appendLine()
        if (log.isNotBlank()) {
            appendLine("【诊断日志】")
            appendLine(log.takeLast(4000))
        } else {
            appendLine("【诊断日志】无")
        }
    }
    val subject = "小德社区 Bug 反馈 v$version"
    // 优先用 mailto，让用户自己选邮件 App
    val uri = Uri.parse("mailto:hrlzhk@qq.com")
        .buildUpon()
        .appendQueryParameter("subject", subject)
        .appendQueryParameter("body", body)
        .build()
    runCatching {
        ctx.startActivity(
            Intent(Intent.ACTION_SENDTO, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }.onFailure {
        // 没有邮件 App，退回通用分享
        runCatching {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_EMAIL, arrayOf("hrlzhk@qq.com"))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(Intent.createChooser(share, "发送反馈").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }
}