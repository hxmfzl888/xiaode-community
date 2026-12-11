package com.xiaode.community.ui.social

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.xiaode.community.ui.common.QfEmojiText
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.data.PrivateMsgOut
import com.xiaode.community.ui.theme.ThemeState
import com.xiaode.community.ui.theme.tr

/** CHAT_UI_V2: 圆形头像（无图则显示首字） */
@Composable
internal fun ChatAvatar(url: String, name: String, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                name.take(1).ifBlank { "?" },
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** CHAT_UI_V2: 时间分割线 */
@Composable
internal fun ChatTimeDivider(text: String) {
    Box(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(
                text,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** CHAT_UI_V2: 文字气泡 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatTextBubble(msg: PrivateMsgOut, mine: Boolean, onLongCopy: () -> Unit) {
    // QF: 源码 bg_bubble_me = 品牌绿 #2FB57C 圆角 14dp
    //     bg_bubble_other = 白底 #FFFFFF 圆角 14dp
    //     两者都是「四角统一」圆角，不是三圆一尖
    val dark = ThemeState.darkMode == 2
    val bgColor = if (mine) Color(0xFF34C759)
    else if (dark) Color(0xFF2A2F35) else Color.White
    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .combinedClickable(onClick = {}, onLongClick = onLongCopy)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        // QF: 文字 15sp / 行距 +2dp（源码 lineSpacingExtra="2dp"）
        //     同时支持 [表情] 内联渲染
        QfEmojiText(
            text = msg.content,
            fontSize = 15.sp,
            color = if (mine) Color.White else Color(0xFF1B1F23),
            emojiSize = 18.sp,
        )
    }
}

/** CHAT_UI_V2: 红包气泡卡片 */
@Composable
internal fun ChatRedPacketBubble(
    amount: Int,
    opened: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(ChatStyle.redStart, ChatStyle.redEnd)))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(ChatStyle.gold),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("¥", fontSize = 17.sp, fontWeight = FontWeight.Black, color = ChatStyle.redDeep)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (opened) tr("red_packet_opened") else tr("red_packet"),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White,
                    )
                    Text(
                        tr("red_packet_blessing"),
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.25f))
            Spacer(Modifier.height(6.dp))
            Text(
                if (amount > 0) "$amount ${tr("coin_unit")}" else tr("red_packet_open"),
                fontSize = 11.sp, color = ChatStyle.gold, fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** CHAT_UI_V2: 单条消息行 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatMessageRow(
    msg: PrivateMsgOut,
    mine: Boolean,
    myAvatar: String,
    peerAvatar: String,
    onAvatarClick: () -> Unit,
    onLongCopy: () -> Unit,
    onOpenPacket: (Int) -> Unit,
) {
    Row(
        // QF: 源码 item_chat_msg 外层 paddingLeft/Right 12dp、Top/Bottom 6dp
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!mine) {
            ChatAvatar(peerAvatar, "友", 36.dp, onAvatarClick)   // QF: 源码 36dp
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 240.dp),   // QF: 源码 maxWidth 240dp
        ) {
            if (msg.msgType == "redpacket") {
                ChatRedPacketBubble(
                    amount = parseRedAmount(msg.content),
                    opened = false,
                    onClick = { if (msg.packetId > 0) onOpenPacket(msg.packetId) },
                )
            } else {
                ChatTextBubble(msg = msg, mine = mine, onLongCopy = onLongCopy)
            }
            // QF: 源码 item_chat_msg 气泡下方无时间/已读标记，这里保持一致
        }

        if (mine) {
            Spacer(Modifier.width(8.dp))
            ChatAvatar(myAvatar, "我", 36.dp, onAvatarClick)     // QF: 源码 36dp
        }
    }
}