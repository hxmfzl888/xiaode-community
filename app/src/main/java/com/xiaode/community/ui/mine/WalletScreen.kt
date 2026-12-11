package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*

/** 我的钱包：金币余额 / 小德币 / 收支流水 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current

    var wallet by remember { mutableStateOf<WalletInfo?>(null) }
    var account by remember { mutableStateOf<AccountInfo?>(null) }
    var loading by remember { mutableStateOf(true) }
    var showAll by remember { mutableStateOf(false) }

    suspend fun load() {
        safeCall { Repo.api.wallet() }.let { if (it is ApiResult.Ok) wallet = it.data }
        safeCall { Repo.api.tipAccount() }.let { if (it is ApiResult.Ok) account = it.data }
        loading = false
    }
    LaunchedEffect(Unit) { load() }

    val primary = Color(0xFF3CC9A4)
    val coin = wallet?.coin ?: WalletCoinPart()
    val xd = wallet?.xd ?: WalletXdPart()
    val logs = account?.logs ?: emptyList()
    val shownLogs = if (showAll) logs else logs.take(8)

    Scaffold(
        containerColor = Color(0xFFF7F8FA),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Surface(color = Color.White) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(56.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            Icons.Filled.ArrowBackIosNew, "返回",
                            tint = Color(0xFF111827),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Text(
                        "我的钱包",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF111827),
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        scope.launch {
                            loading = true
                            load()
                            snackbar.showSnackbar("已刷新")
                        }
                    }) {
                        Icon(
                            Icons.Filled.Refresh, null,
                            tint = primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
    ) { pad ->
        if (loading) {
            Box(Modifier.padding(pad).fillMaxSize()) { LoadingBox() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // ===== 金币主卡 =====
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, RoundedCornerShape(20.dp), spotColor = primary.copy(alpha = 0.28f))
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF3CC9A4), Color(0xFFA78BFA), Color(0xFF60A5FA))
                            )
                        )
                        .padding(20.dp),
                ) {
                    // 装饰光斑
                    Box(
                        Modifier
                            .size(130.dp)
                            .offset(x = 200.dp, y = (-40).dp)
                            .clip(CircleShape)
                            .background(Color(0x22FFFFFF)),
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x33FFFFFF)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.MonetizationOn, null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "金币余额",
                                fontSize = 13.sp,
                                color = Color(0xEEFFFFFF),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                fmtNum(coin.balanceCents),
                                fontSize = 34.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "金币",
                                fontSize = 13.sp,
                                color = Color(0xCCFFFFFF),
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "≈ ${String.format("%.2f", coin.balance)} 元  ·  1 元 = ${coin.coinPerYuan} 金币",
                            fontSize = 11.5.sp,
                            color = Color(0xCCFFFFFF),
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WalletActionBtn("充值", Icons.Filled.AddCircle, solid = true) {
                                nav.navigate("redeem")
                            }
                            WalletActionBtn("兑换", Icons.Filled.CardGiftcard, solid = false) {
                                nav.navigate("redeem")
                            }
                            WalletActionBtn("记录", Icons.Filled.ReceiptLong, solid = false) {
                                showAll = true
                            }
                        }
                    }
                }
            }

            // ===== 小德币卡 =====
            item {
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(wpCardBg())
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFFF3E0)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.AccountBalance, null,
                                tint = Color(0xFFF2994A),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "小德币 XD",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF111827),
                            )
                            Text(
                                if (xd.bound) "已绑定：${xd.bankUsername}"
                                else "未绑定小德银行",
                                fontSize = 11.5.sp,
                                color = if (xd.bound) Color(0xFF6B7280) else Color(0xFFF2994A),
                            )
                        }
                        if (xd.bound) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    String.format("%.2f", xd.balance),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF2994A),
                                )
                                Text(
                                    "XD",
                                    fontSize = 10.sp,
                                    color = Color(0xFF9CA3AF),
                                )
                            }
                        } else {
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFF3CC9A4))
                                    .clickable {
                                        if (xd.bankBindUrl.isNotBlank()) {
                                            try {
                                                ctx.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(xd.bankBindUrl))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            } catch (e: Exception) {
                                                scope.launch { snackbar.showSnackbar("无法打开银行页面") }
                                            }
                                        } else {
                                            scope.launch { snackbar.showSnackbar("银行链接暂不可用") }
                                        }
                                    }
                                    .padding(horizontal = 13.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    "去绑定",
                                    fontSize = 11.5.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                    if (xd.bound) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF3F4F6))
                        Spacer(Modifier.height(11.dp))
                        // SWAP_ENTRY: 兑换比例行 —— 可点进互换页
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "兑换比例：1 XD = ${xd.rateToCoin.toInt()} 金币",
                                fontSize = 11.5.sp,
                                color = Color(0xFF9CA3AF),
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF3F0FF))
                                    .clickable { nav.navigate("swap") }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    "立即兑换",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF3CC9A4),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (xd.bankHomeUrl.isNotBlank()) "去银行 ›" else "",
                                fontSize = 11.5.sp,
                                color = Color(0xFF3CC9A4),
                                modifier = Modifier.clickable {
                                    if (xd.bankHomeUrl.isNotBlank()) {
                                        try {
                                            ctx.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(xd.bankHomeUrl))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        } catch (e: Exception) { }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // ===== 收支统计 =====
            item {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(wpCardBg())
                        .padding(vertical = 15.dp),
                ) {
                    StatMini("总支出", "${account?.totalOut ?: 0}", Color(0xFFEF4444), Modifier.weight(1f))
                    Box(
                        Modifier.width(1.dp).height(28.dp).background(Color(0xFFF3F4F6))
                    )
                    StatMini("总收入", "${account?.totalIn ?: 0}", Color(0xFF34C759), Modifier.weight(1f))
                    Box(
                        Modifier.width(1.dp).height(28.dp).background(Color(0xFFF3F4F6))
                    )
                    StatMini("流水笔数", "${logs.size}", primary, Modifier.weight(1f))
                }
            }

            // ===== 流水列表 =====
            item {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "收支明细",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111827),
                    )
                    Spacer(Modifier.weight(1f))
                    if (logs.size > 8) {
                        Text(
                            if (showAll) "收起" else "查看全部",
                            fontSize = 12.sp,
                            color = primary,
                            modifier = Modifier.clickable { showAll = !showAll },
                        )
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(wpCardBg())
                            .padding(vertical = 34.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF7F8FA)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.ReceiptLong, null,
                                tint = Color(0xFFC7CBD3),
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.height(11.dp))
                        Text(
                            "还没有收支记录",
                            fontSize = 12.5.sp,
                            color = Color(0xFF9CA3AF),
                        )
                    }
                }
            } else {
                item {
                    Spacer(Modifier.height(10.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(wpCardBg()),
                    ) {
                        shownLogs.forEachIndexed { i, lg ->
                            LogRow(lg)
                            if (i < shownLogs.size - 1) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = Color(0xFFF3F4F6),
                                    modifier = Modifier.padding(start = 58.dp),
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(26.dp)) }
        }
    }
}

@Composable
private fun WalletActionBtn(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    solid: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (solid) Color.White else Color(0x33FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon, null,
            tint = if (solid) Color(0xFF3CC9A4) else Color.White,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (solid) Color(0xFF3CC9A4) else Color.White,
        )
    }
}

@Composable
private fun StatMini(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = tint,
        )
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 11.sp, color = Color(0xFF9CA3AF))
    }
}

@Composable
private fun LogRow(lg: BalanceLogItem) {
    val income = lg.delta > 0
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (income) Color(0x1410B981) else Color(0x14EF4444)
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (income) Icons.Filled.SouthWest else Icons.Filled.NorthEast,
                null,
                tint = if (income) Color(0xFF34C759) else Color(0xFFEF4444),
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                lg.detail.ifBlank { kindLabel(lg.kind) },
                fontSize = 13.5.sp,
                color = Color(0xFF111827),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                lg.createdAt.replace("T", " ").take(16),
                fontSize = 11.sp,
                color = Color(0xFF9CA3AF),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                (if (income) "+" else "") + "${lg.delta}",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (income) Color(0xFF34C759) else Color(0xFFEF4444),
            )
            if (lg.balanceAfter != 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    "余额 ${lg.balanceAfter}",
                    fontSize = 10.5.sp,
                    color = Color(0xFFB0B5C0),
                )
            }
        }
    }
}

private fun kindLabel(kind: String): String = when (kind) {
    "tip" -> "打赏"
    "receive_tip" -> "收到打赏"
    "buy_app" -> "购买应用"
    "buy_resource" -> "购买资源"
    "sign_in" -> "每日签到"
    "vip" -> "会员购买"
    "redeem" -> "兑换商品"
    "admin" -> "管理员调整"
    "task" -> "任务奖励"
    else -> "金币变动"
}

/** 金币数格式化：1 万以上显示为 1.2万 */
internal fun fmtNum(v: Int): String {
    return if (v >= 10000) String.format("%.1f万", v / 10000.0) else "$v"
}
