package com.xiaode.community.ui.square

import com.xiaode.community.ui.common.wpCardBg
import com.xiaode.community.ui.common.QfToast
import com.xiaode.community.data.CmtImg
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import com.xiaode.community.ui.common.PollCard  // POLL_UI_V1
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody

private val DPRI = Color(0xFF3CC9A4)
private val DSOFT = Color(0xFFF0FBF7)
private val DT1 = Color(0xFF111827)
private val DT2 = Color(0xFF6B7280)
private val DT3 = Color(0xFF9CA3AF)
private val DDIV = Color(0xFFF3F4F6)
private val DBG = Color(0xFFF7F8FA)
private val DLINK = Color(0xFF3B82F6)

/**
 * CMT_TREE_V2: 帖子详情页
 * 评论区改为「两级树」：
 *   顶层评论  + 它下面的子回复（可折叠）
 *   回复内容开头带 @被回复人，点击可滚动定位
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(nav: NavController, momentId: Int) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    val listState = rememberLazyListState()

    var m by remember { mutableStateOf<MomentOut?>(null) }
    var loading by remember { mutableStateOf(true) }
    var liked by remember { mutableStateOf(false) }
    var likeCount by remember { mutableIntStateOf(0) }
    var faved by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<List<String>>(emptyList()) }
    var viewerIdx by remember { mutableIntStateOf(0) }
    var reportOpen by remember { mutableStateOf(false) }
    // COMMENT_REPORT_V1: 评论举报
    var cmtReportId by remember { mutableStateOf<Int?>(null) }
    var revealLong by remember { mutableStateOf<Set<Int>>(emptySet()) }

    // 子评论展开状态（顶层评论id集合）
    var expanded by remember { mutableStateOf<Set<Int>>(emptySet()) }

    // 评论弹窗
    var dlgOpen by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<CommentOut?>(null) }
    var pickedImgs by remember { mutableStateOf<List<Uri>>(emptyList()) }

    // 点击 @ 后高亮的评论 id
    var highlightId by remember { mutableStateOf<Int?>(null) }
    // POLL_UI_V1: 投票
    var poll by remember { mutableStateOf<com.xiaode.community.data.PollOut?>(null) }

    val myId: Int = remember {
        XiaodeApp.store.currentUserJson?.let { extractId(it) } ?: 0
    }

    suspend fun load() {
        when (val r = safeCall { Repo.api.momentDetail(momentId) }) {
            is ApiResult.Ok -> {
                m = r.data
                liked = r.data.liked
                likeCount = r.data.likeCount
                faved = r.data.favorited
            }
            is ApiResult.Err -> snackbar.showSnackbar(r.message)
        }
        loading = false
            // POLL_UI_V1: 一并加载投票
        (safeCall { Repo.api.pollByMoment(momentId) }).let {
            if (it is ApiResult.Ok) poll = it.data
        }
    }
    LaunchedEffect(momentId) {
        load()
        // READ_REPORT_V1: 打开即视为看过，后台静默上报
        // 后端记入 moment_reads，之后推荐不再推这条
        // 失败不影响页面，静默忽略
        try {
            Repo.api.reportMomentRead(momentId.toString())
        } catch (_: Exception) {
        }
    }

    val imgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        if (uris.isNotEmpty()) pickedImgs = (pickedImgs + uris).take(9)
    }

    fun doLike() {
        scope.launch {
            when (val r = safeCall { Repo.api.likeMoment(momentId) }) {
                is ApiResult.Ok -> {
                    liked = r.data.liked; likeCount = r.data.likeCount
                    if (liked) QfToast.ok("点赞成功") else QfToast.ok("已取消点赞")
                }
                is ApiResult.Err -> QfToast.fail("点赞失败", r.message)
            }
        }
    }

    fun doFav() {
        scope.launch {
            val r = if (faved) safeCall { Repo.api.unfavoriteMoment(momentId) }
            else safeCall { Repo.api.favoriteMoment(momentId) }
            if (r is ApiResult.Ok) {
                faved = r.data.favorited
                snackbar.showSnackbar(if (faved) "已收藏" else "已取消收藏")
            } else if (r is ApiResult.Err) snackbar.showSnackbar(r.message)
        }
    }

    // 发布评论/回复
    fun doSend(text: String, images: List<Uri>) {
        // CMT_IMG_V2: 纯图片评论也允许
        if (sending || (text.isBlank() && images.isEmpty())) return
        sending = true
        scope.launch {
            // 先上传图片
            val urls = mutableListOf<String>()
            for (u in images) {
                try {
                    val f = uriToFile(ctx, u) ?: continue
                    val part = MultipartBody.Part.createFormData(
                        "file", f.name, f.asRequestBody("image/*".toMediaTypeOrNull())
                    )
                    when (val ur = safeCall { Repo.api.uploadImage(part) }) {
                        is ApiResult.Ok -> urls.add(ur.data.url)
                        is ApiResult.Err -> {}
                    }
                } catch (_: Exception) {}
            }
            // CMT_IMG_V2: 图片走独立字段，content 只放文字
            val body = text.trim()

            val rt = replyTarget
            // CMT_IMG_V2: images 走独立字段
            val cIn = if (rt == null) {
                // 普通顶层评论
                CommentCreateIn(content = body, images = urls)
            } else {
                // 回复：parentId 指向顶层评论，replyToId 指向被回复的那条
                CommentCreateIn(
                    content = body,
                    parentId = rt.parentId ?: rt.id,
                    replyToId = rt.id,
                    images = urls,
                )
            }
            when (val r = safeCall { Repo.api.createComment(momentId, cIn) }) {
                is ApiResult.Ok -> {
                    // 回复成功后，自动展开该顶层评论的子回复
                    val rootId = rt?.let { it.parentId ?: it.id }
                    if (rootId != null) expanded = expanded + rootId
                    dlgOpen = false
                    replyTarget = null
                    pickedImgs = emptyList()
                    load()
                    QfToast.ok(if (rt != null) "回复成功" else "评论成功")
                }
                is ApiResult.Err -> QfToast.fail(if (rt != null) "回复失败" else "评论失败", r.message)
            }
            sending = false
        }
    }

    val comments: List<CommentOut> = m?.comments ?: emptyList()

    Scaffold(
        containerColor = wpCardBg(),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(
                Modifier.fillMaxWidth().background(wpCardBg())
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(56.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(Icons.Filled.ArrowBackIosNew, "返回", tint = DT1, modifier = Modifier.size(19.dp))
                }
                Text(
                    (m?.nickname?.ifBlank { m?.username ?: "" } ?: "") + " 的帖子",
                    fontSize = 16.sp, fontWeight = FontWeight.Medium, color = DT1,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { doFav() }) {
                    Icon(
                        if (faved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        "收藏", tint = if (faved) DPRI else DT2, modifier = Modifier.size(21.dp),
                    )
                }
                IconButton(onClick = { reportOpen = true }) {
                    Icon(Icons.Filled.MoreVert, "更多", tint = DT2, modifier = Modifier.size(21.dp))
                }
            }
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().background(wpCardBg()).navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 点击唤起独立评论弹窗
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp))
                        .background(DBG)
                        .clickable {
                            replyTarget = null
                            pickedImgs = emptyList()
                            dlgOpen = true
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text("说说你的想法", fontSize = 13.5.sp, color = DT3)
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(DSOFT)
                        .clickable {
                            replyTarget = null
                            pickedImgs = emptyList()
                            dlgOpen = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.ChatBubbleOutline, null, tint = DPRI, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(DSOFT).clickable { doLike() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        null, tint = if (liked) Color(0xFFEF4444) else DPRI, modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(DSOFT).clickable {
                        shareToWeb(ctx, m?.title?.ifBlank { m?.content?.take(20) ?: "帖子" } ?: "帖子", false)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Share, null, tint = DPRI, modifier = Modifier.size(17.dp))
                }
            }
        },
    ) { pad ->        if (loading) {
            Box(Modifier.padding(pad).fillMaxSize()) { LoadingBox() }
            return@Scaffold
        }
        val mm = m
        if (mm == null) {
            Box(Modifier.padding(pad).fillMaxSize()) { EmptyBox("帖子不存在") }
            return@Scaffold
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.padding(pad).fillMaxSize().background(wpCardBg()),
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
        ) {
            // ═══ 帖子主体 ═══
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // FRAME_APP_V2: 详情页作者头像 + 框
                        QfFrameAvatar(
                            avatarUrl = mm.avatar,
                            frameUrl = mm.frameImage,
                            size = 42.dp,
                            ringWidth = 1.5.dp,
                            onClick = { nav.navigate("user/" + mm.userId) },
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    mm.nickname.ifBlank { mm.username },
                                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DT1,
                                )
                                Spacer(Modifier.width(6.dp))
                                MedalRow(
                                    roleTag = mm.roleTag ?: "",
                                    isVip = mm.isVip,
                                    medals = mm.medals ?: emptyList(),
                                    honor = mm.honor ?: "",
                                    size = 14.dp,
                                    gap = 2.dp,
                                )
                                // IP_REGION_V1: 归属地（头像昵称这一行最右侧）
                                Spacer(Modifier.width(6.dp))
                                IpRegionChip(mm.ipRegion, fontSize = 10.sp)
                            }
                            Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(timeAgo(mm.createdAt), fontSize = 11.sp, color = DT3)
                                if (mm.channelName.isNotBlank()) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        Modifier.clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFE8F7F1))
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text(mm.channelName, fontSize = 9.5.sp, color = Color(0xFF34C759))
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(mm.viewCount.toString() + " 次浏览", fontSize = 11.sp, color = DT3)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (mm.title.isNotBlank()) {
                        // TAG_TITLE_FIX_V1: 标题不够醒目
                        //   宋体小字号加粗效果弱，故提到 20sp + Bold + 更宽行高
                        //   颜色用最深的主文字，与 15sp 正文形成明确层级
                        RichTextText(
                            raw = mm.title, color = DT1, fontSize = 20.sp, lineHeight = 29.sp, bold = true,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    if (mm.codeFileUrl.isNotBlank()) {
                        // CODE_FILE_CARD_V1: 代码文件卡片（预览 / 看代码 / 下载）
                        CodeFileCard(
                            nav = nav,
                            url = mm.codeFileUrl,
                            name = mm.codeFileName.ifBlank { "code.txt" },
                            size = mm.codeFileSize,
                            lang = mm.lang,
                            code = mm.content,
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    if (mm.content.isNotBlank()) {
                        // RICH_LINK_V1: 正文改用可识别 #标签# / 网址的富文本，
                        // 并支持长按选择部分文字复制
                        SelectableRichText(
                            text = mm.content,
                            color = Color(0xFF374151),
                            fontSize = 15,
                            lineHeight = 25,
                            onClickTag = { tag ->
                                nav.navigate("search?tag=" + android.net.Uri.encode(tag))
                            },
                            onClickUrl = { url ->
                                val u = if (url.startsWith("http")) url else "https://" + url
                                nav.navigate("webview?url=" + android.net.Uri.encode(u))
                            },
                        )
                    }
                    val tags = mm.tags ?: emptyList()
                    if (tags.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            tags.take(4).forEach { t ->
                                Box(
                                    Modifier.clip(RoundedCornerShape(4.dp)).background(DSOFT)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) { Text("#" + t, fontSize = 10.5.sp, color = DPRI) }
                            }
                        }
                    }
                    if (mm.images.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(mm.images) { i, img ->
                                AsyncImage(
                                    model = ApiClient.absUrl(img),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(140.dp).clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFF3F4F6))
                                        .clickable { viewerIdx = i; viewer = mm.images },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp)).clickable { doLike() }
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                null, tint = if (liked) Color(0xFFEF4444) else DT3,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (likeCount > 0) likeCount.toString() else "点赞",
                                fontSize = 12.5.sp, color = if (liked) Color(0xFFEF4444) else DT3,
                            )
                        }
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp)).clickable { doFav() }
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (faved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                null, tint = if (faved) DPRI else DT3, modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (faved) "已收藏" else "收藏",
                                fontSize = 12.5.sp, color = if (faved) DPRI else DT3,
                            )
                        }
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                shareToWeb(ctx, mm.title.ifBlank { mm.content.take(20) }, false)
                            }.padding(horizontal = 4.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Share, null, tint = DT3, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("分享", fontSize = 12.5.sp, color = DT3)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(DDIV))
                }
            }
            // POLL_UI_V1: 投票卡片
            poll?.let { pv ->
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        PollCard(
                            poll = pv,
                            onVote = { optId ->
                                scope.launch {
                                    val r = safeCall { Repo.api.votePoll(pv.id, com.xiaode.community.data.PollVoteIn(optId)) }
                                    when (r) {
                                        is ApiResult.Ok -> {
                                            poll = r.data
                                            snackbar.showSnackbar("投票成功")
                                        }
                                        is ApiResult.Err -> {
                                            snackbar.showSnackbar(r.message)
                                            // POLL_UI_V1: 重新拉取投票状态
                                            (safeCall { Repo.api.pollByMoment(momentId) }).let { rr -> if (rr is ApiResult.Ok) poll = rr.data }
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
            // ═══ 评论区标题 ═══
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "评论 " + (mm.commentCount.takeIf { it > 0 } ?: comments.size),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DT1,
                    )
                    Spacer(Modifier.weight(1f))
                    if (comments.isNotEmpty()) {
                        val allExpanded = comments.all { it.replies.isEmpty() || it.id in expanded }
                        if (comments.any { it.replies.isNotEmpty() }) {
                            Text(
                                if (allExpanded) "全部收起" else "展开全部",
                                fontSize = 12.sp, color = DPRI,
                                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        expanded = if (allExpanded) emptySet()
                                        else comments.filter { it.replies.isNotEmpty() }.map { it.id }.toSet()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }

            // ═══ 评论为空 ═══
            if (comments.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Filled.ChatBubbleOutline, null,
                            tint = Color(0xFFD1D5DB), modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("还没有评论，快来抢沙发", fontSize = 12.5.sp, color = DT3)
                    }
                }
            } else {
                itemsIndexed(comments) { _, c ->
                    val isExpand = c.id in expanded
                    val hasReplies = c.replies.isNotEmpty()

                    // 顶层评论
                    CommentRowBlock(
                        c = c,
                        isOwner = c.userId == mm.userId,
                        isChild = false,
                        isHighlight = highlightId == c.id,
                        expandedLong = c.id in revealLong,
                        myId = myId,
                        onUser = { nav.navigate("user/" + c.userId) },
                        onAtClick = { name -> jumpToComment(name, comments) { idx ->
                            highlightId = idx
                            scope.launch {
                                // +2：帖子主体占 1，评论标题占 1
                                listState.animateScrollToItem(idx + 2)
                            }
                        } },
                        onLike = {
                            scope.launch {
                                when (val r = safeCall { Repo.api.likeComment(c.id) }) {
                                    is ApiResult.Ok -> {
                                        load()
                                        if (r.data.liked) QfToast.ok("点赞成功") else QfToast.ok("已取消点赞")
                                    }
                                    is ApiResult.Err -> QfToast.fail("点赞失败", r.message)
                                }
                            }
                        },
                        onReply = {
                            replyTarget = c
                            pickedImgs = emptyList()
                            dlgOpen = true
                        },
                        onToggleLong = {
                            revealLong = if (c.id in revealLong) revealLong - c.id else revealLong + c.id
                        },
                        onImageClick = { u, all ->
                            viewerIdx = u
                            viewer = all
                        },
                        onDelete = {
                            scope.launch {
                                val r = safeCall { Repo.api.deleteComment(c.id) }
                                if (r is ApiResult.Err) snackbar.showSnackbar(r.message) else load()
                            }
                        },
                        onReport = { cmtReportId = c.id },   // COMMENT_REPORT_V1
                    )

                    // 子回复（折叠时隐藏）
                    if (hasReplies && isExpand) {
                        c.replies.forEach { rc ->
                            CommentRowBlock(
                                c = rc,
                                isOwner = rc.userId == mm.userId,
                                isChild = true,
                                isHighlight = highlightId == rc.id,
                                expandedLong = rc.id in revealLong,
                                myId = myId,
                                onUser = { nav.navigate("user/" + rc.userId) },
                                onAtClick = { name ->
                                    jumpToComment(name, comments) { idx ->
                                        highlightId = idx
                                        scope.launch { listState.animateScrollToItem(idx + 2) }
                                    }
                                },
                                onLike = {
                                    scope.launch {
                                        when (val r = safeCall { Repo.api.likeComment(rc.id) }) {
                                            is ApiResult.Ok -> {
                                                load()
                                                if (r.data.liked) QfToast.ok("点赞成功") else QfToast.ok("已取消点赞")
                                            }
                                            is ApiResult.Err -> QfToast.fail("点赞失败", r.message)
                                        }
                                    }
                                },
                                onReply = {
                                    replyTarget = rc
                                    pickedImgs = emptyList()
                                    dlgOpen = true
                                },
                                onToggleLong = {
                                    revealLong = if (rc.id in revealLong) revealLong - rc.id else revealLong + rc.id
                                },
                                onImageClick = { u, all ->
                                    viewerIdx = u
                                    viewer = all
                                },
                                onDelete = {
                                    scope.launch {
                                        val r = safeCall { Repo.api.deleteComment(rc.id) }
                                        if (r is ApiResult.Err) snackbar.showSnackbar(r.message) else load()
                                    }
                                },
                                onReport = { cmtReportId = rc.id },   // COMMENT_REPORT_V1
                            )
                        }
                    }

                    // 展开/收起按钮
                    if (hasReplies) {
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(start = 58.dp, end = 16.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                Modifier.clip(RoundedCornerShape(7.dp))
                                    .background(if (isExpand) Color(0xFFF7F8FA) else DSOFT)
                                    .clickable {
                                        expanded = if (isExpand) expanded - c.id else expanded + c.id
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (isExpand) Icons.Filled.KeyboardArrowUp
                                    else Icons.Filled.KeyboardArrowDown,
                                    null,
                                    tint = DPRI,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    if (isExpand) "收起回复" else "展开 " + c.replies.size + " 条回复",
                                    fontSize = 11.5.sp,
                                    color = DPRI,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(30.dp)) }
        }
    }// ═══ 评论/回复弹窗 ═══
    if (dlgOpen) {
        val rtName = replyTarget?.let { it.nickname.ifBlank { it.username } } ?: ""
        CommentDialog(
            title = if (replyTarget != null) "回复 @" + rtName else "评论",
            placeholder = if (replyTarget != null) "回复 @" + rtName else "说说你的想法",
            onDismiss = { dlgOpen = false },
            onSend = { text, imgs -> doSend(text, imgs) },
            replyToName = "",
            sending = sending,
            onPickImages = {
                imgPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            pickedImages = pickedImgs,
            onRemoveImage = { i -> pickedImgs = pickedImgs.filterIndexed { idx, _ -> idx != i } },
        )
    }

    // ═══ 图片查看器（支持放大缩放 + 左右滑动 + 点空白关闭）═══
    if (viewer.isNotEmpty()) {
        ImageViewerDialog(
            images = viewer,
            startIndex = viewerIdx,
            onDismiss = { viewer = emptyList() },
            allowDownload = true,
        )
    }

    // ═══ 举报 ═══
    if (reportOpen) {
        ReportDialog(
            onDismiss = { reportOpen = false },
            onSubmit = { reason, detail ->
                reportOpen = false
                scope.launch {
                    when (val r = safeCall { Repo.api.report(ReportIn("moment", momentId, reason, detail)) }) {
                        is ApiResult.Ok -> snackbar.showSnackbar("举报已提交")
                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                    }
                }
            },
        )
    }
    // COMMENT_REPORT_V1: 评论举报弹窗
    val _crid = cmtReportId
    if (_crid != null) {
        ReportDialog(
            onDismiss = { cmtReportId = null },
            onSubmit = { reason, detail ->
                cmtReportId = null
                scope.launch {
                    when (val r = safeCall { Repo.api.report(ReportIn("comment", _crid, reason, detail)) }) {
                        is ApiResult.Ok -> snackbar.showSnackbar("举报已提交，感谢反馈")
                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                    }
                }
            },
        )
    }
}

/**
 * CMT_JUMP: 点击 @ 后找到目标评论的列表索引
 * 遍历两级树，返回该评论在 LazyColumn 中的位置
 */
private fun jumpToComment(
    name: String,
    tree: List<CommentOut>,
    onFound: (Int) -> Unit,
) {
    var idx = 0
    for (top in tree) {
        // 顶层评论本身
        if (top.nickname == name || top.username == name) {
            onFound(idx)
            return
        }
        idx++
        // 顶层下所有子回复
        for (rc in top.replies) {
            if (rc.nickname == name || rc.username == name) {
                onFound(idx)
                return
            }
            idx++
        }
        // 若有子回复，还有一个"展开/收起"按钮占一个位置
        if (top.replies.isNotEmpty()) idx++
    }
    // 没找到就不动
    onFound(-1)
}

/**
 * CMT_ROW_V2: 单条评论（顶层 or 子回复）
 * - 用户名 + 楼主标识 + 勋章
 * - 内容：开头 @被回复人（可点击），正文富文本
 * - 评论内图片：点击查看大图
 * - 底部按钮：点赞 / 回复 / 展开
 */
@Composable
private fun CommentRowBlock(
    c: CommentOut,
    isOwner: Boolean,
    isChild: Boolean,
    isHighlight: Boolean,
    expandedLong: Boolean,
    myId: Int,
    onUser: () -> Unit,
    onAtClick: (String) -> Unit,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onToggleLong: () -> Unit,
    onImageClick: (Int, List<String>) -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit = {},   // COMMENT_REPORT_V1: 举报评论
) {
    // 评论里的图片：从内容里提取 URL
    // CMT_IMG_V2: 优先用后端 images 字段
    val imgList = remember(c.images) { c.images }
    val textOnly = remember(c.content) { CmtImg.strip(c.content) }

    val bgColor = when {
        isHighlight -> DSOFT
        else -> Color.Transparent
    }
    val avatarSize = if (isChild) 28.dp else 32.dp
    val startPad = if (isChild) 58.dp else 16.dp

    Column(
        Modifier.fillMaxWidth()
            .background(bgColor)
            .padding(start = startPad, end = 16.dp),
    ) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
            // FRAME_APP_V2: 评论头像 + 框
            QfFrameAvatar(
                avatarUrl = c.avatar,
                frameUrl = c.frameImage,
                size = avatarSize,
                ringWidth = 1.5.dp,
                onClick = onUser,
            )
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                // ── 昵称行 ──
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        c.nickname.ifBlank { c.username },
                        fontSize = if (isChild) 12.5.sp else 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF4B5563),
                        modifier = Modifier.clickable { onUser() },
                    )
                    if (isOwner) {
                        Spacer(Modifier.width(5.dp))
                        // IMG_SWAP_V1: 楼主 -> 用户提供的「帖主」图标
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(
                                id = com.xiaode.community.R.drawable.tag_poster
                            ),
                            contentDescription = "帖主",
                            modifier = Modifier.height(13.dp),
                        )
                    }
                    Spacer(Modifier.width(5.dp))
                    // 勋章：蓝V / 紫V / 彩色V / 科技勋章
                    MedalRow(
                        roleTag = c.roleTag,
                        isVip = c.isVip,
                        medals = c.medals,
                        honor = c.honor,
                        size = if (isChild) 12.dp else 13.dp,
                        gap = 2.dp,
                    )
                }
                Spacer(Modifier.height(4.dp))

                // ── 内容：@被回复人 + 正文 ──
                Row {
                    val replyName = (c.replyToNickname ?: "").trim()
                    if (replyName.isNotBlank()) {
                        Text(
                            "@" + replyName,
                            fontSize = if (isChild) 12.5.sp else 13.5.sp,
                            color = DLINK,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onAtClick(replyName) }
                                .padding(horizontal = 1.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        if (textOnly.isNotBlank()) {
                            // RICH_LINK_V1: 评论也识别 #标签# / 网址
                            SelectableRichText(
                                text = textOnly,
                                color = Color(0xFF374151),
                                fontSize = if (isChild) 13 else 13,
                                lineHeight = 21,
                                onClickTag = { tag ->
                                    com.xiaode.community.data.GlobalNav.nav
                                        ?.navigate("search?tag=" + android.net.Uri.encode(tag))
                                },
                                onClickUrl = { url ->
                                    val u = if (url.startsWith("http")) url else "https://" + url
                                    com.xiaode.community.data.GlobalNav.nav
                                        ?.navigate("webview?url=" + android.net.Uri.encode(u))
                                },
                            )
                        }
                    }
                }

                // ── 评论内图片 ──
                if (imgList.isNotEmpty()) {
                    Spacer(Modifier.height(7.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(imgList) { i, u ->
                            AsyncImage(
                                model = ApiClient.absUrl(u),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(76.dp).clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF3F4F6))
                                    .clickable { onImageClick(i, imgList) },
                            )
                        }
                    }
                }

                // ── 长文展开 ──
                if (textOnly.length > 120) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (expandedLong) "收起" else "展开全文",
                        fontSize = 11.5.sp, color = DPRI,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .clickable { onToggleLong() }
                            .padding(vertical = 2.dp),
                    )
                }

                Spacer(Modifier.height(6.dp))

                // ── 底部按钮：点赞 / 回复 / 删除 ──
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(timeAgo(c.createdAt), fontSize = 10.5.sp, color = DT3)
                    // IP_REGION_V1: 评论归属地（时间后、点赞前）
                    Spacer(Modifier.width(7.dp))
                    IpRegionChip(c.ipRegion, fontSize = 9.5.sp)
                    Spacer(Modifier.width(10.dp))
                    Row(
                        Modifier.clip(RoundedCornerShape(6.dp)).clickable { onLike() }
                            .padding(horizontal = 3.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (c.liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            null,
                            tint = if (c.liked) Color(0xFFEF4444) else DT3,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            if (c.likeCount > 0) c.likeCount.toString() else "赞",
                            fontSize = 10.5.sp,
                            color = if (c.liked) Color(0xFFEF4444) else DT3,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "回复",
                        fontSize = 10.5.sp, color = DT3,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp))
                            .clickable { onReply() }
                            .padding(horizontal = 3.dp, vertical = 2.dp),
                    )
                    if (c.userId == myId) {
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "删除",
                            fontSize = 10.5.sp, color = Color(0xFFEF4444),
                            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                .clickable { onDelete() }
                                .padding(horizontal = 3.dp, vertical = 2.dp),
                        )
                    }
                    // COMMENT_REPORT_V1: 非自己的评论可举报
                    if (c.userId != myId) {
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "举报",
                            fontSize = 10.5.sp, color = DT3,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                .clickable { onReport() }
                                .padding(horizontal = 3.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(DDIV))
    }
}

/** 从文本里提取图片 URL（http/https 开头且以图片扩展名结尾） */
private fun extractImageUrls(text: String): List<String> {
    val re = Regex("""(?:https?://|/uploads/)[^\\s]+\\.(?:jpg|jpeg|png|gif|webp|bmp)""", RegexOption.IGNORE_CASE)
    return re.findAll(text).map { it.value }.toList()
}

/** 从文本里去掉图片 URL，只留文字 */
private fun stripImageUrls(text: String): String {
    val re = Regex("""(?:https?://|/uploads/)[^\\s]+\\.(?:jpg|jpeg|png|gif|webp|bmp)""", RegexOption.IGNORE_CASE)
    return re.replace(text, "").trim()
}