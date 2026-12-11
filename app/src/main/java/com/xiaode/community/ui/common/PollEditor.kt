package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * POLL_EDIT_V1: 发帖页投票编辑器
 *
 * 用户点"添加投票"开关后平滑展开：
 *  - 问题输入框
 *  - 2~4 个选项输入框（可增删，最少 2 个）
 *  - 截止时间显示（默认 3 天后）
 */
private val EPPurple = Color(0xFF7C5CFC)
private val EPGray = Color(0xFFF5F6FA)
private val EPTextMain = Color(0xFF1C1E23)
private val EPTextSub = Color(0xFF8A90A0)

data class PollDraft(
    val enabled: Boolean = false,
    val question: String = "",
    val options: List<String> = listOf("", ""),
) {
    val valid: Boolean
        get() = enabled && question.isNotBlank() &&
                options.count { it.isNotBlank() } >= 2
}

@Composable
fun PollEditor(draft: PollDraft, onChange: (PollDraft) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(wpCardBg())
            .padding(14.dp),
    ) {
        // 开关行
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 3.dp, height = 16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(EPPurple),
            )
            Spacer(Modifier.width(8.dp))
            Text("添加投票", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EPTextMain)
            Spacer(Modifier.weight(1f))
            Switch(
                checked = draft.enabled,
                onCheckedChange = { onChange(draft.copy(enabled = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = EPPurple,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFFD5D8E0),
                ),
            )
        }

        // 展开的编辑区
        AnimatedVisibility(
            visible = draft.enabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column {
                Spacer(Modifier.height(12.dp))
                // 问题
                PollTextField(
                    value = draft.question,
                    placeholder = "提出问题，例如：秦始皇是千古一帝还是暴君？",
                    onValueChange = { if (it.length <= 200) onChange(draft.copy(question = it)) },
                )

                Spacer(Modifier.height(10.dp))
                Text("选项（2–4 个）", fontSize = 11.5.sp, color = EPTextSub)
                Spacer(Modifier.height(6.dp))

                draft.options.forEachIndexed { idx, val0 ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            PollTextField(
                                value = val0,
                                placeholder = "选项 ${idx + 1}",
                                onValueChange = {
                                    if (it.length <= 60) {
                                        val list = draft.options.toMutableList()
                                        list[idx] = it
                                        onChange(draft.copy(options = list))
                                    }
                                },
                            )
                        }
                        // 删除按钮（最少保留 2 个）
                        if (draft.options.size > 2) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val list = draft.options.toMutableList()
                                        list.removeAt(idx)
                                        onChange(draft.copy(options = list))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "删除选项",
                                    tint = Color(0xFF9AA0AE),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // 添加选项
                if (draft.options.size < 4) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onChange(draft.copy(options = draft.options + "")) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = EPPurple,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("添加选项", fontSize = 12.5.sp, color = EPPurple, fontWeight = FontWeight.Medium)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    "单选 · 投票后不可修改 · 默认 3 天后结束",
                    fontSize = 11.sp,
                    color = EPTextSub,
                )
            }
        }
    }
}

@Composable
private fun PollTextField(value: String, placeholder: String, onValueChange: (String) -> Unit) {
    // 浅灰背景、无边框，获焦时底部紫色下划线
    var focused by remember { mutableStateOf(false) }
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(EPGray)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = 13.5.sp,
                    color = EPTextMain,
                ),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(placeholder, fontSize = 13.5.sp, color = Color(0xFFB4B9C5))
                    }
                    inner()
                },
            )
        }
        // 下划线
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(if (focused) EPPurple else Color(0xFFE4E7EE)),
        )
    }
}

