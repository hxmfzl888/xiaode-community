package com.xiaode.community.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.RedPacketOut
import com.xiaode.community.data.Repo
import com.xiaode.community.data.safeCall
import com.xiaode.community.ui.theme.tr
import kotlinx.coroutines.launch

/** CHAT_UI_V2: 发红包弹窗 */
@Composable
internal fun SendRedPacketDialog(
    peerName: String,
    balance: Double,                     // RED_PACKET_FIX2
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit, // RED_PACKET_FIX2
) {
    var amountText by remember { mutableStateOf("") }
    var blessing by remember { mutableStateOf("恭喜发财，大吉大利") }
    val amount = amountText.toDoubleOrNull() ?: 0.0   // RED_PACKET_FIX2
    val valid = amount > 0 && amount <= balance

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(Modifier.padding(horizontal = 24.dp)) {
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(ChatStyle.redStart, ChatStyle.redEnd)))
                    .padding(20.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🧧", fontSize = 34.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("red_packet_send"),
                        fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White,
                    )
                    Text(
                        "发给 $peerName",
                        fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(16.dp))

                    // 金额
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("¥", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (amountText.isEmpty()) {
                                Text(
                                    "0",
                                    fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.4f),
                                )
                            }
                            BasicTextField(
                                value = amountText,
                                onValueChange = { s ->
                                    // RED_PACKET_FIX2: 只留数字和一个小数点，最多两位小数
                                    var t = s.filter { it.isDigit() || it == '.' }
                                    val firstDot = t.indexOf('.')
                                    if (firstDot >= 0) {
                                        val head = t.substring(0, firstDot + 1)
                                        val tail = t.substring(firstDot + 1).replace(".", "").take(2)
                                        t = head + tail
                                    }
                                    if (t.length <= 8) amountText = t
                                },
                                textStyle = TextStyle(
                                    fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                ),
                                cursorBrush = SolidColor(Color.White),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,  // RED_PACKET_FIX2
                                    imeAction = ImeAction.Done,
                                ),
                            )
                        }
                        Text(
                            tr("coin_unit"),
                            fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${tr("coin_balance")}: %.2f".format(balance),
                        fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start,
                    )

                    Spacer(Modifier.height(10.dp))

                    // 祝福语
                    Box(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        BasicTextField(
                            value = blessing,
                            onValueChange = { blessing = it.take(40) },
                            textStyle = TextStyle(fontSize = 13.sp, color = Color.White),
                            cursorBrush = SolidColor(Color.White),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier.weight(1f).height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(tr("cancel"), fontSize = 14.sp, color = Color.White)
                        }
                        Box(
                            Modifier.weight(1f).height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (valid) ChatStyle.gold else Color.White.copy(alpha = 0.28f)
                                )
                                .clickable(enabled = valid) { onConfirm(amount, blessing) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (amount > 0 && amount > balance) tr("insufficient")
                                else tr("red_packet_send"),
                                fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                color = if (valid) ChatStyle.redDeep
                                else Color.White.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** CHAT_UI_V2: 拆红包弹窗 */
@Composable
internal fun OpenRedPacketDialog(
    pkt: RedPacketOut,
    myId: Int,
    onDismiss: () -> Unit,
    onOpened: (RedPacketOut) -> Unit,
    onError: (String) -> Unit,
) {
    val isReceiver = pkt.receiverId == myId
    val canOpen = pkt.status == "pending" && isReceiver
    var opening by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(Modifier.padding(horizontal = 24.dp)) {
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(ChatStyle.redStart, ChatStyle.redEnd)))
                    .padding(20.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ChatAvatar(pkt.senderAvatar, pkt.senderName, 52.dp) { }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "${pkt.senderName}${tr("red_packet_from")}",
                        fontSize = 12.sp, color = Color.White.copy(alpha = 0.88f),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (pkt.status == "opened") "${pkt.amount}" else "?",
                        fontSize = 34.sp, fontWeight = FontWeight.Black, color = ChatStyle.gold,
                    )
                    Text(
                        tr("coin_unit"),
                        fontSize = 12.sp, color = ChatStyle.gold.copy(alpha = 0.8f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (pkt.blessing.isBlank()) tr("red_packet_blessing") else pkt.blessing,
                        fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))

                    Box(
                        Modifier.size(60.dp).clip(CircleShape)
                            .background(ChatStyle.gold)
                            .clickable(enabled = canOpen && !opening) {
                                opening = true
                                scope.launch {
                                    when (val r = safeCall { Repo.api.openRedPacket(pkt.id) }) {
                                        is ApiResult.Ok -> onOpened(r.data)
                                        is ApiResult.Err -> onError(r.message)
                                    }
                                    opening = false
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (opening) {
                            CircularProgressIndicator(
                                Modifier.size(24.dp), strokeWidth = 2.5.dp,
                                color = ChatStyle.redDeep,
                            )
                        } else {
                            Text("開", fontSize = 24.sp, fontWeight = FontWeight.Black, color = ChatStyle.redDeep)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            pkt.status == "opened" -> tr("red_packet_opened")
                            !isReceiver -> "这个红包不是给你的"
                            else -> tr("red_packet_open")
                        },
                        fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}