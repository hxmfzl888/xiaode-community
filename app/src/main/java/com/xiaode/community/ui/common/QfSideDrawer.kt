package com.xiaode.community.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.NoAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.google.gson.Gson
import com.xiaode.community.BuildConfig
import com.xiaode.community.R
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.Repo
import com.xiaode.community.data.UserOut
import com.xiaode.community.data.safeCall
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ══════════ 蓝紫科技风配色 ══════════
private val BG_TOP = Color(0xFF141726)
private val BG_BOTTOM = Color(0xFF1B1630)
private val ACCENT_BLUE = Color(0xFF4F8BFF)
private val ACCENT_PURPLE = Color(0xFF9B6BFF)
private val TEXT_MAIN = Color(0xFFF2F3F8)
private val TEXT_SUB = Color(0xFF8E93A8)
private val ROW_PRESS = Color(0x14FFFFFF)
private val DANGER = Color(0xFFFF7A7A)

/** cubic-bezier(0.22, 1, 0.36, 1) —— 科技感轻微回弹 */
private val EASE_TECH = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * QF_DRAWER_V2: 蓝紫科技风侧边栏
 *
 * 动效（按用户清单，去掉 hover）：
 *   1. 滑入 300ms cubic-bezier(0.22,1,0.36,1) + 淡入 + 右缘光晕
 *   2. 遮罩 0→0.45 同步，点击关闭
 *   3. 条目依次延迟 30ms 入场
 *   4. 按下缩放 0.96 回弹
 *   5. 左侧发光竖条伸展 + 呼吸
 *   6. 红点 2s 呼吸脉动
 *   7. 仅图标模式
 */
@Composable
fun QfSideDrawer(
    nav: NavController,
    onClose: () -> Unit,
    iconOnly: Boolean = false,
) {
    var user by remember {
        mutableStateOf(
            XiaodeApp.store.currentUserJson?.let {
                runCatching { Gson().fromJson(it, UserOut::class.java) }.getOrNull()
            }
        )
    }
    var unread by remember { mutableStateOf(0) }
    var signedToday by remember { mutableStateOf(false) }
    var exp by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        when (val r = safeCall { Repo.api.profile() }) {
            is ApiResult.Ok -> user = r.data
            is ApiResult.Err -> {}
        }
        when (val r = safeCall { Repo.api.notifyUnread() }) {
            is ApiResult.Ok -> unread = r.data.unread
            is ApiResult.Err -> {}
        }
        when (val r = safeCall { Repo.api.tasks() }) {
            is ApiResult.Ok -> {
                signedToday = r.data.signedToday
                exp = r.data.exp
            }
            is ApiResult.Err -> {}
        }
    }

    fun go(route: String) {
        onClose()
        nav.navigate(route)
    }

    val panelW: Dp = if (iconOnly) 74.dp else 300.dp

    // 入场动画
    val slide = remember { Animatable(1f) }
    val fadeIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // DRAWER_DAMPING: 阻尼回弹
        // dampingRatio 越小回弹越明显。0.78 是「有弹性但不抖」的甜点值，
        // 看着像抽屉被推到位后轻轻一顿，而不是硬邦邦停住。
        launch {
            slide.animateTo(
                0f,
                spring(
                    dampingRatio = 0.78f,
                    stiffness = 380f,
                ),
            )
        }
        fadeIn.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
    }

    Box(Modifier.fillMaxSize()) {
        // 遮罩
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.45f * (1f - slide.value) }
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onClose() },
        )

        // 面板容器（多留 26dp 给右缘光晕）
        Box(
            Modifier
                .fillMaxHeight()
                .width(panelW + 26.dp)
                .graphicsLayer {
                    translationX = -(panelW.value + 26f) * slide.value * density
                },
        ) {
            // 右缘光晕
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(26.dp)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = 0.6f * fadeIn.value }
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, ACCENT_PURPLE.copy(alpha = 0.30f)),
                        )
                    ),
            )

            Column(
                Modifier
                    .width(panelW)
                    .fillMaxHeight()
                    .background(Brush.verticalGradient(listOf(BG_TOP, BG_BOTTOM)))
                    .verticalScroll(rememberScrollState()),
            ) {
                // ── 横幅 + 铃铛 ──
                if (!iconOnly) {
                    Box(Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.banner_xiaode),
                            contentDescription = "小德社区",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(148.dp),
                        )
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(56.dp)
                                .background(
                                    Brush.verticalGradient(listOf(Color.Transparent, BG_TOP))
                                ),
                        )
                        DrawerBell(
                            unread = unread,
                            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                            onClick = { go("notifications") },
                        )
                    }
                } else {
                    Box(
                        Modifier.fillMaxWidth().height(68.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        DrawerBell(unread = unread, onClick = { go("notifications") })
                    }
                }

                // ── 用户信息 ──
                if (!iconOnly) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { go("my_profile") }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(user?.avatar.orEmpty(), 50.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                user?.nickname?.takeIf { it.isNotBlank() }
                                    ?: (user?.username ?: "未登录"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TEXT_MAIN,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "UID " + (user?.uid?.takeIf { it.isNotBlank() } ?: "—"),
                                fontSize = 11.5.sp,
                                color = TEXT_SUB,
                            )
                        }
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = TEXT_SUB,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.clickable { go("my_profile") }) {
                            UserAvatar(user?.avatar.orEmpty(), 40.dp)
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                PanelLine()
                Spacer(Modifier.height(6.dp))

                // ── 菜单（依次延迟 30ms 入场）──
                var idx = 0
                fun ni(): Int {
                    val v = idx
                    idx += 1
                    return v
                }

                DRow(ni(), iconOnly, Icons.Filled.AccountBalanceWallet, "我的钱包",
                    if (iconOnly) null else "${user?.balance ?: 0} 金币") { go("wallet") }
                DRow(ni(), iconOnly, Icons.Filled.Style, "个性化",
                    if (iconOnly) null else "头像框 / 勋章") { go("personalize") }
                DRow(ni(), iconOnly, Icons.Filled.WorkspacePremium, "我的勋章",
                    if (iconOnly) null else "佩戴 / 称呼") { go("medal_wear") }
                DRow(ni(), iconOnly, Icons.Filled.MilitaryTech, "等级中心",
                    if (iconOnly) null else "经验 $exp") { go("level") }
                DRow(ni(), iconOnly, Icons.Filled.CheckCircle, "每日签到",
                    if (iconOnly) null else (if (signedToday) "今日已签" else "去签到")) {
                    if (!signedToday) go("level") else onClose()
                }

                DSeparator(iconOnly)

                DRow(ni(), iconOnly, Icons.Filled.Article, "我的帖子") { go("my_moments") }
                DRow(ni(), iconOnly, Icons.Filled.ThumbUp, "我的点赞") { go("my_likes") }
                DRow(ni(), iconOnly, Icons.Filled.Stars, "我的频道") { go("channels") }
                DRow(ni(), iconOnly, Icons.Filled.Favorite, "我的收藏") { go("my_favorites") }
                DRow(ni(), iconOnly, Icons.Filled.Apps, "我的上传") { go("app_mine") }
                DRow(ni(), iconOnly, Icons.Filled.CardGiftcard, "兑换中心",
                    if (iconOnly) null else "金币兑换") { go("redeem") }
                // DL_MOVE_V339: 下载管理已移到应用页 / 资源页，侧边栏移除

                DSeparator(iconOnly)

                DRow(ni(), iconOnly, Icons.Filled.Security, "账户设置",
                    if (iconOnly) null else "密码 / 用户名") { go("security") }
                DRow(ni(), iconOnly, Icons.Filled.SwitchAccount, "切换账号") { go("accounts") }
                DRow(ni(), iconOnly, Icons.Filled.Settings, "设置") { go("settings") }
                DRow(ni(), iconOnly, Icons.Filled.SupportAgent, "小德答疑",
                    if (iconOnly) null else "遇到问题点这里") { go("support") }
                DRow(ni(), iconOnly, Icons.Filled.BugReport, "诊断日志") { go("diag_log") }
                DRow(ni(), iconOnly, Icons.Filled.Info, "关于与更新",
                    if (iconOnly) null else "v${BuildConfig.VERSION_NAME}") { go("about") }
                DRow(ni(), iconOnly, Icons.Filled.NoAccounts, "注销账号",
                    if (iconOnly) null else "永久删除", danger = true) { go("delete_account") }

                // LOGOUT_BTN_V340: 退出登录（之前侧边栏根本没有这个入口！）
                DSeparator(iconOnly)
                DRow(ni(), iconOnly, Icons.Filled.Logout, "退出登录",
                    if (iconOnly) null else "退出当前账号") {
                    com.xiaode.community.XiaodeApp.store.clear()
                    com.xiaode.community.XiaodeApp.syncLoginState()
                    onClose()
                }

                Spacer(Modifier.height(16.dp))

                // 退出登录
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (iconOnly) 14.dp else 16.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x1AFF5A5A))
                        .clickable {
                            XiaodeApp.store.token = null
                            XiaodeApp.store.currentUserJson = null
                            onClose()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (iconOnly) "退" else "退出登录",
                        fontSize = 14.sp,
                        color = DANGER,
                    )
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

// ══════════ 子组件 ══════════

/** 铃铛 + 呼吸红点 */
@Composable
private fun DrawerBell(
    unread: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tr = rememberInfiniteTransition(label = "bell")
    val s by tr.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            tween(2000, easing = LinearEasing),
            RepeatMode.Reverse,
        ),
        label = "dot",
    )
    Box(
        modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(0x66000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Notifications,
            contentDescription = "消息",
            tint = Color.White,
            modifier = Modifier.size(19.dp),
        )
        if (unread > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(7.dp)
                    .graphicsLayer {
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(Color(0xFFFF4D6A)),
            )
        }
    }
}

/** 头像（无头像用默认图） */
@Composable
private fun UserAvatar(url: String, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Color(0x22FFFFFF)),
    ) {
        if (url.isBlank()) {
            Image(
                painter = painterResource(id = R.drawable.avatar_default),
                contentDescription = "头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )
        } else {
            coil.compose.AsyncImage(
                // SIDEBAR_AVATAR_FIX: 必须 absUrl，后端存的是相对路径
                model = com.xiaode.community.data.ApiClient.absUrl(url),
                contentDescription = "头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )
        }
    }
}

/** 菜单条目 */
@Composable
private fun DRow(
    index: Int,
    iconOnly: Boolean,
    icon: ImageVector,
    title: String,
    trailing: String? = null,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(30L * index)
        appear.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed) {
        scale.animateTo(
            if (pressed) 0.96f else 1f,
            tween(150, easing = EASE_TECH),
        )
    }

    val tr = rememberInfiniteTransition(label = "glow")
    val glow by tr.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2000, easing = LinearEasing),
            RepeatMode.Reverse,
        ),
        label = "g",
    )

    val color = if (danger) DANGER else TEXT_MAIN
    val iconColor = if (pressed) ACCENT_PURPLE else if (danger) DANGER else TEXT_SUB

    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 12f * density
                scaleX = scale.value
                scaleY = scale.value
            }
            .padding(horizontal = 10.dp, vertical = 1.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (pressed) ROW_PRESS else Color.Transparent)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(
                    horizontal = if (iconOnly) 0.dp else 12.dp,
                    vertical = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (iconOnly) Arrangement.Center else Arrangement.Start,
        ) {
            if (!iconOnly) {
                // 左侧发光竖条
                Box(
                    Modifier
                        .width(3.dp)
                        .height(if (pressed) 18.dp else 4.dp)
                        .graphicsLayer {
                            alpha = if (pressed) glow else 0.13f
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(Brush.verticalGradient(listOf(ACCENT_BLUE, ACCENT_PURPLE))),
                )
                Spacer(Modifier.width(11.dp))
            }
            Icon(
                icon,
                contentDescription = title,
                tint = iconColor,
                modifier = Modifier.size(19.dp),
            )
            if (!iconOnly) {
                Spacer(Modifier.width(12.dp))
                Text(
                    title,
                    fontSize = 14.sp,
                    color = color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!trailing.isNullOrBlank()) {
                    Text(trailing, fontSize = 11.5.sp, color = TEXT_SUB)
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = Color(0x55FFFFFF),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DSeparator(iconOnly: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (iconOnly) 14.dp else 16.dp, vertical = 7.dp)
            .height(0.6.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0x22FFFFFF), Color.Transparent)
                )
            ),
    )
}

@Composable
private fun PanelLine() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.6.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0x26FFFFFF), Color.Transparent)
                )
            ),
    )
}