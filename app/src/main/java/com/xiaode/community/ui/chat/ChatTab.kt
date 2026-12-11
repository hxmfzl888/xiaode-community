package com.xiaode.community.ui.chat

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import com.xiaode.community.ui.square.timeAgo
import kotlinx.coroutines.launch
import com.xiaode.community.ui.common.GlobalRefresh

private val PRI = Color(0xFF3CC9A4)
private val TXT1 = Color(0xFF111827)
private val TXT2 = Color(0xFF6B7280)
private val TXT3 = Color(0xFF9CA3AF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatTab(nav: NavController) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var list by remember { mutableStateOf<List<PrivateConvOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var sysUnread by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(1) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    // TAB_REFRESH: 全站下拉刷新触发重新加载
    LaunchedEffect(GlobalRefresh.tick) {
        if (GlobalRefresh.tick > 0) reload++
    }
    LaunchedEffect(reload) {
        // REFRESH_V341: 汇报加载状态，让下拉转圈跟真实请求同步
        val report = reload > 0
        if (report) com.xiaode.community.ui.common.GlobalRefresh.begin()
        try {
            when (val r = safeCall { Repo.api.pmConversations() }) {
                is ApiResult.Ok -> list = r.data
                is ApiResult.Err -> {}
            }
            when (val r = safeCall { Repo.api.notifyUnread() }) {
                is ApiResult.Ok -> sysUnread = r.data.unread
                is ApiResult.Err -> {}
            }
            loading = false
        } finally {
            if (report) com.xiaode.community.ui.common.GlobalRefresh.end()
        }
    }

    fun markAllRead() {
        if (busy) return
        busy = true
        scope.launch {
            safeCall { Repo.api.readAll() }
            safeCall { Repo.api.pmReadAll() }
            sysUnread = 0
            reload++
            busy = false
            snackbar.showSnackbar("已全部标为已读")
        }
    }

    Scaffold(
        containerColor = Color.White,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(wpCardBg())) {
            // CHATLIST_QF_V4: 照 view_message_header.xml
            //   标题「消息」真居中 / 高 52dp / 17sp bold / 下方 0.5dp 分割线
            Box(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
                    .height(52.dp)
                    .padding(horizontal = 6.dp),
            ) {
                // 居中标题
                Text(
                    "消息",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TXT1,
                    modifier = Modifier.align(Alignment.Center),
                )
                // 右侧功能组（不影响标题居中）
                Row(
                    Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier.clip(RoundedCornerShape(20.dp)).background(wpCardBg())
                            .clickable { markAllRead() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.DoneAll, null, tint = PRI, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("一键已读", fontSize = 11.sp, color = PRI, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = { nav.navigate("scan") }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Filled.QrCodeScanner, "扫码", tint = TXT2, modifier = Modifier.size(19.dp))
                    }
                    Box(Modifier.size(30.dp)) {
                        IconButton(onClick = { nav.navigate("notifications") }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Filled.Notifications, "通知", tint = TXT2, modifier = Modifier.size(19.dp))
                        }
                        if (sysUnread > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd).size(9.dp).clip(CircleShape).background(PRI),
                            )
                        }
                    }
                }
            }
            // QF: 0.5dp 分割线
            Box(
                Modifier.fillMaxWidth().height(0.5.dp).background(Color(0xFFECEFF2)),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                TabPill2("系统通知", sysUnread, tab == 0, Modifier.weight(1f)) { tab = 0 }
                Spacer(Modifier.width(8.dp))
                TabPill2("用户私聊", 0, tab == 1, Modifier.weight(1f)) { tab = 1 }
            }
            when {
                loading -> LoadingBox()
                tab == 0 -> {
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFF7F8FA))
                                .clickable { nav.navigate("notifications") }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(PRI.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Notifications, null, tint = PRI, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("系统通知", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TXT1)
                                Text(
                                    if (sysUnread > 0) sysUnread.toString() + " 条未读" else "暂无未读",
                                    fontSize = 12.sp,
                                    color = if (sysUnread > 0) PRI else TXT3,
                                )
                            }
                            Icon(Icons.Filled.ChevronRight, null, tint = TXT3, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                list.isEmpty() -> {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.ChatBubbleOutline, null, tint = Color(0xFFD1D5DB), modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("暂无消息", fontSize = 13.sp, color = TXT3)
                    }
                }
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(list) { _, c ->
                        val u = c.user
                        if (u != null) {
                            ConvRow(
                                avatar = u.avatar,
                                name = u.nickname.ifBlank { u.username },
                                preview = c.lastMsg,
                                time = timeAgo(c.lastTime),
                                unread = c.unread,
                                onClick = { nav.navigate("pm/" + u.id + "?name=" + u.nickname.ifBlank { u.username }) },
                            )
                        }
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TabPill2(text: String, badge: Int, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(22.dp))
            .background(if (active) PRI else Color.White)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text, fontSize = 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active) Color.White else TXT2,
        )
        if (badge > 0) {
            Spacer(Modifier.width(5.dp))
            Box(Modifier.size(16.dp).clip(CircleShape).background(if (active) Color.White else PRI), contentAlignment = Alignment.Center) {
                Text(if (badge > 99) "99" else badge.toString(), fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (active) PRI else Color.White)
            }
        }
    }
}

@Composable
private fun ConvRow(
    avatar: String, name: String, preview: String, time: String,
    unread: Int, onClick: () -> Unit,
) {
    // CHATLIST_QF_V1: 照 item_chat_session.xml
    //   padding H16 V12 / 头像 46dp / 名称 15sp bold / 预览 13sp / 时间 11sp
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            if (avatar.isBlank()) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFF3F4F6)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Person, null, tint = Color(0xFFCBD0D8), modifier = Modifier.size(24.dp))
                }
            } else {
                AsyncImage(
                    model = ApiClient.absUrl(avatar), contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFF3F4F6)),
                )
            }
            if (unread > 0) {
                Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(CircleShape).background(PRI))
            }
        }
        Spacer(Modifier.width(12.dp))           // QF: marginStart 12dp
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TXT1,   // QF: 15sp bold
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))       // QF: marginTop 3dp
            Text(preview.ifBlank { "[图片]" }, fontSize = 13.sp, color = TXT3,          // QF: 13sp hint 色
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))           // QF: marginStart 10dp
        Text(time, fontSize = 11.sp, color = TXT3, maxLines = 1)   // QF: 11sp
    }
}
