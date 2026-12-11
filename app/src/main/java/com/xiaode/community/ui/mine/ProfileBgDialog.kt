/** PROFILE_BG_V1: 个性背景图 —— 照抄 StarFree useredit.vue 背景上传逻辑 */
package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.QfToast
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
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
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiClient
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.Repo
import com.xiaode.community.data.safeCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

/**
 * 个性背景图弹窗
 * @param currentBg 当前背景图 URL（可能为空）
 * @param isVip 是否会员（后端限制会员专属）
 * @param onDismiss 关闭
 * @param onDone 成功后回调（刷新页面）
 */
@Composable
fun ProfileBgDialog(
    currentBg: String,
    isVip: Boolean,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var pickedPath by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uriRes: Uri? ->
        val uri = uriRes ?: return@rememberLauncherForActivityResult
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                val tmp = File(ctx.cacheDir, "userbg_${System.currentTimeMillis()}.jpg")
                tmp.writeBytes(bytes)
                pickedPath = tmp.absolutePath
                msg = ""
            }
        } catch (e: Exception) {
            msg = "读取图片失败"
        }
    }

    fun doUpload() {
        val p = pickedPath ?: return
        scope.launch {
            busy = true
            msg = ""
            val r = withContext(Dispatchers.IO) {
                try {
                    val f = File(p)
                    val part = MultipartBody.Part.createFormData(
                        "file", f.name,
                        f.asRequestBody("image/jpeg".toMediaTypeOrNull()),
                    )
                    safeCall { Repo.api.uploadVipBg(part) }
                } catch (e: Exception) {
                    ApiResult.Err(-1, "上传失败：${e.message}")
                }
            }
            busy = false
            when (r) {
                is ApiResult.Ok -> {
                    QfToast.ok("背景图替换成功")
                    msg = "背景图已更新"
                    onDone()
                }
                is ApiResult.Err -> {
                    QfToast.fail("背景图替换失败", r.message)
                    msg = r.message
                }
            }
        }
    }

    fun doRemove() {
        scope.launch {
            busy = true
            val r = withContext(Dispatchers.IO) { safeCall { Repo.api.removeVipBg() } }
            busy = false
            when (r) {
                is ApiResult.Ok -> { msg = "已移除背景图"; onDone() }
                is ApiResult.Err -> msg = r.message
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("个性背景", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.width(8.dp))
                if (false) {
                    Surface(color = Color(0xFFFFF3E0), shape = RoundedCornerShape(50)) {
                        Text(
                            "会员",
                            fontSize = 10.sp,
                            color = Color(0xFFFF9800),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        },
        text = {
            Column {
                Text(
                    "设置后，别人打开你的主页时也会看到这张背景图",
                    fontSize = 12.5.sp,
                    color = Color(0xFF8A90A0),
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(14.dp))

                // 预览区
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF2F3F5))
                        .clickable(enabled = !busy) {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val preview = pickedPath
                    if (preview != null) {
                        AsyncImage(
                            model = File(preview),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (currentBg.isNotBlank()) {
                        AsyncImage(
                            model = ApiClient.absUrl(currentBg),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.Image, null,
                                tint = Color(0xFFB0B5C0),
                                modifier = Modifier.size(30.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("点击选择图片", fontSize = 12.5.sp, color = Color(0xFF9AA0AD))
                        }
                    }

                    if (busy) {
                        Box(
                            Modifier.fillMaxSize().background(Color(0x66000000)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    "建议竖版图片，最大 30MB，不压缩",
                    fontSize = 11.sp,
                    color = Color(0xFFA5AAB8),
                )

                if (msg.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = if (msg.contains("已")) Color(0xFFE8F7EF) else Color(0xFFFFF0F0),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            msg,
                            fontSize = 12.sp,
                            color = if (msg.contains("已")) Color(0xFF1BA55C) else Color(0xFFEF4444),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { doUpload() },
                enabled = !busy && pickedPath != null,
                shape = RoundedCornerShape(50),
            ) {
                Text(if (busy) "上传中…" else "保存", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (currentBg.isNotBlank()) {
                    TextButton(onClick = { doRemove() }, enabled = !busy) {
                        Text("移除", color = Color(0xFFEF4444))
                    }
                }
                TextButton(onClick = onDismiss, enabled = !busy) {
                    Text("取消", color = Color(0xFF8A90A0))
                }
            }
        },
    )
}