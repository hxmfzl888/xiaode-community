package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiClient

/* ==================== DETAIL_V3 设计令牌 ==================== */
object DetailDS {
    val Primary = Color(0xFF3CC9A4)
    val PrimaryLight = Color(0xFFEDE9FE)
    val TextMain = Color(0xFF111827)
    val TextSub = Color(0xFF6B7280)
    val Divider = Color(0xFFF3F4F6)
    val BgGray = Color(0xFFF3F4F6)
    val Warning = Color(0xFF9CA3AF)
    val Star = Color(0xFFFBBF24)
    val Danger = Color(0xFFEF4444)
    const val PAGE_PAD = 16
    const val MAX_W = 720
    const val GAP = 20
}

/** 内容容器：左右 16dp，最大宽 720dp 居中 */
@Composable
fun DetailContainer(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = DetailDS.MAX_W.dp)
                .padding(horizontal = DetailDS.PAGE_PAD.dp),
            content = content,
        )
    }
}

/** 模块间距 */
@Composable
fun DetailGap(h: Int = DetailDS.GAP) { Spacer(Modifier.height(h.dp)) }

/** 模块标题 15sp */
@Composable
fun DetailTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = DetailDS.TextMain,
        modifier = modifier,
    )
}

/** 风险提示条：高 36dp / #f3f4f6 / 12sp / 圆角 8dp */
@Composable
fun RiskNotice(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DetailDS.BgGray)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Info, null,
            tint = DetailDS.Warning,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            fontSize = 12.sp,
            color = DetailDS.Warning,
            lineHeight = 17.sp,
        )
    }
}

/** 截图轮播：容器 180dp / 单张 140dp / 指示器 6dp */
@Composable
fun ShotCarousel(
    shots: List<String>,
    onClick: (Int) -> Unit,
) {
    if (shots.isEmpty()) return
    val state = rememberLazyListState()
    val current by remember {
        derivedStateOf { state.firstVisibleItemIndex }
    }
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp),
        ) {
            LazyRow(
                state = state,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(shots) { i, url ->
                    AsyncImage(
                        model = ApiClient.absUrl(url),
                        contentDescription = "截图${i + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(140.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DetailDS.BgGray)
                            .clickable { onClick(i) },
                    )
                }
            }
        }
        if (shots.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                shots.indices.forEach { i ->
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (i == current) DetailDS.Primary
                                else DetailDS.Primary.copy(alpha = 0.22f)
                            ),
                    )
                }
            }
        }
    }
}

/** 可折叠正文：超过 4 行折叠 */
@Composable
fun ExpandableText(
    text: String,
    fontSize: Int = 14,
    maxLines: Int = 4,
) {
    var expanded by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    Column {
        Text(
            text,
            fontSize = fontSize.sp,
            lineHeight = (fontSize * 1.6).sp,
            color = DetailDS.TextSub,
            maxLines = if (expanded) Int.MAX_VALUE else maxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { r ->
                if (!expanded && r.lineCount >= maxLines) overflow = true
            },
        )
        if (overflow || expanded) {
            Spacer(Modifier.height(6.dp))
            Text(
                if (expanded) "收起" else "展开更多",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = DetailDS.Primary,
                modifier = Modifier.clickable { expanded = !expanded },
            )
        }
    }
}

/** 星星行（可点） */
@Composable
fun StarRow(
    value: Int,
    size: Int = 22,
    enabled: Boolean = true,
    onChange: (Int) -> Unit = {},
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..5).forEach { i ->
            Icon(
                if (i <= value) Icons.Filled.Star else Icons.Filled.StarBorder,
                null,
                tint = if (i <= value) DetailDS.Star else Color(0xFFD1D5DB),
                modifier = Modifier
                    .size(size.dp)
                    .then(if (enabled) Modifier.clickable { onChange(i) } else Modifier),
            )
        }
    }
}

/** 评分汇总条：高 70dp + 五星分布条形图 */
@Composable
fun RatingSummary(
    avg: Double,
    count: Int,
    dist: List<Pair<Int, Int>>,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(70.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧大分
        Column(
            Modifier.width(96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (count > 0) String.format("%.1f", avg) else "—",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DetailDS.TextMain,
            )
            StarRow(if (count > 0) avg.toInt() else 0, size = 11, enabled = false)
            Spacer(Modifier.height(2.dp))
            Text(
                if (count > 0) "$count 条评价" else "暂无评价",
                fontSize = 10.5.sp,
                color = DetailDS.TextSub,
            )
        }
        Spacer(Modifier.width(12.dp))
        // 右侧分布
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val total = dist.sumOf { it.second }.coerceAtLeast(1)
            dist.forEach { (star, num) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$star 星",
                        fontSize = 10.5.sp,
                        color = DetailDS.TextSub,
                        modifier = Modifier.width(26.dp),
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(DetailDS.BgGray),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(num.toFloat() / total)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(DetailDS.Star),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "$num",
                        fontSize = 10.sp,
                        color = DetailDS.TextSub,
                        modifier = Modifier.width(22.dp),
                    )
                }
            }
        }
    }
}

/** 同类推荐：卡片 110x140 圆角 12 */
@Composable
fun SimilarRow(
    items: List<com.xiaode.community.data.SimilarApp>,
    onClick: (Int) -> Unit,
) {
    if (items.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(items) { _, it ->
            Column(
                Modifier
                    .width(110.dp)
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DetailDS.BgGray)
                    .clickable { onClick(it.id) }
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AsyncImage(
                    model = ApiClient.absUrl(it.icon),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(wpCardBg()),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    it.name,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DetailDS.TextMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${it.downloadCount} 次下载",
                    fontSize = 10.sp,
                    color = DetailDS.TextSub,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 详情页骨架屏 */
@Composable
fun DetailSkeleton() {
    val shimmer = Brush.linearGradient(
        listOf(Color(0xFFF3F4F6), Color(0xFFE9EAEE), Color(0xFFF3F4F6))
    )
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(88.dp).clip(RoundedCornerShape(16.dp)).background(shimmer))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth(0.62f).height(18.dp).clip(RoundedCornerShape(6.dp)).background(shimmer))
                Box(Modifier.fillMaxWidth(0.42f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(shimmer))
                Box(Modifier.fillMaxWidth(0.55f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(shimmer))
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(8.dp)).background(shimmer))
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                Box(Modifier.width(140.dp).height(180.dp).clip(RoundedCornerShape(12.dp)).background(shimmer))
            }
        }
        Spacer(Modifier.height(20.dp))
        repeat(3) {
            Box(Modifier.fillMaxWidth().height(13.dp).clip(RoundedCornerShape(6.dp)).background(shimmer))
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 底部下载确认弹窗：宽 84%，圆角 16，按钮 44 */
@Composable
fun DownloadConfirmDialog(
    appName: String,
    urlText: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    onCopy: () -> Unit,
    // YUNX_HINT_V1: 网盘速度慢时的「前往云析」回调
    onYunX: () -> Unit = {},
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(16.dp))
                .background(wpCardBg())
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(DetailDS.PrimaryLight),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Download, null,
                        tint = DetailDS.Primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "即将跳转下载",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DetailDS.TextMain,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "将打开浏览器下载「$appName」安装包，请留意来源安全。",
                    fontSize = 12.5.sp,
                    color = DetailDS.TextSub,
                    lineHeight = 19.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                // ===== YUNX_HINT_V1: 网盘速度慢引导 =====
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF3E8FF))
                        .clickable { onYunX() }
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "如果遇到下载速度慢的网盘，请使用高速下载",
                        fontSize = 11.5.sp,
                        color = Color(0xFF7C3AED),
                        modifier = Modifier.weight(1f),
                        lineHeight = 16.sp,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("前往", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF3CC9A4))
                    Text(" →", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3CC9A4))
                }
                Spacer(Modifier.height(14.dp))
                // 确认
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DetailDS.Primary),
                ) {
                    Text("确认跳转", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(9.dp))
                // 复制链接
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, DetailDS.Primary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DetailDS.Primary),
                ) {
                    Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("复制下载链接", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().height(40.dp)) {
                    Text("取消", fontSize = 13.5.sp, color = DetailDS.TextSub)
                }
            }
        }
    }
}

/** 举报分类（详情页专用） */
val DETAIL_REPORT_REASONS = listOf(
    "恶意软件", "违规内容", "侵权", "诈骗外链",
)
