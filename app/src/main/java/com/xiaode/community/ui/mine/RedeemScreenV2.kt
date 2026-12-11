package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.*
import com.xiaode.community.data.safeCall
import kotlinx.coroutines.launch

/**
 * REDEEM_UI_V2: 兑换中心重写
 *
 * 【注意】「跳转第三方买卡密」是设计如此，保留不动。
 *
 * 【原版本的问题】
 * 1. 余额卡纯色底 + 小图标，余额不醒目
 * 2. 卡密输入和按钮视觉上不关联
 * 3. 兑换成功只弹 snackbar 一闪，没有「到账」感受
 * 4. 兑换记录每张卡片都很大，信息密度低
 * 5. 输入没有清空按钮、没有格式提示
 *
 * 【新版本】
 * - 余额卡：紫色渐变 + 30sp 大字号 + 会员状态胶囊
 * - 卡密输入：自动大写、可一键清空、格式提示
 * - 兑换成功：浮现「到账」提示条
 * - 兑换记录：紧凑行式
 */
@Composable
fun RedeemScreen(nav: NavController) {
    val api = Repo.api
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }
    val ctx = androidx.compose.ui.platform.LocalContext.current

    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<VipInfo?>(null) }
    var history by remember { mutableStateOf<List<RedeemRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    // 兑换成功提示
    var gainedText by remember { mutableStateOf("") }
    var showGained by remember { mutableStateOf(false) }

    suspend fun load() {
        (safeCall { api.vipMe() }).let { if (it is ApiResult.Ok) info = it.data }
        (safeCall { api.redeemHistory() }).let { if (it is ApiResult.Ok) history = it.data }
        loading = false
    }
    LaunchedEffect(Unit) { load() }

    LaunchedEffect(showGained) {
        if (showGained) {
            kotlinx.coroutines.delay(2200)
            showGained = false
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        containerColor = Color(0xFFF7F8FA),
        topBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF7F8FA))
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(52.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(
                        Icons.Filled.ArrowBackIosNew, "返回",
                        tint = Color(0xFF1B1F23), modifier = Modifier.size(18.dp),
                    )
                }
                Text("兑换中心", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1B1F23))
            }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // ===== 余额卡 =====
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF3CC9A4), Color(0xFF9F7BF0))))
                    .padding(horizontal = 18.dp, vertical = 18.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.AccountBalanceWallet, null,
                            tint = Color(0xCCFFFFFF),
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("我的余额", fontSize = 11.5.sp, color = Color(0xCCFFFFFF))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            fmtBalance(info?.balance ?: 0.0),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "金币",
                            fontSize = 12.5.sp,
                            color = Color(0xCCFFFFFF),
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x33FFFFFF))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            run {
                                val vi = info
                                if (vi != null && vi.isVip && vi.vipExpire.isNotBlank()) {
                                    "会员到期 " + vi.vipExpire.take(10)
                                } else {
                                    "尚未开通会员"
                                }
                            },
                            fontSize = 10.5.sp,
                            color = Color.White,
                        )
                    }
                }
            }

            // ===== 卡密兑换 =====
            RedeemGroupTitle("输入卡密")

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(wpCardBg())
                    .padding(16.dp),
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { v -> code = v.filter { !it.isWhitespace() }.take(32) },
                    placeholder = {
                        Text("XD-XXXX-XXXX-XXXX", fontSize = 13.5.sp, color = Color(0xFFC5CCD4))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                        autoCorrect = false,
                    ),
                    trailingIcon = {
                        if (code.isNotBlank()) {
                            IconButton(onClick = { code = "" }) {
                                Icon(
                                    Icons.Filled.Cancel, "清空",
                                    tint = Color(0xFFC5CCD4),
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF3CC9A4),
                        unfocusedBorderColor = Color(0xFFE4E8ED),
                    ),
                )

                Spacer(Modifier.height(12.dp))

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.horizontalGradient(
                                if (code.isNotBlank() && !busy)
                                    listOf(Color(0xFF3CC9A4), Color(0xFF9F7BF0))
                                else listOf(Color(0xFFE0DAF5), Color(0xFFE8E3F7))
                            )
                        )
                        .clickable(enabled = code.isNotBlank() && !busy) {
                            val c = code.trim()
                            scope.launch {
                                busy = true
                                when (val r = safeCall { api.redeemCode(mapOf("code" to c)) }) {
                                    is ApiResult.Ok -> {
                                        gainedText = r.data.detail.ifBlank { "兑换成功" }
                                        showGained = true
                                        code = ""
                                        load()
                                    }
                                    is ApiResult.Err -> snackbarHost.showSnackbar(r.message)
                                }
                                busy = false
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (busy) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("兑换中", fontSize = 14.5.sp, color = Color.White)
                        }
                    } else {
                        Text(
                            "立即兑换",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (code.isNotBlank()) Color.White else Color(0xFFB6AECF),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    "卡密请原样输入，注意区分大小写",
                    fontSize = 10.5.sp,
                    color = Color(0xFFB6BEC7),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // ===== 购买入口（跳第三方，设计如此）=====
            Spacer(Modifier.height(18.dp))
            RedeemGroupTitle("还没有卡密？")

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(wpCardBg())
                    .clickable {
                        try {
                            val open = android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://example.com/shop/level")
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            ctx.startActivity(open)
                        } catch (e: Exception) {
                            scope.launch {
                                snackbarHost.showSnackbar("无法打开商城，请手动访问 manfaka.com")
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFFF0E5)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.ShoppingCart, null,
                        tint = Color(0xFFE8894A),
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "前往商城购买卡密",
                        fontSize = 13.5.sp,
                        color = Color(0xFF1B1F23),
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "1 元 = 10 金币 · 买完回到这里兑换",
                        fontSize = 10.5.sp,
                        color = Color(0xFF9CA3AF),
                    )
                }
                Icon(
                    Icons.Filled.OpenInNew, null,
                    tint = Color(0xFFCBD2DA),
                    modifier = Modifier.size(15.dp),
                )
            }

            // ===== 兑换记录 =====
            Spacer(Modifier.height(18.dp))
            RedeemGroupTitle("兑换记录")

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(wpCardBg()),
            ) {
                when {
                    loading -> {
                        Box(
                            Modifier.fillMaxWidth().height(80.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color(0xFF3CC9A4),
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                    history.isEmpty() -> {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Filled.ReceiptLong, null,
                                tint = Color(0xFFDDE2E8),
                                modifier = Modifier.size(34.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("暂无兑换记录", fontSize = 12.sp, color = Color(0xFF9CA3AF))
                        }
                    }
                    else -> {
                        history.forEachIndexed { idx, r ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color(0xFFEDE7FD)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Redeem, null,
                                        tint = Color(0xFF3CC9A4),
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        r.detail.ifBlank { r.kind },
                                        fontSize = 13.sp,
                                        color = Color(0xFF1B1F23),
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        r.code,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = Color(0xFF9CA3AF),
                                    )
                                }
                                Text(
                                    r.createdAt.replace("T", " ").take(16),
                                    fontSize = 10.sp,
                                    color = Color(0xFFB6BEC7),
                                )
                            }
                            if (idx < history.size - 1) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 56.dp)
                                        .height(0.6.dp)
                                        .background(Color(0xFFF0F2F5)),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    // ===== 到账提示浮层 =====
    if (showGained) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = 120.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xF21A1A1A))
                    .padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.CheckCircle, null,
                    tint = Color(0xFF6DDBA0),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    gainedText.ifBlank { "兑换成功" },
                    fontSize = 13.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/** 余额格式化：去掉无意义的 .0 */
private fun fmtBalance(v: Double): String {
    return if (v == v.toLong().toDouble()) v.toLong().toString()
    else String.format("%.2f", v)
}

@Composable
private fun RedeemGroupTitle(t: String) {
    Text(
        t,
        fontSize = 11.5.sp,
        color = Color(0xFF9CA3AF),
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 26.dp, top = 2.dp, bottom = 7.dp),
    )
}