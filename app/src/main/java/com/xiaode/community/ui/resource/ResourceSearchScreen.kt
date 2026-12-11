package com.xiaode.community.ui.resource

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import kotlinx.coroutines.launch

/** 资源搜索页 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceSearchScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var kw by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<List<ResourceOut>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }

    fun doSearch() {
        val q = kw.trim()
        if (q.isBlank() || loading) return
        loading = true
        scope.launch {
            when (val r = safeCall {
                Repo.api.resources(q = q, category = "", page = 1, size = 30)
            }) {
                is ApiResult.Ok -> result = r.data.items
                is ApiResult.Err -> snackbar.showSnackbar(r.message)
            }
            loading = false
            searched = true
        }
    }

    Scaffold(
        containerColor = Color.White,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(Modifier.background(wpCardBg()).windowInsetsPadding(WindowInsets.statusBars)) {
                Row(
                    Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { nav.popBackStack() }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Filled.ArrowBackIosNew, "返回",
                            tint = ListDS.TextMain, modifier = Modifier.size(19.dp),
                        )
                    }
                    Row(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ListDS.PrimarySoft)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Search, null,
                            tint = ListDS.Primary, modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Box(Modifier.weight(1f)) {
                            if (kw.isEmpty()) {
                                Text("搜索资源名称", fontSize = 14.sp, color = ListDS.TextHint)
                            }
                            BasicTextField(
                                value = kw,
                                onValueChange = { kw = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 14.sp, color = ListDS.TextMain),
                                cursorBrush = SolidColor(ListDS.Primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { doSearch() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (kw.isNotEmpty()) {
                            Icon(
                                Icons.Filled.Close, "清空",
                                tint = ListDS.TextHint,
                                modifier = Modifier.size(16.dp).clickable { kw = "" },
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "搜索",
                        fontSize = 14.sp,
                        color = ListDS.Primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { doSearch() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = ListDS.Divider)
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(wpCardBg())) {
            when {
                loading -> Column(Modifier.padding(top = 14.dp)) {
                    ListContainer { ListSkeleton(5, 90) }
                }
                !searched -> ListEmpty("输入关键词开始搜索")
                result.isEmpty() -> ListEmpty("没有找到相关资源")
                else -> LazyColumn(contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)) {
                    item {
                        ListContainer {
                            Text(
                                "找到 ${result.size} 个资源",
                                fontSize = 12.sp,
                                color = ListDS.TextHint,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    itemsIndexed(result, key = { _, it -> it.id }) { _, r ->
                        ListContainer {
                            ResListCard(
                                id = r.id,
                                name = r.name,
                                meta = listOfNotNull(
                                    r.category.takeIf { it.isNotBlank() },
                                    if (r.resType == "link") "外链"
                                    else if (r.fileSize > 0) fmtSearchSize(r.fileSize) else null,
                                    "${r.downloadCount} 次下载",
                                ).joinToString(" · "),
                                cover = r.cover,
                                resType = r.resType,
                                isPaid = r.isPaid,
                                bookmarked = false,
                                onOpen = { nav.navigate("resource_detail/${r.id}") },
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun fmtSearchSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1024 -> String.format("%.2f GB", mb / 1024)
        mb >= 1 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb)
    }
}
