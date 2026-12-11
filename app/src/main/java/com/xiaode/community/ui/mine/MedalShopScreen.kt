package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import kotlinx.coroutines.launch

private val P = Color(0xFF3CC9A4)
private val PSoft = Color(0xFFF0FBF7)
private val T1 = Color(0xFF111827)
private val T2 = Color(0xFF6B7280)
private val T3 = Color(0xFF9CA3AF)

/** 勋章商城 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedalShopScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var myCoin by remember { mutableIntStateOf(0) }
    var owned by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var detail by remember { mutableStateOf<MedalArt?>(null) }
    var loadingOnce by remember { mutableStateOf(false) }

    suspend fun load() {
        // MEDAL_CLOUD_V2: 先拉云端勋章目录，否则 MedalArt.ALL 是空的
        MedalStore.refresh()
        safeCall { Repo.api.wallet() }.let {
            if (it is ApiResult.Ok) myCoin = it.data.coin.balanceCents
        }
        safeCall { Repo.api.medalMine() }.let {
            if (it is ApiResult.Ok) owned = it.data.owned.toSet()
        }
        loading = false
    }
    LaunchedEffect(Unit) { load() }

    fun doBuy(art: MedalArt) {
        if (loadingOnce) return
        loadingOnce = true
        scope.launch {
            when (val r = safeCall { Repo.api.medalBuy(MedalBuyIn(art.code)) }) {
                is ApiResult.Ok -> {
                    owned = owned + art.code
                    myCoin = r.data.balance
                    snackbar.showSnackbar("兑换成功，可到个人主页佩戴")
                    detail = null
                }
                is ApiResult.Err -> snackbar.showSnackbar(r.message)
            }
            loadingOnce = false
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
                Text(
                    "勋章商城",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = T1,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "积分购买，纯装饰无特权",
                    fontSize = 10.5.sp,
                    color = T3,
                    modifier = Modifier.padding(end = 12.dp),
                )
            }
        },
    ) { pad ->
        if (loading) {
            Box(Modifier.padding(pad).fillMaxSize()) { LoadingBox() }
            return@Scaffold
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 金币余额条
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PSoft)
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.MonetizationOn, null,
                        tint = P, modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text("我的金币", fontSize = 12.5.sp, color = T2)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "$myCoin",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = P,
                    )
                }
            }

            items(MedalArt.ALL) { art ->
                val has = art.code in owned
                MedalCard(art, has) { detail = art }
            }

            // 底部提示
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "勋章不定期上新轮换",
                        fontSize = 11.5.sp,
                        color = T3,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "全部勋章为纯装饰，不附带任何权限",
                        fontSize = 10.5.sp,
                        color = Color(0xFFCBD0D8),
                    )
                }
            }
        }
    }

    // 详情弹窗
    detail?.let { art ->
        val has = art.code in owned
        val enough = myCoin >= art.price
        AlertDialog(
            onDismissRequest = { detail = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = Color.White,
            title = null,
            text = {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MedalBigPreview(art.code, 96.dp, true)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        art.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = T1,
                    )
                    if (art.animated) {
                        Spacer(Modifier.height(5.dp))
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(Color(0xFF3CC9A4), Color(0xFFEC4899))))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text("动态", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(
                        art.desc,
                        fontSize = 12.5.sp,
                        color = T2,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(16.dp))
                    // 价格
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.MonetizationOn, null,
                            tint = Color(0xFFF59E0B), modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "${art.price}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = T1,
                        )
                        Spacer(Modifier.width(3.dp))
                        Text("金币", fontSize = 12.sp, color = T2)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "兑换后可到个人主页「勋章佩戴」中佩戴",
                        fontSize = 11.sp,
                        color = T3,
                        textAlign = TextAlign.Center,
                    )
                    if (!enough && !has) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "金币不足，还差 ${art.price - myCoin}",
                            fontSize = 11.5.sp,
                            color = Color(0xFFEF4444),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!has && enough) doBuy(art)
                    },
                    enabled = !has && enough && !loadingOnce,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = P,
                        disabledContainerColor = if (has) Color(0xFF34C759) else Color(0xFFE5E7EB),
                        disabledContentColor = Color.White,
                    ),
                ) {
                    Text(
                        when {
                            has -> "已拥有"
                            !enough -> "金币不足"
                            else -> "确认兑换"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { detail = null },
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                ) {
                    Text("取消", fontSize = 13.5.sp, color = T3)
                }
            },
        )
    }
}

/** 勋章卡片（网格） */
@Composable
private fun MedalCard(art: MedalArt, owned: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.82f)
            .shadow(2.dp, RoundedCornerShape(14.dp), spotColor = Color(0x12000000))
            .clip(RoundedCornerShape(14.dp))
            .background(wpCardBg())
            .border(
                1.dp,
                if (owned) Color(0xFF34C759) else Color(0xFFF3F4F6),
                RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            MedalBigPreview(art.code, 46.dp, true)
            if (owned) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp)) {
                    OwnedCheck(15.dp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            art.name,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = T1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (art.animated) {
            Spacer(Modifier.height(2.dp))
            Text(
                "动态",
                fontSize = 8.sp,
                color = P,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.MonetizationOn, null,
                tint = Color(0xFFF59E0B),
                modifier = Modifier.size(10.dp),
            )
            Spacer(Modifier.width(2.dp))
            Text(
                "${art.price}",
                fontSize = 10.5.sp,
                color = T2,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(if (owned) Color(0x1410B981) else PSoft)
                .padding(horizontal = 12.dp, vertical = 3.dp),
        ) {
            Text(
                if (owned) "已拥有" else "兑换",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (owned) Color(0xFF34C759) else P,
            )
        }
    }
}
