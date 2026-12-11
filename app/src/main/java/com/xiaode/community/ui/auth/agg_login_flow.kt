package com.xiaode.community.ui.auth

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.gson.Gson
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.SnackbarHostState

// ============================================================
// AGG_LOGIN_FLOW_V1: 第三方登录流程控制
// 在 LoginScreen 内部用，包含：
//   1. 人机验证弹窗 -> 换通行证 pt
//   2. 打开浏览器 /api/agg/start?type=&pt=
//   3. 处理 xiaode://agg 回跳（登录成功 / 需完善资料 / 失败）
// ============================================================

/** 后端基址（与 ApiClient.BASE_URL 保持一致） */
private const val AGG_API_BASE = "https://api.example.com"

/**
 * 第三方登录流程状态机
 */
@Composable
internal fun rememberAggLoginState(
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onLoggedIn: () -> Unit,
): AggLoginState {
    val context = LocalContext.current

    // ---- 人机验证 ----
    var showCaptcha by remember { mutableStateOf(false) }
    var captchaQ by remember { mutableStateOf("") }
    var captchaImage by remember { mutableStateOf("") }
    var captchaToken by remember { mutableStateOf("") }
    var captchaInput by remember { mutableStateOf("") }
    var captchaLoading by remember { mutableStateOf(false) }
    var captchaType by remember { mutableStateOf("") }   // 当前要登录的平台

    // ---- 完善资料 ----
    var showProfile by remember { mutableStateOf(false) }
    var profileType by remember { mutableStateOf("") }
    var profileNick by remember { mutableStateOf("") }
    var profileAvatar by remember { mutableStateOf("") }
    var profileTicket by remember { mutableStateOf("") }
    var profileLoading by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf("") }

    // ---- 唤起人机验证 ----
    fun startCaptcha(type: String) {
        captchaType = type
        captchaInput = ""
        captchaToken = ""
        captchaImage = ""
        captchaLoading = true
        showCaptcha = true
        scope.launch {
            when (val cr = safeCall { Repo.api.getCaptcha() }) {
                is ApiResult.Ok -> {
                    captchaQ = cr.data.question
                    captchaImage = cr.data.imageUrl
                    captchaToken = cr.data.token
                }
                is ApiResult.Err -> {
                    showCaptcha = false
                    snackbar.showSnackbar(cr.message)
                }
            }
            captchaLoading = false
        }
    }

    // ---- 人机验证通过 -> 换 pt -> 打开浏览器 ----
    fun confirmCaptcha() {
        if (captchaInput.isBlank() || captchaLoading) return
        captchaLoading = true
        scope.launch {
            val r = safeCall {
                Repo.api.aggPass(AggPassIn(token = captchaToken, answer = captchaInput.trim()))
            }
            captchaLoading = false
            when (r) {
                is ApiResult.Ok -> {
                    if (r.data.code != 0 || r.data.pt.isBlank()) {
                        snackbar.showSnackbar(r.data.msg.ifBlank { "验证失败，请重试" })
                        // 自动换一题
                        startCaptcha(captchaType)
                        return@launch
                    }
                    showCaptcha = false
                    val url = "$AGG_API_BASE/api/agg/start?type=$captchaType&pt=${r.data.pt}"
                    openBrowser(context, url)
                }
                is ApiResult.Err -> snackbar.showSnackbar(r.message)
            }
        }
    }

    // ---- 注册（完善资料提交） ----
    fun submitProfile(username: String, password: String, nickname: String, avatarUrl: String) {
        if (profileLoading) return
        profileLoading = true
        profileError = ""
        scope.launch {
            val r = safeCall {
                Repo.api.aggRegister(
                    AggRegisterIn(
                        ticket = profileTicket,
                        username = username,
                        password = password,
                        nickname = nickname,
                        avatarUrl = avatarUrl,
                    )
                )
            }
            profileLoading = false
            when (r) {
                is ApiResult.Ok -> {
                    if (r.data.code != 0 || r.data.token.isBlank()) {
                        profileError = r.data.msg.ifBlank { "注册失败，请重试" }
                        return@launch
                    }
                    // 写入登录态
                    XiaodeApp.store.token = r.data.token
                    // 拉完整资料
                    val pr = safeCall { Repo.api.profile() }
                    if (pr is ApiResult.Ok) {
                        XiaodeApp.store.currentUserJson = Gson().toJson(pr.data)
                        saveAccountToList(XiaodeApp.store, pr.data, r.data.token)
                    }
                    showProfile = false
                    AggResultBus.clearPending()
                    snackbar.showSnackbar("注册成功，欢迎加入小德社区")
                    onLoggedIn()
                }
                is ApiResult.Err -> profileError = r.message
            }
        }
    }

    // ---- 消费 AggAuthActivity 回跳结果 ----
    LaunchedEffect(AggResultBus.pendingProfile.value, AggResultBus.loginOk.value, AggResultBus.loginErr.value) {
        // 需要完善资料
        val pend = AggResultBus.pendingProfile.value
        if (pend != null) {
            profileType = pend.type
            profileNick = pend.nickname
            profileAvatar = pend.avatar
            profileTicket = pend.ticket
            profileError = ""
            showProfile = true
            AggResultBus.clearPending()
            return@LaunchedEffect
        }

        // 登录成功（已绑定用户）
        if (AggResultBus.loginOk.value) {
            AggResultBus.clearLogin()
            snackbar.showSnackbar("登录成功")
            onLoggedIn()
            return@LaunchedEffect
        }

        // 登录失败
        val err = AggResultBus.loginErr.value
        if (err.isNotBlank()) {
            AggResultBus.clearLogin()
            snackbar.showSnackbar(err)
        }
    }

    return AggLoginState(
        showCaptcha = showCaptcha,
        captchaQ = captchaQ,
        captchaImage = captchaImage,
        captchaInput = captchaInput,
        captchaLoading = captchaLoading,
        onCaptchaInput = { captchaInput = it },
        onCaptchaRefresh = { startCaptcha(captchaType) },
        onCaptchaConfirm = { confirmCaptcha() },
        onCaptchaDismiss = { showCaptcha = false },
        onStartLogin = { type -> startCaptcha(type) },

        showProfile = showProfile,
        profileType = profileType,
        profileNick = profileNick,
        profileAvatar = profileAvatar,
        profileLoading = profileLoading,
        profileError = profileError,
        onSubmitProfile = { u, p, n, a -> submitProfile(u, p, n, a) },
        onDismissProfile = { showProfile = false },
    )
}

/** 供 UI 消费的只读状态 + 回调 */
internal data class AggLoginState(
    // 人机验证
    val showCaptcha: Boolean,
    val captchaQ: String,
    val captchaImage: String,
    val captchaInput: String,
    val captchaLoading: Boolean,
    val onCaptchaInput: (String) -> Unit,
    val onCaptchaRefresh: () -> Unit,
    val onCaptchaConfirm: () -> Unit,
    val onCaptchaDismiss: () -> Unit,
    val onStartLogin: (String) -> Unit,
    // 完善资料
    val showProfile: Boolean,
    val profileType: String,
    val profileNick: String,
    val profileAvatar: String,
    val profileLoading: Boolean,
    val profileError: String,
    val onSubmitProfile: (String, String, String, String) -> Unit,
    val onDismissProfile: () -> Unit,
)

/** 用系统浏览器打开授权页 */
private fun openBrowser(context: Context, url: String) {
    runCatching {
        val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }.onFailure {
        Toast.makeText(context, "无法打开浏览器", Toast.LENGTH_SHORT).show()
    }
}

/** 把账号写入多账号列表（复用 TokenStore.accountListJson） */
private fun saveAccountToList(
    store: com.xiaode.community.data.TokenStore,
    user: UserOut,
    token: String,
) {
    runCatching {
        val gson = Gson()
        val listType = object : com.google.gson.reflect.TypeToken<List<Map<String, String>>>() {}.type
        val raw = store.accountListJson
        val existing: MutableList<Map<String, String>> = if (raw.isNullOrBlank()) {
            mutableListOf()
        } else {
            runCatching {
                gson.fromJson<MutableList<Map<String, String>>>(raw, listType)
            }.getOrNull() ?: mutableListOf()
        }

        // 移除同 id 的旧记录，再插入到最前
        existing.removeAll { it["id"] == user.id.toString() }
        existing.add(
            0,
            mapOf(
                "id" to user.id.toString(),
                "username" to user.username,
                "nickname" to user.nickname,
                "avatar" to user.avatar,
                "token" to token,
            ),
        )
        store.accountListJson = gson.toJson(existing.take(10))
    }
}
