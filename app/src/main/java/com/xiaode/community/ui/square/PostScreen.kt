@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.xiaode.community.ui.square

import com.xiaode.community.ui.common.QfToast
import android.net.Uri
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.graphics.Typeface
import android.widget.EditText
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.xiaode.community.ui.common.PollEditor  // POLL_EDIT_V1
import com.xiaode.community.ui.common.PollDraft
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.ui.common.CODE_LANGS
import com.xiaode.community.ui.common.ProgressRequestBody
import com.xiaode.community.ui.common.RichEditField
import com.xiaode.community.ui.common.RichFormat
import com.xiaode.community.ui.common.clickableNoRipple
import com.xiaode.community.ui.common.langLabel
import com.xiaode.community.ui.theme.BrandBlue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import com.xiaode.community.ui.common.pageFadeIn

/** v2.1 固定标签（不可自定义） */
val POST_TAGS = listOf("教程", "求助", "分享", "讨论")

/** 颜色选择（VIP 专属） */
private val COLOR_CHOICES: List<Pair<String, Color>> = listOf(
    "红" to Color(0xFFEF4444),
    "蓝" to Color(0xFF2196F3),
    "绿" to Color(0xFF4CAF50),
    "橙" to Color(0xFFFF9800),
    "紫" to Color(0xFF9C27B0),
    "粉" to Color(0xFFE91E63),
)

/** 发帖页状态 */
data class PostUiState(
    val isVip: Boolean = false,
    val level: Int = 1,
    val uploading: Boolean = false,
    val submitting: Boolean = false,
    val toast: String? = null,
    // LOCAL_SHOW_V1: 发布成功后返回的新帖（供本地插入）
    val localCreated: com.xiaode.community.data.MomentOut? = null,
)

class PostViewModel : ViewModel() {
    private val api = Repo.api
    private val _ui = MutableStateFlow(PostUiState())
    val ui = _ui.asStateFlow()
    private val ctx = XiaodeApp.context

    /** 图片上限：非VIP 3张，VIP 5张 */
    val maxImages get() = if (_ui.value.isVip) 5 else 3
    /** 视频上限：非VIP 0，VIP 2个 */
    val maxVideos get() = if (_ui.value.isVip) 2 else 0

    init {
        try {
            val js = com.xiaode.community.XiaodeApp.store.currentUserJson
            val lv = js?.let { Regex("\"level\"\\s*:\\s*(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 1
            _ui.value = _ui.value.copy(level = lv)
        } catch (_: Throwable) {}
        viewModelScope.launch {
            when (val r = safeCall { api.vipMe() }) {
                is ApiResult.Ok -> _ui.value = _ui.value.copy(isVip = r.data.isVip)
                is ApiResult.Err -> {}
            }
        }
    }

    /**
     * VIDEO_UPLOAD_V2: 上传本地文件
     *  - 视频 → /api/users/videos（后端专门接口，100MB 上限）
     *  - 图片 → /api/users/images
     *  - 带进度回调，失败抛异常（不再静默返回 null）
     */
    suspend fun upload(
        uri: Uri,
        isVideo: Boolean,
        onProgress: (Float) -> Unit = {},
    ): String? {
        // 1) 取文件名 + 真实扩展名 + MIME
        var displayName = if (isVideo) "video.mp4" else "image.jpg"
        var mime = if (isVideo) "video/mp4" else "image/jpeg"
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val ni = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (ni >= 0 && c.moveToFirst()) {
                    c.getString(ni)?.let { if (it.isNotBlank()) displayName = it }
                }
            }
            ctx.contentResolver.getType(uri)?.let { mime = it }
        } catch (_: Throwable) {}

        val ext = displayName.substringAfterLast('.', "").lowercase()
            .ifBlank { if (isVideo) "mp4" else "jpg" }

        // 2) 拷到缓存（ContentResolver 的流不能用于进度统计）
        val tmp = File(ctx.cacheDir, "up_${System.currentTimeMillis()}.$ext")
        try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(256 * 1024)
                    var read: Int
                    while (input.read(buf).also { read = it } > 0) {
                        output.write(buf, 0, read)
                    }
                }
            } ?: throw IllegalStateException("无法读取所选文件")
        } catch (e: Throwable) {
            tmp.delete()
            throw IllegalStateException("读取文件失败：${e.message}")
        }

        if (tmp.length() <= 0L) {
            tmp.delete()
            throw IllegalStateException("文件为空")
        }

        // 3) 上传（带进度）
        try {
            val mimePart = (if (mime.isBlank()) "application/octet-stream" else mime).toMediaTypeOrNull()
            val progressBody = ProgressRequestBody(tmp, mimePart, onProgress)
            val part = MultipartBody.Part.createFormData("file", displayName, progressBody)
            val res = if (isVideo) api.uploadVideo(part) else api.uploadImage(part)
            onProgress(1f)
            return res.url
        } catch (e: retrofit2.HttpException) {
            val detail = try {
                e.response()?.errorBody()?.string().orEmpty()
            } catch (_: Throwable) { "" }
            val msg = Regex("\"detail\"\\s*:\\s*\"([^\"]*)\"").find(detail)?.groupValues?.get(1)
                ?: "HTTP ${e.code()}"
            throw IllegalStateException(if (isVideo) "视频上传失败：$msg" else "图片上传失败：$msg")
        } catch (e: java.net.SocketTimeoutException) {
            throw IllegalStateException("上传超时，请检查网络或换小一点的视频")
        } catch (e: Throwable) {
            throw IllegalStateException("上传失败：${e.message ?: e::class.simpleName}")
        } finally {
            tmp.delete()
        }
    }

    fun submit(
        title: String,
        content: String,
        images: List<String>,
        videos: List<String>,
        channelId: Int,
        tags: List<String>,
        allowDownload: Boolean = false,
        lang: String = "",
        pollQuestion: String = "",
        pollOptions: List<String> = emptyList(),
        hideIp: Boolean = false,
        // CODE_FILE_V1: 上传的代码文件（空 = 纯粘贴代码，走老流程）
        codeFileUrl: String = "",
        codeFileName: String = "",
        codeFileSize: Int = 0,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(submitting = true)
            try {
                val body = MomentCreateIn(
                    title = title, content = content, images = images, videos = videos,
                    channelId = channelId, tags = tags, lang = lang, allowDownload = allowDownload,
                    hideIp = hideIp,
                    codeFileUrl = codeFileUrl,
                    codeFileName = codeFileName,
                    codeFileSize = codeFileSize,
                )
                when (val r = safeCall { api.createMoment(body) }) {
                    is ApiResult.Ok -> {
                        // LOCAL_SHOW_V1: 存入桥接，广场页回来时立即显示
                        com.xiaode.community.data.PendingPost.put(r.data)
                        // POLL_CREATE_AFTER: 若填写了投票，紧接着创建
                        if (pollQuestion.isNotBlank() && pollOptions.size >= 2) {
                            try {
                                val endAt = java.text.SimpleDateFormat(
                                    "yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US
                                ).format(java.util.Date(System.currentTimeMillis() + 3L * 24 * 3600 * 1000))
                                safeCall {
                                    api.createPoll(
                                        r.data.id,
                                        com.xiaode.community.data.PollCreateIn(
                                            question = pollQuestion,
                                            options = pollOptions.map {
                                                com.xiaode.community.data.PollOptionIn(it)
                                            },
                                            endAt = endAt,
                                        ),
                                    )
                                }
                            } catch (_: Throwable) {
                            }
                        }
                        QfToast.ok("发布成功，审核中")
                        _ui.value = _ui.value.copy(
                            submitting = false,
                            toast = "",
                        )
                        onDone()
                        return@launch
                    }
                    is ApiResult.Err -> {
                        QfToast.fail("发布失败", r.message)
                        _ui.value = _ui.value.copy(submitting = false, toast = "")
                        return@launch
                    }
                    else -> {}
                }
            } catch (e: Throwable) {
                _ui.value = _ui.value.copy(submitting = false, toast = (e.message ?: "发布失败"))
            } finally {
                // 无论如何都复位，避免按钮永久禁用
                if (_ui.value.submitting) _ui.value = _ui.value.copy(submitting = false)
            }
        }
    }

    fun consumeToast() { _ui.value = _ui.value.copy(toast = null) }
    fun resetSubmitting() { if (_ui.value.submitting) _ui.value = _ui.value.copy(submitting = false) }
}

/**
 * 全屏发帖页（v2.1）。
 * 富文本所见即所得：选中文字点 B/I/U/A 直接变样式，不再显示标记符号。
 * 新增：固定 4 标签多选（最多 3）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostScreen(nav: NavController, channelId: Int = 0) {
    val vm: PostViewModel = viewModel()
    var pollDraft by remember { mutableStateOf(PollDraft()) }  // POLL_EDIT_V1
    // 进入页面时复位提交状态，避免上一次异常导致按钮永远点不动
    LaunchedEffect(Unit) { vm.resetSubmitting() }
    val ui by vm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    // VIDEO_UPLOAD_V3: 上传进度与状态
    var uploadProgress by remember { mutableStateOf(-1f) }
    var uploadLabel by remember { mutableStateOf("") }
    val ctx = LocalContext.current

    // 富文本正文：EditText 是唯一真源，这里镜像一份用于提交
    var richText by remember { mutableStateOf<Spannable>(SpannableString("")) }
    var editor by remember { mutableStateOf<EditText?>(null) }
    var codeText by remember { mutableStateOf("") }
    var codeFilePreview by remember { mutableStateOf("") }  // FILE_ONLY_V1

    var title by remember { mutableStateOf("") }
    val uploadedImages = remember { mutableStateListOf<String>() }
    val uploadedVideos = remember { mutableStateListOf<String>() }
    var allowDownload by remember { mutableStateOf(false) }
    // IP_REGION_V1: 本条帖子是否隐藏归属地
    var hideIp by remember { mutableStateOf(false) }
    val uploading = remember { mutableStateOf(false) }
    var selChannel by remember { mutableStateOf(channelId) }
    var chanMenu by remember { mutableStateOf(false) }
    var joinedChannels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    // 文字 / 代码
    var isCode by remember { mutableStateOf(false) }
    var codeLang by remember { mutableStateOf("js") }
    // CODE_FILE_V1: 上传的代码文件（空 = 纯粘贴，原流程完全不受影响）
    var cfUrl by remember { mutableStateOf("") }
    var cfName by remember { mutableStateOf("") }
    var cfSize by remember { mutableIntStateOf(0) }
    var cfUploading by remember { mutableStateOf(false) }
    var langMenu by remember { mutableStateOf(false) }
    // TAG_INLINE_V2: 标签只存在正文里，不再有独立 state
    // 颜色弹层
    var colorMenu by remember { mutableStateOf(false) }
    var showEmojiPanel by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        when (val r = safeCall { Repo.api.joinedChannels() }) {
            is ApiResult.Ok -> joinedChannels = r.data
            is ApiResult.Err -> {}
        }
    }

    LaunchedEffect(ui.toast) {
        ui.toast?.let { snackbar.showSnackbar(it); vm.consumeToast() }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(vm.maxImages)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val canAdd = vm.maxImages - uploadedImages.size
        uploading.value = true; uploadProgress = 0f; uploadLabel = "图片上传中"
        viewModelScopeUpload(
            vm, uris.take(canAdd), false, uploadedImages,
            onProgress = { uploadProgress = it },
            onError = { msg -> uploading.value = false; uploadProgress = -1f
                kotlinx.coroutines.MainScope().launch { snackbar.showSnackbar(msg) } },
            onDone = { uploading.value = false; uploadProgress = -1f },
        )
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading.value = true; uploadProgress = 0f; uploadLabel = "视频上传中"
        viewModelScopeUpload(
            vm, listOf(uri), true, uploadedVideos,
            onProgress = { uploadProgress = it },
            onError = { msg -> uploading.value = false; uploadProgress = -1f
                kotlinx.coroutines.MainScope().launch { snackbar.showSnackbar(msg) } },
            onDone = { uploading.value = false; uploadProgress = -1f },
        )
    }

    // CODE_FILE_V1: 选择并上传代码文件（仅代码模式可见）
    val codeFilePicker = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        cfUploading = true
        kotlinx.coroutines.MainScope().launch {
            try {
                // 解析文件名
                var name: String = "code.txt"
                try {
                    ctx.contentResolver.query(uri, null, null, null, null)?.use { cur ->
                        val i = cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (i >= 0 && cur.moveToFirst()) {
                            name = cur.getString(i) ?: "code.txt"
                        }
                    }
                } catch (_: Throwable) {}
                val ext: String = name.substringAfterLast('.').lowercase()
                val allow = setOf(
                    "html", "htm", "css", "js", "mjs", "ts", "jsx", "tsx",
                    "json", "xml", "svg", "md", "txt",
                    "py", "java", "kt", "c", "cpp", "h", "hpp", "cs", "go", "rs", "rb",
                    "sql", "vue", "yml", "yaml", "ini", "toml", "lua"
                )
                if (ext !in allow) {
                    snackbar.showSnackbar("不支持的文件类型，仅支持代码/文本文件")
                    cfUploading = false
                    return@launch
                }
                val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes == null || bytes.isEmpty()) {
                    snackbar.showSnackbar("文件为空或无法读取")
                    cfUploading = false
                    return@launch
                }
                if (bytes.size > 2 * 1024 * 1024) {
                    snackbar.showSnackbar("文件过大，最大支持 2MB")
                    cfUploading = false
                    return@launch
                }
                val part = okhttp3.MultipartBody.Part.createFormData(
                    "file", name,
                    okhttp3.RequestBody.create("text/plain".toMediaTypeOrNull(), bytes)
                )
                when (val r = safeCall { Repo.api.uploadCodeFile(part) }) {
                    is ApiResult.Ok -> {
                        cfUrl = r.data.url
                        cfName = r.data.name.ifBlank { name }
                        cfSize = r.data.size
                        // FILE_ONLY_V1: 上传文件后不再把全文填进编辑框，
                        //   编辑框保持空白，只显示文件名卡片，避免"上传后又粘贴成文字"
                        val text = runCatching { bytes.toString(charset("UTF-8")) }
                            .getOrElse { bytes.toString(charset("GBK")) }
                        codeText = ""
                        codeFilePreview = text
                        val langMap = mapOf(
                            "html" to "html", "htm" to "html",
                            "css" to "css", "js" to "js", "mjs" to "js",
                            "py" to "py", "java" to "java", "kt" to "kt",
                            "json" to "json", "xml" to "xml", "md" to "md",
                        )
                        langMap[ext]?.let { codeLang = it }
                        snackbar.showSnackbar("已上传：${cfName}")
                    }
                    is ApiResult.Err -> snackbar.showSnackbar("上传失败：" + r.message)
                    else -> {}
                }
            } catch (e: Throwable) {
                snackbar.showSnackbar("上传失败：" + (e.message ?: "未知错误"))
            } finally {
                cfUploading = false
            }
        }
    }
    // 提交用的最终正文：文字模式序列化为标记，代码模式原样
    // 提交时实时从编辑器读取最新内容（setSpan 不会触发 TextWatcher，richText 镜像会滞后）
    fun buildFinalContent(): String {
        // CODE_FILE_NOBODY_V1: 上传过代码文件时，正文留空
        //   文件本身已单独上传，详情页用 CodeFileCard 显示，不再把全文塞进正文
        if (isCode && cfUrl.isNotBlank()) return ""
        if (isCode) return codeText
        val live = editor?.text
        return if (live is Spanned) RichFormat.toMarkup(live) else RichFormat.toMarkup(richText)
    }
    // 是否可提交：轻量判断，绝不在重组期调用 toMarkup
    val canSubmit by remember {
        derivedStateOf {
            when {
                ui.submitting -> false
                uploadedImages.isNotEmpty() || uploadedVideos.isNotEmpty() -> true
                isCode -> codeText.isNotBlank() || cfUrl.isNotBlank()
                else -> richText.isNotBlank() || (editor?.text?.isNotBlank() == true)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (selChannel > 0) "发到频道" else "发帖",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.Filled.Close, "取消", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            val finalContent = buildFinalContent()
                            if (finalContent.isNotBlank() ||
                                uploadedImages.isNotEmpty() ||
                                uploadedVideos.isNotEmpty()
                            ) {
                                vm.submit(
                                    title = title.trim(),
                                    content = finalContent,
                                    images = uploadedImages,
                                    videos = uploadedVideos,
                                    channelId = selChannel,
                                    tags = parseTagsFromText(finalContent),
                                    allowDownload = allowDownload,
                                    // IP_REGION_V1: 本条帖子隐藏归属地
                                    hideIp = hideIp,
                                    lang = if (isCode) codeLang else "",
                                    // CODE_FILE_V1: 上传过文件才有值
                                    codeFileUrl = if (isCode) cfUrl else "",
                                    codeFileName = if (isCode) cfName else "",
                                    codeFileSize = if (isCode) cfSize else 0,
                                    // POLL_CREATE_AFTER
                                    pollQuestion = if (pollDraft.valid) pollDraft.question.trim() else "",
                                    pollOptions = if (pollDraft.valid)
                                        pollDraft.options.filter { it.isNotBlank() } else emptyList(),
                                    onDone = { nav.popBackStack() },
                                )
                            }
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(50),
                        // POST_UI_V3: 渐变实心胶囊按钮
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            disabledContentColor = Color.White.copy(alpha = 0.8f),
                        ),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 9.dp),
                        elevation = ButtonDefaults.buttonElevation(2.dp, 2.dp, 0.dp),
                        modifier = Modifier.padding(end = 6.dp),
                    ) {
                        Text("发布", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    }
                },
                // STARFREE_POST: 白色顶栏 + 主色文字（替代原紫色）
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
        containerColor = Color(0xFFF5F6F8),
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().background(MaterialTheme.colorScheme.background)
                .pageFadeIn()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(10.dp))
            // UI_MERGE_V342: 发布位置卡片 —— 整块顶部圆角，下方接标题/正文
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Public, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("发布到", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(10.dp))
                Box {
                    // STARFREE_POST: 主色胶囊
                    Row(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .clickable { chanMenu = true }.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (selChannel == 0) "广场" else (joinedChannels.firstOrNull { it.id == selChannel }?.name ?: "频道"),
                            fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium,
                        )
                        Icon(Icons.Filled.ArrowDropDown, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    }
                    DropdownMenu(expanded = chanMenu, onDismissRequest = { chanMenu = false }) {
                        DropdownMenuItem(text = { Text("广场", fontSize = 14.sp) }, onClick = { selChannel = 0; chanMenu = false })
                        joinedChannels.forEach { ch ->
                            DropdownMenuItem(text = { Text("#${ch.name}", fontSize = 14.sp) }, onClick = { selChannel = ch.id; chanMenu = false })
                        }
                    }
                }
            }
            // UI_MERGE_V342: 标题与上方合并，不再单独成卡（去 Spacer + 去独立圆角）
            com.xiaode.community.ui.common.QfGrowDivider(
                Modifier.padding(horizontal = 14.dp),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "标题",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.height(10.dp).width(1.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "一句话说清楚",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${title.length}/50",
                        fontSize = 11.sp,
                        color = if (title.length >= 50) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 50) title = it },
                    placeholder = { Text("标题（至少3个字）", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            }
            // TAG_INLINE_V2: 不再有独立标签框，只提供「#」符号插入按钮
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // # 插入按钮
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .clickable {
                            val et = editor
                            if (et != null) {
                                val st = et.selectionStart.coerceAtLeast(0)
                                val en = et.selectionEnd.coerceAtLeast(0)
                                val a = minOf(st, en); val b = maxOf(st, en)
                                et.text.replace(a, b, "#")
                                et.setSelection(a + 1)
                                richText = SpannableString(et.text)
                            } else {
                                richText = SpannableString(richText.toString() + "#")
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("#", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "点 # 插入标签符号，直接在正文里输入标签名",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                )
                Spacer(Modifier.weight(1f))
                // 从正文解析出的标签预览
                val previewTags = remember(richText) { parseTagsFromText(richText.toString()) }
                if (previewTags.isNotEmpty()) {
                    Text(
                        previewTags.take(3).joinToString(" ") { "#$it" },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
            // 文字 / 代码 切换 + 语言
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(selected = !isCode, onClick = { if (isCode) isCode = false }, label = { Text("文字", fontSize = 12.sp) })
                Spacer(Modifier.width(6.dp))
                FilterChip(selected = isCode, onClick = { if (!isCode) isCode = true }, label = { Text("代码", fontSize = 12.sp) })
                if (isCode) {
                    Spacer(Modifier.width(8.dp))
                    Box {
                        Row(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .clickable { langMenu = true }.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(langLabel(codeLang), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Icon(Icons.Filled.ArrowDropDown, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(expanded = langMenu, onDismissRequest = { langMenu = false }) {
                            CODE_LANGS.forEach { (key, label) ->
                                DropdownMenuItem(text = { Text(label, fontSize = 13.sp) }, onClick = { codeLang = key; langMenu = false })
                            }
                        }
                    }
                }
            }
            // v2.1 富文本工具栏（所见即所得：直接改选区样式）
            if (!isCode) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormatBtn("B", "加粗", FontWeight.Bold, true) { applyStyle(editor, STYLE_BOLD) }
                    FormatBtn("I", "斜体", FontWeight.Normal, true, italic = true) { applyStyle(editor, STYLE_ITALIC) }
                    FormatBtn("U", "下划线", FontWeight.Normal, ui.level >= 3, underline = true) { applyStyle(editor, STYLE_UNDERLINE) }
                    FormatBtn("A", "颜色", FontWeight.Bold, ui.isVip, color = COLOR_CHOICES[0].second, forceColor = true) { colorMenu = true }
                    FormatBtn("☺", "表情", FontWeight.Normal, ui.level >= 5 || ui.isVip) { showEmojiPanel = !showEmojiPanel }
                    FormatBtn("⌫", "清除格式", FontWeight.Normal, true) { clearStyle(editor) }
                    // 表情面板（OwO）
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showEmojiPanel,
                        enter = androidx.compose.animation.expandVertically(
                            animationSpec = androidx.compose.animation.core.tween(200)
                        ) + androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.shrinkVertically(
                            animationSpec = androidx.compose.animation.core.tween(160)
                        ) + androidx.compose.animation.fadeOut(),
                    ) {
                        com.xiaode.community.ui.common.EmojiPanel(
                            onPick = { e -> insertAtCursor(editor, e) },
                        )
                    }
                    // 颜色选择弹层锚点
                    Box {
                        Spacer(Modifier.size(0.dp))
                        DropdownMenu(expanded = colorMenu, onDismissRequest = { colorMenu = false }) {
                            COLOR_CHOICES.forEach { (name, c) ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(c))
                                            Spacer(Modifier.width(8.dp))
                                            Text(name, fontSize = 13.sp)
                                        }
                                    },
                                    onClick = { applyColor(editor, c); colorMenu = false },
                                )
                            }
                            DropdownMenuItem(text = { Text("取消颜色", fontSize = 13.sp) }, onClick = { clearColor(editor); colorMenu = false })
                        }
                    }
                }
                // 门槛提示
                if (ui.level < 3 || !ui.isVip) {
                    Text(
                        buildString {
                            if (ui.level < 3) append("· 下划线需 Lv.3")
                            if (!ui.isVip) { if (isNotEmpty()) append("　"); append("· 颜色/表情需大会员") }
                        },
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            // UI_MERGE_V342: 正文与上方合并，用动效分割线隔开
            com.xiaode.community.ui.common.QfGrowDivider(
                Modifier.padding(horizontal = 14.dp),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (isCode) "代码" else "正文",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.height(10.dp).width(1.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isCode) "支持语法高亮" else "这一刻的想法",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                if (isCode) {
                    // CODE_FILE_UPLOAD_BTN_V1：上传代码文件按钮（新增，不影响下方粘贴）
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = {
                                if (!cfUploading) codeFilePicker.launch(arrayOf("*/*"))
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (cfUploading) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 1.6.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Add,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    if (cfUploading) "上传中…" else "上传代码文件",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (cfUrl.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                cfName,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                onClick = { cfUrl = ""; cfName = ""; cfSize = 0 },
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    "移除文件",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(3.dp).size(13.dp),
                                )
                            }
                        }
                    }
                    // FILE_ONLY_V1: 有文件时显示文件卡片，否则显示代码编辑框
                    if (cfUrl.isNotBlank()) {
                        // ---- 文件卡片（上传后只显示这个，不显示代码全文）----
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(16.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("\uD83D\uDCC4", fontSize = 20.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        cfName.ifBlank { "code.txt" },
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        (codeLang.uppercase().ifBlank { "CODE" }) + " · " +
                                        (if (cfSize < 1024) "${cfSize} B"
                                         else if (cfSize < 1048576) "${cfSize / 1024} KB"
                                         else String.format("%.1f MB", cfSize / 1048576f)),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "发布后以文件卡片展示，支持在线预览 / 查看代码 / 下载",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                lineHeight = 16.sp,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                "改用粘贴代码",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        cfUrl = ""; cfName = ""; cfSize = 0
                                        codeFilePreview = ""
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = codeText,
                            onValueChange = { codeText = it },
                            placeholder = { Text("在此粘贴代码…", fontSize = 13.5.sp) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 13.5.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                lineHeight = 20.sp,
                            ),
                        )
                    }
                } else {
                    RichEditField(
                        initial = richText,
                        onValueChange = { richText = it },
                        onSelection = { _, _ -> },
                        editorHolder = { editor = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                        hint = "这一刻的想法…",
                        textSizeSp = 15.5f,
                    )
                }
            }

            // VIDEO_UPLOAD_V3: 上传进度条
            if (uploading.value && uploadProgress >= 0f) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            uploadLabel, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${(uploadProgress * 100).toInt()}%", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { uploadProgress },
                        modifier = Modifier.fillMaxWidth().height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    )
                }
            }

            // 图片/视频预览
            if (uploadedImages.isNotEmpty() || uploadedVideos.isNotEmpty()) {
                LazyRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(uploadedImages) { i, url -> MediaThumb(url, false) { uploadedImages.removeAt(i) } }
                    itemsIndexed(uploadedVideos) { i, url -> MediaThumb(url, true) { uploadedVideos.removeAt(i) } }
                }
            }

            Spacer(Modifier.height(10.dp))
            // POLL_EDIT_V1: 投票编辑器
            PollEditor(draft = pollDraft, onChange = { pollDraft = it })
            Spacer(Modifier.height(6.dp))
            // POST_UI_V3: 媒体工具栏卡片
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                P3MediaBtn(
                    icon = Icons.Filled.Image,
                    label = "图片",
                    count = uploadedImages.size,
                    max = vm.maxImages,
                    enabled = uploadedImages.size < vm.maxImages,
                    modifier = Modifier.weight(1f),
                ) {
                    imagePicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                P3MediaBtn(
                    icon = Icons.Filled.Videocam,
                    label = if (vm.maxVideos == 0) "视频·会员" else "视频",
                    count = uploadedVideos.size,
                    max = vm.maxVideos,
                    enabled = vm.maxVideos > 0 && uploadedVideos.size < vm.maxVideos,
                    modifier = Modifier.weight(1f),
                ) {
                    if (vm.maxVideos == 0) return@P3MediaBtn
                    videoPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }
            }

            // 图片可下载开关
            if (uploadedImages.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.FileDownload, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("允许他人下载图片", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Switch(checked = allowDownload, onCheckedChange = { allowDownload = it })
                }
            }
            // IP_REGION_V1: 隐藏本条帖子的 IP 归属地
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.LocationOn, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text("隐藏归属地", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "开启后本条帖子显示「未知」",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
                Spacer(Modifier.weight(1f))
                Switch(checked = hideIp, onCheckedChange = { hideIp = it })
            }

            if (uploading.value || ui.submitting) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (ui.submitting) "发布中…" else "上传中…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    if (ui.isVip) "大会员：最多 5 张图片 + 2 个视频" else "普通用户：最多 3 张图片（开通大会员可发 5 图 + 2 视频）",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("发布后需管理员审核，通过后展示", fontSize = 12.sp, color = Color(0xFFFF9800))
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

// ---------- 富文本编辑操作（直接作用于原生 EditText 的选区，所见即所得） ----------

private const val STYLE_BOLD = 1
private const val STYLE_ITALIC = 2
private const val STYLE_UNDERLINE = 3

private fun toastHint(et: EditText?, msg: String) {
    val c = et?.context ?: return
    android.widget.Toast.makeText(c, msg, android.widget.Toast.LENGTH_SHORT).show()
}

/** 施加/移除 粗体/斜体/下划线 */
private fun applyStyle(et: EditText?, kind: Int) {
    if (et == null) return
    val sp = et.text as Spannable
    val r = effectiveRange(et, sp)
    if (r == null) { toastHint(et, "请先选中要设置的文字"); return }
    val lo = r.first; val hi = r.second
    when (kind) {
        STYLE_BOLD -> toggleSpan(sp, lo, hi, Typeface.BOLD)
        STYLE_ITALIC -> toggleSpan(sp, lo, hi, Typeface.ITALIC)
        STYLE_UNDERLINE -> toggleUnderline(sp, lo, hi)
    }
}

/** 若选区内已完整存在同一样式则移除，否则添加 */
private fun toggleSpan(sp: Spannable, lo: Int, hi: Int, style: Int) {
    if (lo >= hi || hi > sp.length) return
    val existing = sp.getSpans(lo, hi, StyleSpan::class.java).filter { it.style == style }
    val fullyCovered = existing.any { sp.getSpanStart(it) <= lo && sp.getSpanEnd(it) >= hi }
    if (fullyCovered) existing.forEach { sp.removeSpan(it) }
    else sp.setSpan(StyleSpan(style), lo, hi, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}

private fun toggleUnderline(sp: Spannable, lo: Int, hi: Int) {
    if (lo >= hi || hi > sp.length) return
    val existing = sp.getSpans(lo, hi, UnderlineSpan::class.java)
    val fullyCovered = existing.any { sp.getSpanStart(it) <= lo && sp.getSpanEnd(it) >= hi }
    if (fullyCovered) existing.forEach { sp.removeSpan(it) }
    else sp.setSpan(UnderlineSpan(), lo, hi, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}

/** 给选区上色 */
private fun applyColor(et: EditText?, color: Color) {
    if (et == null) return
    val sp = et.text as Spannable
    val r = effectiveRange(et, sp)
    if (r == null) { toastHint(et, "请先选中要设置的文字"); return }
    val lo = r.first; val hi = r.second
    sp.getSpans(lo, hi, ForegroundColorSpan::class.java).forEach { sp.removeSpan(it) }
    sp.setSpan(ForegroundColorSpan(color.toArgbInt()), lo, hi, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}

/** 清除选区颜色 */
private fun clearColor(et: EditText?) {
    if (et == null) return
    val s = et.selectionStart; val e = et.selectionEnd
    if (s < 0 || e < 0) { toastHint(et, "请先选中要设置的文字"); return }
    val sp = et.text as Spannable
    val a = minOf(s, e); val b = maxOf(s, e)
    if (a >= b || b > sp.length) { toastHint(et, "请先选中要设置的文字"); return }
    sp.getSpans(a, b, ForegroundColorSpan::class.java).forEach { sp.removeSpan(it) }
}

/** 清除选区所有富文本样式 */
private fun clearStyle(et: EditText?) {
    if (et == null) return
    val s = et.selectionStart; val e = et.selectionEnd
    if (s < 0 || e < 0 || s == e) { toastHint(et, "请先选中要设置的文字"); return }
    val sp = et.text as Spannable
    val lo = minOf(s, e); val hi = maxOf(s, e)
    sp.getSpans(lo, hi, StyleSpan::class.java).forEach { sp.removeSpan(it) }
    sp.getSpans(lo, hi, UnderlineSpan::class.java).forEach { sp.removeSpan(it) }
    sp.getSpans(lo, hi, ForegroundColorSpan::class.java).forEach { sp.removeSpan(it) }
}

/** 在光标处插入文字（表情） */
private fun insertAtCursor(et: EditText?, add: String) {
    if (et == null) return
    val pos = et.selectionStart.coerceIn(0, et.text.length)
    val ed = et.text as android.text.Editable
    ed.insert(pos, add)
    et.setSelection(pos + add.length)
}

/** Compose Color → ARGB Int */
private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt(),
)

@Composable
private fun MediaThumb(url: String, isVideo: Boolean, onRemove: () -> Unit) {
    Box(Modifier.size(90.dp)) {
        if (isVideo) {
            Box(
                Modifier.size(90.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.PlayArrow, null, tint = Color.White) }
        } else {
            AsyncImage(
                model = url, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(90.dp).clip(RoundedCornerShape(8.dp)),
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(Icons.Filled.Cancel, null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
        }
    }
}

/** POST_UI_V3: 精致媒体按钮 */
@Composable
private fun P3MediaBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    max: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val active = enabled && max > 0
    val bg = if (active)
        MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
    else
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val fg = if (active)
        MaterialTheme.colorScheme.primary
    else
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    Row(
        modifier
            .height(42.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .clickable(enabled = active, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, fontSize = 13.sp, color = fg, fontWeight = FontWeight.Medium)
        if (max > 0) {
            Spacer(Modifier.width(4.dp))
            Text(
                "$count/$max",
                fontSize = 11.sp,
                color = fg.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun MediaButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.then(if (enabled) Modifier.clickableNoRipple(onClick) else Modifier),
    ) {
        Icon(
            icon, null,
            tint = if (enabled) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 协程上传多个文件 */
private fun viewModelScopeUpload(
    vm: PostViewModel,
    uris: List<Uri>,
    isVideo: Boolean,
    target: MutableList<String>,
    onProgress: (Float) -> Unit = {},
    onError: (String) -> Unit = {},
    onDone: () -> Unit = {},
) {
    // VIDEO_UPLOAD_V3: 逐个上传，带进度与错误回传
    kotlinx.coroutines.MainScope().launch {
        try {
            uris.forEachIndexed { idx, uri ->
                val base = idx.toFloat() / uris.size
                val span = 1f / uris.size
                try {
                    val url = vm.upload(uri, isVideo) { p ->
                        onProgress(base + p * span)
                    }
                    if (!url.isNullOrBlank()) {
                        target.add(url)
                    } else {
                        onError(if (isVideo) "视频上传失败：服务器未返回地址" else "图片上传失败")
                        return@launch
                    }
                } catch (e: Throwable) {
                    onError(e.message ?: "上传失败")
                    return@launch
                }
            }
            onProgress(1f)
        } finally {
            onDone()
        }
    }
}

/** 工具栏按钮（带解锁状态） */
@Composable
private fun FormatBtn(
    label: String,
    name: String,
    weight: FontWeight,
    unlocked: Boolean,
    italic: Boolean = false,
    underline: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface,
    forceColor: Boolean = false,
    onClick: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Surface(
        color = if (unlocked) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.size(34.dp).clickable {
            if (unlocked) onClick()
            else android.widget.Toast.makeText(ctx, "「" + name + "」需解锁后使用", android.widget.Toast.LENGTH_SHORT).show()
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                fontWeight = weight,
                fontSize = 15.sp,
                color = if (unlocked) color else color.copy(alpha = 0.35f),
                style = androidx.compose.ui.text.TextStyle(
                    textDecoration = if (underline) androidx.compose.ui.text.style.TextDecoration.Underline else null,
                    fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                ),
            )
        }
    }
}

/** 获取有效选区：优先 EditText 实时选区；失焦塌陷时回退到最后一次有效选区。 */
private fun effectiveRange(et: EditText?, sp: Spannable): Pair<Int, Int>? {
    if (et != null) {
        val a = minOf(et.selectionStart, et.selectionEnd)
        val b = maxOf(et.selectionStart, et.selectionEnd)
        if (b > a && b <= sp.length) return a to b
    }
    val cached = com.xiaode.community.ui.common.LastSelection.range()
    if (cached != null && cached.second <= sp.length) return cached
    return null
}

/**
 * TAG_INLINE_V2: 从正文里解析 #标签
 * 规则：中文/字母/数字/下划线/短横线，1~20 字，纯数字不算（避免和 UID 混淆）
 */
fun parseTagsFromText(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    val re = Regex("#([\\u4e00-\\u9fa5A-Za-z0-9_\\-]{1,20})")
    val out = mutableListOf<String>()
    for (m in re.findAll(text)) {
        val t = m.groupValues[1]
        if (t.isNotBlank() && !t.all { it.isDigit() } && !out.contains(t)) {
            out.add(t)
            if (out.size >= 5) break
        }
    }
    return out
}
