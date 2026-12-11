package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.Repo
import com.xiaode.community.data.safeCall
import com.xiaode.community.ui.common.LoadingBox
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.*
import kotlinx.coroutines.launch

/**
 * SWAP_UI_V1: 金币 <-> 小德币 互换
 * 规则：1 小德币 = 1 元 = 10 金币
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwapScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val primary = Color(0xFF3CC9A4)

    var coinCents by remember { mutableStateOf(0) }
    var xdBalance by remember { mutableStateOf(0.0) }
    var bound by remember { mutableStateOf(false) }
    var rate by remember { mutableStateOf(10.0) }
    var rateText by remember { mutableStateOf("1 小德币 ≈ 10.00 金币") }
    var rateOnline by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }

    // 方向：true = 金币→小德币，false = 小德币→金币
    var coin2xd by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }

    suspend fun load() {
        // SWAP_RATE_APP_V1: 用 swap-info 一次拿余额 + 实时汇率
        when (val r = safeCall { Repo.api.swapInfo() }) {
            is ApiResult.Ok -> {
                coinCents = r.data.coinCents
                xdBalance = r.data.xdBalance
                bound = r.data.xdBound
                rate = if (r.data.coinPerXd > 0) r.data.coinPerXd else 10.0
                rateText = r.data.rateText.ifBlank {
                    String.format("1 小德币 ≈ %.2f 金币", rate)
                }
                rateOnline = r.data.rateOnline
            }
            else -> {
                // 降级：汇率拿不到时退回 wallet
                when (val w = safeCall { Repo.api.wallet() }) {
                    is ApiResult.Ok -> {
                        coinCents = w.data.coin.balanceCents
                        xdBalance = w.data.xd.balance
                        bound = w.data.xd.bound
                    }
                    else -> {}
                }
            }
        }
        loading = false
    }
    LaunchedEffect(Unit) { load() }

    val coinBalance = coinCents / 100.0
    val inputNum = input.toIntOrNull() ?: 0
    // SWAP_RATE_APP_V1: 任意正整数，用实时汇率换算
    val validAmount = inputNum > 0
    val xdAmount = if (rate > 0) inputNum / rate else inputNum / 10.0

    val canSubmit = validAmount && bound && !submitting && (
        if (coin2xd) inputNum <= coinBalance else xdAmount <= xdBalance
    )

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
                        "金币兑换", fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold, color = Color(0xFF111827),
                    )
                }
            }
        },
    ) { pad ->
        if (loading) {
            Box(Modifier.padding(pad).fillMaxSize()) { LoadingBox() }
            return@Scaffold
        }

        Column(
            Modifier.padding(pad).fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // ── 余额卡片 ──
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF3CC9A4), Color(0xFFA78BFA))
                        )
                    )
                    .padding(18.dp),
            ) {
                Column {
                    Text("我的余额", fontSize = 12.5.sp, color = Color(0xCCFFFFFF))
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text("金币", fontSize = 11.sp, color = Color(0xB3FFFFFF))
                            Spacer(Modifier.height(2.dp))
                            Text(
                                String.format("%.2f", coinBalance),
                                fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text("小德币", fontSize = 11.sp, color = Color(0xB3FFFFFF))
                            Spacer(Modifier.height(2.dp))
                            Text(
                                String.format("%.2f", xdBalance),
                                fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 未绑定提示
            if (!bound) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFFF3E0)).padding(14.dp),
                ) {
                    Column {
                        Text(
                            "还没有绑定小德银行",
                            fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE8890C),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "绑定后才能金币与小德币互换",
                            fontSize = 11.5.sp, color = Color(0xFFB57A2E),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            // ── 方向切换 ──
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(wpCardBg()).padding(6.dp),
            ) {
                DirectionTab("金币 → 小德币", coin2xd, Modifier.weight(1f)) {
                    coin2xd = true; input = ""
                }
                DirectionTab("小德币 → 金币", !coin2xd, Modifier.weight(1f)) {
                    coin2xd = false; input = ""
                }
            }

            Spacer(Modifier.height(16.dp))

            // ── 输入 ──
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(wpCardBg()).padding(16.dp),
            ) {
                Column {
                    Text(
                        if (coin2xd) "输入要花掉的金币" else "输入要换成的金币",
                        fontSize = 12.5.sp, color = Color(0xFF6B7280),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = input,
                            onValueChange = { v ->
                                input = v.filter { it.isDigit() }.take(9)
                            },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("输入金币数量", color = Color(0xFFB0B7C3)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = primary,
                                unfocusedIndicatorColor = Color(0xFFE5E7EB),
                            ),
                            singleLine = true,
                        )
                        Text(
                            "金币", fontSize = 13.sp, color = Color(0xFF6B7280),
                        )
                    }

                    if (input.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFFF3F0FF)).padding(11.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (coin2xd) "将得到" else "将消耗",
                                    fontSize = 12.5.sp, color = Color(0xFF6B7280),
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    String.format("%.2f 小德币", xdAmount),
                                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    color = primary,
                                )
                            }
                        }
                        if (!validAmount && inputNum > 0) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                rateText + if (rateOnline) "" else "（离线汇率）",
                                fontSize = 11.5.sp, color = Color(0xFFEB5757),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "兑换比例：1 小德币 = 10 金币",
                fontSize = 11.5.sp, color = Color(0xFF9CA3AF),
                modifier = Modifier.padding(start = 4.dp),
            )

            Spacer(Modifier.weight(1f))

            // ── 提交按钮 ──
            Box(
                Modifier.fillMaxWidth().height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (canSubmit) primary else Color(0xFFD9D5F2))
                    .clickable(enabled = canSubmit) {
                        submitting = true
                        scope.launch {
                            val res = safeCall {
                                Repo.api.swap(
                                    SwapIn(
                                        direction = if (coin2xd) "coin2xd" else "xd2coin",
                                        amount = inputNum,
                                    )
                                )
                            }
                            submitting = false
                            when (res) {
                                is ApiResult.Ok -> {
                                    snackbar.showSnackbar(res.data.msg.ifBlank { "兑换成功" })
                                    input = ""
                                    load()
                                    XiaodeApp.markCoinDirty()
                                }
                                is ApiResult.Err -> snackbar.showSnackbar(res.message)
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        color = Color.White, strokeWidth = 2.dp,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.SwapHoriz, null,
                            tint = if (canSubmit) Color.White else Color(0xFF9C98C0),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (coin2xd) "确认兑换成小德币" else "确认兑换成金币",
                            fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                            color = if (canSubmit) Color.White else Color(0xFF9C98C0),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun DirectionTab(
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
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active) Color.White else Color(0xFF6B7280),
        )
    }
}