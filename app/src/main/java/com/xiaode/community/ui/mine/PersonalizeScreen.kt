package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.ApiClient
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.Repo
import com.xiaode.community.data.safeCall
import com.xiaode.community.ui.common.LoadingBox
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.WorkspacePremium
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

/**
 * PERSONALIZE_V1: 个性化中心
 *
 * 汇总两类装扮：
 *  1. 头像框（avatar_frames）
 *  2. 勋章 / 称呼（medal）
 *
 * 入口：我的 → 个性化
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizeScreen(nav: NavController) {
    val primary = Color(0xFF3CC9A4)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var tab by remember { mutableStateOf(0) }   // 0=头像框 1=勋章
    var frames by remember { mutableStateOf<List<FrameOut>>(emptyList()) }
    var coinBalance by remember { mutableStateOf(0.0) }
    var loading by remember { mutableStateOf(true) }
    var busyId by remember { mutableStateOf(-1) }

    suspend fun load() {
        safeCall { Repo.api.frames() }.let {
            if (it is ApiResult.Ok) frames = it.data
        }
        safeCall { Repo.api.wallet() }.let {
            if (it is ApiResult.Ok) coinBalance = it.data.coin.balance
        }
        loading = false
    }
    LaunchedEffect(Unit) { load() }

    Scaffold(
        containerColor = Color(0xFFF7F8FA),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Surface(color = Color.White) {
                Row(
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(56.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            Icons.Filled.ArrowBackIosNew, "返回",
                            tint = Color(0xFF111827), modifier = Modifier.size(19.dp),
                        )
                    }
                    Text(
                        "个性化", fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold, color = Color(0xFF111827),
                    )
                    Spacer(Modifier.weight(1f))
                    // 金币余额
                    Box(
                        Modifier.padding(end = 14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFFFF3E0))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "🪙 ${String.format("%.2f", coinBalance)}",
                            fontSize = 12.sp, color = Color(0xFFE8890C),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            // ── Tab ──
            Row(
                Modifier.fillMaxWidth().background(wpCardBg())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                TabBtn("头像框", tab == 0, Modifier.weight(1f)) { tab = 0 }
                TabBtn("勋章 / 称呼", tab == 1, Modifier.weight(1f)) { tab = 1 }
            }
            if (loading) {
                Box(Modifier.fillMaxSize()) { LoadingBox() }
            } else when (tab) {
                0 -> {
                    // ═══ 头像框 ═══
                    if (frames.isEmpty()) {
                        EmptyHint("暂无可用的头像框")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(frames) { f ->
                                FrameCell(
                                    frame = f,
                                    busy = busyId == f.id,
                                    onBuy = {
                                        busyId = f.id
                                        scope.launch {
                                            when (val r = safeCall { Repo.api.buyFrame(f.id) }) {
                                                is ApiResult.Ok -> {
                                                    snackbar.showSnackbar("购买成功")
                                                    load()
                                                    XiaodeApp.markCoinDirty()
                                                }
                                                is ApiResult.Err ->
                                                    snackbar.showSnackbar(r.message)
                                            }
                                            busyId = -1
                                        }
                                    },
                                    onWear = {
                                        busyId = f.id
                                        scope.launch {
                                            // 佩戴中 → 摘下（传 0）
                                            val targetId = if (f.wearing) 0 else f.id
                                            when (val r = safeCall { Repo.api.wearFrame(targetId) }) {
                                                is ApiResult.Ok -> {
                                                    snackbar.showSnackbar(
                                                        if (f.wearing) "已摘下" else "已佩戴"
                                                    )
                                                    load()
                                                }
                                                is ApiResult.Err ->
                                                    snackbar.showSnackbar(r.message)
                                            }
                                            busyId = -1
                                        }
                                    },
                                )
                            }
                            item {
                                Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Text(
                                        "提示：头像框会在个人主页、评论区展示",
                                        fontSize = 11.sp, color = Color(0xFF9CA3AF),
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {
                    // ═══ 勋章 / 称呼 ═══
                    Column(
                        Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MenuCard(
                            icon = Icons.Filled.WorkspacePremium,
                            title = "我的勋章",
                            subtitle = "佩戴已获得的勋章",
                            color = primary,
                        ) { nav.navigate("medal_wear") }

                        MenuCard(
                            icon = Icons.Filled.AutoAwesome,
                            title = "勋章商店",
                            subtitle = "用金币购买勋章特效",
                            color = Color(0xFFE8890C),
                        ) { nav.navigate("medal_shop") }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            "更多装扮（动态背景、称号特效）即将上线",
                            fontSize = 11.sp, color = Color(0xFF9CA3AF),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FrameCell(
    frame: FrameOut,
    busy: Boolean,
    onBuy: () -> Unit,
    onWear: () -> Unit,
) {
    val primary = Color(0xFF3CC9A4)
    val owned = frame.owned || frame.price <= 0

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // 圆形预览
        Box(
            Modifier.size(86.dp),
            contentAlignment = Alignment.Center,
        ) {
            // 底头像（占位）
            Box(
                Modifier.size(60.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0xFFE9E5FF)),
                contentAlignment = Alignment.Center,
            ) {
                Text("头", fontSize = 20.sp, color = primary, fontWeight = FontWeight.Bold)
            }
            // 框
            if (frame.image.isNotBlank()) {
                AsyncImage(
                    model = ApiClient.absUrl(frame.image),
                    contentDescription = frame.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(86.dp),
                )
            }
            // 佩戴中角标
            if (frame.wearing) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(18.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            frame.name,
            fontSize = 11.5.sp, color = Color(0xFF1B1F23),
            fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(5.dp))

        // 按钮
        val (label, enabled, bg, fg) = when {
            busy -> listOf("处理中…", false, Color(0xFFE5E7EB), Color(0xFF9CA3AF))
            frame.wearing -> listOf("已佩戴", true, Color(0xFFEDE9FF), primary)
            owned -> listOf("佩戴", true, primary, Color.White)
            else -> listOf("${frame.price} 金币", true, Color(0xFFF3F4F6), Color(0xFF6B7280))
        }

        Box(
            Modifier.height(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(bg as Color)
                .clickable(enabled = enabled as Boolean) {
                    if (owned) onWear() else onBuy()
                }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label as String, fontSize = 10.5.sp, color = fg as Color,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
            )
        }
    }
}

@Composable
private fun TabBtn(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = Color(0xFF3CC9A4)
    Box(
        modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, fontSize = 13.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active) Color.White else Color(0xFF6B7280),
        )
    }
}

@Composable
private fun MenuCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(wpCardBg())
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
                .background(color.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1B1F23))
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.5.sp, color = Color(0xFF9CA3AF))
        }
        Text("›", fontSize = 18.sp, color = Color(0xFFC9CED8))
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 13.sp, color = Color(0xFF9CA3AF))
    }
}