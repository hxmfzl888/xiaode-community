package com.xiaode.community.ui.square
import com.xiaode.community.ui.common.QfToast
import kotlinx.coroutines.launch

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.EmptyBox
import com.xiaode.community.ui.common.LoadingBox
import com.xiaode.community.ui.theme.BrandBlue
import coil.compose.AsyncImage
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
// SF_POLISH_ALL: StarFree 风格统一
@Composable
fun ChannelScreen(nav: NavController, embedded: Boolean = false) {
    val api = Repo.api
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current

    var all by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }
    var pendingAvatar by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        (safeCall { api.channels() }).let { if (it is ApiResult.Ok) all = it.data }
        loading = false
    }
    LaunchedEffect(Unit) { reload() }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uriRes ->
        val uri = uriRes ?: return@rememberLauncherForActivityResult
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                val tmp = File(ctx.cacheDir, "newch_${System.currentTimeMillis()}.jpg")
                tmp.writeBytes(bytes)
                pendingAvatar = tmp.absolutePath
            }
        } catch (_: Exception) {}
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            // CH_CREATE_V1: 嵌入模式下也要显示创建/加入按钮
            run {
                TopAppBar(
                    title = { Text("频道", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        if (!embedded) {
                            IconButton(onClick = { nav.popBackStack() }) {
                                Icon(Icons.Filled.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { showJoin = true }) {
                            Icon(Icons.Filled.AddCircleOutline, "加入频道", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = { showCreate = true }) {
                            Icon(Icons.Filled.Add, "创建频道", tint = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f).height(40.dp).clickable { showCreate = true },
                ) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("创建频道", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                Surface(
                    color = Color.White, shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, BrandBlue),
                    modifier = Modifier.weight(1f).height(40.dp).clickable { showJoin = true },
                ) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Filled.AddCircleOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("加入频道", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
            if (loading) { LoadingBox() }
            else if (all.isEmpty()) { EmptyBox("暂无频道，快来创建第一个吧~" ) }
            else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),  // CH_LIST_UI_V4
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(all.size, key = { all[it].id }) { idx ->
                        val ch = all[idx]
                        ChannelRow(
                            ch = ch,
                            onOpen = { nav.navigate("channel_detail/${ch.id}") },
                            onJoin = {
                                scope.launch {
                                    when (val r = safeCall { api.toggleJoin(ch.id) }) {
                                        is ApiResult.Ok -> { snackbar.showSnackbar("已加入「${ch.name}」"); reload() }
                                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                    }
                                }
                            },
                        )
                    }
                    item { Spacer(Modifier.height(30.dp)) }
                }
            }
        }
    }

    if (showCreate) {
        CreateChannelDialog(
            avatarPath = pendingAvatar,
            onPickAvatar = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onDismiss = { showCreate = false; pendingAvatar = null },
            onCreate = { name, intro ->
                scope.launch {
                    when (val r = safeCall { api.createChannel(ChannelCreateIn(name, intro, "")) }) {
                        is ApiResult.Ok -> {
                            val newId = r.data.id
                            val ap = pendingAvatar
                            if (ap != null) {
                                try {
                                    val tmp = File(ap)
                                    val part = MultipartBody.Part.createFormData("file", tmp.name, tmp.asRequestBody("image/jpeg".toMediaTypeOrNull()))
                                    safeCall { api.uploadChannelAvatar(newId, part) }
                                } catch (_: Exception) {}
                            }
                            showCreate = false; pendingAvatar = null
                            QfToast.ok("创建频道成功，等待审核")
                            reload()
                        }
                        is ApiResult.Err -> QfToast.fail("创建频道失败", r.message)
                    }
                }
            },
        )
    }

    if (showJoin) {
        JoinChannelDialog(
            channels = all.filter { !it.joined && it.status == "approved" },
            onDismiss = { showJoin = false },
            onJoin = { ch ->
                scope.launch {
                    when (val r = safeCall { api.toggleJoin(ch.id) }) {
                        is ApiResult.Ok -> { snackbar.showSnackbar("已加入「${ch.name}」"); showJoin = false; reload() }
                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(ch: Channel, onOpen: () -> Unit, onJoin: () -> Unit) {
    // CH_LIST_UI_V4: 极简横排行布局，无卡片边框，留白充足
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 1) 左侧圆形频道头像
        Box(Modifier.size(52.dp)) {
            if (ch.image.isNotBlank()) {
                AsyncImage(
                    model = ApiClient.absUrl(ch.image),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(CircleShape),
                )
            } else {
                // 无头像：占位图标
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Color(0xFFE9E5FF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Groups,
                        contentDescription = null,
                        tint = Color(0xFF7C5CFC),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            if (ch.status == "pending") {
                Surface(
                    color = Color(0xFFFF9800),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Text(
                        "审", fontSize = 8.sp, color = Color.White,
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                    )
                }
            }
        }

        Spacer(Modifier.width(14.dp))

        // 2) 中间文字区（左对齐，与头像垂直居中）
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                ch.name,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color(0xFF1C1E23),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${ch.postCount} 帖子 · ${ch.memberCount} 人",
                fontSize = 12.sp,
                color = Color(0xFF9AA0AE),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            if (ch.intro.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    ch.intro,
                    fontSize = 11.5.sp,
                    color = Color(0xFFB4B9C5),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        // 3) 右侧状态标签（不挤压文字区）
        if (ch.joined) {
            Surface(
                color = Color(0xFFEDE9FF),
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    "已加入",
                    fontSize = 11.5.sp,
                    color = Color(0xFF7C5CFC),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        } else {
            Surface(
                color = Color(0xFF7C5CFC),
                shape = RoundedCornerShape(50),
                modifier = Modifier.clickable(onClick = onJoin),
            ) {
                Text(
                    "加入",
                    fontSize = 11.5.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun CreateChannelDialog(
    avatarPath: String?,
    onPickAvatar: () -> Unit,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var intro by remember { mutableStateOf("") }
    val nameOk = name.trim().length >= 2

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ── 标题 ──
            Text(
                "创建频道", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "创建后需管理员审核，通过后公开", fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))

            // ── 头像（圆形 + 右下角相机角标）──
            Box(
                Modifier.size(84.dp).clickable(onClick = onPickAvatar),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(76.dp).clip(CircleShape)
                        .background(BrandBlue.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarPath != null) {
                        AsyncImage(
                            model = File(avatarPath), contentDescription = "频道头像",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(76.dp).clip(CircleShape),
                        )
                    } else {
                        Icon(
                            Icons.Filled.AddAPhoto, "选择头像", tint = BrandBlue,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                // 相机角标
                Box(
                    Modifier.align(Alignment.BottomEnd).size(26.dp).clip(CircleShape)
                        .background(BrandBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Add, null, tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (avatarPath == null) "点击上传频道头像" else "点击更换头像",
                fontSize = 11.5.sp, color = BrandBlue,
                modifier = Modifier.clickable(onClick = onPickAvatar),
            )

            Spacer(Modifier.height(18.dp))

            // ── 频道名称 ──
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "频道名称", fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(2.dp))
                    Text("*", fontSize = 12.5.sp, color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("${name.length}/20", fontSize = 11.sp, color = Color(0xFF9A9FB0))
                }
                Spacer(Modifier.height(7.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(20) },
                    placeholder = { Text("给频道起个名字", fontSize = 13.5.sp, color = Color(0xFFB0B5C3)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    shape = RoundedCornerShape(11.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurface,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandBlue,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        cursorColor = BrandBlue,
                    ),
                )
                if (name.isNotBlank() && !nameOk) {
                    Spacer(Modifier.height(5.dp))
                    Text("名称至少 2 个字", fontSize = 11.sp, color = Color(0xFFEF4444))
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── 频道简介 ──
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "频道简介", fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("可选", fontSize = 11.sp, color = Color(0xFF9A9FB0))
                    Spacer(Modifier.weight(1f))
                    Text("${intro.length}/80", fontSize = 11.sp, color = Color(0xFF9A9FB0))
                }
                Spacer(Modifier.height(7.dp))
                OutlinedTextField(
                    value = intro,
                    onValueChange = { intro = it.take(80) },
                    placeholder = { Text("介绍一下这个频道", fontSize = 13.5.sp, color = Color(0xFFB0B5C3)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 74.dp),
                    shape = RoundedCornerShape(11.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurface,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandBlue,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        cursorColor = BrandBlue,
                    ),
                )
            }

            Spacer(Modifier.height(20.dp))

            // ── 按钮 ──
            Row(Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f).height(44.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Text("取消", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = { onCreate(name.trim(), intro.trim()) },
                    enabled = nameOk,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandBlue, contentColor = Color.White,
                        disabledContainerColor = BrandBlue.copy(alpha = 0.35f),
                        disabledContentColor = Color.White.copy(alpha = 0.8f),
                    ),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Text("创建", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun JoinChannelDialog(channels: List<Channel>, onDismiss: () -> Unit, onJoin: (Channel) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("加入频道") },
        text = {
            if (channels.isEmpty()) {
                Text("暂无可加入的频道", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(channels.size) { i ->
                        val ch = channels[i]
                        Row(
                            Modifier.fillMaxWidth().clickable { onJoin(ch) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (ch.image.isNotBlank()) {
                                AsyncImage(
                                    model = ApiClient.absUrl(ch.image), contentDescription = null,
                                    contentScale = ContentScale.Crop, modifier = Modifier.size(40.dp).clip(CircleShape),
                                )
                            } else {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                                    Text(ch.name.take(1), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ch.name, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text("${ch.memberCount} 成员", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("加入", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}
