/** IOS_POPUP_V1: 仿 iOS 风格强制弹窗 */
package com.xiaode.community.ui.mine

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xiaode.community.data.VersionInfo
import com.xiaode.community.data.PopupItem
import kotlin.system.exitProcess

/**
 * 仿 iOS 风格的强制弹窗
 *
 * 特点：
 * - 中央卡片，圆角 20dp，白色/深色自适配
 * - 标题粗体居中，正文左对齐可滚动
 * - 底部按钮等宽分割线（iOS 经典样式）
 * - 点空白/返回键都不会关闭（除非后台设置 popup_force_exit=false 时允许）
 * - 按钮行为由后台配置：跳浏览器 / 退出应用 / 无响应
 */
@Composable
fun IosPopup(
    title: String,
    content: String,
    btn1Text: String,
    btn1Action: String,
    btn1Url: String,
    btn2Text: String,
    btn2Action: String,
    btn2Url: String,
    forceExit: Boolean,
    onDismiss: () -> Unit,
    imageUrl: String = "",
) {
    val ctx = LocalContext.current

    // APP_POPUP_MULTI: 三种行为
    //   close  = 关闭弹窗（用户点了窗就消失，这是最常见的「知道了」）
    //   update = 关闭弹窗 + 跳转浏览器
    //   exit   = 退出应用
    fun doAction(action: String, url: String) {
        when (action) {
            "update" -> {
                onDismiss()
                val u = url.ifBlank { "https://example.com/" }
                try {
                    ctx.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(u))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {}
            }
            "exit" -> {
                try {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    exitProcess(0)
                } catch (_: Throwable) {
                    exitProcess(0)
                }
            }
            else -> {
                // close：直接关掉
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = {
            // 只有 forceExit=false 时才允许点空白关闭
            if (!forceExit) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !forceExit,
            dismissOnClickOutside = !forceExit,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            Modifier.fillMaxSize().padding(horizontal = 36.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    // APP_POPUP_MULTI: 可选配图
                    if (imageUrl.isNotBlank()) {
                        coil.compose.AsyncImage(
                            model = com.xiaode.community.data.ApiClient.absUrl(imageUrl),
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                        )
                    }
                    // ===== 标题 =====
                    Spacer(Modifier.height(22.dp))
                    Text(
                        title.ifBlank { "发现新版本" },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1C22),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    )

                    // ===== 正文 =====
                    if (content.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .padding(horizontal = 20.dp),
                        ) {
                            Text(
                                content,
                                fontSize = 13.5.sp,
                                color = Color(0xFF5C6270),
                                lineHeight = 20.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    // ===== iOS 风格按钮区（细分割线）=====
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.6.dp)
                            .background(Color(0xFFE5E5EA)),
                    )

                    Row(Modifier.fillMaxWidth().height(50.dp)) {
                        // 次按钮（有才显示，放左边）
                        if (btn2Text.isNotBlank()) {
                            TextButton(
                                onClick = { doAction(btn2Action, btn2Url) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                shape = RoundedCornerShape(0.dp),
                            ) {
                                Text(
                                    btn2Text,
                                    fontSize = 16.sp,
                                    color = if (btn2Action == "exit") Color(0xFFEF4444) else Color(0xFF6C4CF1),
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                            Box(
                                Modifier
                                    .width(0.6.dp)
                                    .fillMaxHeight()
                                    .background(Color(0xFFE5E5EA)),
                            )
                        }
                        // 主按钮
                        TextButton(
                            onClick = { doAction(btn1Action, btn1Url) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            shape = RoundedCornerShape(0.dp),
                        ) {
                            Text(
                                btn1Text.ifBlank { "确定" },
                                fontSize = 16.sp,
                                color = Color(0xFF6C4CF1),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 兼容旧调用：用 VersionInfo 驱动 iOS 弹窗
 */
@Composable
fun ForceUpdateDialog(info: VersionInfo?, currentVersion: String) {
    val enabled = info?.popupEnabled ?: false
    // 后台没开弹窗 → 不显示任何东西
    if (!enabled) return

    val title = info?.popupTitle.orEmpty().ifBlank { "发现新版本" }
    val content = info?.popupContent.orEmpty().ifBlank {
        info?.notice.orEmpty().ifBlank { "请更新到最新版本后继续使用。" }
    }

    // 如果 changelog 有内容，拼在正文后面
    val finalContent = buildString {
        append(content)
        val cl = info?.changelog.orEmpty()
        if (cl.isNotBlank()) {
            append("\n\n更新内容：\n")
            append(cl)
        }
        if (!info?.latestVersion.isNullOrBlank()) {
            append("\n\n最新版本：v")
            append(info?.latestVersion)
        }
    }

    IosPopup(
        title = title,
        content = finalContent,
        btn1Text = info?.popupBtn1Text.orEmpty().ifBlank { "立即更新" },
        btn1Action = info?.popupBtn1Action.orEmpty().ifBlank { "update" },
        btn1Url = info?.popupBtn1Url.orEmpty().ifBlank { info?.downloadUrl.orEmpty() },
        btn2Text = info?.popupBtn2Text.orEmpty(),
        btn2Action = info?.popupBtn2Action.orEmpty().ifBlank { "exit" },
        btn2Url = info?.popupBtn2Url.orEmpty(),
        forceExit = info?.popupForceExit ?: false,
        onDismiss = { /* 强制弹窗不可关闭 */ },
    )
}

/**
 * APP_POPUP_MULTI: 用 PopupItem 驱动弹窗
 */
@Composable
fun IosPopupItem(item: PopupItem, onDismiss: () -> Unit) {
    val ctx2 = LocalContext.current
    IosPopup(
        title = item.title.ifBlank { "提示" },
        content = item.content,
        btn1Text = item.btn1Text.ifBlank { "知道了" },
        btn1Action = item.btn1Action.ifBlank { "close" },
        btn1Url = item.btn1Url,
        btn2Text = item.btn2Text,
        btn2Action = item.btn2Action.ifBlank { "close" },
        btn2Url = item.btn2Url,
        forceExit = item.forceExit,
        onDismiss = onDismiss,
        imageUrl = item.image,
    )
}
