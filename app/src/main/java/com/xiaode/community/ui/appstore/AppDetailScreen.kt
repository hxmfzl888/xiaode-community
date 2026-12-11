package com.xiaode.community.ui.appstore

import com.xiaode.community.ui.common.wpCardBg
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import kotlinx.coroutines.launch

/** 应用详情页 —— 简约白底 / 主色 #8b5cf6 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailScreen(nav: NavController, appId: Int) {
    val api = Repo.api
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    val myId = remember {
        XiaodeApp.store.currentUserJson?.let { com.xiaode.community.ui.square.extractId(it) } ?: 0
    }

    var app by remember { mutableStateOf<AppOut?>(null) }
    var comments by remember { mutableStateOf<List<AppCommentOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var ratingInfo by remember { mutableStateOf<RatingOut?>(null) }
    var similar by remember { mutableStateOf<List<SimilarApp>>(emptyList()) }
    var bookmarked by remember { mutableStateOf(false) }
    var likeMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var likedMap by remember { mutableStateOf<Map<Int, Boolean>>(emptyMap()) }

    // DL_DIALOG_V339: 下载后「前往下载管理」弹窗状态
    var showDlDialog by remember { mutableStateOf(false) }
    var dlDialogName by remember { mutableStateOf("") }
    // DL_CHOOSE_V339: 下载方式选择弹窗
    var showDlChoose by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }
    var cmtDlgOpen by remember { mutableStateOf(false) }
    var myRating by remember { mutableIntStateOf(0) }

    var shotViewer by remember { mutableStateOf<List<String>>(emptyList()) }
    var shotIndex by remember { mutableIntStateOf(0) }
    var reportOpen by remember { mutableStateOf(false) }
    var reportCommentId by remember { mutableIntStateOf(0) }
    var tipOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var dlConfirm by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadedOnce by remember { mutableStateOf(false) }

    suspend fun reload() {
        when (val r = safeCall { api.appDetail(appId) }) {
            is ApiResult.Ok -> app = r.data
            is ApiResult.Err -> snackbar.showSnackbar(r.message)
        }
        safeCall { api.appComments(appId) }.let { if (it is ApiResult.Ok) comments = it.data }
        safeCall { api.appRating(appId) }.let { if (it is ApiResult.Ok) ratingInfo = it.data }
        safeCall { api.appSimilar(appId) }.let { if (it is ApiResult.Ok) similar = it.data }
        safeCall { api.bookmarkStatus("app", appId) }.let {
            if (it is ApiResult.Ok) bookmarked = it.data.bookmarked
        }
        loading = false
    }

    LaunchedEffect(appId) { reload() }
    LaunchedEffect(comments.size) {
        if (comments.isNotEmpty()) {
            val ids = comments.joinToString(",") { it.id.toString() }
            safeCall { api.commentLikes("app", ids) }.let {
                if (it is ApiResult.Ok) likeMap = it.data
            }
        }
    }

    // 下载链接
    val downloadUrl = remember(app) {
        val a = app ?: return@remember ""
        val u = when {
            a.uploadType == "direct" && a.apkUrl.isNotBlank() -> ApiClient.absUrl(a.apkUrl)
            a.extLink.isNotBlank() -> a.extLink
            else -> ""
        }
        u
    }
    val linkInvalid = downloadUrl.isBlank()

    // ===== 下载动作（防抖）=====
    fun doDownload() {
        if (downloading) return
        if (linkInvalid) {
            scope.launch { snackbar.showSnackbar("下载链接已失效") }
            return
        }
        downloading = true
        scope.launch {
            val a = app
            if (a != null && a.isPaid) {
                when (val pr = safeCall { api.purchaseApp(a.id) }) {
                    is ApiResult.Ok -> if (pr.data.message == "insufficient") {
                        snackbar.showSnackbar("金币不足，请先充值")
                        downloading = false
                        return@launch
                    }
                    is ApiResult.Err -> {
                        snackbar.showSnackbar(pr.message)
                        downloading = false
                        return@launch
                    }
                }
            }
            safeCall { api.recordDownload(appId) }
            safeCall { api.recordDownload(appId) }
            downloading = false
            // DL_CHOOSE_V339: 不再直接下载，先让用户选「本地下载」还是「浏览器下载」
            showDlChoose = true
        }
    }

    // ---- 本地下载：App 内下载，有进度、可暂停续传，但要求直链 ----
    fun doDownloadLocal() {
        val a = app
        val fname = (a?.name?.ifBlank { "app" } ?: "app") + "_" +
                (a?.version?.ifBlank { "1.0" } ?: "1.0") + ".apk"
        try {
            com.xiaode.community.data.DownloadCore.start(
                ctx = ctx,
                url = downloadUrl,
                fileName = fname,
                title = a?.name?.ifBlank { "应用" } ?: "应用",
                kind = "apk",
            )
            downloadedOnce = true
            dlDialogName = fname
            showDlDialog = true
        } catch (e: Exception) {
            scope.launch { snackbar.showSnackbar("下载失败：" + (e.message ?: "未知错误")) }
        }
        // reload() 是 suspend 函数，必须放进协程
        scope.launch { reload() }
    }

    // ---- 浏览器下载：交给系统浏览器，适合网盘等非直链 ----
    fun doDownloadBrowser() {
        try {
            val i = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(downloadUrl)
            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(android.content.Intent.createChooser(i, "选择浏览器"))
        } catch (e: Exception) {
            scope.launch { snackbar.showSnackbar("没有可用的浏览器") }
        }
    }

    // DL_CHOOSE_V339: 下载方式选择
    if (showDlChoose) {
        com.xiaode.community.ui.common.DlChooseDialog(
            fileName = (app?.name ?: "文件") + "_" +
                    (app?.version?.ifBlank { "1.0" } ?: "1.0") + ".apk",
            url = downloadUrl,
            onDismiss = { showDlChoose = false },
            onLocal = { doDownloadLocal() },
            onBrowser = { doDownloadBrowser() },
        )
    }
    // DL_DIALOG_V339: 下载后弹「前往下载管理」
    if (showDlDialog) {
        com.xiaode.community.ui.common.DlStartDialog(
            fileName = dlDialogName,
            onDismiss = { showDlDialog = false },
            onGoManager = {
                showDlDialog = false
                nav.navigate("downloads")
            },
        )
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Color.White,
        topBar = {
            // 1. 顶部导航栏 56dp
            Surface(color = Color.White, shadowElevation = 0.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(56.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            Icons.Filled.ArrowBackIosNew, "返回",
                            tint = DetailDS.TextMain,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Text(
                        app?.name ?: "应用详情",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = DetailDS.TextMain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        val a = app ?: return@IconButton
                        shareToWeb(
                            ctx, a.name, isFile = false,
                            extra = if (a.version.isNotBlank()) "v" + a.version else "",
                        )
                    }) {
                        Icon(
                            Icons.Filled.Share, "分享",
                            tint = DetailDS.TextMain,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                Icons.Filled.MoreVert, "更多",
                                tint = DetailDS.TextMain,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            if (bookmarked) Icons.Filled.Bookmark
                                            else Icons.Filled.BookmarkBorder,
                                            null,
                                            tint = if (bookmarked) DetailDS.Primary else DetailDS.TextSub,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(9.dp))
                                        Text(
                                            if (bookmarked) "取消收藏" else "收藏",
                                            fontSize = 14.sp,
                                        )
                                    }
                                },
                                onClick = {
                                    menuOpen = false
                                    scope.launch {
                                        when (val r = safeCall {
                                            api.toggleBookmark(BookmarkIn("app", appId))
                                        }) {
                                            is ApiResult.Ok -> {
                                                bookmarked = r.data.bookmarked
                                                snackbar.showSnackbar(r.data.msg)
                                            }
                                            is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                        }
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.Flag, null,
                                            tint = DetailDS.Danger,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(9.dp))
                                        Text("举报", fontSize = 14.sp, color = DetailDS.Danger)
                                    }
                                },
                                onClick = {
                                    menuOpen = false
                                    reportCommentId = 0
                                    reportOpen = true
                                },
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (app != null) {
                // 6. 底部按钮区
                Surface(color = Color.White, shadowElevation = 10.dp) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 主下载按钮
                        Button(
                            onClick = { if (!linkInvalid) dlConfirm = true },
                            enabled = !linkInvalid && !downloading,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DetailDS.Primary,
                                contentColor = Color.White,
                                disabledContainerColor = Color(0xFFE5E7EB),
                                disabledContentColor = Color(0xFF9CA3AF),
                            ),
                        ) {
                            Icon(
                                if (downloadedOnce) Icons.Filled.Refresh else Icons.Filled.Download,
                                null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    linkInvalid -> "链接已失效"
                                    downloading -> "处理中…"
                                    downloadedOnce -> "重新下载"
                                    else -> "下载应用(${app!!.downloadCount})"
                                },
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        // 打赏按钮
                        OutlinedButton(
                            onClick = { tipOpen = true },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, DetailDS.Primary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DetailDS.Primary),
                        ) {
                            Icon(Icons.Filled.Star, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("打赏", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        },
    ) { pad ->
        if (loading) {
            Box(Modifier.padding(pad).fillMaxSize().background(wpCardBg())) { DetailSkeleton() }
            return@Scaffold
        }
        val a = app ?: run {
            Box(Modifier.padding(pad).fillMaxSize()) { EmptyBox("应用不存在") }
            return@Scaffold
        }

        LazyColumn(
            Modifier.padding(pad).fillMaxSize().background(wpCardBg()),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
        ) {
            // ===== 2. 头部信息区 =====
            item {
                DetailContainer {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier
                                .size(88.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(DetailDS.BgGray),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (a.icon.isBlank()) {
                                Text(
                                    a.name.take(1),
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DetailDS.Primary,
                                )
                            } else {
                                AsyncImage(
                                    model = ApiClient.absUrl(a.icon),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(88.dp).clip(RoundedCornerShape(16.dp)),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                a.name,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = DetailDS.TextMain,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            val line1 = buildList {
                                if (a.version.isNotBlank()) add("版本 ${a.version}")
                                if (a.category.isNotBlank()) add(a.category)
                            }.joinToString(" · ")
                            if (line1.isNotBlank()) {
                                Text(
                                    line1, fontSize = 13.sp, color = DetailDS.TextSub,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (a.uploaderName.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "开发者 ${a.uploaderName}",
                                    fontSize = 13.sp, color = DetailDS.TextSub,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "更新 ${a.createdAt.take(10)}"
                                        + if (a.apkSize > 0) "  ·  ${fmtSize(a.apkSize)}" else "",
                                fontSize = 13.sp, color = DetailDS.TextSub,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "${a.viewCount} 次浏览 · ${a.downloadCount} 次下载",
                                fontSize = 13.sp, color = DetailDS.TextSub,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    // 风险提示条
                    RiskNotice(
                        if (a.uploadType == "direct")
                            "该应用由社区用户上传，点击将跳转浏览器下载安装包，请自行甄别风险。"
                        else
                            "该应用为外部链接，点击将跳转浏览器打开第三方页面，请自行甄别风险。"
                    )
                }
            }

            // ===== 3. 截图轮播 =====
            if (a.screenshots.isNotEmpty()) {
                item {
                    DetailGap()
                    DetailContainer {
                        ShotCarousel(a.screenshots) { idx ->
                            shotIndex = idx
                            shotViewer = a.screenshots
                        }
                    }
                }
            }

            // ===== 4. 应用介绍 + 更新日志 =====
            if (a.description.isNotBlank() || a.summary.isNotBlank()) {
                item {
                    DetailGap()
                    DetailContainer {
                        DetailTitle("应用介绍")
                        Spacer(Modifier.height(10.dp))
                        ExpandableText(a.description.ifBlank { a.summary })
                    }
                }
            }
            if (a.summary.isNotBlank() && a.description.isNotBlank()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    DetailContainer {
                        DetailTitle("更新日志")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            a.summary,
                            fontSize = 13.sp,
                            lineHeight = 21.sp,
                            color = DetailDS.TextSub,
                        )
                    }
                }
            }

            // ===== 5. 评分评价区 =====
            item {
                DetailGap()
                DetailContainer {
                    DetailTitle("评分与评价")
                    Spacer(Modifier.height(4.dp))
                    RatingSummary(
                        avg = ratingInfo?.avg ?: 0.0,
                        count = ratingInfo?.count ?: 0,
                        dist = ratingInfo?.dist?.map { it.star to it.count }
                            ?: listOf(5 to 0, 4 to 0, 3 to 0, 2 to 0, 1 to 0),
                    )
                }
            }
            // 发表评价卡片
            item {
                Spacer(Modifier.height(14.dp))
                DetailContainer {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFFAFAFB))
                            .padding(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "给它打个分",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DetailDS.TextMain,
                            )
                            Spacer(Modifier.width(10.dp))
                            StarRow(myRating, size = 22, enabled = true) { myRating = it }
                        }
                        Spacer(Modifier.height(11.dp))
                        // APP_CMT_DLG: 点击唤起独立评论弹窗
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF7F8FA))
                                .border(0.6.dp, DetailDS.Divider, RoundedCornerShape(12.dp))
                                .clickable { cmtDlgOpen = true }
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                        ) {
                            Text(
                                if (commentText.isBlank()) "说说你的使用体验…"
                                else commentText,
                                fontSize = 13.5.sp,
                                color = if (commentText.isBlank()) Color(0xFFB0B5C0)
                                else DetailDS.TextMain,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(11.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (myRating == 0) "请先选择星级" else "已选 $myRating 星",
                                fontSize = 11.5.sp,
                                color = if (myRating == 0) DetailDS.Danger else DetailDS.TextSub,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (myRating == 0) {
                                        scope.launch { snackbar.showSnackbar("请先选择星级再提交") }
                                        return@Button
                                    }
                                    if (commentText.isBlank()) {
                                        scope.launch { snackbar.showSnackbar("请输入评价内容") }
                                        return@Button
                                    }
                                    val txt = commentText.trim()
                                    val rt = myRating
                                    scope.launch {
                                        when (val r = safeCall { api.addAppComment(appId, AppCommentIn(txt, rt)) }) {
                                            is ApiResult.Ok -> {
                                                commentText = ""
                                                myRating = 0
                                                snackbar.showSnackbar("评价已发布")
                                                reload()
                                            }
                                            is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                        }
                                    }
                                },
                                modifier = Modifier.height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (myRating > 0) DetailDS.Primary
                                    else Color(0xFFE5E7EB),
                                    contentColor = if (myRating > 0) Color.White
                                    else Color(0xFF9CA3AF),
                                ),
                            ) {
                                Text("发布评价", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // 评价列表
            if (comments.isEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    DetailContainer {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(DetailDS.BgGray),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.RateReview, null,
                                    tint = Color(0xFFC7CBD3),
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "还没有评价，快来抢沙发",
                                fontSize = 12.5.sp,
                                color = DetailDS.TextSub,
                            )
                        }
                    }
                }
            } else {
                item {
                    Spacer(Modifier.height(16.dp))
                    DetailContainer {
                        Text(
                            "全部评价 (${comments.size})",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DetailDS.TextMain,
                        )
                    }
                }
                items(comments.size) { idx ->
                    val c = comments[idx]
                    Spacer(Modifier.height(2.dp))
                    DetailContainer {
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = ApiClient.absUrl(c.avatar),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(DetailDS.BgGray),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        c.nickname.ifBlank { "用户" },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = DetailDS.TextMain,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StarRow(c.rating, size = 11, enabled = false)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            c.createdAt.take(10),
                                            fontSize = 11.sp,
                                            color = DetailDS.TextSub,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                c.content,
                                fontSize = 14.sp,
                                lineHeight = 22.sp,
                                color = DetailDS.TextMain,
                            )
                            Spacer(Modifier.height(8.dp))
                            // 右下角：点赞 / 举报 / 删除
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val lk = likedMap[c.id] == true
                                val cnt = likeMap[c.id.toString()] ?: 0
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            scope.launch {
                                                when (val r = safeCall {
                                                    api.toggleCommentLike(LikeIn("app", c.id))
                                                }) {
                                                    is ApiResult.Ok -> {
                                                        likedMap = likedMap + (c.id to r.data.liked)
                                                        likeMap = likeMap + (c.id.toString() to r.data.count)
                                                    }
                                                    is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                                }
                                            }
                                        }
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (lk) Icons.Filled.ThumbUp else Icons.Filled.ThumbUpOffAlt,
                                        null,
                                        tint = if (lk) DetailDS.Primary else DetailDS.TextSub,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        if (cnt > 0) "$cnt" else "赞",
                                        fontSize = 11.5.sp,
                                        color = if (lk) DetailDS.Primary else DetailDS.TextSub,
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "举报",
                                    fontSize = 11.5.sp,
                                    color = DetailDS.TextSub,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            reportCommentId = c.id
                                            reportOpen = true
                                        }
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                                if (c.userId == myId) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "删除",
                                        fontSize = 11.5.sp,
                                        color = DetailDS.Danger,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                scope.launch {
                                                    val r = safeCall { api.deleteAppComment(c.id) }
                                                    if (r is ApiResult.Err) {
                                                        snackbar.showSnackbar(r.message)
                                                    } else {
                                                        snackbar.showSnackbar("已删除")
                                                        reload()
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = DetailDS.Divider,
                            )
                        }
                    }
                }
            }

            // ===== 7. 同类应用推荐 =====
            if (similar.isNotEmpty()) {
                item {
                    DetailGap(24)
                    DetailContainer {
                        DetailTitle("同类应用")
                        Spacer(Modifier.height(12.dp))
                        SimilarRow(similar) { id -> nav.navigate("app_detail/$id") }
                    }
                }
            }
        }
    }

    // 截图查看
    // APP_CMT_DLG: 独立评论弹窗（打分 + 内容）
    if (cmtDlgOpen) {
        CommentDialog(
            title = "评价",
            placeholder = "说说你的使用体验…",
            initialText = commentText,
            onDismiss = { cmtDlgOpen = false },
            onSend = { text, _ ->
                if (myRating == 0) {
                    scope.launch { snackbar.showSnackbar("请先在页面上选择星级") }
                } else {
                    cmtDlgOpen = false
                    val txt = text.trim()
                    val rt = myRating
                    scope.launch {
                        when (val r = safeCall { api.addAppComment(appId, AppCommentIn(txt, rt)) }) {
                            is ApiResult.Ok -> {
                                commentText = ""
                                myRating = 0
                                snackbar.showSnackbar("评价已发布")
                                reload()
                            }
                            is ApiResult.Err -> snackbar.showSnackbar(r.message)
                        }
                    }
                }
            },
        )
    }
    if (shotViewer.isNotEmpty()) {
        ImageViewerDialog(shotViewer, shotIndex, { shotViewer = emptyList() }, allowDownload = true)
    }

    // 下载确认弹窗
    if (dlConfirm) {
        DownloadConfirmDialog(
            appName = app?.name ?: "该应用",
            urlText = downloadUrl,
            onCancel = { dlConfirm = false },
            onConfirm = {
                dlConfirm = false
                doDownload()
            },
            onCopy = {
                dlConfirm = false
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("url", downloadUrl))
                scope.launch { snackbar.showSnackbar("下载链接已复制") }
            },
            // YUNX_HINT_V1: 点「前往」→ 先复制下载链接 → 再跳云析
            onYunX = {
                dlConfirm = false
                if (downloadUrl.isNotBlank()) {
                    com.xiaode.community.ui.common.YunXJump.copyUrl(ctx, downloadUrl)
                }
                val r = com.xiaode.community.ui.common.YunXJump.smartOpen(ctx)
                if (r == "launched") {
                    scope.launch { snackbar.showSnackbar("已打开云析，可直接粘贴解析") }
                }
            },
        )
    }

    // 打赏弹窗
    if (tipOpen) {
        var amount by remember { mutableStateOf("10") }
        AlertDialog(
            onDismissRequest = { tipOpen = false },
            shape = RoundedCornerShape(16.dp),
            title = { Text("打赏应用", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column {
                    Text(
                        "感谢支持开发者，选择打赏金币数：",
                        fontSize = 12.5.sp,
                        color = DetailDS.TextSub,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 50, 100, 500).forEach { v ->
                            val sel = amount == v.toString()
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (sel) DetailDS.Primary else DetailDS.BgGray)
                                    .clickable { amount = v.toString() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    v.toString(),
                                    fontSize = 12.5.sp,
                                    color = if (sel) Color.White else DetailDS.TextSub,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() } },
                        label = { Text("金币数", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        tipOpen = false
                        val amt = amount.toIntOrNull() ?: 0
                        if (amt <= 0) return@Button
                        scope.launch {
                            when (val r = safeCall { api.tipApp(appId, AppTipIn(amt)) }) {
                                is ApiResult.Ok -> snackbar.showSnackbar("打赏成功，感谢支持！")
                                is ApiResult.Err -> snackbar.showSnackbar(r.message)
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DetailDS.Primary),
                ) { Text("确认打赏") }
            },
            dismissButton = {
                TextButton(onClick = { tipOpen = false }) {
                    Text("取消", color = DetailDS.TextSub)
                }
            },
        )
    }

    // 举报弹窗（详情页专用分类）
    if (reportOpen) {
        DetailReportDialog(
            onDismiss = { reportOpen = false },
            onSubmit = { reason, detail ->
                reportOpen = false
                val cid = reportCommentId
                scope.launch {
                    val target = if (cid > 0) "comment" else "app"
                    val tid = if (cid > 0) cid else appId
                    when (val r = safeCall { api.report(ReportIn(target, tid, reason, detail)) }) {
                        is ApiResult.Ok -> snackbar.showSnackbar("举报已提交，我们会尽快处理")
                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                    }
                }
            },
        )
    }
}

/** 详情页举报弹窗：恶意软件 / 违规内容 / 侵权 / 诈骗外链 */
@Composable
fun DetailReportDialog(
    onDismiss: () -> Unit,
    onSubmit: (reason: String, detail: String) -> Unit,
) {
    var selected by remember { mutableIntStateOf(-1) }
    var detail by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White,
        title = {
            Text("举报", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DetailDS.TextMain)
        },
        text = {
            Column {
                Text("请选择举报类型", fontSize = 12.5.sp, color = DetailDS.TextSub)
                Spacer(Modifier.height(10.dp))
                DETAIL_REPORT_REASONS.forEachIndexed { i, r ->
                    val sel = selected == i
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) DetailDS.PrimaryLight else DetailDS.BgGray)
                            .clickable { selected = i }
                            .padding(horizontal = 11.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (sel) Icons.Filled.RadioButtonChecked
                            else Icons.Filled.RadioButtonUnchecked,
                            null,
                            tint = if (sel) DetailDS.Primary else Color(0xFFC7CBD3),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            r, fontSize = 13.5.sp,
                            color = if (sel) DetailDS.Primary else DetailDS.TextMain,
                            fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal,
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                }
                Spacer(Modifier.height(3.dp))
                OutlinedTextField(
                    value = detail,
                    onValueChange = { if (it.length <= 200) detail = it },
                    placeholder = { Text("补充说明（选填）", fontSize = 12.5.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selected < 0) return@Button
                    onSubmit(DETAIL_REPORT_REASONS[selected], detail.trim())
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selected >= 0) DetailDS.Danger
                    else Color(0xFFE5E7EB),
                    contentColor = if (selected >= 0) Color.White else Color(0xFF9CA3AF),
                ),
            ) { Text("提交举报") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = DetailDS.TextSub) }
        },
    )
}

/** 文件大小格式化 */
internal fun fmtSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1024 -> String.format("%.2f GB", mb / 1024)
        mb >= 1 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb)
    }
}
