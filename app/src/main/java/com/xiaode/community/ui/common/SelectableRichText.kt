package com.xiaode.community.ui.common

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/**
 * SELECTABLE_RICH_V1: 长按可选择的富文本正文
 *
 * 特性：
 *  1. 长按 → 弹出系统选择菜单，可拖选部分文字再复制（不是整段复制）
 *  2. 点击 #标签 → 跳搜索
 *  3. 点击网址 → 弹选择：内置/外置浏览器
 *  4. 支持 **粗体** *斜体* <u>下划线</u> [color=x]颜色[/color]
 */
@Composable
fun SelectableRichText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
    lineHeight: Int = 24,
    color: Color = Color.Unspecified,
    onClickTag: (String) -> Unit = {},
    onClickUrl: (String) -> Unit = {},
) {
    val (ast, _) = remember(text) { buildRichText(text) }

    // 外面套 SelectionContainer：长按可选择部分文字
    SelectionContainer {
        ClickableText(
            text = ast,
            modifier = modifier.pointerInput(ast) {
                detectTapGestures(
                    onTap = { pos ->
                        val offset = try {
                            // ClickableText 的 onClick 会处理，这里只做兜底
                            -1
                        } catch (_: Throwable) { -1 }
                        if (offset >= 0) {
                            // 留空
                        }
                    },
                )
            },
            style = TextStyle(
                fontSize = fontSize.sp,
                lineHeight = lineHeight.sp,
                color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color,
            ),
            onClick = { offset ->
                ast.getStringAnnotations("TAG", offset, offset).firstOrNull()?.let {
                    onClickTag(it.item)
                    return@ClickableText
                }
                ast.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                    onClickUrl(it.item)
                    return@ClickableText
                }
            },
        )
    }
}