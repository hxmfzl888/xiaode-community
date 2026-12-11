package com.xiaode.community.ui.mine

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import com.xiaode.community.ui.theme.BrandBlue
import kotlinx.coroutines.launch

// ============================================================
// WALLET_UI_V1: 我的钱包 —— 小德币(XD) + 金币
// ============================================================

private val GoldMain = Color(0xFFF5A623)
private val GoldDeep = Color(0xFFE8901A)
private val XdMain = Color(0xFF3CC9A4)
private val XdDeep = Color(0xFF6B4AE8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    var info by remember { mutableStateOf<WalletInfo?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            // REFRESH_STUCK_FIX_V2: 用 finally 保证 loading/refreshing 一定复位
            try {
                when (val r = safeCall { Repo.api.wallet() }) {
                    is ApiResult.Ok -> info = r.data
                    is ApiResult.Err -> snackbar.showSnackbar(r.message)
                }
            } catch (e: Throwable) {
                snackbar.showSnackbar("加载失败，请重试")
            } finally {
                loading = false
                refreshing = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    fun openBank(path: String) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(path)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            scope.launch { snackbar.showSnackbar("无法打开银行页面") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("我的钱包", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        refreshing = true
                        load()
                    }) {
                        Icon(
                            Icons.Filled.Refresh, "刷新",
                            modifier = Modifier.size(20.dp),
                            tint = if (refreshing) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandBlue)
            }
            return@Scaffold
        }

        val w = info ?: WalletInfo()

        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(6.dp))

            // ============ 总览卡 ============
            TotalCard(w)

            Spacer(Modifier.height(16.dp))

            // ============ 金币卡 ============
            CoinCard(
                w = w,
                onClick = {
                    scope.launch { snackbar.showSnackbar("金币明细功能开发中") }
                },
            )

            Spacer(Modifier.height(12.dp))

            // ============ 小德币卡 ============
            XdCard(
                w = w,
                onBind = { openBank(w.xd.bankBindUrl.ifBlank { w.xd.bankHomeUrl }) },
                onOpenBank = { openBank(w.xd.bankHomeUrl) },
            )

            Spacer(Modifier.height(16.dp))

            // ============ 兑换入口 ============
            ExchangeEntry(
                bound = w.xd.bound,
                rate = w.xd.rateToCoin,
                onGo = { openBank(w.xd.bankHomeUrl) },
            )
            Spacer(Modifier.height(10.dp))

            // BANK_LITE_V1: 银行极简版入口
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .clickable {
                        val base = w.xd.bankHomeUrl
                        val lite = if (base.isBlank()) base
                        else base.replace(Regex("/index\\.html$"), "").trimEnd('/') + "/lite.html"
                        openBank(lite)
                    }
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "\u26a1",
                    fontSize = 14.sp,
                    modifier = Modifier.width(24.dp),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "银行极简版",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "老机型 / 页面显示异常时使用",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
                Text(
                    "\u203a",
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "小德币由小德银行发行，可在银行内兑换为金币",
                Modifier.fillMaxWidth(),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}

// ============================================================
// 总览
// ============================================================
@Composable
private fun TotalCard(w: WalletInfo) {
    val totalCoin = w.coin.balance + (if (w.xd.bound) w.xd.balance * w.xd.rateToCoin else 0.0)

    Box(
        Modifier.fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(20.dp), ambientColor = BrandBlue.copy(alpha = 0.3f))
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFF6B4AE8), Color(0xFF8B6BFF), Color(0xFFA78BFA)))
            )
            .padding(20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "总资产",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.82f),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text("折合金币", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.9f))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    fmt2(totalCoin),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "金币",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row {
                MiniStat("金币", fmt2(w.coin.balance), Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(30.dp).background(Color.White.copy(alpha = 0.2f)))
                Spacer(Modifier.width(14.dp))
                MiniStat(
                    "小德币",
                    if (w.xd.bound) fmt4(w.xd.balance) else "未绑定",
                    Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, mod: Modifier = Modifier) {
    Column(mod) {
        Text(label, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(3.dp))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

// ============================================================
// 金币卡
// ============================================================
@Composable
private fun CoinCard(w: WalletInfo, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(GoldMain, GoldDeep))),
            contentAlignment = Alignment.Center,
        ) {
            Text("金", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text("金币", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(
                "1 元 = ${w.coin.coinPerYuan} 金币 · 签到/任务获得",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(fmt2(w.coin.balance), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = GoldDeep)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("明细", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
                Icon(
                    Icons.Filled.ArrowForwardIos, null,
                    Modifier.size(9.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                )
            }
        }
    }
}

// ============================================================
// 小德币卡
// ============================================================
@Composable
private fun XdCard(w: WalletInfo, onBind: () -> Unit, onOpenBank: () -> Unit) {
    val bound = w.xd.bound
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (bound) MaterialTheme.colorScheme.surface
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            )
            .then(if (bound) Modifier.clickable { onOpenBank() } else Modifier)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(
                        if (bound) Brush.linearGradient(listOf(XdMain, XdDeep))
                        else Brush.linearGradient(listOf(Color(0xFFBDBDBD), Color(0xFF9E9E9E)))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text("德", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text("小德币", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (bound) "已绑定银行账号 ${w.xd.bankUsername}" else "尚未绑定小德银行",
                    fontSize = 11.sp,
                    color = if (bound) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                    else Color(0xFFE8901A),
                )
            }
            if (bound) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(fmt4(w.xd.balance), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = XdDeep)
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("去银行", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
                        Icon(
                            Icons.Filled.ArrowForwardIos, null,
                            Modifier.size(9.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        )
                    }
                }
            }
        }

        if (!bound) {
            Spacer(Modifier.height(14.dp))
            Text(
                "小德币由小德银行管理。请先在小德银行绑定本社区账号，绑定后这里会自动显示余额。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onBind,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = XdMain,
                    contentColor = Color.White,
                ),
            ) {
                Icon(Icons.Filled.AccountBalance, null, Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text("去小德银行绑定", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ============================================================
// 兑换入口
// ============================================================
@Composable
private fun ExchangeEntry(bound: Boolean, rate: Double, onGo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BrandBlue.copy(alpha = 0.07f))
            .clickable(enabled = bound) { onGo() }
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.SwapHoriz, null,
            Modifier.size(19.dp),
            tint = if (bound) BrandBlue else BrandBlue.copy(alpha = 0.35f),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "小德币 ⇄ 金币",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (bound) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (bound) "1 小德币 = ${fmt2(rate)} 金币 · 去银行兑换"
                else "绑定银行账号后可兑换",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
        Icon(
            Icons.Filled.ArrowForwardIos, null,
            Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (bound) 0.5f else 0.2f),
        )
    }
}

// ============================================================
// 数字格式化
// ============================================================
private fun fmt2(v: Double): String {
    return String.format("%.2f", v)
}

private fun fmt4(v: Double): String {
    val s = String.format("%.4f", v)
    return s.trimEnd('0').trimEnd('.').ifBlank { "0" }
}
