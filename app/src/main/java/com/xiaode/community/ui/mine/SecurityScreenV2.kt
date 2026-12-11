package com.xiaode.community.ui.mine

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.XiaodeApp
import com.xiaode.community.ui.auth.CaptchaDialog
import com.xiaode.community.data.*
import kotlinx.coroutines.launch

/**
 * SECURITY_UI_V2: 安全设置页重写
 *
 * UI：顶部安全状态卡 + 分组列表（图标/标题/说明/右箭头）+ 自定义弹窗
 *
 * 修的 bug：
 * 1. 换绑邮箱点确定不校验 code 是否为空
 * 2. 换绑邮箱成功后没刷新本地用户信息
 * 3. 倒计时 LaunchedEffect(cd) 每秒重启
 * 4. 密码框全部明文
 * 5. SecurityRow 右侧是 ArrowBack 方向错
 * 6. 改用户名后不刷新本地缓存
 * 7. 改密码无二次确认
 */
@Composable
fun SecurityScreen(nav: NavController) {
    val api = Repo.api
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }

    var dlg by remember { mutableIntStateOf(0) }

    var newE by remember { mutableStateOf("") }
    var cd by remember { mutableIntStateOf(0) }
    var bCaptchaShow by remember { mutableStateOf(false) }
    var bCaptchaQ by remember { mutableStateOf("") }
    var bCaptchaToken by remember { mutableStateOf("") }
    var bCaptchaInput by remember { mutableStateOf("") }
    var bCaptchaLoading by remember { mutableStateOf(false) }

    // BUGFIX: 倒计时不能把 cd 当 key（每秒重启协程 + 每秒重组）
    LaunchedEffect(cd > 0) {
        if (cd > 0) {
            while (cd > 0) {
                kotlinx.coroutines.delay(1000)
                cd -= 1
            }
        }
    }

    var curEmail by remember { mutableStateOf("") }
    var curUsername by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        when (val r = safeCall { api.profile() }) {
            is ApiResult.Ok -> {
                curEmail = r.data.email ?: ""
                curUsername = r.data.username ?: ""
            }
            is ApiResult.Err -> {}
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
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
                        tint = Color(0xFF1B1F23), modifier = Modifier.size(18.dp),
                    )
                }
                Text("安全设置", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1B1F23))
            }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF3CC9A4), Color(0xFF9F7BF0))))
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Shield, null, tint = Color.White, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text("账户保护中", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (curEmail.isBlank()) "尚未补填邮箱，建议补填以便找回密码"
                            else "已绑定 " + maskEmail(curEmail),
                            fontSize = 11.5.sp,
                            color = Color(0xCCFFFFFF),
                        )
                    }
                }
            }

            SecGroupTitle("账户凭据")
            SecCard {
                SecItem(
                    icon = Icons.Filled.Lock,
                    iconBg = Color(0xFFEDE7FD),
                    iconTint = Color(0xFF3CC9A4),
                    title = "修改密码",
                    subtitle = "定期更换密码更安全",
                ) { dlg = 1 }
                SecDivider()
                SecItem(
                    icon = Icons.Filled.Person,
                    iconBg = Color(0xFFE3F0FF),
                    iconTint = Color(0xFF3A7BD5),
                    title = "修改用户名",
                    subtitle = if (curUsername.isBlank()) "登录时使用的账号名" else "当前：" + curUsername,
                ) { dlg = 2 }
            }

            SecGroupTitle("邮箱")
            SecCard {
                SecItem(
                    icon = Icons.Filled.AlternateEmail,
                    iconBg = Color(0xFFFFEDE3),
                    iconTint = Color(0xFFE8894A),
                    title = if (curEmail.isBlank()) "补填邮箱" else "换绑邮箱",
                    subtitle = if (curEmail.isBlank())
                        "你的账号还没有邮箱，补填后可用邮箱登录、找回密码"
                    else maskEmail(curEmail),
                ) { dlg = 3 }
            }
            // AGG_BIND_UI_V1: 第三方账号绑定（QQ / GitHub）
            AggBindGroup(
                snackbarHost = snackbarHost,
                scope = scope,
            )

            Spacer(Modifier.height(14.dp))

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    Icons.Filled.Info, null,
                    tint = Color(0xFFB6BEC7),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "小德社区不会以任何理由向你要密码。请勿在第三方页面输入账号密码。",
                    fontSize = 10.5.sp,
                    color = Color(0xFF9CA3AF),
                    lineHeight = 15.sp,
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    // ============ 弹窗 1：修改密码 ============
    if (dlg == 1) {
        SecDialog("修改密码", { dlg = 0 }) {
            var oldP by remember { mutableStateOf("") }
            var newP by remember { mutableStateOf("") }
            var newP2 by remember { mutableStateOf("") }
            var showOld by remember { mutableStateOf(false) }
            var showNew by remember { mutableStateOf(false) }
            var loading by remember { mutableStateOf(false) }
            var err by remember { mutableStateOf("") }

            // BUGFIX: 原代码没有二次确认，打错一个字符就锁死
            SecField("原密码", oldP, { oldP = it; err = "" }, showOld, true) { showOld = !showOld }
            Spacer(Modifier.height(10.dp))
            SecField("新密码（至少 6 位）", newP, { newP = it; err = "" }, showNew, true) { showNew = !showNew }
            Spacer(Modifier.height(10.dp))
            SecField("再次输入新密码", newP2, { newP2 = it; err = "" }, showNew, true) { showNew = !showNew }

            if (err.isNotBlank()) SecError(err)

            SecActions(
                loading = loading,
                enabled = oldP.isNotBlank() && newP.length >= 6 && newP == newP2,
                onCancel = { dlg = 0 },
                onConfirm = {
                    if (newP != newP2) {
                        err = "两次输入的新密码不一致"
                    } else if (newP == oldP) {
                        err = "新密码不能与原密码相同"
                    } else {
                        loading = true
                        scope.launch {
                            when (val r = safeCall { api.changePassword(ChangePasswordIn(oldP, newP)) }) {
                                is ApiResult.Ok -> {
                                    snackbarHost.showSnackbar("密码已修改，请牢记新密码")
                                    dlg = 0
                                }
                                is ApiResult.Err -> err = r.message
                            }
                            loading = false
                        }
                    }
                },
            )
        }
    }

    // ============ 弹窗 2：修改用户名 ============
    if (dlg == 2) {
        SecDialog("修改用户名", { dlg = 0 }) {
            var newU by remember { mutableStateOf("") }
            var pwd by remember { mutableStateOf("") }
            var showPwd by remember { mutableStateOf(false) }
            var loading by remember { mutableStateOf(false) }
            var err by remember { mutableStateOf("") }

            Text(
                "用户名用于登录，修改后需要用新用户名登录",
                fontSize = 11.sp,
                color = Color(0xFF9CA3AF),
            )
            Spacer(Modifier.height(10.dp))
            SecField("新用户名（至少 3 个字符）", newU, { newU = it; err = "" }, false, false) {}
            Spacer(Modifier.height(10.dp))
            SecField("当前密码", pwd, { pwd = it; err = "" }, showPwd, true) { showPwd = !showPwd }

            if (err.isNotBlank()) SecError(err)

            SecActions(
                loading = loading,
                enabled = newU.length >= 3 && pwd.isNotBlank(),
                onCancel = { dlg = 0 },
                onConfirm = {
                    loading = true
                    scope.launch {
                        when (val r = safeCall { api.changeUsername(ChangeUsernameIn(newU, pwd)) }) {
                            is ApiResult.Ok -> {
                                curUsername = newU
                                // BUGFIX: 刷新本地缓存，否则侧边栏/个人主页还显示旧用户名
                                when (val p = safeCall { api.profile() }) {
                                    is ApiResult.Ok -> {
                                        XiaodeApp.store.currentUserJson =
                                            com.google.gson.Gson().toJson(p.data)
                                    }
                                    else -> {}
                                }
                                snackbarHost.showSnackbar("用户名已修改")
                                dlg = 0
                            }
                            is ApiResult.Err -> err = r.message
                        }
                        loading = false
                    }
                },
            )
        }
    }

    // ============ 弹窗 3：换绑邮箱 ============
    if (dlg == 3) {
        var code by remember { mutableStateOf("") }
        var loading by remember { mutableStateOf(false) }
        var err by remember { mutableStateOf("") }

        SecDialog("换绑邮箱", { dlg = 0 }) {
            Text(
                "验证码会发送到新邮箱，请确认能收到",
                fontSize = 11.sp,
                color = Color(0xFF9CA3AF),
            )
            Spacer(Modifier.height(10.dp))
            SecField("新邮箱", newE, { newE = it; err = "" }, false, false) {}
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SecField("验证码", code, { code = it; err = "" }, false, false) {}
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        bCaptchaInput = ""
                        bCaptchaToken = ""
                        bCaptchaQ = ""
                        bCaptchaLoading = true
                        bCaptchaShow = true
                        scope.launch {
                            when (val cr = safeCall { Repo.api.getCaptcha() }) {
                                is ApiResult.Ok -> {
                                    bCaptchaQ = cr.data.question
                                    bCaptchaToken = cr.data.token
                                }
                                is ApiResult.Err -> {
                                    bCaptchaShow = false
                                    err = "获取验证题失败：" + cr.message
                                }
                            }
                            bCaptchaLoading = false
                        }
                    },
                    enabled = cd == 0 && newE.isNotBlank(),
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF3CC9A4),
                        disabledContainerColor = Color(0xFFE4E8ED),
                    ),
                ) {
                    Text(
                        if (cd > 0) cd.toString() + "s" else "获取验证码",
                        fontSize = 12.sp,
                        color = if (cd > 0) Color(0xFF9CA3AF) else Color.White,
                    )
                }
            }

            if (err.isNotBlank()) SecError(err)

            SecActions(
                loading = loading,
                enabled = newE.contains("@") && newE.contains(".") && code.isNotBlank(),
                onCancel = { dlg = 0 },
                onConfirm = {
                    if (!newE.contains("@") || !newE.contains(".")) {
                        err = "请输入正确的邮箱地址"
                    } else if (code.isBlank()) {
                        err = "请输入邮箱收到的验证码"
                    } else {
                        loading = true
                        scope.launch {
                            when (val r = safeCall { api.changeEmail(ChangeEmailIn(newE.trim(), code.trim())) }) {
                                is ApiResult.Ok -> {
                                    curEmail = newE.trim()
                                    // BUGFIX: 换绑成功后更新本地缓存
                                    when (val p = safeCall { api.profile() }) {
                                        is ApiResult.Ok -> {
                                            XiaodeApp.store.currentUserJson =
                                                com.google.gson.Gson().toJson(p.data)
                                        }
                                        else -> {}
                                    }
                                    snackbarHost.showSnackbar("邮箱已换绑")
                                    dlg = 0
                                }
                                is ApiResult.Err -> err = r.message
                            }
                            loading = false
                        }
                    }
                },
            )
        }
    }

    // ============ 图片人机验证 ============
    if (bCaptchaShow) {
        CaptchaDialog(
            question = bCaptchaQ,
            input = bCaptchaInput,
            onInput = { bCaptchaInput = it },
            loading = bCaptchaLoading,
            onRefresh = {
                bCaptchaInput = ""
                bCaptchaToken = ""
                bCaptchaLoading = true
                scope.launch {
                    when (val cr = safeCall { Repo.api.getCaptcha() }) {
                        is ApiResult.Ok -> {
                            bCaptchaQ = cr.data.question
                            bCaptchaToken = cr.data.token
                        }
                        is ApiResult.Err -> snackbarHost.showSnackbar(cr.message)
                    }
                    bCaptchaLoading = false
                }
            },
            onConfirm = {
                val ans = bCaptchaInput.trim().toIntOrNull()
                if (ans == null) {
                    scope.launch { snackbarHost.showSnackbar("请输入计算结果") }
                } else {
                    scope.launch {
                        bCaptchaLoading = true
                        val r = safeCall {
                            api.sendCode(
                                SendCodeIn(
                                    email = newE.trim(),
                                    purpose = "bind",
                                    captchaToken = bCaptchaToken,
                                    captchaAnswer = ans,
                                )
                            )
                        }
                        bCaptchaLoading = false
                        when (r) {
                            is ApiResult.Ok -> {
                                bCaptchaShow = false
                                snackbarHost.showSnackbar("验证码已发送，请查收新邮箱")
                                cd = 60
                            }
                            is ApiResult.Err -> {
                                snackbarHost.showSnackbar(r.message)
                                when (val cr = safeCall { Repo.api.getCaptcha() }) {
                                    is ApiResult.Ok -> {
                                        bCaptchaQ = cr.data.question
                                        bCaptchaToken = cr.data.token
                                        bCaptchaInput = ""
                                    }
                                    else -> {}
                                }
                            }
                        }
                    }
                }
            },
            onDismiss = { bCaptchaShow = false },
        )
    }
}

// ==================== UI 组件 ====================

private fun maskEmail(e: String): String {
    val at = e.indexOf("@")
    if (at <= 1) return e
    val name = e.substring(0, at)
    val domain = e.substring(at)
    return if (name.length <= 3) name.substring(0, 1) + "***" + domain
    else name.substring(0, 1) + "***" + name.substring(name.length - 1) + domain
}

@Composable
internal fun SecGroupTitle(t: String) {
    Text(
        t,
        fontSize = 11.5.sp,
        color = Color(0xFF9CA3AF),
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 26.dp, top = 14.dp, bottom = 7.dp),
    )
}

@Composable
internal fun SecCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(wpCardBg()),
        content = content,
    )
}

@Composable
internal fun SecDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 58.dp)
            .height(0.6.dp)
            .background(Color(0xFFF0F2F5)),
    )
}

@Composable
internal fun SecItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = Color(0xFF1B1F23), fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 11.sp, color = Color(0xFF9CA3AF), maxLines = 1)
            }
        }
        // BUGFIX: 原来是 ArrowBack（左箭头），方向完全错了
        Icon(
            Icons.Filled.ChevronRight, null,
            tint = Color(0xFFCBD2DA),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun SecDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(wpCardBg())
                .padding(20.dp),
        ) {
            Text(title, fontSize = 16.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B1F23))
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SecField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    visible: Boolean,
    isSecret: Boolean,
    onToggle: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label, fontSize = 12.5.sp) },
        singleLine = true,
        // BUGFIX: 密码框原来全部明文，现在支持切换
        visualTransformation = if (isSecret && !visible) PasswordVisualTransformation()
        else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next,
        ),
        trailingIcon = {
            if (isSecret) {
                IconButton(onClick = onToggle) {
                    Icon(
                        if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = Color(0xFFB6BEC7),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF3CC9A4),
            unfocusedBorderColor = Color(0xFFE4E8ED),
            focusedLabelColor = Color(0xFF3CC9A4),
        ),
    )
}

@Composable
internal fun SecError(msg: String) {
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.ErrorOutline, null,
            tint = Color(0xFFEF4444),
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(msg, fontSize = 11.5.sp, color = Color(0xFFEF4444))
    }
}

@Composable
internal fun SecActions(
    loading: Boolean,
    enabled: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFFF7F8FA))
                .clickable(enabled = !loading) { onCancel() },
            contentAlignment = Alignment.Center,
        ) {
            Text("取消", fontSize = 14.sp, color = Color(0xFF6B7280))
        }
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(if (enabled && !loading) Color(0xFF3CC9A4) else Color(0xFFD9D3F0))
                .clickable(enabled = enabled && !loading) { onConfirm() },
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(17.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            } else {
                Text("确定", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}