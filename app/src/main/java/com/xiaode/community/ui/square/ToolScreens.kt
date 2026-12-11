package com.xiaode.community.ui.square


import com.xiaode.community.ui.common.PhKind
import com.xiaode.community.ui.common.KindPlaceholderFill
import com.xiaode.community.ui.common.QfToast
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.*
import com.xiaode.community.ui.theme.BrandBlue
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File




/** 工具列表（嵌入广场的第三个板块） */
// SF_POLISH_ALL: StarFree 风格统一
@Composable
fun ToolsTab(nav: NavController) {
    val scope = rememberCoroutineScope()
    var tools by remember { mutableStateOf<List<ToolOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    suspend fun load() {
        loading = true
        when (val r = safeCall { Repo.api.tools() }) {
            is ApiResult.Ok -> tools = r.data
            is ApiResult.Err -> tools = emptyList()
        }
        loading = false
    }
    LaunchedEffect(Unit) { load() }


    Box(Modifier.fillMaxSize()) {
        when {
            loading -> LoadingBox()
            tools.isEmpty() -> EmptyBox("还没有工具，点右下角上传第一个吧～")
            else -> LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(tools, key = { _, it -> "tool_" + it.id }) { _, t ->
                    ToolRow(t) { nav.navigate("tool_use/" + t.id) }
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
        SmallFloatingActionButton(
            onClick = { nav.navigate("tool_upload") },
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = androidx.compose.foundation.shape.CircleShape,
            elevation = FloatingActionButtonDefaults.elevation(4.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) { Icon(Icons.Filled.Add, "上传工具", modifier = Modifier.size(22.dp)) }
    }
}


@Composable
fun ToolRow(t: ToolOut, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (t.cover.isBlank()) KindPlaceholderFill(PhKind.TOOL)
                else AsyncImage(
                    model = ApiClient.absUrl(t.cover), contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(13.dp)),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                    if (t.status == "pending") {
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFFFF9800).copy(alpha = 0.14f)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                            Text("待审核", fontSize = 9.sp, color = Color(0xFFFF9800))
                        }
                    }
                }
                if (t.intro.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(t.intro, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Spacer(Modifier.height(3.dp))
                Text(t.useCount.toString() + " 次使用 · @" + t.uploaderName, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.OpenInNew, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}




/** 工具使用：WebView 内嵌，右上角跳浏览器 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolWebScreen(nav: NavController, toolId: Int) {
    val ctx = LocalContext.current
    var tool by remember { mutableStateOf<ToolOut?>(null) }
    var webRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableStateOf(0) }
    LaunchedEffect(toolId) {
        when (val r = safeCall { Repo.api.toolDetail(toolId) }) {
            is ApiResult.Ok -> tool = r.data
            is ApiResult.Err -> {}
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tool?.name ?: "工具", fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                },
                actions = {
                    IconButton(onClick = {
                        tool?.url?.let { u ->
                            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (_: Exception) {}
                        }
                    }) { Icon(Icons.Filled.OpenInBrowser, "在浏览器打开", tint = Color.White) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface, titleContentColor = MaterialTheme.colorScheme.onSurface),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().pageFadeIn()) {
            if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            val u = tool?.url
            if (u.isNullOrBlank()) {
                LoadingBox()
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { c ->
                        WebView(c).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) { super.onPageFinished(view, url) }
                            }
                            webChromeClient = object : android.webkit.WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) { progress = newProgress }
                            }
                            loadUrl(u)
                            webRef = this
                        }
                    },
                )
            }
        }
    }
}





/** 上传工具 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolUploadScreen(nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var intro by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var cover by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }


    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                val tmp = File(ctx.cacheDir, "tool_" + System.currentTimeMillis() + ".jpg")
                tmp.writeBytes(bytes)
                val part = MultipartBody.Part.createFormData("file", tmp.name, tmp.asRequestBody("image/jpeg".toMediaTypeOrNull()))
                when (val r = safeCall { Repo.api.uploadToolCover(part) }) {
                    is ApiResult.Ok -> cover = r.data.url
                    is ApiResult.Err -> snackbar.showSnackbar(r.message)
                }
                tmp.delete()
            } catch (e: Exception) { snackbar.showSnackbar(e.message ?: "上传失败") }
        }
    }


    // ==================== TOOL_UPLOAD_V2 上传工具页（重做 UI）====================
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("上传工具", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
        ) {
            Spacer(Modifier.height(6.dp))

            // ── 顶部提示条 ──
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrandBlue.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Info, null, tint = BrandBlue, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "提交后需审核，通过后会展示在「工具」板块",
                    fontSize = 12.sp, color = BrandBlue,
                )
            }
            Spacer(Modifier.height(14.dp))

            // ── 卡片1：封面 ──
            ToolUploadCard(title = "工具封面", icon = Icons.Filled.Image) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(96.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                picker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (cover.isBlank()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Filled.AddPhotoAlternate, null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("上传封面", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            AsyncImage(
                                model = ApiClient.absUrl(cover), contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(14.dp)),
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (cover.isBlank()) "建议方图，尺寸 512×512" else "封面已上传",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "清晰封面能提升点击率",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (cover.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "点击图片可更换",
                                fontSize = 11.sp, color = BrandBlue,
                                modifier = Modifier.clickable {
                                    picker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ── 卡片2：基本信息 ──
            ToolUploadCard(title = "基本信息", icon = Icons.Filled.Edit) {
                ToolField(
                    label = "工具名称",
                    required = true,
                    value = name,
                    onChange = { name = it.take(30) },
                    placeholder = "例如：在线图片压缩",
                    counter = "${name.length}/30",
                )
                Spacer(Modifier.height(14.dp))
                ToolField(
                    label = "工具简介",
                    required = false,
                    value = intro,
                    onChange = { intro = it.take(100) },
                    placeholder = "一句话说明这个工具能做什么",
                    singleLine = false,
                    minHeight = 76.dp,
                    counter = "${intro.length}/100",
                )
            }

            Spacer(Modifier.height(12.dp))

            // ── 卡片3：网站地址 ──
            ToolUploadCard(title = "网站地址", icon = Icons.Filled.Link) {
                ToolField(
                    label = "网址",
                    required = true,
                    value = url,
                    onChange = { url = it },
                    placeholder = "https://example.com",
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val okUrl = url.startsWith("http://") || url.startsWith("https://")
                    Icon(
                        if (okUrl) Icons.Filled.CheckCircle else Icons.Filled.Info, null,
                        tint = if (okUrl) Color(0xFF2BB673) else Color(0xFF9A9FB0),
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (url.isBlank()) "需以 http:// 或 https:// 开头"
                        else if (okUrl) "地址格式正确" else "地址需以 http:// 或 https:// 开头",
                        fontSize = 11.5.sp,
                        color = if (url.isBlank()) Color(0xFF9A9FB0)
                        else if (okUrl) Color(0xFF2BB673) else Color(0xFFEF4444),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── 提交大按钮 ──
            Button(
                onClick = submit@{
                    if (name.isBlank()) {
                        scope.launch { snackbar.showSnackbar("请填写工具名称") }; return@submit
                    }
                    if (!url.startsWith("http")) {
                        scope.launch { snackbar.showSnackbar("网址需以 http:// 或 https:// 开头") }; return@submit
                    }
                    submitting = true
                    scope.launch {
                        when (val r = safeCall {
                            Repo.api.createTool(ToolCreateIn(name.trim(), cover, intro.trim(), url.trim()))
                        }) {
                            is ApiResult.Ok -> {
                                snackbar.showSnackbar("提交成功，等待审核")
                                delay(700)
                                    QfToast.ok("上传工具成功，等待审核")
                            nav.popBackStack()
                            }
                            is ApiResult.Err -> QfToast.fail("上传工具失败", r.message)
                        }
                        submitting = false
                    }
                },
                enabled = !submitting && name.isNotBlank() && url.isNotBlank(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                        color = Color.White,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("提交中…", fontWeight = FontWeight.Bold)
                } else {
                    Text("提交审核", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
@Composable
private fun ToolUploadCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(24.dp).clip(RoundedCornerShape(7.dp))
                    .background(BrandBlue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = BrandBlue, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

/** TOOL_UPLOAD_V2: 带独立标签行的输入框 */
@Composable
private fun ToolField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    required: Boolean = false,
    singleLine: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp = 44.dp,
    counter: String? = null,
    keyboardType: androidx.compose.ui.text.input.KeyboardType =
        androidx.compose.ui.text.input.KeyboardType.Text,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (required) {
                Spacer(Modifier.width(2.dp))
                Text("*", fontSize = 12.5.sp, color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            if (counter != null) {
                Text(counter, fontSize = 11.sp, color = Color(0xFF9A9FB0))
            }
        }
        Spacer(Modifier.height(7.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = { Text(placeholder, fontSize = 13.5.sp, color = Color(0xFFB0B5C3)) },
            singleLine = singleLine,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
            shape = RoundedCornerShape(11.dp),
            textStyle = androidx.compose.ui.text.TextStyle(
                fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurface,
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BrandBlue,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                cursorColor = BrandBlue,
            ),
        )
    }
}
