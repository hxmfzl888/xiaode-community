package com.xiaode.community.ui.social

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import com.xiaode.community.data.ReportIn
import com.xiaode.community.data.ApiClient
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.AppOut
import com.xiaode.community.data.MomentOut
import com.xiaode.community.data.Repo
import com.xiaode.community.data.ResourceOut
import com.xiaode.community.data.safeCall
import com.xiaode.community.ui.appstore.AppRow
import com.xiaode.community.ui.common.MedalRow
import com.xiaode.community.ui.common.LoadingBox
import com.xiaode.community.ui.common.XiaodeAvatar
import com.xiaode.community.ui.common.QfFrameAvatar
import com.xiaode.community.ui.resource.ResourceCard
import com.xiaode.community.ui.square.MomentCard
import com.xiaode.community.ui.theme.BrandBlue
import com.xiaode.community.ui.common.IconEmptyState
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Android
import com.xiaode.community.ui.theme.tr

/**
 * PROFILE_PAGE_V2: 加载更多按钮
 */
@Composable
private fun ProfLoadMore(loading: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = BrandBlue,
                )
                Spacer(Modifier.width(8.dp))
                Text("加载中…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Text(
                "点击加载更多",
                fontSize = 12.5.sp,
                color = BrandBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onClick() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * PROFILE_PAGE_V2: 全部加载完毕提示
 */
@Composable
private fun ProfEnd(total: Int) {
    Box(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "— 已全部加载（共 ${if (total > 0) total else 0} 个）—",
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}

/**
 * 个人主页 v2：头部资料 + 内容 Tab（帖子 / 资源 / 应用）
 * UI_ANIM_MERGE: 头部折叠、Tab 指示器滑动、内容淡入、关注按钮弹性
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(nav: NavController, userId: Int) {
    var u by remember { mutableStateOf<com.xiaode.community.data.SocialUserOut?>(null) }
    var loading by remember { mutableStateOf(true) }
    var errMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // 内容数据
    var moments by remember { mutableStateOf<List<MomentOut>>(emptyList()) }
    var resources by remember { mutableStateOf<List<ResourceOut>>(emptyList()) }
    var apps by remember { mutableStateOf<List<AppOut>>(emptyList()) }
    var contentLoading by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    // PROFILE_PAGE_V1: 三个列表的分页状态
    var mHasMore by remember { mutableStateOf(true) }
    var rHasMore by remember { mutableStateOf(true) }
    var aHasMore by remember { mutableStateOf(true) }
    var mTotal by remember { mutableIntStateOf(0) }
    var rTotal by remember { mutableIntStateOf(0) }
    var aTotal by remember { mutableIntStateOf(0) }
    var mLoadingMore by remember { mutableStateOf(false) }
    var rLoadingMore by remember { mutableStateOf(false) }
    var aLoadingMore by remember { mutableStateOf(false) }
    var myId by remember { mutableIntStateOf(0) }
    // USER_QR_V1: 我的二维码弹窗
    var showQr by remember { mutableStateOf(false) }

    // ---- 加载用户资料 ----
    LaunchedEffect(userId, reload) {
        loading = true
        errMsg = null
        when (val r = safeCall { Repo.api.socialUser(userId) }) {
            is ApiResult.Ok -> u = r.data
            is ApiResult.Err -> if (u == null) errMsg = r.message
        }
        loading = false
    }

    // ---- 加载用户内容（三个接口并行）----
    // PROFILE_PAGE_V1: 分页大小
    val profPageSize = 20
    // PROFILE_PAGE_V1: 加载更多（按当前 tab）
    suspend fun loadMoreProfiles(which: Int) {
        if (which == 0 && (mLoadingMore || !mHasMore)) return
        if (which == 1 && (rLoadingMore || !rHasMore)) return
        if (which == 2 && (aLoadingMore || !aHasMore)) return
        when (which) {
            0 -> mLoadingMore = true
            1 -> rLoadingMore = true
            2 -> aLoadingMore = true
        }
        try {
            when (which) {
                0 -> when (val rr = safeCall {
                    Repo.api.userMoments(userId, limit = profPageSize, offset = moments.size)
                }) {
                    is ApiResult.Ok -> {
                        if (rr.data.items.isEmpty()) mHasMore = false
                        else moments = moments + rr.data.items
                        mHasMore = moments.size < rr.data.total
                    }
                    is ApiResult.Err -> mHasMore = false
                }
                1 -> when (val rr = safeCall {
                    Repo.api.userResources(userId, limit = profPageSize, offset = resources.size)
                }) {
                    is ApiResult.Ok -> {
                        if (rr.data.items.isEmpty()) rHasMore = false
                        else resources = resources + rr.data.items
                        rHasMore = resources.size < rr.data.total
                    }
                    is ApiResult.Err -> rHasMore = false
                }
                2 -> when (val rr = safeCall {
                    Repo.api.userApps(userId, limit = profPageSize, offset = apps.size)
                }) {
                    is ApiResult.Ok -> {
                        if (rr.data.items.isEmpty()) aHasMore = false
                        else apps = apps + rr.data.items
                        aHasMore = apps.size < rr.data.total
                    }
                    is ApiResult.Err -> aHasMore = false
                }
            }
        } finally {
            when (which) {
                0 -> mLoadingMore = false
                1 -> rLoadingMore = false
                2 -> aLoadingMore = false
            }
        }
    }
    LaunchedEffect(userId, reload) {
        contentLoading = true
        // 重置分页状态
        mHasMore = true; rHasMore = true; aHasMore = true
        mLoadingMore = false; rLoadingMore = false; aLoadingMore = false
        val m = safeCall { Repo.api.userMoments(userId, limit = profPageSize, offset = 0) }
        val r = safeCall { Repo.api.userResources(userId, limit = profPageSize, offset = 0) }
        val a = safeCall { Repo.api.userApps(userId, limit = profPageSize, offset = 0) }
        if (m is ApiResult.Ok) {
            moments = m.data.items
            mTotal = m.data.total
            mHasMore = m.data.items.size < m.data.total
        }
        if (r is ApiResult.Ok) {
            resources = r.data.items
            rTotal = r.data.total
            rHasMore = r.data.items.size < r.data.total
        }
        if (a is ApiResult.Ok) {
            apps = a.data.items
            aTotal = a.data.total
            aHasMore = a.data.items.size < a.data.total
        }
        if (m is ApiResult.Ok && m.data.items.isEmpty()) mTotal = 0
        if (r is ApiResult.Ok && r.data.items.isEmpty()) rTotal = 0
        if (a is ApiResult.Ok && a.data.items.isEmpty()) aTotal = 0
        contentLoading = false
    }

    // ---- 自己的 id（判断能否删除自己的帖子）----
    LaunchedEffect(Unit) {
        when (val me = safeCall { Repo.api.me() }) {
            is ApiResult.Ok -> myId = me.data.id
            is ApiResult.Err -> {}
        }
    }

    val listState = rememberLazyListState()
    // 头部随滚动轻微缩放 + 淡出（滚动融合）
    val headerScale by animateFloatAsState(
        targetValue = if (listState.firstVisibleItemIndex > 0) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "headerScale",
    )
    val headerAlpha by animateFloatAsState(
        targetValue = if (listState.firstVisibleItemScrollOffset > 120) 0.6f else 1f,
        animationSpec = tween(220),
        label = "headerAlpha",
    )

    var reportOpen by remember { mutableStateOf(false) }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(tr("title_profile")) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    // REPORT_USER: 看别人主页时才显示举报
                    if (u != null && !u!!.isSelf) {
                        IconButton(onClick = { reportOpen = true }) {
                            Icon(
                                Icons.Filled.Flag, "举报",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { pad ->
        val usr = u
        if (loading && usr == null) {
            Box(Modifier.fillMaxSize().padding(pad)) { LoadingBox() }
        } else if (usr == null) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.CloudOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(errMsg ?: "加载失败", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Row {
                        Button(onClick = { reload++ }) { Text("重新加载") }
                        Spacer(Modifier.width(10.dp))
                        TextButton(onClick = { nav.popBackStack() }) { Text("返回") }
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxSize().padding(pad)) {
                // BG_HEADER_V2: 顶部横幅背景图（不再整页铺满）
                var bgPreview by remember { mutableStateOf(false) }
                val hasBg = usr.pageBg.isNotBlank()
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    // ---------- 顶部背景横幅（照抄 StarFree userinfo.vue）----------
                    item(key = "bgheader") {
                        // 有背景图 → 显示背景图；没背景图 → 用头像模糊当默认背景（照抄源码 bgurl || avatar）
                        val bgModel = if (hasBg) ApiClient.absUrl(usr.pageBg) else ApiClient.absUrl(usr.avatar)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(if (hasBg) 200.dp else 150.dp)
                                .clickable(enabled = hasBg) { bgPreview = true },
                        ) {
                            AsyncImage(
                                model = bgModel,
                                contentDescription = "背景图",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (hasBg) Modifier else Modifier.blur(22.dp)),
                            )
                            // 默认背景（头像模糊）时加一层柔和白雾，避免杂乱
                            if (!hasBg) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color(0xB8FFFFFF)),
                                )
                            }
                            // 底部柔和渐变，让内容过渡自然
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0x22000000))
                                        )
                                    ),
                            )
                            // 右上角「查看」提示（仅真实背景图时显示）
                            if (hasBg) {
                                Surface(
                                    color = Color(0x59000000),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp),
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Filled.Fullscreen, null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("查看", fontSize = 10.5.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                        if (bgPreview && hasBg) {
                            androidx.compose.ui.window.Dialog(
                                onDismissRequest = { bgPreview = false },
                                properties = androidx.compose.ui.window.DialogProperties(
                                    usePlatformDefaultWidth = false,
                                ),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.Black)
                                        .clickable { bgPreview = false },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AsyncImage(
                                        model = ApiClient.absUrl(usr.pageBg),
                                        contentDescription = "背景图全屏",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    IconButton(
                                        onClick = { bgPreview = false },
                                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Close, "关闭",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // ========== 头部 ==========
                    item(key = "header") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .graphicsLayer(scaleX = headerScale, scaleY = headerScale, alpha = headerAlpha)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // FRAME_APP_V2: 个人主页头像 + 框
                                QfFrameAvatar(
                                    avatarUrl = usr.avatar,
                                    frameUrl = usr.frameImage,
                                    size = 72.dp,
                                    ringWidth = 2.dp,
                                )
                                Spacer(Modifier.width(16.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        usr.nickname.ifBlank { usr.username },
                                        fontSize = 19.sp, fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    MedalRow(
                                        roleTag = usr.roleTag,
                                        isVip = usr.isVip,
                                        medals = usr.medals ?: emptyList(),
                                        honor = usr.honor,
                                        size = 16.dp,
                                        gap = 2.dp,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Lv.${usr.level}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (usr.isVip) {
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                Modifier.clip(RoundedCornerShape(4.dp))
                                                    .background(
                                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                                        listOf(Color(0xFFF2AD5C), Color(0xFFE6216D), Color(0xFF901CCB))
                                                    )
                                                )
                                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                            ) { Text("VIP", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                                        }
                                    }
                                    // UID_SHOW_V1: 显示 8 位 UID（可长按复制）
                                    if (usr.uid.isNotBlank()) {
                                        Spacer(Modifier.height(5.dp))
                                        val clipCtx = androidx.compose.ui.platform.LocalContext.current
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f))
                                                .clickable {
                                                    try {
                                                        val cm = clipCtx.getSystemService(
                                                            android.content.Context.CLIPBOARD_SERVICE
                                                        ) as android.content.ClipboardManager
                                                        cm.setPrimaryClip(
                                                            android.content.ClipData.newPlainText("UID", usr.uid)
                                                        )
                                                        android.widget.Toast.makeText(clipCtx, "UID 已复制", android.widget.Toast.LENGTH_SHORT).show()
                                                    } catch (_: Throwable) {}
                                                }
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                "UID " + usr.uid,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    if (usr.bio.isNotBlank()) {
                                        Spacer(Modifier.height(5.dp))
                                        Box(
                                            Modifier.clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) { Text(usr.bio, fontSize = 11.sp, color = Color(0xFF7C4DFF)) }
                                    }
                                    // IP_REGION_V1: 归属地（bio 下方）
                                    Spacer(Modifier.height(5.dp))
                                    com.xiaode.community.ui.square.IpRegionChip(
                                        usr.ipRegion,
                                        fontSize = 10.sp,
                                    )
                                    // PROFILE_TAG_V6: 个性标签美化（渐变胶囊 + 审核状态）
                                    if ((usr.customize ?: "").isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        val _tagPending = (usr.customizeStatus == "pending")
                                        Row(
                                            Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                                        colors = if (_tagPending)
                                                            listOf(Color(0xFFFBBF24), Color(0xFFF59E0B))
                                                        else
                                                            listOf(Color(0xFFA855F7), Color(0xFF7C3AED))
                                                    )
                                                )
                                                .padding(horizontal = 12.dp, vertical = 4.5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                if (_tagPending) "\u23F3" else "\u2728",
                                                fontSize = 10.sp,
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                usr.customize ?: "",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                letterSpacing = 0.3.sp,
                                            )
                                            if (_tagPending) {
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    "审核中",
                                                    fontSize = 9.sp,
                                                    color = Color.White.copy(alpha = 0.85f),
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            // 统计条（带圆角卡片 + 分割线）
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(vertical = 10.dp),
                            ) {
                                StatCol("帖子", usr.momentCount, Modifier.weight(1f)) { tab = 0 }
                                VDivider()
                                StatCol("资源", resources.size, Modifier.weight(1f)) { tab = 1 }
                                VDivider()
                                StatCol("应用", usr.appCount, Modifier.weight(1f)) { tab = 2 }
                                VDivider()
                                StatCol("粉丝", usr.followerCount, Modifier.weight(1f), enabled = false)
                                VDivider()
                                StatCol("关注", usr.followingCount, Modifier.weight(1f), enabled = false)
                            }
                            // USER_QR_V1: 看自己主页时，显示「我的二维码」入口
                            if (usr.isSelf) {
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(BrandBlue.copy(alpha = 0.07f))
                                        .clickable { showQr = true }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Filled.QrCode2,
                                        null,
                                        tint = BrandBlue,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(Modifier.width(9.dp))
                                    Text(
                                        "我的二维码",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "让别人扫我",
                                        fontSize = 12.sp,
                                        color = BrandBlue.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            // PROFILE_FAV_ENTRY_V1: 看自己主页时，显示「我的收藏」入口
                            if (usr.isSelf) {
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                                        )
                                        .clickable { nav.navigate("my_favorites") }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Filled.Bookmark,
                                        null,
                                        tint = BrandBlue,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(Modifier.width(9.dp))
                                    Text(
                                        "我的收藏",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "查看全部 ›",
                                        fontSize = 12.sp,
                                        color = BrandBlue.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            if (!usr.isSelf) {
                                Spacer(Modifier.height(14.dp))
                                Row {
                                    val sc by animateFloatAsState(
                                        targetValue = if (busy) 0.94f else 1f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                        label = "followScale",
                                    )
                                    Button(
                                        onClick = {
                                            if (!busy) {
                                                busy = true
                                                scope.launch {
                                                    when (val r = safeCall { Repo.api.toggleFollow(userId) }) {
                                                        is ApiResult.Ok -> reload++
                                                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                                    }
                                                    busy = false
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (usr.followed) MaterialTheme.colorScheme.surfaceVariant else BrandBlue,
                                            contentColor = if (usr.followed) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                                        ),
                                        modifier = Modifier.weight(1f).height(44.dp).graphicsLayer(scaleX = sc, scaleY = sc),
                                    ) { Text(if (usr.followed) "已关注" else "关注") }
                                    Spacer(Modifier.width(10.dp))
                                    OutlinedButton(
                                        onClick = { nav.navigate("pm/${usr.id}?name=${usr.nickname.ifBlank { usr.username }}") },
                                        modifier = Modifier.weight(1f).height(44.dp),
                                    ) { Text("发私信") }
                                }
                            }
                        }
                    }

                    // ========== Tab 栏（吸顶）==========
                    item(key = "tabs") {
                        ContentTabs(
                            // PROFILE_PAGE_V2: 用 total 显示真实总数（不是已加载数）
                            tabs = listOf(
                                "帖子 ${if (mTotal > 0) mTotal else moments.size}",
                                "资源 ${if (rTotal > 0) rTotal else resources.size}",
                                "应用 ${if (aTotal > 0) aTotal else apps.size}",
                            ),
                            selected = tab,
                            onSelect = { tab = it },
                        )
                    }

                    // ========== 内容区 ==========
                    if (contentLoading) {
                        item(key = "cloading") {
                            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp), color = BrandBlue)
                                    Spacer(Modifier.height(10.dp))
                                    Text("正在加载…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        when (tab) {
                            0 -> {
                                if (moments.isEmpty()) {
                                    item(key = "empty_m") {
                                        IconEmptyState(
                                            icon = Icons.Filled.EditNote,
                                            title = "还没有发过帖子",
                                            verticalPadding = 40.dp,
                                        )
                                    }
                                } else {
                                    items(moments, key = { "m_${it.id}" }) { m ->
                                        MomentCard(
                                            m = m,
                                            myId = myId,
                                            onLike = {
                                                scope.launch {
                                                    when (val r = safeCall { Repo.api.likeMoment(m.id) }) {
                                                        is ApiResult.Ok -> reload++
                                                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                                    }
                                                }
                                            },
                                            onDelete = {
                                                scope.launch {
                                                    when (val r = safeCall { Repo.api.deleteMoment(m.id) }) {
                                                        is ApiResult.Ok -> { moments = moments.filter { it.id != m.id }; snackbar.showSnackbar("已删除") }
                                                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                                    }
                                                }
                                            },
                                            onOpenDetail = { nav.navigate("detail/${m.id}") },
                                            onOpenUser = { nav.navigate("user/${m.userId}") },
                                        )
                                        Spacer(Modifier.height(6.dp))
                                    }
                                    // PROFILE_PAGE_V2: 帖子加载更多
                                    if (mHasMore) {
                                        item(key = "load_m") {
                                            ProfLoadMore(mLoadingMore) { scope.launch { loadMoreProfiles(0) } }
                                        }
                                    } else if (moments.size > 20) {
                                        item(key = "end_m") { ProfEnd(mTotal) }
                                    }
                                }
                            }
                            1 -> {
                                if (resources.isEmpty()) {
                                    item(key = "empty_r") {
                                        IconEmptyState(
                                            icon = Icons.Filled.FolderOpen,
                                            title = "还没有上传资源",
                                            verticalPadding = 40.dp,
                                        )
                                    }
                                } else {
                                    items(resources, key = { "r_${it.id}" }) { r ->
                                        ResourceCard(r, onClick = { nav.navigate("resource_detail/${r.id}") })
                                    }
                                    // PROFILE_PAGE_V2: 资源加载更多
                                    if (rHasMore) {
                                        item(key = "load_r") {
                                            ProfLoadMore(rLoadingMore) { scope.launch { loadMoreProfiles(1) } }
                                        }
                                    } else if (resources.size > 20) {
                                        item(key = "end_r") { ProfEnd(rTotal) }
                                    }
                                }
                            }
                            else -> {
                                if (apps.isEmpty()) {
                                    item(key = "empty_a") {
                                        IconEmptyState(
                                            icon = Icons.Filled.Android,
                                            title = "还没有上传应用",
                                            verticalPadding = 40.dp,
                                        )
                                    }
                                } else {
                                    items(apps, key = { "a_${it.id}" }) { a ->
                                        AppRow(a, onClick = { nav.navigate("app_detail/${a.id}") })
                                    }
                                    // PROFILE_PAGE_V2: 应用加载更多
                                    if (aHasMore) {
                                        item(key = "load_a") {
                                            ProfLoadMore(aLoadingMore) { scope.launch { loadMoreProfiles(2) } }
                                        }
                                    } else if (apps.size > 20) {
                                        item(key = "end_a") { ProfEnd(aTotal) }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "bottom") { Spacer(Modifier.height(24.dp)) }
                }
            }
            // USER_QR_V1: 我的二维码弹窗
            // REPORT_USER: 用户举报弹窗
    if (reportOpen && u != null) {
        com.xiaode.community.ui.square.ReportDialog(
            onDismiss = { reportOpen = false },
            onSubmit = { reason, detail ->
                reportOpen = false
                scope.launch {
                    when (val rr = safeCall {
                        Repo.api.report(ReportIn("user", u!!.id, reason, detail))
                    }) {
                        is ApiResult.Ok -> snackbar.showSnackbar("举报已提交，我们会尽快处理")
                        is ApiResult.Err -> snackbar.showSnackbar(rr.message)
                    }
                }
            },
        )
    }
    if (showQr) {
                androidx.compose.ui.window.Dialog(onDismissRequest = { showQr = false }) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(20.dp),
                    ) {
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "我的二维码",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "让别人扫一扫，直接关注我",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(wpCardBg())
                                    .padding(12.dp),
                            ) {
                                com.xiaode.community.ui.common.QrCodeView(
                                    content = "XIAODE:USER:" + usr.uid,
                                    size = 200.dp,
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                usr.nickname.ifBlank { usr.username },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "UID " + usr.uid,
                                fontSize = 12.sp,
                                color = BrandBlue,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(16.dp))
                            androidx.compose.material3.TextButton(onClick = { showQr = false }) {
                                Text("关闭", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

        }
    }
}

/** 滑动指示器 Tab 栏 */
@Composable
private fun ContentTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
            tabs.forEachIndexed { i, label ->
                val active = i == selected
                val color by androidx.compose.animation.animateColorAsState(
                    targetValue = if (active) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200), label = "tabColor$i",
                )
                // 弹簧动画会过冲（可能 <0 或 >1），必须钳制，否则 Color.copy(alpha<0) 会崩溃
                val rawWeight by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "tabWeight$i",
                )
                val weight = rawWeight.coerceIn(0f, 1f)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(i) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = color,
                        modifier = Modifier.graphicsLayer(scaleX = 1f + weight * 0.04f, scaleY = 1f + weight * 0.04f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier
                            .height(3.dp)
                            .width((20.dp * weight).coerceAtLeast(0.dp))
                            .clip(CircleShape)
                            .background(BrandBlue.copy(alpha = weight.coerceIn(0f, 1f))),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.surfaceVariant)
    }
}

@Composable
private fun VDivider() {
    Box(Modifier.width(0.5.dp).height(24.dp).background(MaterialTheme.colorScheme.surfaceVariant))
}

@Composable
private fun EmptyHint(emoji: String, text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 50.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, fontSize = 34.sp)
            Spacer(Modifier.height(8.dp))
            Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatCol(
    label: String,
    n: Int,
    mod: Modifier,
    // PROFILE_STAT_NOCLICK_V1: 传 false 则整个格子不可点击（如粉丝/关注）
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    Column(
        if (enabled) mod.clickable { onClick() } else mod,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$n", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}