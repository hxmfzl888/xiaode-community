/** SHARE_WEB_V1: 应用/资源分享 —— 结合网页版 */
package com.xiaode.community.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * 分享应用/资源到网页版
 *
 * 分享出去的是 web.html 的链接，别人点开就能在网页版看到这个应用/文件，
 * 网页版里再引导去下载，形成闭环。
 *
 * @param ctx 上下文
 * @param name 应用/资源名称
 * @param isFile true=文件资源，false=应用
 * @param extra 额外信息（版本号或分类）
 */
fun shareToWeb(ctx: Context, name: String, isFile: Boolean, extra: String = "") {
    val url = if (isFile) "https://example.com/web.html#file" else "https://example.com/web.html#app"

    val title = if (isFile) {
        buildString {
            append("【小德社区】").append(name)
            append(" —— 社区文件资源")
            if (extra.isNotBlank()) append("（").append(extra).append("）")
        }
    } else {
        buildString {
            append("【小德社区】").append(name)
            if (extra.isNotBlank()) append(" ").append(extra)
            append(" —— 社区应用")
        }
    }

    val text = "$title\n$url\n\n打开链接即可在网页版查看，或在「小德社区」App 内下载。"

    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(
            Intent.createChooser(intent, "分享到").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        // 兜底：复制到剪贴板
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("小德社区", text))
        } catch (_: Exception) {}
    }
}

/** 只分享网页版链接（更轻量） */
fun shareWebLink(ctx: Context, isFile: Boolean) {
    val url = if (isFile) "https://example.com/web.html#file" else "https://example.com/web.html#app"
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "小德社区 · 社区${if (isFile) "文件" else "应用"}\n$url")
        }
        ctx.startActivity(
            Intent.createChooser(intent, "分享到").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {}
}