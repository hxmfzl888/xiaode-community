package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.PhKind
import com.xiaode.community.ui.common.KindPlaceholderFill
import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.data.*
import kotlinx.coroutines.delay

private val P_PRI = Color(0xFF3CC9A4)
private val P_SOFT = Color(0xFFF0FBF7)
private val T1 = Color(0xFF111827)
private val T3 = Color(0xFF9CA3AF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(nav: NavController, isResource: Boolean = false) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var cats by remember { mutableStateOf(listOf("全部")) }
    var selCat by remember { mutableIntStateOf(0) }
    var apps by remember { mutableStateOf<List<AppOut>>(emptyList()) }
    var res by remember { mutableStateOf<List<ResourceOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var page by remember { mutableIntStateOf(1) }
    val pageSize = 20
    val title = if (isResource) "资源分类" else "软件分类"

    LaunchedEffect(isResource) {
        cats = if (isResource) {
            when (val r = safeCall { Repo.api.resCategories() }) {
                is ApiResult.Ok -> listOf("全部") + r.data.items
                is ApiResult.Err -> listOf("全部", "软件工具", "游戏", "素材模板", "学习资料", "源码脚本")
            }
        } else {
            listOf("全部", "游戏", "工具", "社交", "影音", "阅读", "其他")
        }
    }

    suspend fun load(reset: Boolean) {
        if (reset) { page = 1; hasMore = true; loading = true }
        val p = if (reset) 1 else page
        val c = if (selCat == 0) "" else cats.getOrElse(selCat) { "" }
        if (isResource) {
            when (val r = safeCall { Repo.api.resources(q = "", category = c, page = p, size = pageSize) }) {
                is ApiResult.Ok -> {
                    res = if (reset) r.data.items else res + r.data.items
                    hasMore = r.data.hasMore
                    if (hasMore) page = p + 1
                }
                is ApiResult.Err -> { if (reset) snackbar.showSnackbar(r.message); hasMore = false }
            }
        } else {
            when (val r = safeCall { Repo.api.apps(q = "", category = c, limit = pageSize, offset = (p - 1) * pageSize) }) {
                is ApiResult.Ok -> {
                    apps = if (reset) r.data else apps + r.data
                    hasMore = r.data.size >= pageSize
                    if (hasMore) page = p + 1
                }
                is ApiResult.Err -> { if (reset) snackbar.showSnackbar(r.message); hasMore = false }
            }
        }
        loading = false
        loadingMore = false
    }

    LaunchedEffect(selCat, cats.size, isResource) {
        if (cats.isNotEmpty()) load(true)
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last to listState.layoutInfo.totalItemsCount
        }.collect { (last, total) ->
            if (!loading && !loadingMore && hasMore && total > 0 && last >= total - 3) {
                loadingMore = true
                load(false)
            }
        }
    }

    Scaffold(
        containerColor = wpCardBg(),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(wpCardBg())) {
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { nav.popBackStack() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.ArrowBackIosNew, "返回", tint = T1, modifier = Modifier.size(18.dp))
                }
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = T1)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(P_SOFT),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = { nav.navigate(if (isResource) "resource_search" else "app_search") }) {
                        Icon(Icons.Filled.Search, "搜索", tint = P_PRI, modifier = Modifier.size(19.dp))
                    }
                }
            }
            Row(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(0.26f).background(Color(0xFFF7F8FA)),
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                        cats.forEachIndexed { i, name ->
                            val sel = i == selCat
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) P_SOFT else Color.Transparent)
                                    .clickable { selCat = i }
                                    .padding(vertical = 11.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    name, fontSize = 13.sp,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (sel) P_PRI else Color(0xFF4B5563),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (loading) {
                        Column(Modifier.padding(10.dp)) {
                            repeat(6) {
                                Box(Modifier.fillMaxWidth().height(64.dp).padding(vertical = 5.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF3F4F6)))
                            }
                        }
                    } else if ((isResource && res.isEmpty()) || (!isResource && apps.isEmpty())) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.Inbox, null, tint = Color(0xFFCBD0D8), modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("暂无资源", fontSize = 13.sp, color = T3)
                        }
                    } else {
                        LazyColumn(state = listState, contentPadding = PaddingValues(start = 10.dp, end = 12.dp, top = 4.dp, bottom = 20.dp)) {
                            if (isResource) {
                                itemsIndexed(res, key = { _, it -> it.id }) { _, r ->
                                    CatRow(
                                        name = r.name, icon = r.cover, iconFallback = r.resType,
                                        author = r.uploaderName, category = r.category,
                                        summary = if (r.resType == "link") "外链资源" else r.summary.ifBlank { "资源文件" },
                                        onClick = { nav.navigate("resource_detail/" + r.id) },
                                    )
                                }
                            } else {
                                itemsIndexed(apps, key = { _, it -> it.id }) { _, a ->
                                    CatRow(
                                        name = a.name, icon = a.icon, iconFallback = "",
                                        author = a.uploaderName, category = a.category,
                                        summary = a.summary.ifBlank { "应用" },
                                        onClick = { nav.navigate("app_detail/" + a.id) },
                                    )
                                }
                            }
                            item { ListFooter(loadingMore, hasMore, false) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatRow(
    name: String, icon: String, iconFallback: String,
    author: String, category: String, summary: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(P_SOFT),
            contentAlignment = Alignment.Center,
        ) {
            if (icon.isNotBlank()) {
                AsyncImage(
                    model = ApiClient.absUrl(icon), contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else if (iconFallback.isNotBlank()) {
                Icon(ResTypeStyle.icon(iconFallback), null, tint = ResTypeStyle.fg(iconFallback), modifier = Modifier.size(22.dp))
            } else {
                KindPlaceholderFill(PhKind.CATEGORY)
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            MarqueeName(name)
            if (author.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(author, fontSize = 13.sp, color = T3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (category.isNotBlank()) {
                    Box(
                        Modifier.clip(RoundedCornerShape(4.dp)).background(P_SOFT).padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(category, fontSize = 9.5.sp, color = P_PRI, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.width(5.dp))
                }
                Text(summary, fontSize = 11.5.sp, color = T3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MarqueeName(name: String) {
    var paused by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val needScroll = name.length > 9
    LaunchedEffect(name, paused) {
        if (!needScroll) {
            scrollState.scrollTo(0)
            return@LaunchedEffect
        }
        while (!paused) {
            delay(1800)
            if (paused) break
            scrollState.animateScrollTo(scrollState.maxValue)
            delay(800)
            if (paused) break
            scrollState.animateScrollTo(0)
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .horizontalScroll(scrollState, enabled = !needScroll)
            
    ) {
        Text(
            name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = T1,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
        )
    }
}
