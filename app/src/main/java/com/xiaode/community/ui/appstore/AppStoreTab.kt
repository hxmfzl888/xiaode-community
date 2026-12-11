package com.xiaode.community.ui.appstore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import com.xiaode.community.ui.common.GlobalRefresh

/**
 * QF_APPSTORE_V3: 应用商店 —— 1:1 复刻清风社区
 *
 * 结构：顶栏（品牌 26sp + 搜索 52dp）→ 横滑 tab（72dp/格 + 橙色渐变条）
 *      → 上传入口 → 排序栏 → 白底行列表（56dp 图标 + 30dp 下载按钮）
 * 动效：入场 46dp 位移 + 0.90 缩放 + 560ms + 56ms 错开
 *      按压 0.88 缩放 + 0.72 变暗
 */
@Composable
fun AppStoreTab(nav: NavController) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var apps by remember { mutableStateOf<List<AppOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var page by remember { mutableIntStateOf(0) }
    var catIdx by remember { mutableIntStateOf(0) }
    var sortIdx by remember { mutableIntStateOf(0) }
    var confirmApp by remember { mutableStateOf<AppOut?>(null) }

    val cats = listOf("全部", "游戏", "工具", "社交", "影音", "阅读", "其他")
    val sorts = listOf("最新", "最热", "下载最多")
    val pageSize = 20

    suspend fun load(reset: Boolean) {
        if (reset) { page = 0; hasMore = true; loading = true }
        val offset = if (reset) 0 else page * pageSize
        val cat = if (catIdx == 0) "" else cats[catIdx]
        when (val r = safeCall {
            Repo.api.apps(q = "", category = cat, limit = pageSize, offset = offset)
        }) {
            is ApiResult.Ok -> {
                // PAGEFIX_V2: 空页返回时立即停止，避免转圈卡死
                if (r.data.isEmpty()) { hasMore = false; loadingMore = false; loading = false; if (reset) apps = emptyList(); return }
                val base = if (reset) r.data else apps + r.data
                apps = when (sortIdx) {
                    1 -> base.sortedByDescending { it.viewCount }
                    2 -> base.sortedByDescending { it.downloadCount }
                    else -> base
                }
                hasMore = r.data.size >= pageSize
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
            // ── 顶部栏（品牌 + 搜索）──
            QfTopBar(
                brand = "小德社区",
                onSearchClick = { nav.navigate("app_search") },
            )
            // ── 横滑 tab 条 ──
            QfTabBar(
                tabs = cats,
                selectedIndex = catIdx,
                onSelect = { catIdx = it },
            )
            // tab 条底部一条极淡分割线
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(QfSpec.DIVIDER))

            // ── 上传入口行 ──
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "我的上传",
                    fontSize = 12.5.sp,
                    color = QfSpec.BRAND,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable { nav.navigate("app_mine") }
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
                        .clickable { nav.navigate("app_upload") }
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Add, contentDescription = null,
                        tint = Color.White, modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "上传应用", fontSize = 11.5.sp, color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // ── 排序栏 ──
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

            // ── 列表 ──
            when {
                loading && apps.isEmpty() -> {
                    Column(Modifier.fillMaxSize()) {
                        repeat(8) { QfSkeletonRow(it) }
                    }
                }
                apps.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无内容", fontSize = 13.sp, color = QfSpec.TEXT_HINT)
                    }
                }
                else -> {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(apps, key = { _, a -> a.id }) { i, a ->
                            // 瀑布式入场：46dp 位移 + 0.90 缩放 + 56ms 错开
                            Box(qfEnterModifier(i)) {
                                QfAppRow(
                                    name = a.name,
                                    desc = a.summary,
                                    iconUrl = if (a.icon.isBlank()) null
                                    else ApiClient.absUrl(a.icon),
                                    category = a.category.ifBlank { null },
                                    meta = "v" + a.version.ifBlank { "1.0" } +
                                        "  ·  " + fmtSize(a.apkSize),
                                    onDownload = { confirmApp = a },
                                    onClick = { nav.navigate("app_detail/" + a.id) },
                                )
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

    // 下载确认弹窗
    confirmApp?.let { a ->
        AlertDialog(
            onDismissRequest = { confirmApp = null },
            shape = RoundedCornerShape(18.dp),
            containerColor = Color.White,
            title = {
                Text(
                    "下载 " + a.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = QfSpec.TEXT_PRIMARY,
                )
            },
            text = {
                Column {
                    Text("版本：" + a.version.ifBlank { "未知" }, fontSize = 13.sp, color = QfSpec.TEXT_SECONDARY)
                    Spacer(Modifier.height(4.dp))
                    Text("大小：" + fmtSize(a.apkSize), fontSize = 13.sp, color = QfSpec.TEXT_SECONDARY)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "该应用由社区用户上传，请自行甄别风险。",
                        fontSize = 12.sp, color = QfSpec.TEXT_HINT, lineHeight = 18.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmApp = null
                    nav.navigate("app_detail/" + a.id)
                }) { Text("前往详情", color = QfSpec.BRAND_DARK) }
            },
            dismissButton = {
                TextButton(onClick = { confirmApp = null }) {
                    Text("取消", color = QfSpec.TEXT_HINT)
                }
            },
        )
    }
}

private fun fmtSize(b: Int): String {
    if (b <= 0) return "未知"
    return when {
        b < 1024 -> b.toString() + " B"
        b < 1048576 -> String.format("%.1f KB", b / 1024.0)
        b < 1073741824 -> String.format("%.1f MB", b / 1048576.0)
        else -> String.format("%.2f GB", b / 1073741824.0)
    }
}