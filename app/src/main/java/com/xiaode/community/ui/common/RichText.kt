package com.xiaode.community.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * RT_V1: 轻量富文本解析
 * 支持：
 *   **加粗**        -> 加粗
 *   __下划线__      -> 下划线
 *   {#FF5722}文字{/} -> 指定颜色
 *   ~~删除线~~      -> 删除线
 *   *斜体*          -> 斜体
 * 解析失败时原样显示，不会崩。
 */
object RichText {

    // FIX_REGEX: android 的 java.util.regex 解析 \{/} 会抛 PatternSyntaxException
    // 导致 ExceptionInInitializerError。改为手动扫描，逻辑等价
    private const val COLOR_OPEN = "{#"
    private const val COLOR_CLOSE = "{/}"

    /** 把纯文本解析成 AnnotatedString */
    fun parse(
        raw: String,
        color: Color,
        fontSize: TextUnit = 15.sp,
        bold: Boolean = false,
    ): AnnotatedString {
        if (raw.isEmpty()) return AnnotatedString("")
        return buildAnnotatedString {
            // FIX_REGEX: 手动扫描 {#RRGGBB}...{/} ，不使用正则
            // （android 的 java.util.regex 对 \{/} 会抛 PatternSyntaxException）
            var i = 0
            var plainStart = 0
            while (i < raw.length) {
                if (raw.startsWith(COLOR_OPEN, i)) {
                    val hexStart = i + COLOR_OPEN.length
                    if (hexStart + 6 <= raw.length) {
                        val hexPart = raw.substring(hexStart, hexStart + 6)
                        val isHex = hexPart.all { ch ->
                            (ch in '0'..'9') || (ch in 'a'..'f') || (ch in 'A'..'F')
                        }
                        if (isHex && hexStart + 6 < raw.length && raw[hexStart + 6] == '}') {
                            val closeIdx = raw.indexOf(COLOR_CLOSE, hexStart + 7)
                            if (closeIdx >= 0) {
                                if (i > plainStart) {
                                    appendInline(raw.substring(plainStart, i), color, bold)
                                }
                                val inner = raw.substring(hexStart + 7, closeIdx)
                                val c = try {
                                    Color(android.graphics.Color.parseColor("#" + hexPart))
                                } catch (_: Exception) {
                                    color
                                }
                                val styleStart = length
                                appendInline(inner, color, bold)
                                if (length > styleStart) {
                                    addStyle(SpanStyle(color = c), styleStart, length)
                                }
                                i = closeIdx + COLOR_CLOSE.length
                                plainStart = i
                                continue
                            }
                        }
                    }
                }
                i++
            }
            if (plainStart < raw.length) {
                appendInline(raw.substring(plainStart), color, bold)
            }
        }
    }

    /** 解析 **加粗** __下划线__ ~~删除~~ *斜体* */
    private fun AnnotatedString.Builder.appendInline(
        text: String,
        baseColor: Color,
        baseBold: Boolean,
    ) {
        val tokenRe = Regex("""\*\*(.+?)\*\*|__(.+?)__|~~(.+?)~~|\*(.+?)\*""", RegexOption.DOT_MATCHES_ALL)
        var idx = 0
        val found = tokenRe.findAll(text).toList()
        if (found.isEmpty()) {
            pushStyle(baseColor, baseBold, false, false, false)
            append(text)
            pop()
            return
        }
        for (m in found) {
            if (m.range.first > idx) {
                pushStyle(baseColor, baseBold, false, false, false)
                append(text.substring(idx, m.range.first))
                pop()
            }
            val g = m.groupValues
            val start = length
            when {
                g[1].isNotEmpty() -> { // **加粗**
                    pushStyle(baseColor, true, false, false, false)
                    append(g[1])
                    pop()
                }
                g[2].isNotEmpty() -> { // __下划线__
                    pushStyle(baseColor, baseBold, true, false, false)
                    append(g[2])
                    pop()
                }
                g[3].isNotEmpty() -> { // ~~删除线~~
                    pushStyle(baseColor, baseBold, false, false, true)
                    append(g[3])
                    pop()
                }
                g[4].isNotEmpty() -> { // *斜体*
                    pushStyle(baseColor, baseBold, false, true, false)
                    append(g[4])
                    pop()
                }
            }
            if (length == start) append("")
            idx = m.range.last + 1
        }
        if (idx < text.length) {
            pushStyle(baseColor, baseBold, false, false, false)
            append(text.substring(idx))
            pop()
        }
    }

    private fun AnnotatedString.Builder.pushStyle(
        c: Color,
        b: Boolean,
        u: Boolean,
        italic: Boolean,
        strike: Boolean,
    ) {
        pushStyle(
            SpanStyle(
                color = c,
                fontWeight = if (b) FontWeight.Bold else FontWeight.Normal,
                textDecoration = when {
                    u && strike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                    u -> TextDecoration.Underline
                    strike -> TextDecoration.LineThrough
                    else -> null
                },
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            )
        )
    }
}

/** 富文本 Text：帖子正文/评论内容统一用这个渲染 */
@Composable
fun RichTextText(
    raw: String,
    color: Color = Color(0xFF374151),
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 24.sp,
    bold: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    overflow: androidx.compose.ui.text.style.TextOverflow = androidx.compose.ui.text.style.TextOverflow.Clip,
    modifier: Modifier = Modifier,
) {
    val annotated = remember(raw, color, bold) { RichText.parse(raw, color, fontSize, bold) }
    Text(
        text = annotated,
        fontSize = fontSize,
        lineHeight = lineHeight,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier,
    )
}
/**
 * URI_TO_FILE: 把 content Uri 拷贝到缓存目录，返回 File
 * 用于评论选图后上传
 */
fun uriToFile(ctx: android.content.Context, uri: android.net.Uri): java.io.File? {
    return try {
        val resolver = ctx.contentResolver
        val mime = resolver.getType(uri) ?: "image/jpeg"
        val ext = when {
            mime.contains("png") -> ".png"
            mime.contains("gif") -> ".gif"
            mime.contains("webp") -> ".webp"
            else -> ".jpg"
        }
        val f = java.io.File(ctx.cacheDir, "cm_" + System.currentTimeMillis() + "_" + (0..999).random() + ext)
        resolver.openInputStream(uri)?.use { input ->
            f.outputStream().use { out -> input.copyTo(out) }
        } ?: return null
        f
    } catch (_: Exception) {
        null
    }
}
