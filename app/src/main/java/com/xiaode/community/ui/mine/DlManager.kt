package com.xiaode.community.ui.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.DlTask
// YUNX_ENTRY_V2: 云析跳转 + 免责声明
import com.xiaode.community.ui.common.YunXJump
import com.xiaode.community.ui.common.YunXDisclaimerDialog
import com.xiaode.community.data.DownloadCore
import java.io.File

// DL_DARK: 黑紫主题
private val WLPRI = Color(0xFF3CC9A4)     // 主紫（黑底上提亮）
private val WLPRI2 = Color(0xFF7C3AED)    // 深紫
private val WLSOFT = Color(0xFF1E1033)    // 紫色微光底
private val WLT1 = Color(0xFFF5F3FF)      // 主文字（近白）
private val WLT2 = Color(0xFFA78BFA)      // 次文字（浅紫）
private val WLT3 = Color(0xFF6B6478)      // 弱文字（灰紫）
private val WLDIV = Color(0xFF2A1F3D)     // 分割线
private val WLGREEN = Color(0xFF34D399)
private val WLRED = Color(0xFFF87171)
private val WLBG = Color(0xFF0B0A10)      // 页面底：近黑
private val WLCARD = Color(0xFF15121F)    // 卡片底：黑紫
private val WLCARD2 = Color(0xFF1C1729)   // 卡片高亮态
private val WLBORDER = Color(0xFF2A1F3D)  // 卡片描边
private val WLTRACK = Color(0xFF241A38)   // 进度条轨道

/**
 * DL_MANAGER: 下载管理器
 * - 正在下载 / 已完成 分 Tab
 * - 实时进度、速度
 * - 暂停/继续/重试、打开、删除
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadManagerScreen(nav: NavController) {
    val ctx = LocalContext.current
    val tasks by DownloadCore.tasks.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    // DL_MGR_V339: 下载路径选择 / 删除确认
    var showPathDlg by remember { mutableStateOf(false) }
    var deleteTask by remember { mutableStateOf<com.xiaode.community.data.DlTask?>(null) }
    var currentPath by remember { mutableStateOf("") }
    // 焚毁动效：正在焚毁的任务 id
    var burningId by remember { mutableStateOf<String?>(null) }
    // YUNX_ENTRY_V1: 云析免责声明弹窗
    var showYunXDlg by remember { mutableStateOf(false) }
    // 不用 by 委托：DelMode 是嵌套 enum，nullable 泛型推断会让委托失败
    val deleteModeState = remember {
        mutableStateOf<com.xiaode.community.data.DownloadCore.DelMode?>(
            com.xiaode.community.data.DownloadCore.DelMode.BOTH
        )
    }

    fun reloadPath() {
        currentPath = com.xiaode.community.data.DownloadCore.currentPathLabel(ctx)
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { reloadPath() }

    val running = tasks.filter { it.status == "running" || it.status == "waiting" || it.status == "paused" }
    val finished = tasks.filter { it.status == "done" || it.status == "error" }
    val shown = if (tab == 0) running else finished

    Scaffold(
        containerColor = WLBG,
        topBar = {
            Row(
                Modifier.fillMaxWidth().background(WLBG)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(56.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(Icons.Filled.ArrowBackIosNew, "返回", tint = WLT1, modifier = Modifier.size(19.dp))
                }
                Text("下载管理", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = WLT1,
                    modifier = Modifier.weight(1f))
                // ===== YUNX_ENTRY_V1: 云析·网盘快速下载入口 =====
                Row(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFF3E8FF))
                        .clickable { showYunXDlg = true }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("☁", fontSize = 12.sp, color = Color(0xFF3CC9A4))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "云析 YunX",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF7C3AED),
                    )
                }
                Spacer(Modifier.width(6.dp))
                if (tasks.isNotEmpty()) {
                    Text(
                        "清空",
                        fontSize = 13.sp, color = WLT2,
                        modifier = Modifier.clip(RoundedCornerShape(7.dp))
                            .clickable { DownloadCore.clearAll(ctx) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            // Tab
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TabItem("下载中 " + running.size, tab == 0) { tab = 0 }
                TabItem("已完成 " + finished.size, tab == 1) { tab = 1 }
            }

            // DL_MGR_V339: 下载路径栏（点击可切换）
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF6F7F9))
                    .clickable { showPathDlg = true }
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Folder,
                    contentDescription = null,
                    tint = Color(0xFF3CC9A4),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text("下载路径", fontSize = 10.sp, color = Color(0xFF9CA3AF))
                    Spacer(Modifier.height(1.dp))
                    Text(
                        currentPath.ifBlank { "应用内部存储（默认）" },
                        fontSize = 11.5.sp,
                        color = Color(0xFF3A3F45),
                        maxLines = 1,
                    )
                }
                Text("更改", fontSize = 11.5.sp, color = Color(0xFF3CC9A4))
            }

            if (shown.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(bottom = 80.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier.size(76.dp).clip(CircleShape)
                            .background(if (tab == 0) WLSOFT else Color(0xFF13221C)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (tab == 0) Icons.Filled.CloudDownload
                            else Icons.Filled.CheckCircle,
                            null,
                            tint = if (tab == 0) WLPRI else WLGREEN,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        if (tab == 0) "暂无下载任务" else "暂无已完成文件",
                        fontSize = 14.sp, fontWeight = FontWeight.Medium, color = WLT2,
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        if (tab == 0) "在应用商店或资源页点击下载即可" else "下载完成的文件会出现在这里",
                        fontSize = 12.sp, color = WLT3,
                    )
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    items(shown, key = { it.id }) { t ->
                        DlRow(t, ctx, onAskDelete = { deleteTask = it })
                        Spacer(Modifier.height(10.dp))
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
    }

    // ===== DL_MGR_V339: 下载路径选择 =====
    if (showPathDlg) {
        AlertDialog(
            onDismissRequest = { showPathDlg = false },
            title = { Text("选择下载路径", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    com.xiaode.community.data.DownloadCore.pathOptions(ctx).forEach { pair ->
                        val label = pair.first
                        val dir = pair.second
                        val sel = currentPath == label
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) Color(0xFFF3E8FF) else Color.Transparent)
                                .clickable {
                                    val ok = com.xiaode.community.data.DownloadCore.setDownloadDir(ctx, dir)
                                    if (ok) {
                                        currentPath = com.xiaode.community.data.DownloadCore.currentPathLabel(ctx)
                                        showPathDlg = false
                                    } else {
                                        android.widget.Toast.makeText(
                                            ctx, "该路径不可写，换一个试试",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    label,
                                    fontSize = 12.5.sp,
                                    color = if (sel) Color(0xFF3CC9A4) else Color(0xFF3A3F45),
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    dir.absolutePath,
                                    fontSize = 9.5.sp,
                                    color = Color(0xFF9CA3AF),
                                    maxLines = 1,
                                )
                            }
                            if (sel) Text("\u2713", fontSize = 14.sp, color = Color(0xFF3CC9A4))
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "切换路径只影响之后下载的文件，已下载的留在原位置",
                        fontSize = 10.sp,
                        color = Color(0xFF9CA3AF),
                        lineHeight = 14.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPathDlg = false }) {
                    Text("关闭", fontSize = 13.sp, color = Color(0xFF3CC9A4))
                }
            },
        )
    }

    // ===== DL_MGR_V339: 删除确认（三种模式）=====
    deleteTask?.let { dt ->
        com.xiaode.community.ui.common.DlDeleteDialog(
            fileName = dt.title.ifBlank { dt.fileName },
            onDismiss = { deleteTask = null },
            onDeleteRecord = {
                deleteModeState.value = com.xiaode.community.data.DownloadCore.DelMode.RECORD_ONLY
                burningId = dt.id
                deleteTask = null
            },
            onDeleteFile = {
                deleteModeState.value = com.xiaode.community.data.DownloadCore.DelMode.FILE_ONLY
                burningId = dt.id
                deleteTask = null
            },
            onDeleteBoth = {
                deleteModeState.value = com.xiaode.community.data.DownloadCore.DelMode.BOTH
                burningId = dt.id
                deleteTask = null
            },
        )
    }

    // ===== YUNX_ENTRY_V2: 云析免责声明 + 跳转 =====
    if (showYunXDlg) {
        val sp = remember {
            ctx.getSharedPreferences("xiaode_yunx", android.content.Context.MODE_PRIVATE)
        }
        var agreed by remember { mutableStateOf(sp.getBoolean("agreed", false)) }
        if (agreed) {
            // 已同意过：直接跳转
            androidx.compose.runtime.LaunchedEffect(Unit) {
                showYunXDlg = false
                YunXJump.smartOpen(ctx)
            }
        } else {
            YunXDisclaimerDialog(
                onAgree = {
                    sp.edit().putBoolean("agreed", true).apply()
                    agreed = true
                },
                onCancel = { showYunXDlg = false },
            )
        }
    }

    // ===== DL_MGR_V339: 焚毁动效 + 延迟执行删除 =====
    burningId?.let { bid ->
        val burnP = com.xiaode.community.ui.common.rememberBurnProgress(true)
        LaunchedEffect(bid) {
            kotlinx.coroutines.delay(640)
            com.xiaode.community.data.DownloadCore.remove(
                ctx, bid,
                deleteModeState.value ?: com.xiaode.community.data.DownloadCore.DelMode.BOTH,
            )
            burningId = null
            deleteModeState.value = null
        }
        com.xiaode.community.ui.common.BurnOverlay(progress = burnP)
    }

}

@Composable
private fun TabItem(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (selected) WLPRI else WLCARD)
            .border(
                1.dp,
                if (selected) WLPRI else WLBORDER,
                RoundedCornerShape(20.dp),
            )
            .clickable(
                interactionSource = remember {
                    androidx.compose.foundation.interaction.MutableInteractionSource()
                },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else WLT3,
        )
    }
}

@Composable
private fun DlRow(
    t: DlTask,
    ctx: android.content.Context,
    onAskDelete: (DlTask) -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(
                        if (t.status == "running") Color(0xFF1A1230) else WLCARD,
                        WLCARD,
                    )
                )
            )
            .border(
                1.dp,
                if (t.status == "running") Color(0xFF3B2A5C) else WLBORDER,
                RoundedCornerShape(14.dp),
            )
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 类型图标
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(11.dp))
                    .background(if (t.kind == "apk") WLSOFT else Color(0xFF13221C)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (t.kind == "apk") "📦" else "📄",
                    fontSize = 18.sp,
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    t.title,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = WLT1,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    buildString {
                        when (t.status) {
                            "done" -> {
                                append(DownloadCore.fmtSize(t.downloadedBytes))
                                append(" · 已完成")
                            }
                            "error" -> {
                                append("失败")
                                if (t.error.isNotBlank()) append("：").append(t.error)
                            }
                            "paused" -> {
                                append(t.progressText)
                                append(" · ")
                                append(DownloadCore.fmtSize(t.downloadedBytes))
                                append(" / ")
                                append(DownloadCore.fmtSize(t.totalBytes))
                            }
                            else -> {
                                append(DownloadCore.fmtSize(t.downloadedBytes))
                                append(" / ")
                                append(DownloadCore.fmtSize(t.totalBytes))
                                if (t.speed > 0) {
                                    append(" · ")
                                    append(DownloadCore.fmtSpeed(t.speed))
                                }
                            }
                        }
                    },
                    fontSize = 11.5.sp,
                    color = when (t.status) {
                        "error" -> WLRED
                        "done" -> WLGREEN
                        else -> WLT3
                    },
                )
            }
            Spacer(Modifier.width(10.dp))
            // 操作按钮
            when (t.status) {
                "running" -> IconAction(Icons.Filled.Pause, "暂停", WLPRI) {
                    DownloadCore.pause(t.id)
                }
                "paused" -> IconAction(Icons.Filled.PlayArrow, "继续", WLGREEN) {
                    DownloadCore.start(ctx, t.url, t.fileName, t.title, t.kind)
                }
                "error" -> IconAction(Icons.Filled.Refresh, "重试", WLPRI) {
                    DownloadCore.remove(ctx, t.id)
                    DownloadCore.start(ctx, t.url, t.fileName, t.title, t.kind)
                }
                "done" -> {
                    Text(
                        "打开",
                        fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(9.dp))
                            .background(
                                androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(WLPRI, WLPRI2)
                                )
                            )
                            .clickable { DownloadCore.openFile(ctx, t) }
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            // DL_MGR_V339: 删除改为弹选择（只删记录 / 只删文件 / 都删）
            IconAction(Icons.Filled.DeleteOutline, "删除", WLT3) {
                onAskDelete(t)
            }
        }

        // 进度条
        if (t.status == "running" || t.status == "paused") {
            Spacer(Modifier.height(10.dp))
            BoxWithConstraints(
                Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                    .background(WLTRACK),
            ) {
                val w = maxWidth * t.progress.coerceIn(0f, 1f)
                val barBrush: androidx.compose.ui.graphics.Brush =
                    if (t.status == "paused") {
                        androidx.compose.ui.graphics.SolidColor(WLT3)
                    } else {
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(WLPRI, WLPRI2, Color(0xFFD946EF))
                        )
                    }
                Box(
                    Modifier.width(w).fillMaxHeight().clip(CircleShape)
                        .background(barBrush),
                )
            }
            Spacer(Modifier.height(5.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(t.progressText, fontSize = 10.5.sp, color = WLT3)
                Spacer(Modifier.weight(1f))
                Text(
                    if (t.totalBytes > 0) DownloadCore.fmtSize(t.totalBytes) else "",
                    fontSize = 10.5.sp, color = WLT3,
                )
            }
        }
    }
}

@Composable
private fun IconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(tint.copy(alpha = 0.10f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(16.dp))
    }
}