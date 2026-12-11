package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.PhKind
import com.xiaode.community.ui.common.KindPlaceholderFill
import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiClient

/* ==================== LIST_V3 设计令牌 ==================== */
object ListDS {
    val Primary = Color(0xFF3CC9A4)
    val PrimarySoft = Color(0xFFF0FBF7)
    val TextMain = Color(0xFF111827)
    val TextSub = Color(0xFF6B7280)
    val TextHint = Color(0xFF9CA3AF)
    val Bg = Color(0xFFFFFFFF)
    val Divider = Color(0xFFF3F4F6)
    val Green = Color(0xFF34C759)
    const val PAGE_PAD = 16
    const val MAX_W = 720
    const val GAP = 18
}

/** 页面内容容器：左右16dp，最大720dp居中 */
@Composable
fun ListContainer(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = ListDS.MAX_W.dp)
                .padding(horizontal = ListDS.PAGE_PAD.dp),
            content = content,
        )
    }
}

/** 顶部导航栏 56dp：返回 + 标题17 + 搜索 */
@Composable
fun ListTopBar(
    title: String,
    onBack: () -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.Filled.ArrowBackIosNew, "返回",
                tint = ListDS.TextMain,
                modifier = Modifier.size(19.dp),
            )
        }
        Text(
            title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            color = ListDS.TextMain,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSearch) {
            Icon(
                Icons.Filled.Search, "搜索",
                tint = ListDS.TextMain,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

/** 分类 Tab 栏：高44dp，选中紫色+2dp下划线，可横向滑动 */
@Composable
fun CategoryTabs(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    LazyRow(
        Modifier
            .fillMaxWidth()
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(items.size, key = { it }) { i ->
            val sel = i == selected
            Column(
                Modifier
                    .fillMaxHeight()
                    .clickable { onSelect(i) },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    items[i],
                    fontSize = 14.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (sel) ListDS.Primary else ListDS.TextSub,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .width(if (sel) 20.dp else 0.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) ListDS.Primary else Color.Transparent),
                )
            }
        }
    }
}

/** 排序筛选栏：高38dp，文字13sp，选中紫色，靠右 */
@Composable
fun SortBar(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(38.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
    ) {
        options.forEachIndexed { i, t ->
            val sel = i == selected
            Text(
                t,
                fontSize = 13.sp,
                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                color = if (sel) ListDS.Primary else ListDS.TextHint,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelect(i) }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
            )
            if (i < options.size - 1) {
                Text("|", fontSize = 10.sp, color = Color(0xFFE5E7EB))
            }
        }
    }
}

/** 卡片通用外壳：白底 / 阴影 / 圆角14 / 内距14 */
@Composable
fun ListCard(
    height: Int,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(height.dp)
                .shadow(
                    2.dp,
                    RoundedCornerShape(14.dp),
                    spotColor = Color(0x14000000),
                    ambientColor = Color(0x0A000000),
                )
                .clip(RoundedCornerShape(14.dp))
                .background(wpCardBg())
                .clickable(onClick = onClick)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** 应用卡片：高96dp，图标64，右侧按钮36 */
@Composable
fun AppListCard(
    id: Int,
    name: String,
    icon: String,
    meta: String,
    buttonText: String,
    buttonEnabled: Boolean,
    buttonPrimary: Boolean,
    bookmarked: Boolean,
    onOpen: () -> Unit,
    onButton: () -> Unit,
) {
    ListCard(height = 68, onClick = onOpen) {
        // 图标
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(ListDS.PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            if (icon.isBlank()) {
                // PLACEHOLDER_V1: 无图标用类别矢量占位，不再显示孤零零的首字
                KindPlaceholderFill(PhKind.APP)
            } else {
                AsyncImage(
                    model = ApiClient.absUrl(icon),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)),
                )
            }
            // 收藏星标
            if (bookmarked) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(wpCardBg()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Star, null,
                        tint = ListDS.Primary,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        // 文字
        Column(Modifier.weight(1f)) {
            Text(
                name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = ListDS.TextMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                meta,
                fontSize = 12.sp,
                color = ListDS.TextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        // 按钮 36dp
        val bg = when {
            !buttonEnabled -> Color(0xFFF3F4F6)
            buttonPrimary -> ListDS.Primary
            else -> ListDS.PrimarySoft
        }
        val fg = when {
            !buttonEnabled -> ListDS.TextHint
            buttonPrimary -> Color.White
            else -> ListDS.Primary
        }
        Box(
            Modifier
                .height(36.dp)
                .widthIn(min = 62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .clickable(enabled = buttonEnabled, onClick = onButton)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                buttonText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

/** 资源卡片：高90dp，图标56，右侧「查看」34dp */
@Composable
fun ResListCard(
    id: Int,
    name: String,
    meta: String,
    cover: String,
    resType: String,
    isPaid: Boolean,
    bookmarked: Boolean,
    onOpen: () -> Unit,
) {
    ListCard(height = 66, onClick = onOpen) {
        // 文件类型图标 56dp
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ResTypeStyle.bg(resType)),
            contentAlignment = Alignment.Center,
        ) {
            if (cover.isNotBlank() && resType != "link") {
                AsyncImage(
                    model = ApiClient.absUrl(cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Icon(
                    ResTypeStyle.icon(resType),
                    null,
                    tint = ResTypeStyle.fg(resType),
                    modifier = Modifier.size(25.dp),
                )
            }
            // 免费资源左下角绿色角标
            if (!isPaid) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .clip(
                            RoundedCornerShape(
                                topEnd = 6.dp,
                                bottomStart = 12.dp,
                            )
                        )
                        .background(ListDS.Green)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        "免费",
                        fontSize = 7.5.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            // 收藏星标
            if (bookmarked) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(wpCardBg()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Star, null,
                        tint = ListDS.Primary,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = ListDS.TextMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                meta,
                fontSize = 12.sp,
                color = ListDS.TextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .height(34.dp)
                .widthIn(min = 56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ListDS.PrimarySoft)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "查看",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = ListDS.Primary,
            )
        }
    }
}

/** 资源类型视觉 */
object ResTypeStyle {
    fun icon(t: String) = when (t) {
        "link" -> Icons.Filled.Link
        "code" -> Icons.Filled.Code
        "doc" -> Icons.Filled.Description
        "zip" -> Icons.Filled.FolderZip
        "video" -> Icons.Filled.PlayCircle
        "image" -> Icons.Filled.Image
        else -> Icons.Filled.InsertDriveFile
    }

    fun bg(t: String) = when (t) {
        "link" -> Color(0xFFEFF6FF)
        "code" -> Color(0xFFF5F3FF)
        "doc" -> Color(0xFFFEF3C7)
        "zip" -> Color(0xFFECFDF5)
        "video" -> Color(0xFFFCE7F3)
        "image" -> Color(0xFFFEF2F2)
        else -> Color(0xFFF3F4F6)
    }

    fun fg(t: String) = when (t) {
        "link" -> Color(0xFF3B82F6)
        "code" -> Color(0xFF3CC9A4)
        "doc" -> Color(0xFFF59E0B)
        "zip" -> Color(0xFF34C759)
        "video" -> Color(0xFFEC4899)
        "image" -> Color(0xFFEF4444)
        else -> Color(0xFF6B7280)
    }
}

/** 列表骨架屏 */
@Composable
fun ListSkeleton(count: Int = 6, cardHeight: Int = 96) {
    val shimmer = Brush.linearGradient(
        listOf(Color(0xFFF3F4F6), Color(0xFFE9EAEE), Color(0xFFF3F4F6))
    )
    Column(Modifier.fillMaxWidth()) {
        repeat(count) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(cardHeight.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(wpCardBg())
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(if (cardHeight >= 96) 64.dp else 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(shimmer),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(0.55f).height(15.dp).clip(RoundedCornerShape(5.dp)).background(shimmer))
                    Box(Modifier.fillMaxWidth(0.38f).height(11.dp).clip(RoundedCornerShape(5.dp)).background(shimmer))
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.width(62.dp).height(36.dp).clip(RoundedCornerShape(10.dp)).background(shimmer))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

/** 空状态 */
@Composable
fun ListEmpty(text: String = "暂无内容") {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Color(0xFFF7F8FA)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Inbox, null,
                tint = Color(0xFFCBD0D8),
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(text, fontSize = 14.sp, color = ListDS.TextHint)
    }
}

/** 列表底部提示 */
@Composable
fun ListFooter(loading: Boolean, hasMore: Boolean, isEmpty: Boolean) {
    if (isEmpty) return
    Box(
        Modifier.fillMaxWidth().padding(vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    Modifier.size(14.dp),
                    strokeWidth = 1.8.dp,
                    color = ListDS.Primary,
                )
                Spacer(Modifier.width(7.dp))
                Text("加载中…", fontSize = 12.sp, color = ListDS.TextHint)
            }
        } else if (!hasMore) {
            Text("— 已经到底啦 —", fontSize = 11.5.sp, color = Color(0xFFCBD0D8))
        }
    }
}
