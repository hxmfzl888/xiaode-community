package com.xiaode.community.ui.square

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

/**
 * CODE_FILE_CARD_V1: 代码文件卡片
 *
 * 三个操作：
 *  - 预览：仅 html/web/css/js 显示（能真正渲染），跳 HtmlPreviewScreen
 *  - 查看代码：展开/收起源码，等宽字体
 *  - 下载：接入 DownloadCore，进入下载管理
 */
@Composable
fun CodeFileCard(
    nav: NavController?,
    url: String,
    name: String,
    size: Int,
    lang: String,
    code: String,
) {
    val ctx = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    val l = lang.lowercase()
    val canPreview = l in setOf("html", "web", "css", "js", "mjs", "")
    val ext = name.substringAfterLast('.', "").lowercase()

    val pair = when (ext.ifBlank { l }) {
        "html", "htm" -> "HTML" to Color(0xFFE44D26)
        "css" -> "CSS" to Color(0xFF2965F1)
        "js", "mjs" -> "JavaScript" to Color(0xFFC9A227)
        "ts" -> "TypeScript" to Color(0xFF3178C6)
        "py" -> "Python" to Color(0xFF3776AB)
        "java" -> "Java" to Color(0xFFB07219)
        "kt" -> "Kotlin" to Color(0xFFA97BFF)
        "json" -> "JSON" to Color(0xFF6B7280)
        "xml" -> "XML" to Color(0xFF8B5CF6)
        "md" -> "Markdown" to Color(0xFF083FA1)
        "go" -> "Go" to Color(0xFF00ADD8)
        "rs" -> "Rust" to Color(0xFFDEA584)
        "c", "h" -> "C" to Color(0xFF555555)
        "cpp", "hpp" -> "C++" to Color(0xFF00599C)
        "sql" -> "SQL" to Color(0xFFE38C00)
        "vue" -> "Vue" to Color(0xFF41B883)
        else -> (ext.uppercase().ifBlank { "CODE" }) to Color(0xFF6B7280)
    }
    val langLabel = pair.first
    val langColor = pair.second

    Column(
        modifier = Modifier.fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp)
                    .background(langColor.copy(alpha = 0.12f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Description, null,
                    tint = langColor, modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.background(langColor.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(langLabel, fontSize = 9.sp, color = langColor, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        fmtCodeSize(size),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (canPreview) {
                CodeCardBtn("预览", Icons.Filled.PlayArrow, primary = true) {
                    nav?.navigate(
                        "html_preview?code=" + android.net.Uri.encode(code) +
                            "&lang=" + android.net.Uri.encode(lang)
                    )
                }
            }
            CodeCardBtn("查看代码", Icons.Filled.Code, primary = false) {
                expanded = !expanded
            }
            CodeCardBtn("下载", Icons.Filled.Download, primary = false) {
                val full = if (url.startsWith("http")) url else "https://example.com" + url
                com.xiaode.community.data.DownloadCore.start(
                    ctx = ctx,
                    url = full,
                    fileName = name,
                    title = name,
                    kind = "code",
                )
                com.xiaode.community.ui.common.QfToast.ok("已加入下载：" + name)
            }
        }
        if (expanded && code.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth()
                    .background(Color(0xFF1E1E1E), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text(
                    code,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = Color(0xFFD4D4D4),
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun CodeCardBtn(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (primary) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surface,
        border = if (primary) null
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon, null,
                tint = if (primary) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                label,
                fontSize = 11.sp,
                color = if (primary) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private fun fmtCodeSize(bytes: Int): String = when {
    bytes <= 0 -> "未知大小"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MB", bytes / 1024f / 1024f)
}