package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.MultipartBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import java.io.File
import androidx.compose.ui.platform.LocalContext
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.google.gson.Gson
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.xiaode.community.ui.common.GlobalRefresh

/**
 * QF_MINE_TAB_V3: 「我的」页 —— 1:1 复刻清风社区
 *
 * 结构完全对齐 view_mine.xml：
 *   header（背景 280dp + 用户卡居中浮在图上 + 头像 56dp/白环 60dp/框 84dp）
 *   → 统计卡 3 格（-24dp 上移叠压）
 *   → 会员卡
 *   → 菜单组（图标 22dp + 标题 15sp bold + 右箭头 18sp）
 *
 * 【保留全部原有功能】18 个菜单入口一个不少。
 */
@Composable
fun MineTab(nav: NavController) {
    // BUGFIX_BG: 更换背景图 —— 直接弹选图器上传（原来错误地跳转到资料编辑页）
    val bgCtx = LocalContext.current
    val bgScope = rememberCoroutineScope()
    var bgUploading by remember { mutableStateOf(false) }
    var lastLoadAt by remember { mutableStateOf(0L) }
    var bgReload by remember { mutableStateOf(0) }
    // FIX3_V1: 这两个状态必须声明在 bgPicker 之前，
    // 因为 bgPicker 的 lambda 里要写它们（先声明后使用）。
    val bgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uriRes ->
        val uri = uriRes ?: return@rememberLauncherForActivityResult
        bgScope.launch {
            bgUploading = true
            val bytes = bgCtx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                val tmp = File(bgCtx.cacheDir, "pagebg_${System.currentTimeMillis()}.jpg")
                    .apply { writeBytes(bytes) }
                val part = MultipartBody.Part.createFormData(
                    "file", tmp.name, tmp.asRequestBody("image/jpeg".toMediaTypeOrNull())
                )
                when (val r = safeCall { Repo.api.uploadVipBg(part) }) {
                    is ApiResult.Ok -> {
                        bgUploading = false
                        // 触发 LaunchedEffect 重新拉取用户资料（含背景图）
                        lastLoadAt = 0L
                        bgReload++
                    }
                    is ApiResult.Err -> bgUploading = false
                }
                tmp.delete()
            } else {
                bgUploading = false
            }
        }
    }

    val api = Repo.api
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var user by remember {
        mutableStateOf(
            XiaodeApp.store.currentUserJson?.let {
                runCatching { Gson().fromJson(it, UserOut::class.java) }.getOrNull()
            }
        )
    }
    var vip by remember { mutableStateOf<VipInfo?>(null) }
    var taskInfo by remember { mutableStateOf<TaskListOut?>(null) }
    var unread by remember { mutableStateOf(0) }
    var statPosts by remember { mutableStateOf(0) }
    var statFollowing by remember { mutableStateOf(0) }
    var statFans by remember { mutableStateOf(0) }
    var showBgDialog by remember { mutableStateOf(false) }
    var bgStatus by remember { mutableStateOf("none") }
    var bgReason by remember { mutableStateOf("") }
    var frameUrl by remember { mutableStateOf<String?>(null) }
    // BG_SHEET_V1: 点背景图弹出的选项面板
    var showBgSheet by remember { mutableStateOf(false) }
    var showBgPreview by remember { mutableStateOf(false) }

    // TAB_REFRESH: 全站下拉刷新触发资料重新加载
    LaunchedEffect(GlobalRefresh.tick) {
        if (GlobalRefresh.tick > 0) { lastLoadAt = 0L; bgReload++ }
    }
    LaunchedEffect(bgReload) {
        // REFRESH_V341: 汇报加载状态，让下拉转圈跟真实请求同步
        val report = bgReload > 0
        if (report) com.xiaode.community.ui.common.GlobalRefresh.begin()
        try {
        val now = System.currentTimeMillis()
        if (now - lastLoadAt >= 20_000L) {
            val vipJob = async { safeCall { api.vipMe() } }
            val taskJob = async { safeCall { api.tasks() } }
            val unreadJob = async { safeCall { api.unreadMessages() } }
            val profileJob = async { safeCall { api.profile() } }
            profileJob.await().let {
                if (it is ApiResult.Ok) {
                    user = it.data
                    withContext(Dispatchers.IO) {
                        XiaodeApp.store.currentUserJson = Gson().toJson(it.data)
                    }
                    val statJob = async { safeCall { api.socialUser(it.data.id) } }
                    statJob.await().let { r ->
                        if (r is ApiResult.Ok) {
                            statPosts = r.data.momentCount
                            statFollowing = r.data.followingCount
                            statFans = r.data.followerCount
                        }
                    }
                    // 取当前佩戴的头像框（FrameOut.wearing）
                    val fr = async { safeCall { api.frames() } }
                    fr.await().let { f ->
                        if (f is ApiResult.Ok) {
                            frameUrl = f.data.firstOrNull { x -> x.wearing }?.image
                                ?.takeIf { s -> s.isNotBlank() }
                                ?.let { s -> ApiClient.absUrl(s) }
                        }
                    }
                }
            }
            vipJob.await().let {
                if (it is ApiResult.Ok) {
                    vip = it.data
                    bgStatus = it.data.pageBgStatus.ifBlank { "none" }
                    bgReason = it.data.pageBgReason
                }
            }
            taskJob.await().let { if (it is ApiResult.Ok) taskInfo = it.data }
            unreadJob.await().let { if (it is ApiResult.Ok) unread = it.data.unread }
            lastLoadAt = System.currentTimeMillis()
        }
        } finally {
            if (report) com.xiaode.community.ui.common.GlobalRefresh.end()
        }
    }

    val isVip = vip?.isVip ?: (user?.isVip ?: false)

    Scaffold(
        containerColor = wpCardBg(),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .background(wpCardBg())
                .verticalScroll(rememberScrollState()),
        ) {
            // ══════ 1. header：背景 280dp + 用户卡居中 ══════
            // BG_SHEET_V1: 点背景图 → 弹出「查看 / 更换」选项
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clickable { showBgSheet = true }
            ) {
                // 背景图（支持 GIF）
                if ((user?.pageBg ?: "").isNotBlank()) {
                    AsyncImage(
                        model = ApiClient.absUrl(user!!.pageBg),
                        contentDescription = "背景",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // 顶部压暗，保证白色文字可读
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(Color(0x40000000), Color(0x00000000), Color(0x20000000))
                            )
                        )
                    )
                } else {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.linearGradient(
                                listOf(Color(0xFF34C759), Color(0xFF5FCF9D), Color(0xFF8FE3BE))
                            )
                        )
                    )
                }

                // 用户卡：从顶部下移 70dp，居中竖排
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 70.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 头像 56dp + 白环 60dp + 框 84dp
                    // FRAME_APP_V2: 我的页头像 + 框（统一组件）
                    QfFrameAvatar(
                        avatarUrl = user?.avatar,
                        frameUrl = frameUrl,
                        size = 56.dp,
                        ringWidth = 3.dp,
                        onClick = { nav.navigate("edit_profile") },
                    )
                    Spacer(Modifier.height(10.dp))
                    // 名字 18sp bold 白色 + 阴影
                    Text(
                        user?.let { it.nickname.ifBlank { it.username } } ?: "点击登录",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            if (user == null) nav.navigate("login") else nav.navigate("edit_profile")
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                    // 签名 13sp
                    Text(
                        (user?.bio ?: "").ifBlank { "这个人很懒，什么都没留下" },
                        fontSize = 13.sp,
                        color = Color(0xE6FFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    // UID 11sp
                    Text(
                        "UID: ${user?.id ?: 0}",
                        fontSize = 11.sp,
                        color = Color(0xE0E0E0),
                        maxLines = 1,
                    )
                }
            }

            // ══════ 2. 统计卡（-24dp 上移叠压）══════
            QfMineStatsCard(
                items = listOf(
                    Triple("$statFans", "粉丝") { nav.navigate("follow_list/followers") },
                    Triple("$statFollowing", "关注") { nav.navigate("follow_list/following") },
                    Triple("$statPosts", "帖子") { nav.navigate("my_moments") },
                ),
            )
            Spacer(Modifier.height(4.dp))

            // ══════ 3. 会员卡 ══════
            QfVipCard(isVip = isVip, onClick = { nav.navigate("vip") })
            Spacer(Modifier.height(6.dp))

            // ══════ 4. 菜单一组：基本 / 钱包 / 背景 / 个性化 ══════
            Column(Modifier.fillMaxWidth().background(wpCardBg())) {
                QfMenuRow(Icons.Filled.AccountBalanceWallet, "我的钱包",
                    trailing = "${user?.balance ?: 0} 金币",
                    onClick = { nav.navigate("wallet") })
                QfMenuDivider()
                // BG_SHEET_V1: 「个性背景」菜单项已移除，
                // 改为直接点顶部背景图弹出「查看 / 更换」
                QfMenuRow(Icons.Filled.Style, "个性化",
                    trailing = "头像框 / 勋章",
                    onClick = { nav.navigate("personalize") })
                QfMenuDivider()
                QfMenuRow(Icons.Filled.WorkspacePremium, "我的勋章",
                    trailing = "佩戴 / 称呼",
                    onClick = { nav.navigate("medal_wear") })
                QfMenuDivider()
                QfMenuRow(Icons.Filled.MilitaryTech, "等级中心",
                    trailing = "经验 ${taskInfo?.exp ?: user?.exp ?: 0}",
                    onClick = { nav.navigate("level") })
                QfMenuDivider()
                QfMenuRow(Icons.Filled.CheckCircle, "每日签到",
                    trailing = if (taskInfo?.signedToday == true) "今日已签" else "去签到",
                    onClick = {
                        if (taskInfo?.signedToday == true) {
                            scope.launch { snackbar.showSnackbar("今日已签到") }
                        } else nav.navigate("level")
                    })
            }

            Spacer(Modifier.height(10.dp))

            // MINE_TRIM_V1: 原「内容相关 / 账户相关」两组菜单与退出登录已迁移到左侧边栏（QfSideDrawer）
        }
    }

    // ══════════════════════════════════════════════════════════
    // BG_SHEET_V1: 点背景图弹出的选项面板
    //   「查看背景图」→ 全屏大图预览
    //   「更换背景图」→ 跳转上传流程
    // ══════════════════════════════════════════════════════════
    if (showBgSheet) {
        AlertDialog(
            onDismissRequest = { showBgSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    "主页背景",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = QfSpec.TEXT_PRIMARY,
                )
            },
            text = {
                Column {
                    Text(
                        when (bgStatus) {
                            "pending" -> "当前背景正在审核中"
                            "rejected" -> "上次背景未通过" +
                                if (bgReason.isBlank()) "" else "：$bgReason"
                            "approved" -> "当前背景已通过审核"
                            else -> if ((user?.pageBg ?: "").isBlank()) "还没有设置背景图"
                            else "已设置背景图"
                        },
                        fontSize = 12.5.sp,
                        color = QfSpec.TEXT_HINT,
                    )
                    Spacer(Modifier.height(14.dp))
                    // 查看背景图
                    BgOptionRow(
                        icon = Icons.Filled.Visibility,
                        title = "查看背景图",
                        enabled = (user?.pageBg ?: "").isNotBlank(),
                    ) {
                        showBgSheet = false
                        showBgPreview = true
                    }
                    Spacer(Modifier.height(8.dp))
                    // 更换背景图
                    BgOptionRow(
                        icon = Icons.Filled.PhotoCamera,
                        title = "更换背景图",
                        enabled = bgStatus != "pending",
                    ) {
                        showBgSheet = false
                        // BUGFIX_BG: 直接弹选图器，不再跳资料编辑页
                        bgPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBgSheet = false }) {
                    Text("关闭", color = QfSpec.TEXT_HINT)
                }
            },
        )
    }

    // ══════════════════════════════════════════════════════════
    // BG_PREVIEW_V1: 背景图全屏预览
    // ══════════════════════════════════════════════════════════
    if (showBgPreview && (user?.pageBg ?: "").isNotBlank()) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showBgPreview = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
            ),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { showBgPreview = false },
            ) {
                AsyncImage(
                    model = ApiClient.absUrl(user!!.pageBg),
                    contentDescription = "背景图",
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                )
                // 关闭按钮
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .clickable { showBgPreview = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "关闭",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                // 底部提示
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x88000000))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        "点击任意处关闭",
                        fontSize = 12.sp,
                        color = Color(0xCCFFFFFF),
                    )
                }
            }
        }
    }

    // 背景图设置弹窗（保留原功能）
    if (showBgDialog) {
        AlertDialog(
            onDismissRequest = { showBgDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    "个性背景",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = QfSpec.TEXT_PRIMARY,
                )
            },
            text = {
                Column {
                    Text(
                        when (bgStatus) {
                            "pending" -> "当前背景正在审核中，请耐心等待。"
                            "rejected" -> "上次背景未通过" +
                                if (bgReason.isBlank()) "。" else "：$bgReason"
                            "approved" -> "当前背景已通过审核。"
                            else -> "上传一张图片作为个人主页背景，支持 JPG / PNG / GIF（动图会播放）。"
                        },
                        fontSize = 13.sp,
                        color = QfSpec.TEXT_SECONDARY,
                        lineHeight = 19.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showBgDialog = false
                    nav.navigate("edit_profile")
                }) { Text("去上传", color = QfSpec.BRAND_DARK) }
            },
            dismissButton = {
                TextButton(onClick = { showBgDialog = false }) {
                    Text("取消", color = QfSpec.TEXT_HINT)
                }
            },
        )
    }
}

/**
 * BG_SHEET_V1: 背景图选项行
 */
@Composable
private fun BgOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressMod = qfPressModifier(src)
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(pressMod)
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) Color(0xFFF7F8FA) else Color(0xFFFAFAFA))
            .clickable(
                interactionSource = src,
                indication = null,
                enabled = enabled,
            ) { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) QfSpec.BRAND else Color(0xFFCCCCCC),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            fontSize = 14.sp,
            color = if (enabled) QfSpec.TEXT_PRIMARY else Color(0xFFBBBBBB),
            fontWeight = FontWeight.Medium,
        )
    }
}
