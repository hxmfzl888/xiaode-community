package com.xiaode.community.ui.social

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Redeem
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.PrivateMsgIn
import com.xiaode.community.data.PrivateMsgOut
import com.xiaode.community.data.RedPacketOut
import com.xiaode.community.data.RedPacketSendIn
import com.xiaode.community.data.Repo
import com.xiaode.community.data.safeCall
import com.xiaode.community.ui.common.LoadingBox
import com.xiaode.community.ui.common.pageFadeIn
import com.xiaode.community.ui.square.extractId
import com.xiaode.community.ui.theme.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * CHAT_UI_V2: 全新私信界面
 *
 * 改进点：
 * - 头像 + 气泡（渐变、圆角分方向）
 * - 时间分组（间隔 >5 分钟显示）
 * - 已读状态勾、发送中动画
 * - 空状态美化、自动滚到底
 * - 红包发送与领取
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PmScreen(nav: NavController, peerId: Int, peerName: String) {
    val store = XiaodeApp.store
    var list by remember { mutableStateOf<List<PrivateMsgOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var peerAvatar by remember { mutableStateOf("") }
    var showRedDialog by remember { mutableStateOf(false) }
    var openPacket by remember { mutableStateOf<RedPacketOut?>(null) }
    var myBalance by remember { mutableStateOf(0.0) }  // RED_PACKET_FIX2

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val myId = remember { store.currentUserJson?.let { extractId(it) } ?: 0 }
    val myAvatar = remember { extractAvatar(store.currentUserJson ?: "") }
    val ctx = LocalContext.current

    LaunchedEffect(peerId) {
        loading = true
        // 拉取对方资料（头像 / 昵称）
        if (peerAvatar.isBlank() && peerId > 0) {
            when (val ur = safeCall { Repo.api.socialUser(peerId) }) {
                is ApiResult.Ok -> peerAvatar = ur.data.avatar
                is ApiResult.Err -> {}
            }
        }
        when (val r = safeCall { Repo.api.pmHistory(peerId) }) {
            is ApiResult.Ok -> list = r.data
            is ApiResult.Err -> { }
        }
        loading = false
        if (list.isNotEmpty()) listState.animateScrollToItem(list.size - 1)
    }

    LaunchedEffect(list.size) {
        if (list.isNotEmpty()) {
            delay(60)
            listState.animateScrollToItem(list.size - 1)
        }
    }

    val doSend = {
        val t = input.trim()
        if (t.isNotEmpty() && !sending) {
            sending = true
            scope.launch {
                when (val r = safeCall { Repo.api.sendPm(peerId, PrivateMsgIn(t)) }) {
                    is ApiResult.Ok -> {
                        input = ""
                        list = list + r.data
                    }
                    is ApiResult.Err -> snackbar.showSnackbar(r.message)
                }
                sending = false
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            ChatTopBar(
                peerName = peerName.ifBlank { tr("chat") },
                peerId = peerId,
                peerAvatar = peerAvatar,
                onBack = { nav.popBackStack() },
                onAvatar = { if (peerId > 0) nav.navigate("user/$peerId") },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().pageFadeIn().padding(pad)) {
            Box(Modifier.weight(1f)) {
                when {
                    loading -> LoadingBox()
                    list.isEmpty() -> ChatEmptyState()
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        itemsIndexed(list) { idx, msg ->
                            val prevMs = if (idx > 0) parseTimeMillis(list[idx - 1].createdAt) else 0L
                            val curMs = parseTimeMillis(msg.createdAt)
                            if (needTimeDivider(prevMs, curMs)) {
                                ChatTimeDivider(fmtChatTime(msg.createdAt))
                            }
                            val mine = msg.senderId == myId
                            ChatMessageRow(
                                msg = msg,
                                mine = mine,
                                myAvatar = myAvatar,
                                peerAvatar = peerAvatar,
                                onAvatarClick = {
                                    val uid = if (mine) myId else peerId
                                    if (uid > 0) nav.navigate("user/$uid")
                                },
                                onLongCopy = { copyPmText(ctx, msg.content) },
                                onOpenPacket = { pid ->
                                    scope.launch {
                                        when (val r = safeCall { Repo.api.getRedPacket(pid) }) {
                                            is ApiResult.Ok -> openPacket = r.data
                                            is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
            ChatInputBar(
                value = input,
                onValueChange = { input = it },
                sending = sending,
                onSend = { doSend() },
                onRedPacket = {
                    scope.launch {
                        when (val r = safeCall { Repo.api.wallet() }) {
                            is ApiResult.Ok -> myBalance = r.data.coin?.balance ?: 0.0
                            is ApiResult.Err -> { }
                        }
                        showRedDialog = true
                    }
                },
            )
        }
    }

    if (showRedDialog) {
        SendRedPacketDialog(
            peerName = peerName,
            balance = myBalance,
            onDismiss = { showRedDialog = false },
            onConfirm = { amount, blessing ->
                showRedDialog = false
                scope.launch {
                    sending = true
                    when (val r = safeCall {
                        Repo.api.sendRedPacket(RedPacketSendIn(peerId, amount, blessing))
                    }) {
                        is ApiResult.Ok -> {
                            r.data.message?.let { list = list + it }
                            myBalance = r.data.balance
                            snackbar.showSnackbar("红包已发出")
                        }
                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                    }
                    sending = false
                }
            },
        )
    }

    openPacket?.let { pkt ->
        OpenRedPacketDialog(
            pkt = pkt,
            myId = myId,
            onDismiss = { openPacket = null },
            onOpened = { opened ->
                myBalance = opened.balance
                openPacket = null
                scope.launch { snackbar.showSnackbar("已领取 ${opened.amount} 金币") }
            },
            onError = { msg ->
                openPacket = null
                scope.launch { snackbar.showSnackbar(msg) }
            },
        )
    }
}

/* ═══ 顶部栏（照抄 chat.vue：返回 + 头像 + 昵称）═══ */
@Composable
private fun ChatTopBar(
    peerName: String,
    peerId: Int,
    peerAvatar: String,
    onBack: () -> Unit,
    onAvatar: () -> Unit,
) {
    // QF: 源码 activity_chat.xml 顶栏
    //   高 52dp / 白底 surface / 无阴影
    //   左返回 44dp 容器内 padding 10dp
    //   标题「私信」居中 17sp bold
    //   右侧 44dp 隐形占位（保证标题真居中）
    //   下方 1dp 分割线
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(52.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 返回 44dp 容器 / 图标 10dp padding（源码 btnChatBack）
            Box(
                Modifier
                    .size(44.dp)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.ArrowBack, "返回",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp),
                )
            }
            // 标题居中 17sp bold（源码 tvChatTitle gravity=center）
            Text(
                peerName.ifBlank { "私信" },
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onAvatar() },
            )
            // 右侧 44dp 隐形占位（源码占位 TextView）
            Spacer(Modifier.size(44.dp))
        }
        // 1dp 分割线（源码 divider）
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xFFECEFF2)),
        )
    }
}

/* ═══ 空状态 ═══ */
@Composable
private fun ChatEmptyState() {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text("💬", fontSize = 30.sp)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            tr("no_message"),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/* ═══ 输入栏 ═══ */
@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
    onRedPacket: () -> Unit,
) {
    val canSend = value.isNotBlank() && !sending
    val scale by animateFloatAsState(
        targetValue = if (canSend) 1f else 0.86f,
        animationSpec = tween(140),
        label = "sendScale",
    )

    // QF: 源码 activity_chat.xml 底部输入栏
    //   顶分割线 1dp / 白底 / padding 8dp
    //   表情钮 40×42dp / 输入框圆角 21dp minHeight 42dp 15sp / 发送钮 64dp×42dp 圆角21dp 15sp bold
    var showEmoji by remember { mutableStateOf(false) }
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFECEFF2)))
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(8.dp)
                .navigationBarsPadding(),
            verticalAlignment = Alignment.Bottom,
        ) {
            // 红包（原有功能保留）
            Box(
                Modifier.size(40.dp, 42.dp).clickable { onRedPacket() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Redeem, "红包",
                    tint = ChatStyle.redEnd, modifier = Modifier.size(22.dp),
                )
            }
            // 表情入口 40×42dp（源码 btnChatEmoji）
            Box(
                Modifier.size(40.dp, 42.dp).clickable { showEmoji = !showEmoji },
                contentAlignment = Alignment.Center,
            ) {
                Text("😊", fontSize = 20.sp)
            }
            // 输入框：圆角 21dp / minHeight 42dp / 15sp（源码 bg_chat_input）
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp, max = 96.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(Color(0xFFF5F7FA))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (value.isEmpty()) {
                    Text("发消息…", fontSize = 15.sp, color = Color(0xFF9CA3AF))
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(Color(0xFF34C759)),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(8.dp))
            // 发送钮「发送」：64dp 最小宽 / 42dp 高 / 圆角 21dp（源码 bg_chat_send）
            Box(
                Modifier
                    .scale(scale)
                    .height(42.dp)
                    .widthIn(min = 64.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(if (canSend) Color(0xFF34C759) else Color(0xFFE0E4E8))
                    .clickable(enabled = canSend) { onSend() },
                contentAlignment = Alignment.Center,
            ) {
                if (sending) {
                    CircularProgressIndicator(
                        Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White,
                    )
                } else {
                    Text("发送", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
        // 表情面板：199 张完整表情（源码 EmojiPanel / 每行7个 / 180ms）
        if (showEmoji) {
            com.xiaode.community.ui.common.QfEmojiPanel(
                onPick = { label -> onValueChange(value + "[$label]") },
                onClose = { showEmoji = false },
            )
        }
    }
}

/** CHAT_UI_V2: 从 currentUserJson 里提取头像 URL */
internal fun extractAvatar(json: String): String =
    Regex("\"avatar\"\\s*:\\s*\"([^\"]*)\"").find(json)?.groupValues?.get(1) ?: ""
