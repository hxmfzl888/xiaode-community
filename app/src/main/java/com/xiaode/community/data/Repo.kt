package com.xiaode.community.data

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

/**
 * 统一返回：Either 风格。
 */
sealed class ApiResult<out T> {
    data class Ok<T>(val data: T) : ApiResult<T>()
    data class Err(val code: Int, val message: String) : ApiResult<Nothing>()
}

/**
 * 网络调用包装：把异常转成可读错误提示（含 FastAPI 的 detail 字段）。
 */
suspend fun <T> safeCall(block: suspend () -> T): ApiResult<T> = withContext(Dispatchers.IO) {
    try {
        val _r = block()
        // BAN_UI_V1: 请求成功说明已解封，清掉封禁横幅
        BannedState.clear()
        ApiResult.Ok(_r)
    } catch (e: HttpException) {
        val detail = try {
            val body = e.response()?.errorBody()?.string().orEmpty()
            Regex("\"detail\"\\s*:\\s*\"([^\"]*)\"").find(body)?.groupValues?.get(1) ?: body
        } catch (_: Exception) { "" }
        // BAN_KICK_V1: 403 且 detail 含「封禁」→ 记录提示 + 强制退出登录
        // 用户要求：封号时如果这个人登录了，就自动退出登录。
        if (e.code() == 403 && detail.contains("封禁")) {
            BannedState.set(detail)
            try {
                // 清掉本地 token 与用户信息，syncLoginState 会让界面回到登录页
                com.xiaode.community.XiaodeApp.store.clear()
                com.xiaode.community.XiaodeApp.syncLoginState()
            } catch (_: Throwable) {
                // store 未初始化等极端情况，忽略，不影响错误提示
            }
        }
        val msg = when (e.code()) {
            401 -> "登录已过期，请重新登录"
            403 -> detail.ifBlank { "没有权限" }
            404 -> detail.ifBlank { "内容不存在" }
            429 -> detail.ifBlank { "操作太频繁，请稍后再试" }
            else -> detail.ifBlank { "请求失败(${e.code()})" }
        }
        ApiResult.Err(e.code(), msg)
    } catch (e: IOException) {
        ApiResult.Err(-1, "网络连接失败，请检查网络")
    } catch (e: Exception) {
        // ERR_FILTER_V1: 不要把技术性异常原文吐给用户
        val raw = e.message ?: ""
        val friendly = when {
            raw.contains("NumberFormatException") || raw.contains("Expected an int") -> "数据格式异常，请更新 App"
            raw.contains("JsonSyntaxException") || raw.contains("IllegalStateException") -> "数据解析失败，请稍后重试"
            raw.contains("SocketTimeout") || raw.contains("timeout", true) -> "请求超时，请稍后重试"
            raw.isBlank() -> "未知错误"
            raw.length > 40 -> "操作失败，请稍后重试"
            raw.contains("Exception") || raw.contains("at line") || raw.contains("path \$") -> "操作失败，请稍后重试"
            else -> raw
        }
        ApiResult.Err(-2, friendly)
    }
}

/**
 * 仓库：对 ApiService 做一层薄封装（后续可加本地缓存）。
 */
object Repo {
    val api get() = ApiClient.api

    // ===== 资源上传辅助（Uri → MultipartBody）=====

    private fun uriToPart(ctx: android.content.Context, uri: android.net.Uri, field: String): okhttp3.MultipartBody.Part {
        val resolver = ctx.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        val ext = android.webkit.MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(mime) ?: "jpg"
        val body = okhttp3.RequestBody.create(
            mime.toMediaTypeOrNull(), bytes
        )
        return okhttp3.MultipartBody.Part.createFormData(
            field, "upload.${ext}", body
        )
    }

    /** QF_UPLOAD: App 图标上传（对应 api/apps/upload_icon） */
    suspend fun uploadAppIconUri(ctx: android.content.Context, uri: android.net.Uri): String {
        val part = uriToPart(ctx, uri, "file")
        return api.uploadAppIcon(part).url
    }

    /** QF_UPLOAD: App 截图上传（对应 api/apps/upload_shot） */
    suspend fun uploadAppShotUri(ctx: android.content.Context, uri: android.net.Uri): String {
        val part = uriToPart(ctx, uri, "file")
        return api.uploadAppShot(part).url
    }

    suspend fun uploadResCover(ctx: android.content.Context, uri: android.net.Uri): String {
        val part = uriToPart(ctx, uri, "file")
        val map = api.uploadResCoverRaw(part)
        return (map["url"] as? String) ?: ""
    }

    suspend fun uploadResShot(ctx: android.content.Context, uri: android.net.Uri): String {
        val part = uriToPart(ctx, uri, "file")
        val map = api.uploadResShotRaw(part)
        return (map["url"] as? String) ?: ""
    }
}




/**
 * BAN_UI_V1: 全局封禁状态。
 * 后端 403 的 detail 里带「账号已被封禁，剩余 X 天 Y 小时解封（解封时间 ...）」，
 * safeCall 检测到后写进来，主页横幅读取展示。
 * 解封后任意请求成功（非 403）即自动清空。
 */
object BannedState {
    private val _msg = androidx.compose.runtime.mutableStateOf<String?>(null)
    val msg: String? get() = _msg.value

    fun set(m: String) {
        _msg.value = m
    }

    fun clear() {
        _msg.value = null
    }
}
