package com.xiaode.community.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

private val CPRIPRI = Color(0xFF3CC9A4)
private val CPT1 = Color(0xFF111827)
private val CPT2 = Color(0xFF9CA3AF)

/** 常用表情（与旧版一致，不改样式） */
val COMMENT_EMOJIS = listOf(
    "😀", "😂", "😊", "😍", "🤔", "😅", "😭", "😡",
    "👍", "👎", "🎉", "🔥", "❤️", "💔", "🌟", "👏",
    "🙏", "💪", "🤝", "😴", "🤣", "😇", "🙃", "😜",
)

/**
 * CM_DIALOG_V1: 独立评论浮层弹窗
 * 顶部：左「评论」 右「发布」(绿色)
 * 中部：表情区 + 大圆角输入框（占位：说说你的想法）
 * 输入框左下：图片选择图标
 * 点击外部关闭
 */
@Composable
fun CommentDialog(
    onDismiss: () -> Unit,
    onSend: (text: String, imageUris: List<android.net.Uri>) -> Unit,
    title: String = "评论",
    placeholder: String = "说说你的想法",
    initialText: String = "",
    replyToName: String = "",
    sending: Boolean = false,
    onPickImages: (() -> Unit)? = null,
    pickedImages: List<android.net.Uri> = emptyList(),
    onRemoveImage: ((Int) -> Unit)? = null,
) {
    var text by remember { mutableStateOf(initialText) }
    var showEmoji by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = { if (!sending) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0x66000000)).clickable { if (!sending) onDismiss() },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable(enabled = false) {},
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = Color.White,
            ) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
                    // ── 顶部行 ──
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CPT1)
                        if (replyToName.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF0FBF7))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text("回复 @" + replyToName, fontSize = 11.sp, color = CPRIPRI)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (sending) "发布中…" else "发布",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            // CMT_IMG_V2: 纯图片也允许发送
                            color = if ((text.isBlank() && pickedImages.isEmpty()) || sending)
                                Color(0xFFB9C0CC) else Color(0xFF22C55E),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = (text.isNotBlank() || pickedImages.isNotEmpty()) && !sending) {
                                    onSend(text.trim(), pickedImages)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }

                    // ── 表情区 ──
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(28.dp).clip(CircleShape)
                                .background(if (showEmoji) Color(0xFFF0FBF7) else Color(0xFFF7F8FA))
                                .clickable { showEmoji = !showEmoji },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("😊", fontSize = 15.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (showEmoji) "收起表情" else "展开表情",
                            fontSize = 11.5.sp, color = CPT2,
                            modifier = Modifier.clickable { showEmoji = !showEmoji },
                        )
                    }

                    if (showEmoji) {
                        LazyRow(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(COMMENT_EMOJIS) { e ->
                                Box(
                                    Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                                        .clickable { text = text + e },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(e, fontSize = 21.sp)
                                }
                            }
                        }
                    }

                    // ── 输入框 ──
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            .heightIn(min = 128.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFF7F8FA))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        if (text.isEmpty()) {
                            Text(placeholder, fontSize = 14.sp, color = CPT2)
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = { if (it.length <= 1000) text = it },
                            textStyle = TextStyle(fontSize = 14.sp, color = CPT1, lineHeight = 21.sp),
                            cursorBrush = SolidColor(CPRIPRI),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 104.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }

                    // ── 已选图片预览 ──
                    if (pickedImages.isNotEmpty()) {
                        LazyRow(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(pickedImages.size) { i ->
                                Box(Modifier.size(64.dp)) {
                                    AsyncImage(
                                        model = pickedImages[i],
                                        contentDescription = null,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(9.dp))
                                            .background(Color(0xFFF3F4F6)),
                                    )
                                    Box(
                                        Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape)
                                            .background(Color(0x99000000))
                                            .clickable { onRemoveImage?.invoke(i) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.Close, null,
                                            tint = Color.White, modifier = Modifier.size(11.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ── 底部工具行 ──
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Image, "添加图片",
                            tint = if (pickedImages.size >= 9) Color(0xFFD1D5DB) else CPRIPRI,
                            modifier = Modifier.size(23.dp).clip(CircleShape)
                                .clickable(enabled = pickedImages.size < 9) { onPickImages?.invoke() },
                        )
                        Spacer(Modifier.width(16.dp))
                        Icon(
                            Icons.Filled.Mood, "表情",
                            tint = CPT2, modifier = Modifier.size(23.dp)
                                .clickable { showEmoji = !showEmoji },
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text.length.toString() + "/1000",
                            fontSize = 11.sp,
                            color = if (text.length > 900) Color(0xFFEF4444) else Color(0xFFC4C9D4),
                        )
                    }
                }
            }
        }
    }
}