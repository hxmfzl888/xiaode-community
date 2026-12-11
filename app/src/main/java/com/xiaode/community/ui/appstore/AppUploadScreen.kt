package com.xiaode.community.ui.appstore

import com.xiaode.community.ui.common.QfToast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import kotlinx.coroutines.launch

/**
 * ══════════════════════════════════════════════════════════════
 * QF_APP_UPLOAD_V3: 上传应用页 —— 1:1 复刻清风社区
 * ══════════════════════════════════════════════════════════════
 *
 * 源码出处：activity_publish_app.xml + PublishAppActivity.java
 *
 * ── 顶栏（52dp / 白底）──
 *   左「返回」16sp #333，paddingH 16dp
 *   中「发布应用」17sp bold #222222
 *   右「投稿」16sp 白字 / h 32dp / 圆角 24dp / 品牌橙 #F56C1F / marginRight 16dp
 *
 * ── 正文（padding 16dp，可滚动）──
 *   应用名称       标签 14sp bold #333 ｜ 上距 0
 *                  输入框 44dp / 圆角 10dp / 底 #F5F7FA / hint #AAAAAA 14sp / max 60
 *   应用分区       上距 18dp ｜ 标签 + 说明 12sp #999（上距 4dp）
 *                  选择器 46dp / 白底 / 圆角 12dp / 1dp 边 #E3E7EC（上距 10dp）
 *   应用简介       上距 18dp ｜ 标签 + 右「插入表情」13sp #2FB57C
 *                  输入框 120dp / 圆角 10dp / 顶对齐（上距 8dp）
 *                  计数 0/500 12sp #999 右对齐（上距 4dp）
 *   下载链接       上距 18dp ｜ 输入框 44dp（上距 8dp）
 *   应用图标       上距 18dp ｜ 说明 12sp #999（上距 4dp）
 *                  88dp 方块（上距 10dp）+ 右侧「移除」14sp #E4572E
 *   应用截图       上距 18dp ｜ 标签 + 右计数 0/9
 *                  说明 12sp #999（上距 4dp）
 *                  九宫格 3 列 / 间距 6dp，格子 = (屏宽-32dp-12dp)/3
 *                  每格右上角删除钮 22dp / 底 0x88000000
 *                  「+ 添加截图」88dp 方块（上距 6dp）
 *   底部提示       上距 24dp / 12sp #999 / 行距 4sp
 *
 * ── 校验顺序（源码 doPublish，逐条对齐）──
 *   1 请填写应用名称
 *   2 应用名称最多 60 字
 *   3 简介最多 500 字
 *   4 请填写下载链接
 *   5 下载链接须以 http:// 或 https:// 开头
 *   6 图标太大了（请选择 2MB 以内）
 *   7 截图最多 9 张
 *   8 登录状态已失效，请重新登录
 *
 * ── 本轮改动 ──
 *   · 分区改成下拉选择（QfCategoryPicker）
 *   · 取消「直传服务器」，只走外链
 *   · 接入真实图片选择器 + 九宫格
 */

// ═══════ 清社设计参数 ═══════
private val UP_LABEL = Color(0xFF333333)
private val UP_HINT = Color(0xFFAAAAAA)
private val UP_SUB = Color(0xFF999999)
private val UP_INPUT_BG = Color(0xFFF5F7FA)
private val UP_TEXT = Color(0xFF222222)
private val UP_BRAND = Color(0xFFF56C1F)      // bg_btn_brand 品牌橙
private val UP_REMOVE = Color(0xFFE4572E)     // 移除红
private val UP_GREEN = Color(0xFF34C759)      // 表情绿

private const val MAX_NAME = 60
private const val MAX_DESC = 500
private const val MAX_SHOTS = 9
private const val GRID_COLUMNS = 3
private const val MAX_ICON_BYTES = 2L * 1024 * 1024   // 2MB
private const val MAX_SHOT_BYTES = 5L * 1024 * 1024   // 5MB

@Composable
fun AppUploadScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    // ── 表单 ──
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("综合") }
    var desc by remember { mutableStateOf("") }
    var downloadUrl by remember { mutableStateOf("") }
    var iconUrl by remember { mutableStateOf("") }
    var shots by remember { mutableStateOf<List<String>>(emptyList()) }

    // 原有功能
    var isPaid by remember { mutableStateOf(false) }
    var price by remember { mutableStateOf("") }

    var submitting by remember { mutableStateOf(false) }

    /**
     * 校验（严格照源码 doPublish 的顺序）
     */
    fun validate(): String? {
        val n = name.trim()
        val d = desc.trim()
        val u = downloadUrl.trim()
        if (n.isEmpty()) return "请填写应用名称"
        if (n.length > MAX_NAME) return "应用名称最多 $MAX_NAME 字"
        if (d.length > MAX_DESC) return "简介最多 $MAX_DESC 字"
        if (u.isEmpty()) return "请填写下载链接"
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            return "下载链接须以 http:// 或 https:// 开头"
        }
        if (shots.size > MAX_SHOTS) return "截图最多 $MAX_SHOTS 张"
        return null
    }

    // ── 图标选择（单选）──
    val iconPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val size = ctx.contentResolver.openInputStream(uri)?.use { it.available().toLong() } ?: 0L
            if (size > MAX_ICON_BYTES) {
                snackbar.showSnackbar("图标太大了（请选择 2MB 以内）")
                return@launch
            }
            when (val r = safeCall { Repo.uploadAppIconUri(ctx, uri) }) {
                is ApiResult.Ok -> iconUrl = r.data
                is ApiResult.Err -> snackbar.showSnackbar(r.message)
            }
        }
    }

    // ── 截图选择（多选，补满 9 张）──
    val shotPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_SHOTS)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            uris.take(MAX_SHOTS - shots.size).forEach { u ->
                val size = ctx.contentResolver.openInputStream(u)?.use { it.available().toLong() } ?: 0L
                if (size > MAX_SHOT_BYTES) {
                    snackbar.showSnackbar("截图太大了（请选择 5MB 以内）")
                    return@forEach
                }
                when (val r = safeCall { Repo.uploadAppShotUri(ctx, u) }) {
                    is ApiResult.Ok -> shots = shots + r.data
                    is ApiResult.Err -> snackbar.showSnackbar(r.message)
                }
            }
        }
    }

    // 九宫格格子尺寸用 BoxWithConstraints 在布局内计算（见下方 maxWidth）

    Scaffold(
        containerColor = Color.White,   // 源码 page_bg = #FFFFFF 纯白
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Surface(color = Color.White) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(52.dp),
                ) {
                    Text(
                        "返回",
                        fontSize = 16.sp,
                        color = UP_LABEL,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .clickable { nav.popBackStack() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                    Text(
                        "发布应用",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = UP_TEXT,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    // 投稿按钮
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (submitting) Color(0xFFE0E0E0) else UP_BRAND)
                            .clickable(enabled = !submitting) {
                                val err = validate()
                                if (err != null) {
                                    scope.launch { snackbar.showSnackbar(err) }
                                    return@clickable
                                }
                                scope.launch {
                                    submitting = true
                                    when (val r = safeCall {
                                        Repo.api.createApp(
                                            AppCreateIn(
                                                name = name.trim(),
                                                category = category,
                                                summary = desc.trim(),
                                                description = desc.trim(),
                                                icon = iconUrl,
                                                screenshots = shots,
                                                // 只走外链，不再直传服务器
                                                uploadType = "external",
                                                extLink = downloadUrl.trim(),
                                                apkUrl = "",
                                                isPaid = isPaid,
                                                price = price.toIntOrNull() ?: 0,
                                            )
                                        )
                                    }) {
                                        is ApiResult.Ok -> {
                                            QfToast.ok("上传应用成功，等待审核")
                                            nav.popBackStack()
                                        }
                                        is ApiResult.Err -> QfToast.fail(
                                            "上传应用失败",
                                            if (r.message.isBlank()) "未知错误" else r.message
                                        )
                                    }
                                    submitting = false
                                }
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (submitting) "投稿中…" else "投稿",
                            fontSize = 14.sp,
                            color = Color.White,
                        )
                    }
                }
            }
        },
    ) { pad ->
        BoxWithConstraints(
            Modifier
                .padding(pad)
                .fillMaxSize(),
        ) {
        // 九宫格格子：(可用宽 - 32dp padding - 2×6dp gap) / 3，最小 40dp
        val cellSize = ((maxWidth - 32.dp - 12.dp) / GRID_COLUMNS).coerceAtLeast(40.dp)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            // ══════ 应用名称 ══════
            UpLabel("应用名称")
            Spacer(Modifier.height(8.dp))
            UpInput(
                value = name,
                onValue = { if (it.length <= MAX_NAME) name = it },
                hint = "请输入应用名称（最多 $MAX_NAME 字）",
            )

            // ══════ 应用分区（选择器）══════
            Spacer(Modifier.height(18.dp))
            UpLabel("应用分区")
            Spacer(Modifier.height(4.dp))
            Text("请选择一个分区，展示在应用名称旁边", fontSize = 12.sp, color = UP_SUB)
            Spacer(Modifier.height(10.dp))
            QfCategoryPicker(selected = category, onSelect = { category = it })

            // ══════ 应用简介 ══════
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                UpLabel("应用简介")
                Spacer(Modifier.weight(1f))
                Text(
                    "插入表情",
                    fontSize = 13.sp,
                    color = UP_GREEN,
                    modifier = Modifier
                        .clickable {
                            if (desc.length < MAX_DESC) desc = desc + "😊"
                        }
                        .padding(4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            UpInput(
                value = desc,
                onValue = { if (it.length <= MAX_DESC) desc = it },
                hint = "简单介绍一下这个应用吧（最多 $MAX_DESC 字，可留空）",
                height = 120.dp,
                singleLine = false,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${desc.length}/$MAX_DESC",
                fontSize = 12.sp,
                color = UP_SUB,
                modifier = Modifier.align(Alignment.End),
            )

            // ══════ 下载链接 ══════
            Spacer(Modifier.height(18.dp))
            UpLabel("下载链接")
            Spacer(Modifier.height(8.dp))
            UpInput(
                value = downloadUrl,
                onValue = { downloadUrl = it },
                hint = "须以 http:// 或 https:// 开头",
                keyboard = KeyboardType.Uri,
            )

            // ══════ 应用图标 ══════
            Spacer(Modifier.height(18.dp))
            UpLabel("应用图标（可选）")
            Spacer(Modifier.height(4.dp))
            Text("支持 JPG / PNG / GIF / WebP，不超过 2MB", fontSize = 12.sp, color = UP_SUB)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(UP_INPUT_BG)
                        .clickable {
                            iconPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (iconUrl.isNotBlank()) {
                        AsyncImage(
                            model = ApiClient.absUrl(iconUrl),
                            contentDescription = "图标",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text("+ 选择图标", fontSize = 13.sp, color = UP_SUB)
                    }
                }
                if (iconUrl.isNotBlank()) {
                    Spacer(Modifier.width(16.dp))
                    Text(
                        "移除",
                        fontSize = 14.sp,
                        color = UP_REMOVE,
                        modifier = Modifier
                            .clickable { iconUrl = "" }
                            .padding(6.dp),
                    )
                }
            }

            // ══════ 应用截图（九宫格）══════
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                UpLabel("应用截图（可选）")
                Spacer(Modifier.weight(1f))
                Text("${shots.size}/$MAX_SHOTS", fontSize = 12.sp, color = UP_SUB)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "最多 $MAX_SHOTS 张，单张不超过 5MB，会展示在应用详情页",
                fontSize = 12.sp,
                color = UP_SUB,
            )
            Spacer(Modifier.height(10.dp))

            // 九宫格：每行 3 格，gap 6dp
            val rows = shots.chunked(GRID_COLUMNS)
            rows.forEachIndexed { rIdx, rowItems ->
                if (rIdx > 0) Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowItems.forEachIndexed { cIdx, url ->
                        val globalIdx = rIdx * GRID_COLUMNS + cIdx
                        Box(
                            Modifier
                                .size(cellSize)
                                .clip(RoundedCornerShape(8.dp))
                                .background(UP_INPUT_BG),
                        ) {
                            AsyncImage(
                                model = ApiClient.absUrl(url),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            // 删除钮 22dp / 底 0x88000000
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp)
                                    .background(Color(0x88000000))
                                    .clickable {
                                        shots = shots.toMutableList().also { it.removeAt(globalIdx) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "删除",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
            // 添加按钮（满 9 张则隐藏）
            if (shots.size < MAX_SHOTS) {
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(UP_INPUT_BG)
                        .clickable {
                            shotPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+ 添加截图", fontSize = 13.sp, color = UP_SUB)
                }
            }

            // ══════ 付费设置（原有功能保留）══════
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                UpLabel("付费下载")
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = isPaid,
                    onCheckedChange = { isPaid = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = UP_GREEN,
                    ),
                )
            }
            if (isPaid) {
                Spacer(Modifier.height(8.dp))
                UpInput(
                    value = price,
                    onValue = { price = it.filter { c -> c.isDigit() }.take(6) },
                    hint = "设置价格（金币）",
                    keyboard = KeyboardType.Number,
                )
            }

            // ══════ 底部提示（源码原话）══════
            Spacer(Modifier.height(24.dp))
            Text(
                "投稿后需等待审核，通过后会在首页「应用」区展示。",
                fontSize = 12.sp,
                color = UP_SUB,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(40.dp))
        }
        }
    }
}

// ═══════ 组件 ═══════

@Composable
private fun UpLabel(text: String) {
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = UP_LABEL)
}

/**
 * 输入框（源码 bg_edit_input）
 * 44dp / 圆角 10dp / 底 #F5F7FA / 无边框 / hint #AAAAAA / 文字 14sp #222222
 */
@Composable
private fun UpInput(
    value: String,
    onValue: (String) -> Unit,
    hint: String,
    height: androidx.compose.ui.unit.Dp = 44.dp,
    singleLine: Boolean = true,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(UP_INPUT_BG)
            .padding(horizontal = 12.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValue,
            singleLine = singleLine,
            textStyle = TextStyle(fontSize = 14.sp, color = UP_TEXT),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(UP_GREEN),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboard,
                imeAction = if (singleLine) ImeAction.Done else ImeAction.Default,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (singleLine) Modifier else Modifier.padding(top = 12.dp)),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            hint,
                            fontSize = 14.sp,
                            color = UP_HINT,
                            modifier = if (singleLine) Modifier else Modifier.padding(top = 12.dp),
                        )
                    }
                    inner()
                }
            },
        )
    }
}