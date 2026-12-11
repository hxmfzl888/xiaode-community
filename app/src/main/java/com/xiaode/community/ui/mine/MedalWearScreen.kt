package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import kotlinx.coroutines.launch

private val P = Color(0xFF3CC9A4)
private val PSoft = Color(0xFFF0FBF7)
private val T1 = Color(0xFF111827)
private val T2 = Color(0xFF6B7280)
private val T3 = Color(0xFF9CA3AF)

/** 勋章佩戴管理 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedalWearScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var owned by remember { mutableStateOf<List<String>>(emptyList()) }
    var wearing by remember { mutableStateOf<List<String>>(emptyList()) }
    var roleTag by remember { mutableStateOf("") }
    var isVip by remember { mutableStateOf(false) }
    var honor by remember { mutableStateOf("") }
    var honorStatus by remember { mutableStateOf("none") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var honorDialog by remember { mutableStateOf(false) }

    suspend fun load() {
        safeCall { Repo.api.medalMine() }.let {
            if (it is ApiResult.Ok) {
                owned = it.data.owned
                wearing = it.data.wearing
                roleTag = it.data.roleTag
                honor = it.data.honor
                honorStatus = it.data.honorStatus
            }
        }
        safeCall { Repo.api.profile() }.let {
            if (it is ApiResult.Ok) isVip = it.data.isVip
        }
        loading = false
    }
    LaunchedEffect(Unit) {
        MedalStore.refresh()  // MEDAL_CLOUD_V2: 拉云端勋章目录
        load()
    }

    fun toggle(code: String) {
        if (busy) return
        val next = if (code in wearing) wearing - code
        else {
            if (wearing.size >= 4) {
                scope.launch { snackbar.showSnackbar("最多佩戴 4 个勋章") }
                return
            }
            wearing + code
        }
        busy = true
        scope.launch {
            when (val r = safeCall { Repo.api.medalWear(MedalWearIn(next)) }) {
                is ApiResult.Ok -> wearing = r.data.wearing
                is ApiResult.Err -> snackbar.showSnackbar(r.message)
            }
            busy = false
        }
    }

    Scaffold(
        containerColor = Color.White,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(wpCardBg())
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(
                        Icons.Filled.ArrowBackIosNew, "返回",
                        tint = T1, modifier = Modifier.size(19.dp),
                    )
                }
                Text("我的勋章", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = T1)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(PSoft)
                        .clickable { nav.navigate("medal_shop") }
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Text("勋章商城", fontSize = 11.5.sp, color = P, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(10.dp))
            }
        },
    ) { pad ->
        if (loading) {
            Box(Modifier.padding(pad).fillMaxSize()) { LoadingBox() }
            return@Scaffold
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 佩戴预览
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PSoft)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("佩戴预览", fontSize = 11.5.sp, color = T2)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "我的昵称",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = T1,
                        )
                        Spacer(Modifier.width(6.dp))
                        MedalRow(
                            roleTag = roleTag,
                            isVip = isVip,
                            medals = wearing,
                            honor = if (honorStatus == "approved") honor else "",
                            size = 18.dp,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "已佩戴 ${wearing.size} / 4",
                        fontSize = 11.sp,
                        color = if (wearing.size >= 4) P else T3,
                    )
                }
            }

            // 身份V 说明
            if (roleTag.isNotBlank() || isVip) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFAFAFB))
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            roleTag == "official" -> VBadge("official", 20.dp)
                            roleTag == "tech" -> VBadge("tech", 20.dp)
                            else -> VBadge("vip", 20.dp)
                        }
                        Spacer(Modifier.width(9.dp))
                        Column {
                            Text(
                                when {
                                    roleTag == "official" -> "官方人员 V"
                                    roleTag == "tech" -> "技术人员 V"
                                    else -> "大会员 V"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = T1,
                            )
                            Text(
                                if (roleTag == "official" || roleTag == "tech")
                                    "身份标识，由管理员分配，无需佩戴"
                                else "会员专属，开通期间自动显示",
                                fontSize = 10.5.sp,
                                color = T3,
                            )
                        }
                    }
                }
            }

            // 称呼
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(wpCardBg())
                        .border(0.5.dp, Color(0xFFF3F4F6), RoundedCornerShape(12.dp))
                        .clickable { honorDialog = true }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Sell, null, tint = P, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("我的称呼", fontSize = 13.5.sp, color = T1, fontWeight = FontWeight.Medium)
                        Text(
                            when (honorStatus) {
                                "approved" -> "已通过：$honor"
                                "pending" -> "审核中：$honor"
                                "rejected" -> "未通过，可重新申请"
                                else -> "可申请专属称呼（需审核）"
                            },
                            fontSize = 11.sp,
                            color = when (honorStatus) {
                                "approved" -> Color(0xFF34C759)
                                "pending" -> Color(0xFFF59E0B)
                                "rejected" -> Color(0xFFEF4444)
                                else -> T3
                            },
                        )
                    }
                    Icon(
                        Icons.Filled.ChevronRight, null,
                        tint = Color(0xFFCBD0D8), modifier = Modifier.size(18.dp),
                    )
                }
            }

            // 我的勋章
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    "我的勋章（点击佩戴 / 取下）",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = T1,
                )
            }

            if (owned.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(64.dp).clip(CircleShape).background(Color(0xFFF7F8FA)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.MilitaryTech, null,
                                tint = Color(0xFFCBD0D8), modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("还没有勋章", fontSize = 13.sp, color = T3)
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(P)
                                .clickable { nav.navigate("medal_shop") }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                        ) {
                            Text(
                                "去勋章商城",
                                fontSize = 12.5.sp,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        owned.chunked(4).forEach { row ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                row.forEach { code ->
                                    val art = MedalArt.of(code)
                                    val on = code in wearing
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (on) PSoft else Color(0xFFFAFAFB))
                                            .border(
                                                if (on) 1.4.dp else 0.5.dp,
                                                if (on) P else Color(0xFFF0F0F0),
                                                RoundedCornerShape(12.dp),
                                            )
                                            .clickable { toggle(code) }
                                            .padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        TechMedal(code, 34.dp, art.animated)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            art.name,
                                            fontSize = 9.5.sp,
                                            color = if (on) P else T2,
                                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            if (on) "已佩戴" else "佩戴",
                                            fontSize = 8.5.sp,
                                            color = if (on) P else T3,
                                        )
                                    }
                                }
                                repeat(4 - row.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    // 申请称呼弹窗
    if (honorDialog) {
        var input by remember { mutableStateOf(honor) }
        AlertDialog(
            onDismissRequest = { honorDialog = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = Color.White,
            title = { Text("申请专属称呼", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "最多 6 个字，提交后需管理员审核。审核通过后会显示在你的昵称后面，同时最多带 1 个称呼 + 4 个勋章。",
                        fontSize = 12.sp,
                        color = T2,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= 6) input = it },
                        placeholder = { Text("例如：摸鱼达人", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(11.dp),
                        supportingText = { Text("${input.length}/6", fontSize = 10.sp) },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val t = input.trim()
                        if (t.isBlank()) return@Button
                        scope.launch {
                            when (val r = safeCall { Repo.api.honorApply(mapOf("honor" to t)) }) {
                                is ApiResult.Ok -> {
                                    honor = t
                                    honorStatus = "pending"
                                    honorDialog = false
                                    snackbar.showSnackbar("已提交，等待管理员审核")
                                }
                                is ApiResult.Err -> snackbar.showSnackbar(r.message)
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = P),
                ) { Text("提交申请") }
            },
            dismissButton = {
                TextButton(onClick = { honorDialog = false }) {
                    Text("取消", color = T3)
                }
            },
        )
    }
}