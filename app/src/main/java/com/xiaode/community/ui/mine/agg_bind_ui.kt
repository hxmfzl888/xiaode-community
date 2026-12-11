package com.xiaode.community.ui.mine

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.R
import com.xiaode.community.data.*
import com.xiaode.community.ui.auth.CaptchaDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// ============================================================
// AGG_BIND_UI_V1: 安全设置页 —— 第三方账号绑定分组
// 插入位置：SecurityScreenV2.kt 里「邮箱」分组之后
// ============================================================

/**
 * 第三方账号绑定状态与操作
 *
 * 交互：
 *  - 已绑定：显示平台昵称，右侧「解绑」，点击需输入密码
 *  - 未绑定：显示「去绑定」，点击先人机验证再跳转授权
 *  - 人机验证与后端均限流 3 次 / 30 分钟
 */
@Composable
internal fun AggBindGroup(
    snackbarHost: SnackbarHostState,
    scope: CoroutineScope,
    nav: NavController? = null,
) {
    val ctx = LocalContext.current

    // 绑定状态
    var binds by remember { mutableStateOf(AggBindsMap()) }
    var loading by remember { mutableStateOf(false) }

    // 人机验证（绑定用）
    var capShow by remember { mutableStateOf(false) }
    var capQ by remember { mutableStateOf("") }
    var capImg by remember { mutableStateOf("") }
    var capToken by remember { mutableStateOf("") }
    var capInput by remember { mutableStateOf("") }
    var capLoading by remember { mutableStateOf(false) }
    var capType by remember { mutableStateOf("") }

    // 解绑弹窗
    var unbindType by remember { mutableStateOf("") }

    // 刷新绑定状态
    suspend fun refresh() {
        loading = true
        when (val r = safeCall { Repo.api.aggBinds() }) {
            is ApiResult.Ok -> binds = r.data.binds
            is ApiResult.Err -> snackbarHost.showSnackbar(r.message)
        }
        loading = false
    }

    // 首次加载 + 绑定回跳后刷新
    LaunchedEffect(Unit) { refresh() }

    // 监听 AggAuthActivity 绑定结果
    LaunchedEffect(AggResultBus.bindOk.value, AggResultBus.bindErr.value) {
        if (AggResultBus.bindOk.value) {
            AggResultBus.clearBind()
            snackbarHost.showSnackbar("绑定成功")
            refresh()
        } else if (AggResultBus.bindErr.value.isNotBlank()) {
            val e = AggResultBus.bindErr.value
            AggResultBus.clearBind()
            snackbarHost.showSnackbar(e)
        }
    }

    // 唤起人机验证
    fun startCaptcha(type: String) {
        capType = type
        capInput = ""
        capToken = ""
        capImg = ""
        capQ = ""
        capLoading = true
        capShow = true
        scope.launch {
            when (val cr = safeCall { Repo.api.getCaptcha() }) {
                is ApiResult.Ok -> {
                    capQ = cr.data.question
                    capImg = cr.data.imageUrl
                    capToken = cr.data.token
                }
                is ApiResult.Err -> {
                    capShow = false
                    snackbarHost.showSnackbar(cr.message)
                }
            }
            capLoading = false
        }
    }

    // 验证通过 -> 发起绑定 -> 打开浏览器
    fun confirmCaptcha() {
        if (capInput.isBlank() || capLoading) return
        capLoading = true
        scope.launch {
            val r = safeCall {
                Repo.api.aggBind(AggBindIn(type = capType, token = capToken, answer = capInput.trim()))
            }
            capLoading = false
            when (r) {
                is ApiResult.Ok -> {
                    if (r.data.code != 0 || r.data.bindUrl.isBlank()) {
                        snackbarHost.showSnackbar(r.data.msg.ifBlank { "绑定失败，请重试" })
                        capShow = false
                        return@launch
                    }
                    capShow = false
                    runCatching {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(r.data.bindUrl))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }.onFailure {
                        snackbarHost.showSnackbar("无法打开浏览器")
                    }
                }
                is ApiResult.Err -> snackbarHost.showSnackbar(r.message)
            }
        }
    }

    SecGroupTitle("第三方账号")
    SecCard {
        // ---- QQ ----
        AggBindRow(
            iconRes = R.drawable.ic_login_qq,
            title = "QQ",
            info = binds.qq,
            loading = loading,
            onBind = { startCaptcha("qq") },
            onUnbind = { unbindType = "qq" },
        )
        SecDivider()
        // ---- GitHub ----
        AggBindRow(
            iconRes = R.drawable.ic_login_github,
            title = "GitHub",
            info = binds.github,
            loading = loading,
            onBind = { startCaptcha("github") },
            onUnbind = { unbindType = "github" },
        )
    }

    // ---- 人机验证弹窗 ----
    if (capShow) {
        CaptchaDialog(
            question = capQ,
            imageUrl = capImg,
            input = capInput,
            onInput = { capInput = it },
            loading = capLoading,
            onRefresh = { startCaptcha(capType) },
            onConfirm = { confirmCaptcha() },
            onDismiss = { capShow = false },
        )
    }

    // ---- 解绑弹窗 ----
    if (unbindType.isNotBlank()) {
        val pname = if (unbindType == "qq") "QQ" else "GitHub"
        SecDialog("解除 $pname 绑定", { unbindType = "" }) {
            var pwd by remember { mutableStateOf("") }
            var showPwd by remember { mutableStateOf(false) }
            var busy by remember { mutableStateOf(false) }
            var err by remember { mutableStateOf("") }

            Text(
                "解绑后将无法用 $pname 登录，需要输入登录密码确认。",
                fontSize = 11.sp,
                color = Color(0xFF9CA3AF),
            )
            Spacer(Modifier.height(10.dp))
            SecField("登录密码", pwd, { pwd = it; err = "" }, showPwd, true) { showPwd = !showPwd }
            if (err.isNotBlank()) SecError(err)
            SecActions(
                loading = busy,
                enabled = pwd.isNotBlank(),
                onCancel = { unbindType = "" },
                onConfirm = {
                    busy = true
                    scope.launch {
                        val r = safeCall {
                            Repo.api.aggUnbind(AggUnbindIn(type = unbindType, password = pwd))
                        }
                        busy = false
                        when (r) {
                            is ApiResult.Ok -> {
                                snackbarHost.showSnackbar("已解除 $pname 绑定")
                                unbindType = ""
                                refresh()
                            }
                            is ApiResult.Err -> err = r.message
                        }
                    }
                },
            )
        }
    }
}

/** 单行绑定项：左侧平台图标，右侧状态 / 按钮 */
@Composable
private fun AggBindRow(
    iconRes: Int,
    title: String,
    info: AggBindInfo,
    loading: Boolean,
    onBind: () -> Unit,
    onUnbind: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 平台图标
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xFFF3F4F7)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(13.dp))

        // 平台名 + 状态
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = Color(0xFF1B1F23), fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(
                when {
                    loading -> "加载中…"
                    info.bound -> "已绑定" + if (info.nickname.isNotBlank()) "：${info.nickname}" else ""
                    else -> "未绑定"
                },
                fontSize = 11.sp,
                color = if (info.bound) Color(0xFF47B881) else Color(0xFF9CA3AF),
                maxLines = 1,
            )
        }

        // 右侧按钮
        if (loading) {
            CircularProgressIndicator(
                Modifier.size(15.dp),
                strokeWidth = 1.6.dp,
                color = Color(0xFFB6BEC7),
            )
        } else if (info.bound) {
            TextButton(onClick = onUnbind, contentPadding = PaddingValues(horizontal = 10.dp)) {
                Text("解绑", fontSize = 12.5.sp, color = Color(0xFFEF4444))
            }
        } else {
            TextButton(onClick = onBind, contentPadding = PaddingValues(horizontal = 10.dp)) {
                Text("去绑定", fontSize = 12.5.sp, color = Color(0xFF3CC9A4), fontWeight = FontWeight.Medium)
            }
        }
    }
}