package com.xiaode.community.ui.resource

import com.xiaode.community.ui.common.PhKind
import com.xiaode.community.ui.common.KindPlaceholderFill
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import com.xiaode.community.ui.common.GlobalRefresh

/**
 * QF_RESOURCES_V3: 资源广场 —— 1:1 复刻清风社区
 *
 * 结构完全对齐 AppStoreTab：顶栏 → 横滑 tab → 上传入口 → 排序栏 → 白底行列表
 * 保留：分类拉取 / 排序 / 分页 / 类型配色 / 预览图
 */
@Composable
fun ResourcesTab(nav: NavController) {
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var res by remember { mutableStateOf<List<ResourceOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var page by remember { mutableIntStateOf(1) }
    var catIdx by remember { mutableIntStateOf(0) }
    var sortIdx by remember { mutableIntStateOf(0) }
    var cats by remember { mutableStateOf(listOf("全部")) }
    val sorts = listOf("最新", "最热", "下载最多")
    val pageSize = 20

    // 分类从后端拉
    LaunchedEffect(Unit) {
        when (val r = safeCall { Repo.api.resCategories() }) {
            is ApiResult.Ok -> {
                val names = r.data.items.filter { it.isNotBlank() }
                cats = listOf("全部") + names
            }
            is ApiResult.Err -> {}
        }
    }

    suspend fun load(reset: Boolean) {
        if (reset) { page = 1; hasMore = true; loading = true }
        val cat = if (catIdx == 0) "" else cats.getOrNull(catIdx) ?: ""
        val sort = when (sortIdx) { 1 -> "hot"; 2 -> "download"; else -> "new" }
        when (val r = safeCall {
            Repo.api.resources(category = cat, sort = sort, page = page, size = pageSize)
        }) {
            is ApiResult.Ok -> {
                // PAGEFIX_V2: 空页返回时立即停止，避免转圈卡死
                if (r.data.items.isEmpty()) { hasMore = false; loadingMore = false; loading = false; if (reset) res = emptyList(); return }
                res = if (reset) r.data.items else res + r.data.items
                hasMore = r.data.items.size >= pageSize
                if (!reset) page++
            }
            is ApiResult.Err -> snackbar.showSnackbar(r.message)
        }
        loading = false
        loadingMore = false
    }

    // TAB_REFRESH: 全站下拉刷新触发重新加载
    LaunchedEffect(GlobalRefresh.tick) {
        if (GlobalRefresh.tick > 0) {
            GlobalRefresh.begin()
            try { load(true) } finally { GlobalRefresh.end() }
        }
    }
    LaunchedEffect(catIdx, sortIdx) { load(true) }

    /* PAGEFIX_V2: shouldLoadMore 已被 snapshotFlow 取代 */
    // PAGEFIX_V2: 用 snapshotFlow 持续监听滚动位置，避免只触发一次
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = info.totalItemsCount
            (total > 0) to (last >= total - 4)
        }.collect { (hasItems, nearEnd) ->
            if (hasItems && nearEnd && hasMore && !loading && !loadingMore) {
                loadingMore = true
                load(false)
            }
        }
    }

    Scaffold(
        containerColor = QfSpec.PAGE_BG,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            QfTopBar(
                brand = "资源",
                onSearchClick = { nav.navigate("resource_search") },
            )
            QfTabBar(
                tabs = cats,
                selectedIndex = catIdx,
                onSelect = { catIdx = it },
            )
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(QfSpec.DIVIDER))

            // 上传入口
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "我的资源",
                    fontSize = 12.5.sp,
                    color = QfSpec.BRAND,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable { nav.navigate("resource_mine") }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                // DL_ENTRY_V339: 下载管理入口（从侧边栏移到这里）
                Row(
                    Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable { nav.navigate("downloads") }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.FileDownload,
                        contentDescription = null,
                        tint = QfSpec.BRAND,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text("下载管理", fontSize = 12.5.sp, color = QfSpec.BRAND)
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(14.dp))
                        .background(QfSpec.BRAND)
                        .clickable { nav.navigate("resource_upload") }
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Add, contentDescription = null,
                        tint = Color.White, modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "上传资源", fontSize = 11.5.sp, color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // 排序栏
            Row(
                Modifier.fillMaxWidth().height(38.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                sorts.forEachIndexed { i, s ->
                    val sel = i == sortIdx
                    Box(
                        Modifier.clip(RoundedCornerShape(7.dp))
                            .background(if (sel) QfSpec.BRAND_LIGHT else Color.Transparent)
                            .clickable { sortIdx = i }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            s,
                            fontSize = 11.5.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) QfSpec.BRAND_DARK else QfSpec.TEXT_HINT,
                        )
                    }
                    if (i != sorts.lastIndex) Spacer(Modifier.width(4.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(QfSpec.DIVIDER))

            when {
                loading && res.isEmpty() -> {
                    Column(Modifier.fillMaxSize()) {
                        repeat(8) { QfSkeletonRow(it) }
                    }
                }
                res.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无内容", fontSize = 13.sp, color = QfSpec.TEXT_HINT)
                    }
                }
                else -> {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(res, key = { _, r -> r.id }) { i, r ->
                            Box(qfEnterModifier(i)) {
                                QfResRow(r) { nav.navigate("resource_detail/" + r.id) }
                            }
                        }
                        if (loadingMore) {
                            item {
                                Box(
                                    Modifier.fillMaxWidth().padding(14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = QfSpec.BRAND,
                                        strokeWidth = 2.dp,
                                    )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(12.dp)) }  /* PAGEFIX_V2 */
                    }
                }
            }
        }
    }
}

/**
 * 资源行 —— 复刻 item_app_row.xml 的骨架
 * 56dp 图标（用类型首字 + 类型色）→ 名称 14sp bold + 类型 chip → 简介 12sp
 * → 下载按钮 30dp
 */
@Composable
private fun QfResRow(r: ResourceOut, onClick: () -> Unit) {
    val (label, color, _) = resTypeStyle(r.resType)
    val src = remember { MutableInteractionSource() }
    val pressMod = qfPressModifier(src)

    Column(Modifier.fillMaxWidth().background(QfSpec.PAGE_BG)) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(pressMod)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .padding(horizontal = QfSpec.ROW_PAD_H.dp, vertical = QfSpec.ROW_PAD_V.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(QfSpec.ICON_ROW.dp)
                    .clip(RoundedCornerShape(QfSpec.ICON_ROW_RADIUS.dp))
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                if (r.cover.isNotBlank()) {
                    AsyncImage(
                        model = ApiClient.absUrl(r.cover),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    // PLACEHOLDER_V1: 渐变底上用白色图标
                    KindPlaceholderFill(PhKind.RESOURCE, tintOverride = Color.White)
                }
            }
            Spacer(Modifier.width(QfSpec.ICON_TEXT_GAP.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        r.name,
                        fontSize = QfSpec.NAME_SP.sp,
                        fontWeight = FontWeight.Bold,
                        color = QfSpec.TEXT_PRIMARY,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    QfCategoryChip(label, color)
                }
                if (r.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        r.description,
                        fontSize = QfSpec.DESC_SP.sp,
                        color = QfSpec.TEXT_HINT,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    fmtSizeBytes(r.fileSize),
                    fontSize = 11.sp,
                    color = QfSpec.TEXT_HINT,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .height(QfSpec.BTN_H.dp)
                    .clip(RoundedCornerShape(QfSpec.BTN_RADIUS.dp))
                    .background(QfSpec.BTN_BG)
                    .padding(horizontal = QfSpec.BTN_PAD_H.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "查看",
                    fontSize = QfSpec.BTN_SP.sp,
                    fontWeight = FontWeight.Bold,
                    color = QfSpec.BTN_TEXT,
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = QfSpec.DIVIDER_INDENT.dp, end = QfSpec.ROW_PAD_H.dp)
                .height(1.dp)
                .background(Color(0x0F000000)),
        )
    }
}

/** 资源类型配色（保留原有逻辑） */
private fun resTypeStyle(t: String): Triple<String, Color, Color> = when (t.lowercase()) {
    "zip", "rar", "7z" -> Triple("压缩包", Color(0xFF34C759), Color(0xFFECFDF5))
    "apk" -> Triple("安装包", Color(0xFF34C759), Color(0xFFE4F7EE))
    "pdf", "doc", "docx", "txt" -> Triple("文档", Color(0xFFF59E0B), Color(0xFFFFFBEB))
    "mp4", "mkv", "avi" -> Triple("视频", Color(0xFFEF4444), Color(0xFFFEF2F2))
    "mp3", "wav", "flac" -> Triple("音频", Color(0xFF06B6D4), Color(0xFFECFEFF))
    "link" -> Triple("外链", Color(0xFF3B82F6), Color(0xFFEFF6FF))
    else -> Triple("文件", Color(0xFF6B7280), Color(0xFFF9FAFB))
}

private fun fmtSizeBytes(b: Long): String = when {
    b <= 0 -> "未知大小"
    b < 1024 -> "$b B"
    b < 1048576 -> String.format("%.1f KB", b / 1024.0)
    b < 1073741824 -> String.format("%.1f MB", b / 1048576.0)
    else -> String.format("%.2f GB", b / 1073741824.0)
}