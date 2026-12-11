package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import com.xiaode.community.ui.auth.CaptchaDialog
import com.xiaode.community.ui.theme.BrandBlue
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import com.xiaode.community.ui.theme.THEME_PRESETS
import com.xiaode.community.ui.theme.ThemeState
import com.xiaode.community.ui.theme.tr
import com.xiaode.community.ui.theme.FONT_OPTS
import com.xiaode.community.ui.theme.LANGS
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.NoAccounts
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Check

@OptIn(ExperimentalMaterial3Api::class)
// SF_POLISH_ALL: StarFree 风格统一
@Composable
private fun Scaffold2(nav: NavController, title: String, content: @Composable (PaddingValues) -> Unit) {
    androidx.compose.material3.Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface, titleContentColor = MaterialTheme.colorScheme.onSurface),
            )
        },
        content = content,
    )
}

/** 安全设置：改密码 / 改用户名 / 改邮箱 */



/** 设置页 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavController) {
    var notifyOn by remember { mutableStateOf(true) }
    var autoCache by remember { mutableStateOf(XiaodeApp.store.imageCacheEnabled) }
    val curPreset = ThemeState.presetKey
    val curDark = ThemeState.darkMode
    var navAlpha by remember { mutableStateOf(ThemeState.navAlpha) }
    var navCap by remember { mutableStateOf(ThemeState.navCapsule) }
    // SETTINGS_TAG_V2: 个性标签
    var tagOpen by remember { mutableStateOf(false) }
    var curTag by remember { mutableStateOf("") }
    // IP_REGION_V1: 是否显示归属地（true=显示）
    var ipRegionOn by remember { mutableStateOf(true) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        when (val r = safeCall { Repo.api.profile() }) {
            is ApiResult.Ok -> {
                curTag = r.data.customize ?: ""
                ipRegionOn = r.data.ipHidden == 0
            }
            is ApiResult.Err -> {}
        }
    }
    Scaffold2(nav, tr("settings")) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(6.dp))

            // ═══ 外观 ═══
            SetGroupTitle("外观")
            SetCard {
                SetBlock("主题颜色", Icons.Filled.Palette, "换一个心情") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        THEME_PRESETS.take(4).forEach { preset ->
                            val selected = preset.key == curPreset
                            Box(
                                Modifier.weight(1f).height(42.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(preset.color)
                                    .clickable { ThemeState.applyTheme(preset.key) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        THEME_PRESETS.drop(4).forEach { preset ->
                            val selected = preset.key == curPreset
                            Box(
                                Modifier.weight(1f).height(42.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(preset.color)
                                    .clickable { ThemeState.applyTheme(preset.key) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
                SetDiv()
                SetBlock("深色模式", Icons.Filled.DarkMode, "") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        val opts = listOf(0 to tr("follow_system"), 1 to tr("light"), 2 to tr("dark"))
                        opts.forEach { pair ->
                            val sel = curDark == pair.first
                            Box(
                                Modifier.weight(1f).height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (sel) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable { ThemeState.applyDark(pair.first) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    pair.second, fontSize = 12.5.sp,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                SetDiv()
                SetBlock("字体", Icons.Filled.TextFields, "") {
                    Box(
                        Modifier.fillMaxWidth().height(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tr("font_preview"),
                            fontSize = 16.sp,
                            fontFamily = FONT_OPTS.firstOrNull { it.key == ThemeState.fontFamily }?.family
                                ?: androidx.compose.ui.text.font.FontFamily.Serif,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    FlowRowSimple(
                        items = FONT_OPTS.map { it.key to tr(it.labelKey) },
                        selected = ThemeState.fontFamily,
                        onSelect = { ThemeState.applyFont(it) },
                    )
                }
                SetDiv()
                SetBlock("语言", Icons.Filled.Translate, "") {
                    FlowRowSimple(
                        items = LANGS.map { it.code to it.nativeLabel },
                        selected = ThemeState.appLang,
                        onSelect = { ThemeState.applyLang(it) },
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        "切换后立即生效，无需重启",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SetDiv()
                SetBlock("导航栏", Icons.Filled.Layers, "") {
                    SetSwitchRow(tr("nav_capsule"), navCap) { navCap = it; ThemeState.applyNavCapsule(it) }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("nav_alpha"), fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                        Text(
                            "${(navAlpha * 100).toInt()}%", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Slider(
                        value = navAlpha,
                        onValueChange = { navAlpha = it; ThemeState.applyNavAlpha(it) },
                        valueRange = 0.35f..1f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        tr("nav_alpha_hint"),
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ═══ 个人资料 ═══
            Spacer(Modifier.height(4.dp))
            SetGroupTitle("个人资料")
            SetCard {
                SetRow(
                    "个性标签", Icons.Filled.Sell,
                    if (curTag.isNotBlank()) curTag else "显示在头像下方",
                ) { tagOpen = true }
                SetDiv()
                SetRow("编辑资料", Icons.Filled.Edit, "昵称 / 简介 / 头像") {
                    nav.navigate("edit_profile")
                }
                SetDiv()
                SetRow("个性背景", Icons.Filled.Image, "主页顶部背景图") {
                    nav.navigate("mine")
                }
                SetDiv()
                SetRow("自定义背景", Icons.Filled.Image, "全局背景，仅自己可见") {
                    nav.navigate("wallpaper")
                }
                SetDiv()
                // IP_REGION_V1: 显示归属地开关（关闭后全站对我的内容显示「未知」）
                SetSwitchRow("显示 IP 归属地", ipRegionOn) { want ->
                    ipRegionOn = want
                    scope.launch {
                        try {
                            val r = safeCall { Repo.api.toggleMyIp(if (want) 0 else 1) }
                            if (r is ApiResult.Ok) {
                                ipRegionOn = r.data.ipHidden == 0
                                android.widget.Toast.makeText(
                                    XiaodeApp.context,
                                    if (ipRegionOn) "已开启归属地显示" else "已关闭，将显示「未知」",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                ipRegionOn = !want
                            }
                        } catch (_: Throwable) {
                            ipRegionOn = !want
                        }
                    }
                }
            }

            // ═══ 通知与存储 ═══
            Spacer(Modifier.height(4.dp))
            SetGroupTitle("通知与存储")
            SetCard {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF5B7CFA).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Notifications, null, tint = Color(0xFF5B7CFA), modifier = Modifier.size(17.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Text(tr("notification"), fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = notifyOn, onCheckedChange = { notifyOn = it })
                }
                SetDiv()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFFF2994A).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Storage, null, tint = Color(0xFFF2994A), modifier = Modifier.size(17.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("image_cache"), fontSize = 14.sp)
                        Text(
                            tr("image_cache_hint"), fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = autoCache, onCheckedChange = { autoCache = it; XiaodeApp.store.imageCacheEnabled = it })
                }
            }

            // ═══ 账号与安全 ═══
            Spacer(Modifier.height(4.dp))
            SetGroupTitle("账号与安全")
            SetCard {
                SetRow("账号安全", Icons.Filled.Security, "修改密码 / 用户名 / 邮箱") {
                    nav.navigate("security")
                }
                SetDiv()
                SetRow("切换账号", Icons.Filled.SwitchAccount, "") { nav.navigate("accounts") }
                SetDiv()
                SetRow("诊断日志", Icons.Filled.BugReport, "查看 / 导出崩溃日志") { nav.navigate("diag_log") }
                SetDiv()
                SetRow("注销账号", Icons.Filled.NoAccounts, "永久删除账号与数据", danger = true) {
                    nav.navigate("delete_account")
                }
            }

            // ═══ 关于 ═══
            Spacer(Modifier.height(4.dp))
            SetGroupTitle("关于")
            SetCard {
                SetRow(
                    "关于与更新", Icons.Filled.Info,
                    "版本 ${com.xiaode.community.BuildConfig.VERSION_NAME}",
                ) { nav.navigate("about") }
                SetDiv()
                SetRow("用户协议", Icons.Filled.Description, "") { nav.navigate("legal/privacy") }
            }

            Spacer(Modifier.height(26.dp))
        }
    }

    // 个性标签弹窗
    if (tagOpen) {
        var input by remember { mutableStateOf(curTag) }
        AlertDialog(
            onDismissRequest = { tagOpen = false },
            title = { Text("个性标签", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "最多 8 个字，会显示在你头像下方，别人也能看到",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= 8) input = it },
                        placeholder = { Text("例如：摸鱼达人") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        supportingText = { Text("${input.length}/8", fontSize = 10.5.sp) },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("预览：", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(5.dp))
                    if (input.isNotBlank()) {
                        Row(
                            Modifier
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(wpCardBg())
                                .border(1.6.dp, Color(0xFF333333), androidx.compose.foundation.shape.CircleShape)
                                .padding(horizontal = 11.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Sell, null, tint = Color(0xFF333333), modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(input, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF222222))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = input.trim()
                    scope.launch {
                        val res = when (val r = safeCall { Repo.api.setCustomize(mapOf("customize" to t)) }) {
                            is ApiResult.Ok -> "已保存" to true
                            is ApiResult.Err -> r.message to false
                        }
                        if (res.second) {
                            curTag = t
                            tagOpen = false
                            snackbar.showSnackbar(res.first)
                        } else {
                            snackbar.showSnackbar(res.first)
                        }
                    }
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { tagOpen = false }) { Text("取消") }
            },
        )
    }
}

/** 设置页分组标题 */
@Composable
private fun SetGroupTitle(t: String) {
    Text(
        t,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 26.dp, top = 14.dp, bottom = 6.dp),
    )
}

/** 设置页卡片容器 */
@Composable
private fun SetCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface),
        content = content,
    )
}

/** 设置页块（带图标 + 子标题 + 内容） */
@Composable
private fun SetBlock(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    sub: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (sub.isNotBlank()) {
                    Text(sub, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/** 设置页普通行 */
@Composable
private fun SetRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    sub: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (danger) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            fontSize = 14.sp,
            color = if (danger) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (sub.isNotBlank()) {
            Text(
                sub, fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp),
            )
            Spacer(Modifier.width(3.dp))
        }
        Icon(
            Icons.Filled.ChevronRight, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SetSwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SetDiv() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)),
    )
}

/**
 * SETTINGS_FONT_LANG_V1: 简易流式选择器
 * 用 Row + 折行手写实现，避免依赖 ExperimentalLayoutApi
 */
@androidx.compose.runtime.Composable
fun FlowRowSimple(
    items: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { (key, label) ->
                    val isSel = key == selected
                    Box(
                        Modifier.weight(1f).height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { onSelect(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isSel) {
                                Icon(
                                    Icons.Filled.Check, null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                label,
                                fontSize = 13.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSel) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
