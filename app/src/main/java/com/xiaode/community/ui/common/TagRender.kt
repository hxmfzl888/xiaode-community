package com.xiaode.community.ui.common
import androidx.compose.animation.animateColorAsState
import com.xiaode.community.ui.theme.AppColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.scale

/**
 * RICH_TAG_URL_V2: 统一富文本渲染
 *
 * 支持语法（与原 RichText 完全兼容，并新增标签与网址）：
 *   **粗体**            *斜体*            <u>下划线</u>
 *   [color=red]文字[/color]
 *   #标签#  或  #标签      → 蓝色，可点击
 *   https://xxx          → 蓝色下划线，可点击
 *
 * 关键：所有 span 都是叠加的，不会互相覆盖
 */

/** 标签蓝 */
val TagBlue = Color(0xFF2F80ED)
/** 网址蓝 */
val UrlBlue = Color(0xFF1A73E8)

/** 标签：允许中文、字母、数字、下划线、短横线，1~20 字 */
private val TAG_REGEX = Regex("#([\\u4e00-\\u9fa5A-Za-z0-9_\\-]{1,20})#?")

/**
 * 网址识别 URL_ALL_V1
 *
 * 支持三种形态，任意一种都算网址：
 *   1) 带协议：https://a.com/path?x=1   http://b.cn  ftp://c.io  ws://d.dev
 *   2) 带 www：www.shop.fun/abc
 *   3) 裸域名：shop.fun   you.com   bilibili.com/video/BV1xx   a.b.co
 *
 * 后缀白名单覆盖常见顶级域（含中文场景常用的 .cn/.top/.xyz/.fun/.you 等）。
 * 不匹配纯 IP 之外的无点字符串，避免把「1.5」「v2.8.6」误判为网址。
 */
private const val TLD = "com|cn|net|org|edu|gov|mil|int|io|co|me|tv|cc|xyz|top|shop|site|online|store|tech|app|dev|fun|you|info|biz|pro|link|live|club|space|website|press|host|cloud|art|design|blog|wiki|today|life|world|name|so|la|im|fm|am|gg|to|ai|ly|us|uk|jp|kr|hk|tw|sg|de|fr|ru|in|au|ca|br|it|nl|es|se|no|fi|dk|pl|ch|at|be|cz|pt|gr|tr|il|ae|sa|th|vn|my|id|ph|nz|za|mx|ar|cl"

private val URL_REGEX = Regex(
    "(?i)(" +
        "\\b(?:[a-z][a-z0-9+\\-]*://)[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+" +   // 1) 带协议
        "|\\bwww\\.[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+" +                     // 2) www.
        "|\\b(?:[a-z0-9](?:[a-z0-9\\-]{0,61}[a-z0-9])?\\.)+(?:" + TLD + ")\\b(?::\\d{1,5})?(?:[/?#][\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]*)?" +  // 3) 裸域名
        ")"
)

/** 网址是否「看起来合法」：至少含一个点，且不是纯版本号/小数 */
private fun looksLikeUrl(t: String): Boolean {
    if (t.length < 4) return false
    if (!t.contains('.')) return false
    // 排除 1.5、2.8.6 这类纯数字点分（版本号 / 小数）
    if (t.all { it.isDigit() || it == '.' || it == ':' }) return false
    return true
}

/**
 * 构建富文本
 * @return Pair(富文本, 标签列表)
 */
fun buildRichText(
    raw: String,
    tagColor: Color = TagBlue,
    urlColor: Color = UrlBlue,
): Pair<AnnotatedString, List<String>> {
    val tags = mutableListOf<String>()
    val ast = buildAnnotatedString {
        var i = 0
        // Markdown 状态栈
        var bold = false
        var italic = false
        var underline = false
        var strike = false
        val colorStack = ArrayDeque<Color?>()

        fun curColor(): Color? = colorStack.lastOrNull()

        fun styleOf(): SpanStyle = SpanStyle(
            fontWeight = if (bold) FontWeight.Bold else null,
            fontStyle = if (italic) FontStyle.Italic else null,
            textDecoration = when {
                underline && strike -> TextDecoration.combine(
                    listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                )
                underline -> TextDecoration.Underline
                strike -> TextDecoration.LineThrough
                else -> null
            },
            color = curColor() ?: Color.Unspecified,
        )

        fun appendStyled(s: String, extra: SpanStyle? = null, linkTag: String? = null) {
            val base = styleOf()
            val merged = if (extra == null) base else SpanStyle(
                fontWeight = extra.fontWeight ?: base.fontWeight,
                fontStyle = extra.fontStyle ?: base.fontStyle,
                textDecoration = extra.textDecoration ?: base.textDecoration,
                color = if (extra.color != Color.Unspecified) extra.color else base.color,
                background = extra.background,
            )
            if (linkTag != null) {
                pushStringAnnotation(tag = linkTag, annotation = s)
                withStyle(merged) { append(s) }
                pop()
            } else {
                withStyle(merged) { append(s) }
            }
        }

        while (i < raw.length) {
            // ── {#RRGGBB} 颜色（RichText 语法）──
            if (raw[i] == '{' && i + 1 < raw.length && raw[i + 1] == '#') {
                val end = raw.indexOf('}', i)
                if (end > i + 2 && end - i == 8) {
                    val hex = raw.substring(i + 2, end)
                    val c = parseColorSafe("#" + hex)
                    if (c != null) { colorStack.addLast(c); i = end + 1; continue }
                }
            }
            if (raw.startsWith("{/}", i)) {
                if (colorStack.isNotEmpty()) colorStack.removeLast()
                i += 3; continue
            }
            // ── [color=xxx] ──
            if (raw.startsWith("[color=", i)) {
                val end = raw.indexOf(']', i)
                if (end > 0) {
                    val v = raw.substring(i + 7, end)
                    val c = parseColorSafe(v)
                    if (c != null) { colorStack.addLast(c); i = end + 1; continue }
                }
            }
            if (raw.startsWith("[/color]", i)) {
                if (colorStack.isNotEmpty()) colorStack.removeLast()
                i += 8; continue
            }
            // ── <u> </u> ──
            if (raw.startsWith("<u>", i)) { underline = true; i += 3; continue }
            if (raw.startsWith("</u>", i)) { underline = false; i += 4; continue }
            // ── **粗体** ──
            if (raw.startsWith("**", i)) { bold = !bold; i += 2; continue }
            // ── ~~删除线~~ ──
            if (raw.startsWith("~~", i)) { strike = !strike; i += 2; continue }
            // ── *斜体*（单个星号）──
            if (raw[i] == '*') { italic = !italic; i += 1; continue }

            // ── #标签 ──
            if (raw[i] == '#') {
                val m = TAG_REGEX.matchAt(raw, i)
                if (m != null && m.value.length > 2) {
                    val name = m.groupValues[1]
                    if (name.isNotBlank() && !name.all { it.isDigit() }) {
                        if (!tags.contains(name)) tags.add(name)
                        appendStyled("#$name", SpanStyle(color = tagColor, fontWeight = FontWeight.Medium), "TAG")
                        i = m.range.last + 1
                        continue
                    }
                }
            }

            // ── 网址 URL_ALL_V1：不限定 h/w 开头，能匹配域名就识别 ──
            if (true) {
                val c = raw[i]
                // 域名首字符：字母或数字（数字用于 1.1.1.1 这类，但 looksLikeUrl 会排除纯数字）
                if (c.isLetterOrDigit()) {
                    // 前面若是字母/数字/./@（说明是单词中间），不当作网址开头
                    val prev = if (i > 0) raw[i - 1] else ' '
                    val canStart = !(prev.isLetterOrDigit() || prev == '.' || prev == '@' || prev == '/' || prev == '-')
                    if (canStart) {
                        val m = URL_REGEX.matchAt(raw, i)
                        if (m != null && looksLikeUrl(m.value)) {
                            // 去掉尾部的 .,;:!? 等标点（句末标点不算网址）
                            var url = m.value
                            var cut = 0
                            while (url.isNotEmpty() && url.last() in ".,;:!?\u3002\uff0c\uff1b\uff1a\uff01\uff1f") {
                                url = url.dropLast(1); cut += 1
                            }
                            if (url.length > 3 && looksLikeUrl(url)) {
                                appendStyled(
                                    url,
                                    SpanStyle(color = urlColor, textDecoration = TextDecoration.Underline),
                                    "URL",
                                )
                                i = m.range.last + 1 - cut
                                continue
                            }
                        }
                    }
                }
            }

            // ── 普通字符 ──
            appendStyled(raw[i].toString())
            i += 1
        }
    }
    return ast to tags
}

/** 颜色解析（与 RichText 的 parseColor 保持一致） */
private fun parseColorSafe(s: String): Color? {
    val t = s.trim()
    val NAMED = mapOf(
        "red" to Color(0xFFE53935), "orange" to Color(0xFFFB8C00),
        "yellow" to Color(0xFFFDD835), "green" to Color(0xFF43A047),
        "blue" to Color(0xFF1E88E5), "purple" to Color(0xFF8E24AA),
        "pink" to Color(0xFFEC407A), "gray" to Color(0xFF757575),
        "grey" to Color(0xFF757575), "black" to Color(0xFF000000),
        "white" to Color(0xFFFFFFFF),
    )
    NAMED[t.lowercase()]?.let { return it }
    if (t.startsWith("#")) {
        return try {
            val hex = t.substring(1)
            val full = if (hex.length == 3) hex.map { "$it$it" }.joinToString("") else hex
            val c = full.toLong(16)
            if (full.length == 6) Color((0xFF000000L or c).toInt()) else Color(c.toInt())
        } catch (_: Throwable) { null }
    }
    return null
}

/**
 * 富文本正文组件
 *  - 标签可点 → onClickTag
 *  - 网址可点 → onClickUrl
 */
@Composable
fun RichTagText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
    lineHeight: Int = 23,
    color: Color = Color.Unspecified,
    onClickTag: (String) -> Unit = {},
    onClickUrl: (String) -> Unit = {},
) {
    val (ast, _) = remember(text) { buildRichText(text) }

    // 用 ClickableText 实现 span 点击
    androidx.compose.foundation.text.ClickableText(
        text = ast,
        modifier = modifier,
        style = TextStyle(
            fontSize = fontSize.sp,
            lineHeight = lineHeight.sp,
            color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color,
        ),
        onClick = { offset ->
            ast.getStringAnnotations("TAG", offset, offset).firstOrNull()?.let {
                onClickTag(it.item); return@ClickableText
            }
            ast.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                onClickUrl(it.item); return@ClickableText
            }
        },
    )
}

/** 兼容旧调用名 */
@Composable
fun TagRichText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
    lineHeight: Int = 23,
    color: Color = Color.Unspecified,
    onClickTag: (String) -> Unit = {},
    onClickUrl: (String) -> Unit = {},
) = RichTagText(text, modifier, fontSize, lineHeight, color, onClickTag, onClickUrl)

/** 兼容旧调用（MomentCard 用的） */
fun buildTagString(
    raw: String,
    tagColor: Color = TagBlue,
    baseColor: Color = Color.Unspecified,
): Pair<AnnotatedString, List<String>> = buildRichText(raw, tagColor)

/**
 * 标签胶囊行
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TagChips(
    tags: List<String>,
    modifier: Modifier = Modifier,
    onClickTag: (String) -> Unit,
) {
    if (tags.isEmpty()) return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tags.forEach { t ->
            // TAG_TITLE_FIX_V1: 去掉 Material 默认涟漪（深色涟漪在浅色胶囊上会变黑块）
            //   改为按下时轻微变深 + 缩放，反馈清晰且不发黑
            //   同时点击热区扩到整个胶囊（含内边距），更容易点中
            val pressed = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            val bgColor by androidx.compose.animation.animateColorAsState(
                targetValue = if (pressed.value) AppColors.primary.copy(alpha = 0.26f)
                              else AppColors.primary.copy(alpha = 0.12f),
                label = "tagBg",
            )
            val interaction = androidx.compose.runtime.remember {
                androidx.compose.foundation.interaction.MutableInteractionSource()
            }
            androidx.compose.runtime.LaunchedEffect(interaction) {
                interaction.interactions.collect { ev ->
                    when (ev) {
                        is androidx.compose.foundation.interaction.PressInteraction.Press -> pressed.value = true
                        is androidx.compose.foundation.interaction.PressInteraction.Release -> pressed.value = false
                        is androidx.compose.foundation.interaction.PressInteraction.Cancel -> pressed.value = false
                    }
                }
            }
            Text(
                "#$t",
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bgColor)
                    .then(if (pressed.value) Modifier.scale(0.94f) else Modifier)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                    ) { onClickTag(t) }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                fontSize = 12.sp,
                style = TextStyle(color = AppColors.primary, fontWeight = FontWeight.Medium),
            )
        }
    }
}