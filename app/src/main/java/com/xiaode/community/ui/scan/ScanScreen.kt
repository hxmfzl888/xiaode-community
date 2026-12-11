package com.xiaode.community.ui.scan

import android.Manifest
import androidx.annotation.OptIn
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.Repo
import com.xiaode.community.data.safeCall
import kotlinx.coroutines.launch
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

// ============================================================
// SCAN_UI_V1: 扫码
// 支持：UID / 用户主页链接 / 普通链接 / 登录二维码
// ============================================================

@OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
fun ScanScreen(nav: NavController) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current

    var hasPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok -> hasPerm = ok }

    var result by remember { mutableStateOf<String?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var scanning by remember { mutableStateOf(true) }
    var resolving by remember { mutableStateOf(false) }   // SCAN_UID_RESOLVE
    val scope = rememberCoroutineScope()

    // 首次进入申请权限
    LaunchedEffect(Unit) {
        if (!hasPerm) permLauncher.launch(Manifest.permission.CAMERA)
    }

    // 扫描线动画
    val inf = rememberInfiniteTransition(label = "scan")
    val scanY by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Reverse),
        label = "y",
    )

    Box(Modifier.fillMaxSize().background(Color.Black)) {

        if (hasPerm) {
            // ===== 相机预览 =====
            AndroidView(
                factory = { c ->
                    val pf = PreviewView(c).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture = ProcessCameraProvider.getInstance(c)
                    providerFuture.addListener({
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(pf.surfaceProvider)
                        }
                        val scanner = BarcodeScanning.getClient(
                            BarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_CODE_128, Barcode.FORMAT_EAN_13)
                                .build()
                        )
                        val exec = Executors.newSingleThreadExecutor()
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(exec) { proxy: ImageProxy ->
                            val media = proxy.image
                            if (media == null) {
                                proxy.close()
                                return@setAnalyzer
                            }
                            val img = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                            scanner.process(img)
                                .addOnSuccessListener { list ->
                                    if (scanning && result == null) {
                                        list.firstOrNull()?.rawValue?.let { v ->
                                            if (v.isNotBlank()) {
                                                scanning = false
                                                result = v
                                            }
                                        }
                                    }
                                }
                                .addOnCompleteListener { proxy.close() }
                        }
                        try {
                            provider.unbindAll()
                            val cam = provider.bindToLifecycle(
                                lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis,
                            )
                            camera = cam
                        } catch (e: Exception) {
                        }
                    }, ContextCompat.getMainExecutor(c))
                    pf
                },
                modifier = Modifier.fillMaxSize(),
            )

            // ===== 取景框 =====
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(250.dp)
                        .border(
                            2.5.dp,
                            Brush.linearGradient(listOf(Color(0xFF9C7BFF), Color(0xFF3CC9A4))),
                            RoundedCornerShape(22.dp),
                        )
                ) {
                    // 扫描线
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val h = maxHeight
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .offset(y = h * scanY)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color(0xFF9C7BFF).copy(alpha = 0.9f),
                                            Color.Transparent,
                                        )
                                    )
                                )
                        )
                    }
                }
            }

            // ===== 顶部栏 =====
            Row(
                Modifier.fillMaxWidth().padding(top = 44.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f))
                        .clickable { nav.popBackStack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, "关闭", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f))
                        .clickable {
                            torchOn = !torchOn
                            try {
                                camera?.cameraControl?.enableTorch(torchOn)
                            } catch (e: Exception) {
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (torchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        "闪光灯",
                        tint = if (torchOn) Color(0xFFFFD54F) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // ===== 底部提示 =====
            Column(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 60.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "将二维码放入框内，自动识别",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "支持：用户 UID / 主页链接 / 网页链接",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.5f),
                )
            }
        } else {
            // ===== 无权限 =====
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("📷", fontSize = 48.sp)
                Spacer(Modifier.height(16.dp))
                Text("需要相机权限", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "扫码需要使用相机，请授予权限",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3CC9A4)),
                ) { Text("授予权限") }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { nav.popBackStack() }) {
                    Text("返回", color = Color.White.copy(alpha = 0.6f))
                }
            }
        }
    }

    // ===== 识别结果弹窗 =====
    if (result != null) {
        val v = result!!
        val action = remember(v) { classify(v) }
        AlertDialog(
            onDismissRequest = {
                result = null
                scanning = true
            },
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(action.emoji, fontSize = 20.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("识别结果", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column {
                    Text(
                        action.label,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ) {
                        Text(
                            v,
                            Modifier.padding(12.dp).fillMaxWidth(),
                            fontSize = 13.sp,
                            maxLines = 6,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !resolving, onClick = {
                    when (action.type) {
                        // QR_LOGIN_CLIENT_V1: 确认扫码登录
                        "qrlogin" -> {
                            resolving = true
                            scope.launch {
                                when (val r = safeCall { Repo.api.qrConfirm(
                                    com.xiaode.community.data.QrConfirmIn(action.url)
                                ) }) {
                                    is ApiResult.Ok -> {
                                        resolving = false
                                        result = null
                                        scanning = true
                                        android.widget.Toast.makeText(
                                            ctx,
                                            "✅ 登录确认成功，电脑端即将进入",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                        nav.popBackStack()
                                    }
                                    is ApiResult.Err -> {
                                        resolving = false
                                        android.widget.Toast.makeText(
                                            ctx, r.message, android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                        "user" -> {
                            if (action.userId > 0) {
                                result = null
                                scanning = true
                                nav.popBackStack()
                                nav.navigate("user/${action.userId}")
                            } else {
                                // SCAN_UID_RESOLVE: 纯 UID 需要先反查 userId
                                resolving = true
                                scope.launch {
                                    when (val r = safeCall { Repo.api.searchUsers(v) }) {
                                        is ApiResult.Ok -> {
                                            val hit = r.data.firstOrNull { it.uid == v }
                                                ?: r.data.firstOrNull()
                                            resolving = false
                                            if (hit != null) {
                                                result = null
                                                scanning = true
                                                nav.popBackStack()
                                                nav.navigate("user/${hit.id}")
                                            }
                                        }
                                        is ApiResult.Err -> {
                                            resolving = false
                                            scanning = true
                                        }
                                    }
                                }
                            }
                        }
                        "url" -> {
                            result = null
                            scanning = true
                            try {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(action.url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (e: Exception) {
                            }
                        }
                        else -> {
                            result = null
                            scanning = true
                        }
                    }
                }) {
                    Text(if (resolving) "查询中…" else if (action.type == "none") "知道了" else action.btnText)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    result = null
                    scanning = true
                }) { Text("重新扫描") }
            },
        )
    }
}

// ============================================================
// 内容分类
// ============================================================
private data class ScanAction(
    val type: String,      // user / url / text
    val label: String,
    val emoji: String,
    val btnText: String,
    val userId: Int = 0,
    val url: String = "",
)

private fun classify(raw: String): ScanAction {
    val v = raw.trim()

    // 1. 纯 UID（6-10 位数字）→ 但当心与普通数字混淆
    if (v.length in 6..10 && v.all { it.isDigit() }) {
        return ScanAction("user", "用户 UID", "👤", "查看用户", userId = 0)
    }

    // 2. 社区用户链接 https://api.example.com/user/12 或 example.com/user/12
    Regex("""(?:https?://)?(?:api\.)?delai\.fun/(?:#/)?user/(\d+)""").find(v)?.let {
        return ScanAction("user", "用户主页", "👤", "打开主页", userId = it.groupValues[1].toInt())
    }

    // 3. XIAODE:USER:12 自定义协议
    Regex("""^XIAODE:USER:(\d+)$""").let { _ ->
        if (v.startsWith("XIAODE:USER:")) {
            v.removePrefix("XIAODE:USER:").toIntOrNull()?.let {
                return ScanAction("user", "用户主页", "👤", "打开主页", userId = it)
            }
        }
    }

    // 4. QR_LOGIN_CLIENT_V1: 登录二维码
    if (v.startsWith("XIAODE:LOGIN:")) {
        return ScanAction(
            type = "qrlogin",
            label = "登录确认",
            emoji = "🔑",
            btnText = "确认登录",
            url = v.removePrefix("XIAODE:LOGIN:"),
        )
    }
    if (v.startsWith("XDBANK:LOGIN:")) {
        return ScanAction("none", "小德银行登录码", "🏦", "知道了")
    }

    // 5. 普通链接
    if (v.startsWith("http://") || v.startsWith("https://")) {
        return ScanAction("url", "网页链接", "🌐", "打开链接", url = v)
    }

    // 6. 其他文本
    return ScanAction("none", "文本内容", "📝", "知道了")
}
