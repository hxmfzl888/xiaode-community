package com.xiaode.community.ui.square

import com.xiaode.community.ui.theme.QF_LIKE_COUNT
import com.xiaode.community.ui.theme.QF_LIKE_ON
import com.xiaode.community.ui.theme.qfHeiFont
import com.xiaode.community.ui.common.QfLikeButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiClient
import com.xiaode.community.data.MomentOut
import com.xiaode.community.ui.common.*

@Composable
fun MomentCard(
    m: MomentOut,
    myId: Int,
    onLike: () -> Unit,
    onDelete: () -> Unit,
    onOpenDetail: () -> Unit,
    onOpenUser: (Int) -> Unit = {},
    onReport: () -> Unit = {},
    // FAV_VIEW_CARD_V1: 收藏回调（默认空实现，未接的页面不显示收藏按钮）
    onFavorite: (() -> Unit)? = null,
    // TAG_CARD_V1: 点击标签
    onTagClick: (String) -> Unit = {},
            ) {
    var menuOpen by remember { mutableStateOf(false) }
    var viewerImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var viewerIndex by remember { mutableIntStateOf(0) }
    var showVideo by remember { mutableStateOf(false) }

    // STARFREE_V2: 更圆润的卡片 + 更宽松的内边距
    // SF_CARD_SLIM: 按 StarFree 源码 20rpx≈10dp 圆角、15dp 内外边距重做
    Card(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 7.dp),   // QF: 源码上7 左右12
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(32.dp),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.clickable(onClick = onOpenDetail).padding(12.dp)) {
            // ---- 头部 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                // FRAME_APP_V2: 头像框（1:1 复刻清社 FrameLoader 机制）
                QfFrameAvatar(
                    avatarUrl = m.avatar,
                    frameUrl = m.frameImage,
                    size = 40.dp,   // QF: 源码 40dp
                    ringWidth = 1.5.dp,
                    onClick = { onOpenUser(m.userId) },
                )
                Spacer(Modifier.width(12.dp))   // QF: 源码 marginEnd 12dp
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            m.nickname.orEmpty().ifBlank { m.username.orEmpty() },
                            fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFD81E06),
                        )
                        Spacer(Modifier.width(6.dp))
                        MedalRow(
                            roleTag = m.roleTag ?: "",
                            isVip = m.isVip,
                            medals = m.medals ?: emptyList(),
                            honor = m.honor ?: "",
                            size = 14.dp,
                            gap = 2.dp,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(timeAgo(m.createdAt), fontSize = 10.sp, color = Color(0xFFB3B3B3))
                        if (m.channelName.orEmpty().isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            // STARFREE_V2: 薄荷绿胶囊标签
                            Box(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("#${m.channelName}", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                            }
                        }
                        if (m.status == "pending") {
                            Spacer(Modifier.width(6.dp))
                            Text("审核中", fontSize = 10.sp, color = Color(0xFFFF9800))
                        }
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreHoriz, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (m.userId == myId) {
                            DropdownMenuItem(
                                text = { Text("删除", color = Color(0xFFEF4444)) },
                                onClick = { menuOpen = false; onDelete() },
                            )
                        } else {
                            DropdownMenuItem(text = { Text("举报") }, onClick = { menuOpen = false; onReport() })
                        }
                    }
                }
            }

            // ---- 标题 ----
            if (m.title.orEmpty().isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(m.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
            // ---- 正文：代码块 or 普通文本（超45字折叠） ----
            if (m.content.orEmpty().isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                if (m.lang.orEmpty().isNotBlank()) {
                    // 代码块：不折叠，深色框 + 语言标签 + 复制
                    CodeBlock(code = m.content, lang = m.lang)
                } else {
                    val maxLen = 45
                    val isLong = m.content.length > maxLen
                    var expanded by remember(m.id) { mutableStateOf(false) }
                    val rawContent = m.content.orEmpty()
                    // 一次性渲染并缓存，避免滚动时反复计算
                    // TAG_CARD_V1: 正文里的 #标签 高亮为蓝色
                    val renderedCache = remember(rawContent) {
                        val (tagAst, _) = buildTagString(rawContent)
                        tagAst
                    }
                    val rendered = remember(rawContent, isLong, expanded) {
                        if (isLong && !expanded) {
                            // CARD_RICH: 截断时保留 span 样式（加粗/下划线/颜色）
                            val fullText = renderedCache.text
                            // 统计去掉换行后的可见长度，找到截断位置
                            var visible = 0
                            var cutAt = fullText.length
                            for (idx in fullText.indices) {
                                if (fullText[idx] != '\n') visible += 1
                                if (visible >= maxLen) { cutAt = idx + 1; break }
                            }
                            val truncated = if (cutAt < fullText.length) {
                                androidx.compose.ui.text.AnnotatedString.Builder()
                                    .apply {
                                        append(fullText.substring(0, cutAt).replace("\n", " "))
                                        append("…")
                                    }.toAnnotatedString()
                            } else {
                                androidx.compose.ui.text.AnnotatedString(fullText.replace("\n", " "))
                            }
                            // 把原 AnnotatedString 的 spanStyle 按区间搬过来（区间内不含换行的直接沿用）
                            val styled = androidx.compose.ui.text.AnnotatedString.Builder(truncated)
                            renderedCache.spanStyles.forEach { r ->
                                val st = r.start
                                val en = minOf(r.end, cutAt)
                                if (st < en) {
                                    styled.addStyle(r.item, st, en)
                                }
                            }
                            styled.toAnnotatedString()
                        } else renderedCache
                    }
                    // QF_POST_DETAIL_V1: 正文套黑体（对齐清社 FontHelper.applyHeiFont）
                    Text(
                        rendered,
                        fontSize = 14.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 21.sp,
                        fontFamily = qfHeiFont(),
                    )
                    // TAG_CARD_V1: 已选标签（蓝色可点）
                    // TAG_NULL_FIX: Gson 可能把 null 塞进来，必须安全调用
                    val safeTags = m.tags.orEmpty()
                    if (safeTags.isNotEmpty()) {
                        Spacer(Modifier.height(7.dp))
                        TagChips(tags = safeTags, onClickTag = onTagClick)
                    }
                    if (isLong) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (expanded) "收起" else "查看详情",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { expanded = !expanded },
                        )
                    }
                }
            }

            // ---- 图片 ----
            if (m.images.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                ImageGrid(m.images, onImageClick = { idx -> viewerImages = m.images; viewerIndex = idx })
            }
            // ---- 视频 ----
            if (m.videos.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.clickable { showVideo = true }) {
                    // VIDEO_PLAYER_V2
                    VideoPlayerV2(url = m.videos.first(), height = 200.dp)
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            Spacer(Modifier.height(10.dp))
            // SF_POLISH_CARD: 操作栏胶囊化 + 点赞弹跳
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // QF_POST_DETAIL_V1: 点赞改成清社样式
                //   · 无胶囊背景（清社直接是图标 + 数字）
                //   · 图标 1.0→1.6→1.0 弹跳 480ms（源码 Anim.playLikePop）
                //   · 点赞时 12 颗粒子四散（源码 EmojiBurst）
                //   · 数字颜色固定 #64707D，不随点赞变红（源码 LikeIcon.countColor）
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QfLikeButton(
                        liked = m.liked,
                        boxSize = 28.dp,
                        onToggle = { onLike() },
                    ) { liked ->
                        Icon(
                            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "点赞",
                            tint = if (liked) QF_LIKE_ON else QF_LIKE_COUNT,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    // MOTION_V342: 点赞数滚动，变化时平滑过渡而非硬切
                    Text(
                        "${com.xiaode.community.ui.common.qfAnimatedCount(m.likeCount)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = QF_LIKE_COUNT,
                    )
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .clickable(onClick = onOpenDetail)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.ChatBubbleOutline, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "${m.commentCount}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // FAV_VIEW_CARD_V1: 浏览量（只读展示）
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Visibility, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        formatCount(m.viewCount),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // IP_REGION_V1: 归属地（播放量旁边）
                IpRegionChip(m.ipRegion)
                Spacer(Modifier.weight(1f))
                // FAV_VIEW_CARD_V1: 收藏按钮（最右侧，仅接了回调才显示）
                if (onFavorite != null) {
                    val favScale by animateFloatAsState(
                        targetValue = if (m.favorited) 1.18f else 1f,
                        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow),
                        label = "favBounce",
                    )
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (m.favorited) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            )
                            .clickable(onClick = onFavorite)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (m.favorited) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, null,
                            tint = if (m.favorited) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { scaleX = favScale; scaleY = favScale },
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (m.favorited) "已收藏" else "收藏",
                            fontSize = 12.sp,
                            fontWeight = if (m.favorited) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (m.favorited) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    // ---- 全屏查看 ----
    if (viewerImages.isNotEmpty()) {
        ImageViewerDialog(viewerImages, viewerIndex, { viewerImages = emptyList() }, allowDownload = m.allowDownload)
    }
    if (showVideo && m.videos.isNotEmpty()) {
        VideoViewerDialog(m.videos.first()) { showVideo = false }
    }
}


/** 图片九宫格（旧版，保留兼容；新代码请用 ui.common.ImageGrid） */
@Composable
fun ImageGrid(images: List<String>, onImageClick: ((Int) -> Unit)? = null, allowDownload: Boolean = true) {
    val n = images.size
    when {
        n == 1 -> AsyncImage(
            model = ApiClient.absUrl(images[0]), contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp))
                .then(if (onImageClick != null) Modifier.clickable { onImageClick(0) } else Modifier),
        )
        n == 2 -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            images.forEachIndexed { i, it ->
                AsyncImage(
                    model = ApiClient.absUrl(it), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).height(130.dp).clip(RoundedCornerShape(16.dp))
                        .then(if (onImageClick != null) Modifier.clickable { onImageClick(i) } else Modifier),
                )
            }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            images.chunked(3).take(3).forEach { row ->
                val startIdx = images.indexOf(row.first())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEachIndexed { j, it ->
                        AsyncImage(
                            model = ApiClient.absUrl(it), contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp))
                                .then(if (onImageClick != null) Modifier.clickable { onImageClick(startIdx + j) } else Modifier),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** 视频播放器（本地/远程直接播放，带系统控件） */
@Composable
fun VideoPlayer(url: String, height: androidx.compose.ui.unit.Dp = 200.dp) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { c ->
            android.widget.VideoView(c).apply {
                setVideoURI(android.net.Uri.parse(ApiClient.absUrl(url)))
                setOnPreparedListener { it.isLooping = false; start() }
                setMediaController(android.widget.MediaController(c).apply { setAnchorView(this@apply) })
            }
        },
        modifier = Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(16.dp)).background(Color.Black),
    )
}

/** 简易相对时间 */
fun timeAgo(iso: String): String {
    if (iso.orEmpty().isBlank()) return ""
    return try {
        val t = java.time.OffsetDateTime.parse(iso.replace("Z", "+00:00")).toInstant().toEpochMilli()
        val diff = System.currentTimeMillis() - t
        when {
            diff < 60_000 -> "刚刚"
            diff < 3_600_000 -> "${diff / 60_000}分钟前"
            diff < 86_400_000 -> "${diff / 3_600_000}小时前"
            diff < 7 * 86_400_000L -> "${diff / 86_400_000}天前"
            else -> iso.orEmpty().take(10)
        }
    } catch (_: Exception) {
        try {
            val t = java.time.LocalDateTime.parse(iso).atZone(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
            "${(System.currentTimeMillis() - t) / 86_400_000}天前"
        } catch (_: Exception) { iso.orEmpty().take(10) }
    }
}


/**
 * FAV_VIEW_CARD_V1: 数字格式化 —— 1234 → 1234，12345 → 1.2万
 */
private fun formatCount(n: Int): String {
    return when {
        n < 10000 -> n.toString()
        n < 100000000 -> String.format("%.1f万", n / 10000.0)
        else -> String.format("%.1f亿", n / 100000000.0)
    }
}


/**
 * IP_REGION_V1: 归属地小标签（所有页面共用）
 *
 * 视觉：极淡底色小胶囊 + 定位图标，12sp 灰字
 * 显示「未知」时淡化处理，避免视觉噪音
 */
@androidx.compose.runtime.Composable
fun IpRegionChip(
    region: String,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 11.sp,
) {
    val text = (region ?: "").trim().ifEmpty { "未知" }
    val isUnknown = text == "未知"
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isUnknown) 0.45f else 0.8f)
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            androidx.compose.material.icons.Icons.Filled.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isUnknown) 0.5f else 0.75f),
            modifier = Modifier.size((fontSize.value + 2).dp),
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text,
            fontSize = fontSize,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isUnknown) 0.6f else 0.9f),
            maxLines = 1,
        )
    }
}
