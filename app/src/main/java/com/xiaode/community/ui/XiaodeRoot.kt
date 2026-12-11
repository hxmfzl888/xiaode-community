package com.xiaode.community.ui

import com.xiaode.community.ui.common.GlobalDrawer
import com.xiaode.community.ui.common.edgeSwipeToOpenDrawer
import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.xiaode.community.XiaodeApp
import com.xiaode.community.ui.auth.LoginScreen
import com.xiaode.community.ui.appstore.*
import com.xiaode.community.ui.legal.LegalScreen
import com.xiaode.community.ui.legal.LegalType
import com.xiaode.community.ui.chat.ChatTab
import com.xiaode.community.ui.mine.*
import com.xiaode.community.ui.social.*
import com.xiaode.community.ui.square.*
import com.xiaode.community.ui.common.QfAnim
import com.xiaode.community.ui.common.QfSpec
import com.xiaode.community.ui.theme.tr
import com.xiaode.community.ui.theme.XiaodeTheme
import com.xiaode.community.ui.theme.ThemeState
import kotlinx.coroutines.launch

private data class TabItem(val route: String, val label: String, val icon: ImageVector)

// 底栏保持 4 个（频道/工具从广场页广告下方进入）
// I18N_WIDE_V1: Tab 名称走翻译 key，渲染时再取词
private val TABS = listOf(
    TabItem("square", "tab_square", Icons.Filled.Public),
    TabItem("appstore", "tab_apps", Icons.Filled.Apps),
    TabItem("resource_tab", "tab_res", Icons.Filled.Folder),
    TabItem("chat", "tab_chat", Icons.Filled.Chat),
    TabItem("mine", "tab_mine", Icons.Filled.Person),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun XiaodeRoot() {
    XiaodeTheme {
        var forceBlock by remember { mutableStateOf(false) }
        var forceInfo by remember { mutableStateOf<com.xiaode.community.data.VersionInfo?>(null) }
        // IOS_POPUP_V1: 仿 iOS 强制弹窗（后台可开关、按钮行为可配置）
        var iosPopup by remember { mutableStateOf<com.xiaode.community.data.VersionInfo?>(null) }
        // APP_POPUP_MULTI: 多条弹窗
        var popupItem by remember { mutableStateOf<com.xiaode.community.data.PopupItem?>(null) }
        LaunchedEffect(Unit) {
            try {
                val r = com.xiaode.community.data.safeCall { com.xiaode.community.data.Repo.api.popupActive() }
                if (r is com.xiaode.community.data.ApiResult.Ok) {
                    popupItem = r.data.popup
                }
            } catch (_: Throwable) {}
        }
        LaunchedEffect(Unit) {
            when (val r = com.xiaode.community.data.safeCall { com.xiaode.community.data.Repo.api.appVersion() }) {
                is com.xiaode.community.data.ApiResult.Ok -> {
                    val info = r.data
                    // 后台没开弹窗 → 什么都不弹
                    if (!info.popupEnabled) return@LaunchedEffect
                    // 强制模式：旧版必须更新才准用
                    if (info.force && com.xiaode.community.ui.mine.isNewer(info.minVersion, com.xiaode.community.BuildConfig.VERSION_NAME)) {
                        forceInfo = info; forceBlock = true
                    }
                    // 展示仿 iOS 弹窗
                    iosPopup = info
                }
                else -> {}
            }
        }
        // 先弹强制更新（旧版拦截）
        if (forceBlock) {
            com.xiaode.community.ui.mine.ForceUpdateDialog(info = forceInfo, currentVersion = com.xiaode.community.BuildConfig.VERSION_NAME)
            return@XiaodeTheme
        }
        // 再弹仿 iOS 公告窗（可停留，按后台配置的动作执行）
        // APP_POPUP_MULTI: 后台多条弹窗
        popupItem?.let { it1 ->
            androidx.compose.runtime.LaunchedEffect(it1.id) {
                // 记录一下（once 用）
                try { com.xiaode.community.data.safeCall { com.xiaode.community.data.Repo.api.popupSeen(it1.id) } } catch (_: Throwable) {}
            }
            com.xiaode.community.ui.mine.IosPopupItem(item = it1) { popupItem = null }
        }
        iosPopup?.let { inf ->
            com.xiaode.community.ui.mine.IosPopup(
                title = inf.popupTitle.ifBlank { "发现新版本" },
                content = buildString {
                    append(inf.popupContent.ifBlank {
                        inf.notice.ifBlank { "请更新到最新版本后继续使用。" }
                    })
                    if (inf.changelog.isNotBlank()) {
                        append("\n\n更新内容：\n")
                        append(inf.changelog)
                    }
                    if (inf.latestVersion.isNotBlank()) {
                        append("\n\n最新版本：v")
                        append(inf.latestVersion)
                    }
                },
                btn1Text = inf.popupBtn1Text.ifBlank { "立即更新" },
                btn1Action = inf.popupBtn1Action.ifBlank { "update" },
                btn1Url = inf.popupBtn1Url.ifBlank { inf.downloadUrl },
                btn2Text = inf.popupBtn2Text,
                btn2Action = inf.popupBtn2Action.ifBlank { "exit" },
                btn2Url = inf.popupBtn2Url,
                forceExit = inf.popupForceExit,
                onDismiss = { iosPopup = null },
            )
        }
        val nav = rememberNavController()
        // CODE_FILE_V1: 注册全局导航（供浅层作用域外的深层 Composable 使用）
        androidx.compose.runtime.LaunchedEffect(nav) {
            com.xiaode.community.data.GlobalNav.nav = nav
        }
        val backStack by nav.currentBackStackEntryAsState()
        val currentRoute = backStack?.destination?.route
        val tabRoutes = TABS.map { it.route }
        val showBottomBar = currentRoute in tabRoutes
        val loggedIn by XiaodeApp.loginState
        LaunchedEffect(Unit) { XiaodeApp.syncLoginState() }
        if (loggedIn == false) {
            NavHost(navController = nav, startDestination = "login") {
                composable("login") { LoginScreen(nav) { XiaodeApp.syncLoginState() } }
                composable("legal/privacy") { LegalScreen(onBack = { nav.popBackStack() }, type = LegalType.PRIVACY) }
                composable("legal/disclaimer") { LegalScreen(onBack = { nav.popBackStack() }, type = LegalType.DISCLAIMER) }
                // LOGIN_SCAN_FIX_V1: 登录态也要能进扫码页（之前缺失导致点击闪退）
                composable("scan") {
                    com.xiaode.community.ui.scan.ScanScreen(nav)
                }
            }
            return@XiaodeTheme
        }
        val scope = rememberCoroutineScope()
        // BADGE_LOAD_V1: 未读数（聊天 + 通知 合计），底部「消息」图标显示红点
        var unreadTotal by remember { mutableStateOf(0) }
        LaunchedEffect(currentRoute) {
            if (!showBottomBar) return@LaunchedEffect
            var sum = 0
            when (val r = com.xiaode.community.data.safeCall { com.xiaode.community.data.Repo.api.unreadTotal() }) {
                is com.xiaode.community.data.ApiResult.Ok -> sum += r.data.unread
                else -> {}
            }
            when (val r2 = com.xiaode.community.data.safeCall { com.xiaode.community.data.Repo.api.unreadMessages() }) {
                is com.xiaode.community.data.ApiResult.Ok -> sum += r2.data.unread
                else -> {}
            }
            unreadTotal = sum
        }
        val startIndex = TABS.indexOfFirst { it.route == (currentRoute ?: "square") }.coerceAtLeast(0)
        val pagerState = rememberPagerState(initialPage = startIndex) { TABS.size }
        LaunchedEffect(pagerState.settledPage, showBottomBar) {
            if (showBottomBar) {
                val target = TABS[pagerState.settledPage].route
                if (currentRoute != null && currentRoute != target) {
                    nav.navigate(target) {
                        popUpTo("square") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
        com.xiaode.community.ui.common.WallpaperRoot(
            uid = com.xiaode.community.ui.common.currentUid()
        ) {
        Box(
            Modifier
                .fillMaxSize()
                .edgeSwipeToOpenDrawer(
                    enabled = !GlobalDrawer.open
                )
        ) {
            // DL_TOAST_HOST: 全局黑色轻提示宿主

        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    AnimatedBottomBar(
                        tabs = TABS,
                        currentRoute = currentRoute,
                        pagerPage = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                        onSelect = { i -> scope.launch { pagerState.animateScrollToPage(i) } },
                        unread = unreadTotal,
                    )
                }
            }
        ) { padding ->
            if (showBottomBar) {
                // TOUCH_FIX_V2: 原 slowFling 把动画拉到 400-550ms，
                // 导致 Pager 在每个页面挂的 drag 探测器长时间处于活跃状态，
                // 手指轻点会被判定为滑动起始，造成"点不动/要连点"。
                // 改回标准 fling，动画时长由系统默认（约 200ms）负责。
                val touchFling = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                    state = pagerState,
                    pagerSnapDistance = androidx.compose.foundation.pager.PagerSnapDistance.atMost(1),
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.padding(padding),
                    userScrollEnabled = true,
                    pageSpacing = 0.dp,
                    // PERF_FIX_V1: 0 = 只保活当前页（原来是 1，同时存活 3 个全功能页面，
                    // 内存翻倍、GC 频繁、老机型明显卡顿）。
                    // 各 tab 数据有 ViewModel 缓存，切回来不会重新请求，所以不影响体验。
                    beyondBoundsPageCount = 0,
                    flingBehavior = touchFling,
                ) { page ->
                    // TAB_REFRESH_V1: 全页面下拉刷新（清社样式 + 背景模糊）
                    // REFRESH_REAL_V339: 转圈跟真实加载状态走，不再写死 2.1 秒。
                    // 之前 delay(2100) 是假的：数据 0.5s 回来还要空转 1.6s，
                    // 数据 3s 才回来却在 2.1s 就停了 —— 用户感觉「刷新了但没刷新」。
                    val pageScope = androidx.compose.runtime.rememberCoroutineScope()
                    val pageRefreshing = remember { androidx.compose.runtime.mutableStateOf(false) }
                    // REFRESH_V341: 刷新收尾状态机
                    //   refreshing 只由两条路径结束：
                    //     1) inflight 归零（正常结束）
                    //     2) 超时兜底（8 秒，防止某 tab 没汇报 end 导致永久转圈）
                    //   用 generation 区分「同一轮刷新」，避免旧定时器误关新一轮。
                    var refreshGen by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                    // REFRESH_FIX_342: 修复「转圈卡住 / 闪一下就停」
                    //  旧逻辑：onRefresh 先把 refreshGen+1 再 trigger()，此时各 tab
                    //  尚未 begin()，inflight 仍为 0，LaunchedEffect 立即重跑并走进
                    //  【inflight==0 且 refreshing==true】分支 -> delay(320) 就关掉，
                    //  随后 tab 又 begin() 打开 -> 开开关关，视觉上就是卡住。
                    //  修法：引入 armedGen，只有真正见到 inflight>0 之后才允许收尾。
                    // REFRESH_FIX_V1: 必须用 State 读，否则 begin()/end() 变化
                    // 不会触发重组，LaunchedEffect 永远不重跑
                    val inflightNow by com.xiaode.community.ui.common.GlobalRefresh.inflightState
                    var armedGen by remember { androidx.compose.runtime.mutableIntStateOf(-1) }
                    // REFRESH_TIMEOUT_V2: 超时兜底换成「记录时间戳 + 独立常驻协程」
                    // 旧写法 LaunchedEffect(refreshGen) 的问题：
                    //   refreshGen 短时间内被多次 +1 时，每个 LaunchedEffect 都会
                    //   取消上一个协程，导致 delay(8000) 永远走不到结尾，
                    //   pageRefreshing 永远停在 true -> 转圈停不下来。
                    // 新写法：记录本轮刷新开始时间，常驻协程每秒检查一次，
                    //        超过 6 秒无条件关闭，不受 generation 变化影响。
                    var refreshStartAt by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
                    LaunchedEffect(Unit) {
                        while (true) {
                            kotlinx.coroutines.delay(1000)
                            val started = refreshStartAt
                            if (started > 0L && pageRefreshing.value) {
                                if (System.currentTimeMillis() - started > 6000L) {
                                    pageRefreshing.value = false
                                    refreshStartAt = 0L
                                }
                            }
                        }
                    }
                    // 正常结束：已见 inflight>0（armed）后，inflight 归零才收尾
                    LaunchedEffect(inflightNow, refreshGen) {
                        if (refreshGen == 0) return@LaunchedEffect
                        if (inflightNow > 0) {
                            armedGen = refreshGen
                            pageRefreshing.value = true
                        } else if (armedGen == refreshGen && pageRefreshing.value) {
                            kotlinx.coroutines.delay(320)
                            pageRefreshing.value = false
                        }
                    }
                    com.xiaode.community.ui.square.QfRefreshBox(
                        refreshing = pageRefreshing.value,
                        onRefresh = {
                            pageRefreshing.value = true
                            refreshStartAt = System.currentTimeMillis()
                            refreshGen += 1
                            com.xiaode.community.ui.common.GlobalRefresh.trigger()
                        },
                        // REFRESH_V3: 点击模糊区域手动停止刷新
                        // 直接把 pageRefreshing 置 false，
                        // LaunchedEffect(refreshing) 会立刻走收尾动画
                        onStop = {
                            pageRefreshing.value = false
                            refreshGen += 1
                        },
                    ) {
                        when (TABS[page].route) {
                            "square" -> SquareTab(nav)
                            "appstore" -> AppStoreTab(nav)
                            "resource_tab" -> com.xiaode.community.ui.resource.ResourcesTab(nav)
                            "chat" -> ChatTab(nav)
                            "mine" -> MineTab(nav)
                        }
                    }
                }
            } else {
                NavHost(navController = nav, startDestination = "square", modifier = Modifier.padding(padding)) {
                    composable("square") { SquareTab(nav) }
                    composable("appstore") { AppStoreTab(nav) }
                    composable("app_search") { com.xiaode.community.ui.appstore.AppSearchScreen(nav) }
                    composable("frame_shop") { com.xiaode.community.ui.common.FrameShopScreen(onBack = { nav.popBackStack() }) }
                    composable("resource_search") { com.xiaode.community.ui.resource.ResourceSearchScreen(nav) }
                    composable("resource_tab") { com.xiaode.community.ui.resource.ResourcesTab(nav) }
                    // REMOVE_AI_V1: AI 功能已下线（使用率低、易崩溃、占用 CPU/GPU 高）
                    // 保留路由做兼容，直接跳回广场
                    composable("ai") {
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            nav.navigate("square") { popUpTo("square") { inclusive = true } }
                        }
                    }
                    composable("resource_upload") { com.xiaode.community.ui.resource.ResourceUploadScreen(nav) }
                    composable("resource_detail/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> com.xiaode.community.ui.resource.ResourceDetailScreen(nav, e.arguments?.getInt("id") ?: 0) }
                    composable("resource_mine") { com.xiaode.community.ui.resource.ResourceMineScreen(nav) }
                    composable("channels") { ChannelScreen(nav, embedded = true) }
                    composable("tools") { ToolsTab(nav) }
                    composable("chat") { ChatTab(nav) }
                    composable("mine") { MineTab(nav) }
                    composable("user/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> UserProfileScreen(nav, e.arguments?.getInt("id") ?: 0) }
                    // MY_PROFILE_ENTRY_V1: 我的主页（自动取当前用户 id）
                    composable("my_profile") {
                        val myId = XiaodeApp.store.currentUserJson?.let {
                            runCatching { com.google.gson.Gson().fromJson(it, com.xiaode.community.data.UserOut::class.java).id }.getOrDefault(0)
                        } ?: 0
                        UserProfileScreen(nav, myId)
                    }
                    composable("pm/{id}?name={name}", arguments = listOf(navArgument("id") { type = NavType.IntType }, navArgument("name") { type = NavType.StringType; defaultValue = "" })) { e -> PmScreen(nav, e.arguments?.getInt("id") ?: 0, e.arguments?.getString("name") ?: "") }
                    composable("follow_list/{type}") { e -> FollowScreen(nav, e.arguments?.getString("type") ?: "following") }
                    composable("tool_upload") { ToolUploadScreen(nav) }
                    composable("tool_use/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> ToolWebScreen(nav, e.arguments?.getInt("id") ?: 0) }
                    composable("post?channelId={channelId}", arguments = listOf(navArgument("channelId") { type = NavType.IntType; defaultValue = 0 })) { e -> PostScreen(nav, e.arguments?.getInt("channelId") ?: 0) }
                    composable("channels") { ChannelScreen(nav) }
                    // SF_AD_ENTRY 路由：独立进入频道 / 工具页
                    composable("channels_tab") {
                        // CH_CREATE_V3: 改用 ChannelScreen（自带「创建频道 / 加入频道」按钮）
                        androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                            com.xiaode.community.ui.square.ChannelScreen(nav)
                        }
                    }
                    composable("tools_tab") {
                        androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                            com.xiaode.community.ui.square.ToolsTab(nav)
                        }
                    }
                    composable("my_channels") { com.xiaode.community.ui.mine.MyChannelsScreen(nav) }
                    composable("notifications") { NotificationsScreen(nav) }
                    composable(
                        "search?tag={tag}",
                        arguments = listOf(androidx.navigation.navArgument("tag") {
                            type = androidx.navigation.NavType.StringType; defaultValue = ""
                        }),
                    ) { be ->
                        // TAG_SEARCH_V1: 从标签跳进来时自动带关键词
                        SearchScreen(nav, 0, be.arguments?.getString("tag").orEmpty())
                    }
                    composable("channel_detail/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry -> ChannelDetailScreen(nav, entry.arguments?.getInt("id") ?: 0) }
                    composable("app_upload") { AppUploadScreen(nav) }
                    // CODE_FILE_V1: 代码文件在线预览
                    composable(
                        "html_preview?code={code}&lang={lang}",
                        arguments = listOf(
                            navArgument("code") {
                                type = NavType.StringType; defaultValue = ""
                            },
                            navArgument("lang") {
                                type = NavType.StringType; defaultValue = "html"
                            },
                        ),
                    ) { e ->
                        com.xiaode.community.ui.common.HtmlPreviewScreen(
                            nav = nav,
                            code = android.net.Uri.decode(e.arguments?.getString("code").orEmpty()),
                            lang = e.arguments?.getString("lang").orEmpty().ifBlank { "html" },
                        )
                    }
                    // URL_OPEN_V1: 内置浏览器
                    composable(
                        "webview?url={url}",
                        arguments = listOf(navArgument("url") {
                            type = NavType.StringType; defaultValue = ""
                        }),
                    ) { e ->
                        com.xiaode.community.ui.common.WebViewScreen(
                            nav, e.arguments?.getString("url").orEmpty()
                        )
                    }
                    composable("app_mine") { AppMineScreen(nav) }
                    composable("my_moments") { com.xiaode.community.ui.mine.MyMomentsScreen(nav) }
                    composable("my_likes") { com.xiaode.community.ui.mine.MyLikesScreen(nav) }
                    composable("my_favorites") { com.xiaode.community.ui.mine.MyFavoritesScreen(nav) }
                    composable("account") { AccountScreen(nav) }
                    // SCAN_ENTRY_V1: 扫一扫
                    composable("scan") { com.xiaode.community.ui.scan.ScanScreen(nav) }
composable("wallpaper") { com.xiaode.community.ui.mine.WallpaperScreen(nav) }
                                        composable("security") { com.xiaode.community.ui.mine.SecurityScreen(nav) }
                    composable("settings") { com.xiaode.community.ui.mine.SettingsScreen(nav) }
                    composable("about") { com.xiaode.community.ui.mine.AboutScreen(nav) }
                    composable("diag_log") { com.xiaode.community.ui.mine.DiagLogScreen(nav) }
                    composable("support") { SupportScreen(nav) }
                    composable("edit_profile") { com.xiaode.community.ui.mine.EditProfileScreen(nav) }
                    composable("accounts") { com.xiaode.community.ui.mine.AccountsScreen(nav) }
                    composable("vip") { com.xiaode.community.ui.mine.VipScreenV2(nav) }
                    composable("swap") { com.xiaode.community.ui.mine.SwapScreen(nav) }
                    composable("personalize") { com.xiaode.community.ui.mine.PersonalizeScreen(nav) }
                    composable("wallet") { com.xiaode.community.ui.mine.WalletScreen(nav) }
                    composable("downloads") { com.xiaode.community.ui.mine.DownloadManagerScreen(nav) }
                    composable("medal_shop") { com.xiaode.community.ui.mine.MedalShopScreen(nav) }
                    composable("medal_wear") { com.xiaode.community.ui.mine.MedalWearScreen(nav) }
                    composable("app_category") { com.xiaode.community.ui.common.CategoryScreen(nav, false) }
                    composable("res_category") { com.xiaode.community.ui.common.CategoryScreen(nav, true) }
                    composable("redeem") { com.xiaode.community.ui.mine.RedeemScreen(nav) }
                    composable("messages") { com.xiaode.community.ui.mine.MessageScreen(nav) }
                    composable("level") { com.xiaode.community.ui.mine.LevelScreen(nav) }
                    composable("delete_account") { com.xiaode.community.ui.mine.DeleteAccountScreen(nav) }
                    composable("app_detail/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry -> AppDetailScreen(nav, entry.arguments?.getInt("id") ?: 0) }
                    composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry -> DetailScreen(nav, entry.arguments?.getInt("id") ?: 0) }
                    composable("rank") { com.xiaode.community.ui.mine.RankScreen(nav) }
                    composable("legal/privacy") { LegalScreen(onBack = { nav.popBackStack() }, type = LegalType.PRIVACY) }
                    composable("legal/disclaimer") { LegalScreen(onBack = { nav.popBackStack() }, type = LegalType.DISCLAIMER) }
                }
            }
        }
            // GLOBAL_DRAWER_V1: 侧边栏覆盖整屏（含底部导航），点击遮罩关闭
            if (com.xiaode.community.ui.common.GlobalDrawer.open) {
                com.xiaode.community.ui.common.QfSideDrawer(
                    nav = nav,
                    onClose = { com.xiaode.community.ui.common.GlobalDrawer.hide() },
                )
            }
            com.xiaode.community.ui.common.QfToastHost()
        }
        }
    }
}


/** 胶囊悬浮式底部导航条：透明磨砂背景 + 跟随翻页的高亮药丸 + 图标缩放上浮 */
@OptIn(ExperimentalFoundationApi::class)
// 旧的 AnimatedBottomBar 已被替换为高性能版
/**
 * 胶囊悬浮式底部导航条（高性能版）。
 * 优化点：
 *  - 高频的 pagerPage 变化只用 graphicsLayer 驱动，不触发布局/测量；
 *  - 药丸位置用 translationX（graphics 阶段），不再用 offset{}（layout 阶段）；
 *  - 每个 tab 的图标位移/缩放独立用 graphicsLayer，避免整条重组。
 */
/**
 * 底部导航条：只留图标 + 平滑药丸（无文字）。
 * 性能：用 animateFloatAsState 对 pagerPage 做插值，避免每帧在 graphicsLayer
 * 里做多次浮点运算；药丸位移在 graphics 阶段完成，不触发测量/布局。
 */
@Composable
private fun AnimatedBottomBar(
    tabs: List<TabItem>,
    currentRoute: String?,
    pagerPage: Float,
    onSelect: (Int) -> Unit,
    // BADGE_DOT_V1: 「消息」Tab 未读数
    unread: Int = 0,
) {
    // QF_BOTTOMNAV_V3: 1:1 复刻清风社区底部导航
    //   白底通栏 92dp（含导航栏 insets）
    //   图标 24dp + 文字 10sp
    //   选中：图标 1.28 倍弹动 + 主色；未选中：灰
    //   顶部 1px 分割线
    val n = tabs.size
    val smoothPage = pagerPage

    Column(
        Modifier
            .fillMaxWidth()
            .background(wpCardBg())
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // 顶部 1px 分割线
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFECEFF2)))
        Row(
            Modifier.fillMaxWidth().height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, tab ->
                val selState = androidx.compose.runtime.derivedStateOf {
                    (1f - kotlin.math.abs(smoothPage - i)).coerceIn(0f, 1f)
                }
                val sel = selState.value
                // QF_NAV_BOUNCE_V1: 选中时 1.28 倍弹动
                val bounce by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (sel > 0.5f) QfAnim.NAV_PEAK else 1f,
                    animationSpec = androidx.compose.animation.core.keyframes {
                        durationMillis = QfAnim.NAV_MS
                        0f at 0
                        QfAnim.NAV_PEAK at QfAnim.NAV_MS / 2
                        1f at QfAnim.NAV_MS
                    },
                    label = "navBounce",
                )
                // 稳定后回到 1.0
                val settled by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (sel > 0.5f) 1f else 1f,
                    label = "settle",
                )

                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickableNoRipple { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                tab.icon,
                                contentDescription = tr(tab.label),
                                tint = if (sel > 0.5f) QfSpec.BRAND else Color(0xFF8A9490),
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        val s = 1f + (bounce - 1f) * sel.coerceIn(0f, 1f)
                                        scaleX = s
                                        scaleY = s
                                    },
                            )
                            if (tab.route == "chat" && unread > 0) {
                                UnreadDot(unread)
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        androidx.compose.material3.Text(
                            tr(tab.label),
                            fontSize = 10.sp,
                            fontWeight = if (sel > 0.5f) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel > 0.5f) QfSpec.BRAND else Color(0xFF8A9490),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}



private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = MutableInteractionSource(),
        indication = null,
        onClick = onClick,
    )


// ============================================================
// BADGE_DOT_V1: 未读红点（带数字，>99 显示 99+）
// 视觉：红色圆角胶囊，白字，带一圈与背景同色的描边（避免贴在图标上看不清）
// ============================================================
@Composable
private fun UnreadDot(count: Int) {
    // BADGE_ANIM_V342: 出现时弹入（带过冲）+ 数字滚动
    val shown = com.xiaode.community.ui.common.qfAnimatedCount(count)
    val pop = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        pop.animateTo(
            1f,
            androidx.compose.animation.core.spring(
                dampingRatio = 0.55f,
                stiffness = 620f,
            ),
        )
    }
    val text = if (count > 99) "99+" else shown.toString()
    val wide = count > 9
    Box(
        Modifier
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }
            .offset(x = if (wide) 12.dp else 10.dp, y = (-10).dp)
            .height(15.dp)
            .widthIn(min = 15.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xFFFF4D4F))
            .border(1.2.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(50))
            .padding(horizontal = if (wide) 3.5.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = Color.White,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

