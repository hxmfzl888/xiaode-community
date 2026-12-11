package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.data.Wallpaper
import com.xiaode.community.ui.common.QfToast
import com.xiaode.community.ui.common.WallpaperState
import com.xiaode.community.ui.common.currentUid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * WALLPAPER_SCREEN_V1: 自定义背景（仅本地，仅自己可见）
 *
 * 与「个性背景」的区别：
 *   个性背景 = 上传到服务器，别人看你主页时看到
 *   自定义背景 = 只存本地，只有你自己看到的整个 App 底色
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperScreen(nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val uid = remember { currentUid() }
    val ver = WallpaperState.version

    var busy by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var hasBg by remember { mutableStateOf(false) }
    var dim by remember { mutableStateOf(Wallpaper.DEFAULT_DIM) }
    var confirmClear by remember { mutableStateOf(false) }

    // 加载预览
    fun reload() {
        val f = Wallpaper.file(ctx, uid)
        hasBg = f != null
        dim = Wallpaper.dim(ctx, uid)
        preview = if (f != null) {
            runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
        } else null
    }
    LaunchedEffect(uid, ver) { reload() }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) { Wallpaper.save(ctx, uid, uri) }
            busy = false
            if (ok) {
                WallpaperState.bump()
                QfToast.ok("背景设置成功")
            } else {
                QfToast.fail("背景设置失败", "图片解码或写入失败 uri=$uri")
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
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
                        tint = Color(0xFF1B1F23),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    "自定义背景",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1B1F23),
                )
            }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(14.dp))

            // ===== 预览卡 =====
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(200.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFEDEFF2))
                    .clickable(enabled = !busy) {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                val img = preview
                if (img != null) {
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    // 暗度效果预览
                    if (dim > 0.001f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = dim))
                        )
                    }
                    // 底部小提示
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0x66000000))
                            .padding(vertical = 6.dp),
                    ) {
                        Text(
                            "点击更换",
                            fontSize = 11.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.AddPhotoAlternate, null,
                            tint = Color(0xFFB0B8C1),
                            modifier = Modifier.size(38.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "从相册选择背景图",
                            fontSize = 13.sp,
                            color = Color(0xFF8A939D),
                        )
                    }
                }

                if (busy) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                        )
                    }
                }
            }

            // ===== 说明 =====
            Spacer(Modifier.height(10.dp))
            Text(
                "背景图只保存在本机，不会上传服务器。\n别人访问你主页时看到的仍是「个性背景」。",
                fontSize = 10.5.sp,
                color = Color(0xFF9CA3AF),
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            // ===== 暗度 =====
            if (hasBg) {
                Spacer(Modifier.height(18.dp))
                WpGroupTitle("背景暗度")

                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(wpCardBg())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "调暗一点，文字更清楚",
                            fontSize = 12.5.sp,
                            color = Color(0xFF4A5560),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${(dim * 100).toInt()}%",
                            fontSize = 12.5.sp,
                            color = Color(0xFF3CC9A4),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Slider(
                        value = dim,
                        onValueChange = { v ->
                            dim = v
                            Wallpaper.setDim(ctx, uid, v)
                            WallpaperState.bump()
                        },
                        valueRange = 0f..Wallpaper.MAX_DIM,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF3CC9A4),
                            activeTrackColor = Color(0xFF3CC9A4),
                            inactiveTrackColor = Color(0xFFE4E0F2),
                        ),
                    )
                }
            }

            // ===== 恢复默认 =====
            if (hasBg) {
                Spacer(Modifier.height(18.dp))
                WpGroupTitle("恢复")

                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(wpCardBg())
                        .clickable { confirmClear = true }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.RestartAlt, null,
                        tint = Color(0xFFE05A5A),
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "恢复默认背景",
                        fontSize = 13.5.sp,
                        color = Color(0xFFE05A5A),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }

    // ===== 确认清除 =====
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("恢复默认背景？", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "删除本机保存的背景图，界面恢复成白色。",
                    fontSize = 13.sp,
                    color = Color(0xFF5A6570),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Wallpaper.clear(ctx, uid)
                    WallpaperState.bump()
                    confirmClear = false
                    QfToast.ok("已恢复默认背景")
                }) {
                    Text("恢复", color = Color(0xFFE05A5A), fontWeight = FontWeight.Medium)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("取消", color = Color(0xFF8A939D))
                }
            },
            containerColor = wpCardBg(),
            shape = RoundedCornerShape(18.dp),
        )
    }
}

@Composable
private fun WpGroupTitle(t: String) {
    Text(
        t,
        fontSize = 11.5.sp,
        color = Color(0xFF9CA3AF),
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 26.dp, bottom = 7.dp),
    )
}