package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.QfToast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.google.gson.Gson
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import com.xiaode.community.ui.theme.BrandBlue
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import android.net.Uri
import com.xiaode.community.ui.theme.tr

@OptIn(ExperimentalMaterial3Api::class)
// SF_POLISH_ALL: StarFree 风格统一
@Composable
private fun SimpleScaffold(nav: NavController, title: String, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface, titleContentColor = MaterialTheme.colorScheme.onSurface),
            )
        },
        content = content,
    )
}

/** 编辑资料（换头像 / 改昵称） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(nav: NavController) {
    val api = Repo.api
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val ctx = XiaodeApp.context
    var user by remember { mutableStateOf<UserOut?>(null) }
    var nickname by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    // IP_REGION_V1: 归属地显示 + 刷新中状态
    var ipRegion by remember { mutableStateOf("未知") }
    var ipRefreshing by remember { mutableStateOf(false) }
    // EDIT_PROFILE_V2: 裁剪流程
    var cropUri by remember { mutableStateOf<android.net.Uri?>(null) }

    LaunchedEffect(Unit) {
        (safeCall { api.profile() }).let {
            if (it is ApiResult.Ok) {
                user = it.data; nickname = it.data.nickname; bio = it.data.bio
                ipRegion = it.data.ipRegion.ifBlank { "未知" }
            }
        }
    }

    // 选图后 -> 进入裁剪
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uriRes ->
        if (uriRes != null) cropUri = uriRes
    }

    // 裁剪完成 -> 上传
    fun uploadCropped(file: File) {
        scope.launch {
            uploading = true
            val part = MultipartBody.Part.createFormData(
                "file", file.name, file.asRequestBody("image/jpeg".toMediaTypeOrNull())
            )
            when (val r = safeCall { api.uploadAvatar(part) }) {
                is ApiResult.Ok -> {
                    user = r.data
                    XiaodeApp.store.currentUserJson = Gson().toJson(r.data)
                    snackbar.showSnackbar("✅ 头像已更新")
                }
                is ApiResult.Err -> snackbar.showSnackbar(r.message)
            }
            file.delete()
            uploading = false
        }
    }

    // 裁剪弹窗
    cropUri?.let { u ->
        com.xiaode.community.ui.common.AvatarCropDialog(
            uri = u,
            onDismiss = { cropUri = null },
            onCropped = { f -> cropUri = null; uploadCropped(f) },
        )
    }

    val isDark = MaterialTheme.colorScheme.background.luminanceLocal() < 0.5f
    val glassBg = if (isDark) Color(0xFF1E1E24) else Color.White
    val primary = MaterialTheme.colorScheme.primary

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(tr("title_edit_profile")) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {

            // ============ 头像卡片 ============
            Box(
                Modifier
                    .fillMaxWidth()
                    .shadow(6.dp, RoundedCornerShape(22.dp),
                        ambientColor = primary.copy(alpha = 0.18f),
                        spotColor = primary.copy(alpha = 0.22f))
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                primary.copy(alpha = 0.16f),
                                primary.copy(alpha = 0.05f),
                                Color.Transparent,
                            )
                        )
                    )
                    .background(glassBg.copy(alpha = 0.92f))
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.85f), primary.copy(alpha = 0.12f))
                        ),
                        RoundedCornerShape(22.dp),
                    )
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.clickable {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        // 头像 + 渐变描边
                        Box(
                            Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(primary, primary.copy(alpha = 0.55f))
                                    )
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                        ) {
                            XiaodeAvatar(user?.avatar, 98.dp)
                        }
                        // 相机角标
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(primary)
                                .border(2.5.dp, glassBg, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (uploading) {
                                CircularProgressIndicator(
                                    Modifier.size(15.dp), color = Color.White, strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Filled.PhotoCamera, "换头像",
                                    Modifier.size(16.dp), tint = Color.White,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (uploading) "正在上传…" else "点击头像更换",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )

                    Spacer(Modifier.height(10.dp))
                    // UID 徽章
                    val uidStr = user?.uid ?: ""
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(primary.copy(alpha = 0.1f))
                            .border(0.8.dp, primary.copy(alpha = 0.22f), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Badge, null,
                            Modifier.size(13.dp), tint = primary,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "UID " + (uidStr.ifBlank { "—" }),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = primary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // ============ 昵称卡片 ============
            Column(
                Modifier
                    .fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(18.dp),
                        ambientColor = Color.Black.copy(alpha = 0.06f),
                        spotColor = Color.Black.copy(alpha = 0.06f))
                    .clip(RoundedCornerShape(18.dp))
                    .background(glassBg.copy(alpha = 0.95f))
                    .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Person, null, Modifier.size(16.dp), tint = primary)
                    Spacer(Modifier.width(6.dp))
                    Text("昵称", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${nickname.length}/20",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    if (nickname.isEmpty()) {
                        Text("起个好听的名字", fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f))
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = nickname,
                        onValueChange = { if (it.length <= 20) nickname = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        cursorBrush = SolidColor(primary),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // ============ 个性标签卡片 ============
            Column(
                Modifier
                    .fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(18.dp),
                        ambientColor = Color.Black.copy(alpha = 0.06f),
                        spotColor = Color.Black.copy(alpha = 0.06f))
                    .clip(RoundedCornerShape(18.dp))
                    .background(glassBg.copy(alpha = 0.95f))
                    .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.EditNote, null, Modifier.size(16.dp), tint = primary)
                    Spacer(Modifier.width(6.dp))
                    Text("个性标签", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${bio.length}/80",
                        fontSize = 11.sp,
                        color = if (bio.length > 75) Color(0xFFE53935)
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    if (bio.isEmpty()) {
                        Text("介绍一下自己吧…", fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f))
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 80) bio = it },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4,
                        cursorBrush = SolidColor(primary),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            // IP_REGION_V1: 归属地（可刷新）
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.LocationOn, null,
                    tint = primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("IP 归属地", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        ipRegion,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(primary.copy(alpha = 0.12f))
                        .clickable(enabled = !ipRefreshing) {
                            scope.launch {
                                ipRefreshing = true
                                try {
                                    val r = safeCall { api.refreshMyIp() }
                                    if (r is ApiResult.Ok) {
                                        ipRegion = r.data.ipRegion.ifBlank { "未知" }
                                        android.widget.Toast.makeText(
                                            ctx, "归属地已刷新", android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        android.widget.Toast.makeText(
                                            ctx, "刷新失败，请稍后再试", android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } catch (_: Throwable) {
                                } finally {
                                    ipRefreshing = false
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (ipRefreshing) {
                        CircularProgressIndicator(
                            Modifier.size(13.dp),
                            strokeWidth = 1.8.dp,
                            color = primary,
                        )
                    } else {
                        Icon(
                            Icons.Filled.Refresh, null,
                            tint = primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (ipRefreshing) "刷新中" else "刷新",
                        fontSize = 12.sp,
                        color = primary,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))

            // ============ 保存按钮 ============
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .shadow(8.dp, RoundedCornerShape(25.dp),
                        ambientColor = primary.copy(alpha = 0.4f),
                        spotColor = primary.copy(alpha = 0.45f))
                    .clip(RoundedCornerShape(25.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(primary, primary.copy(alpha = 0.82f))
                        )
                    )
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(25.dp))
                    .clickable(enabled = !saving) {
                        scope.launch {
                            saving = true
                            when (val r = safeCall {
                                api.updateProfile(ProfileUpdateIn(nickname.trim(), bio.trim()))
                            }) {
                                is ApiResult.Ok -> {
                                    XiaodeApp.store.currentUserJson = Gson().toJson(r.data)
                                    QfToast.ok("名字已更新")
                                }
                                is ApiResult.Err -> QfToast.fail("名字更新失败", r.message)
                            }
                            saving = false
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (saving) {
                    androidx.compose.material3.CircularProgressIndicator(
                        Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        "保存",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

/** 亮度判断（编辑资料用） */
private fun Color.luminanceLocal(): Float = 0.299f * red + 0.587f * green + 0.114f * blue


/** 切换账号 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(nav: NavController) {
    var accounts by remember { mutableStateOf<List<UserOut>>(emptyList()) }
    var currentId by remember { mutableIntStateOf(-1) }
    var pending by remember { mutableStateOf<UserOut?>(null) }

    fun reload() {
        val json = XiaodeApp.store.accountListJson
        accounts = if (json.isNullOrBlank()) emptyList() else
            runCatching {
                val arr = Gson().fromJson(json, com.google.gson.JsonArray::class.java)
                arr.mapNotNull { el ->
                    val o = el.asJsonObject
                    runCatching { Gson().fromJson(o.get("user"), UserOut::class.java) }.getOrNull()
                }
            }.getOrDefault(emptyList())
        val cur = XiaodeApp.store.currentUserJson
        currentId = cur?.let { runCatching { Gson().fromJson(it, UserOut::class.java).id }.getOrDefault(-1) } ?: -1
    }

    LaunchedEffect(Unit) { reload() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("切换账号", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface, titleContentColor = MaterialTheme.colorScheme.onSurface),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Spacer(Modifier.height(8.dp))
            if (accounts.isEmpty()) {
                EmptyBox("暂无已保存的其他账号")
            } else {
                accounts.forEach { acc ->
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)
                            .clickable { if (acc.id != currentId) pending = acc },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            XiaodeAvatar(acc.avatar, 44.dp, isVip = acc.isVip)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(acc.nickname.ifBlank { acc.username }, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                                Text("@" + acc.username, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (acc.id == currentId) Icon(Icons.Filled.Check, null, tint = Color(0xFF4CAF50))
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    // 清 token 后由 loginState 驱动导航图自动切到登录页，
                    // 不要再手动 navigate("login")，否则会因目标不在当前图中而崩溃
                    XiaodeApp.store.clear()
                    XiaodeApp.syncLoginState()
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) { Text("登录新账号") }
        }
    }

    pending?.let { acc ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("切换账号") },
            text = { Text("确定切换到 @" + acc.username + " 吗？") },
            confirmButton = {
                TextButton(onClick = {
                    val json = XiaodeApp.store.accountListJson
                    val tok = runCatching {
                        Gson().fromJson(json, com.google.gson.JsonArray::class.java)
                            .firstOrNull { it.asJsonObject.get("user")?.asJsonObject?.get("id")?.asInt == acc.id }
                            ?.asJsonObject?.get("token")?.asString
                    }.getOrNull()
                    if (!tok.isNullOrBlank()) {
                        XiaodeApp.store.token = tok
                        XiaodeApp.store.currentUserJson = Gson().toJson(acc)
                        pending = null
                        XiaodeApp.syncLoginState()
                        nav.navigate("square") { popUpTo(0) }
                    }
                }) { Text("切换") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("取消") } },
        )
    }
}
