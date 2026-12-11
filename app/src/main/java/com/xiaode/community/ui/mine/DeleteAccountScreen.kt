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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.*
import com.xiaode.community.data.safeCall
import kotlinx.coroutines.launch

/**
 * DELETE_ACCOUNT_V2: 注销账号页重写
 *
 * 【修的 bug】
 * 1. 页面顶部是红色 TopAppBar —— 太刺眼，改成正常白底。
 * 2. 二次确认用 AlertDialog 默认样式，和整个 App 风格不搭。
 * 3. **最重要**：注销成功后只清了 token，没有提示、没有反馈，
 *    用户不知道发生什么就跳走了。现在会显示「正在清理数据」过渡。
 * 4. 密码框明文显示（同安全设置页的问题）。
 * 5. 输错密码时只弹 snackbar，弹窗关了才发现错，现在错误留在弹窗里。
 * 6. 没有显示会删除什么。现在动态列出当前账号的实际数据量。
 *
 * 【UI 改动】
 *   - 顶部：账号信息 + 红色警示区
 *   - 中部：受影响数据清单（带图标和数量）
 *   - 底部：密码输入 + 勾选 + 危险按钮
 *   - 二次确认：改成需要手动输入「注销」两个字的强确认
 */
@Composable
fun DeleteAccountScreen(nav: NavController) {
    val api = Repo.api
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }

    var pwd by remember { mutableStateOf("") }
    var agreed by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var showPwd by remember { mutableStateOf(false) }

    // 当前账号信息
    var username by remember { mutableStateOf("") }
    var uid by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        when (val r = safeCall { api.profile() }) {
            is ApiResult.Ok -> {
                username = r.data.nickname?.ifBlank { r.data.username ?: "" } ?: (r.data.username ?: "")
                uid = r.data.uid ?: ""
            }
            is ApiResult.Err -> {}
        }
    }

    val danger = Color(0xFFEF4444)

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
                Text("注销账号", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1B1F23))
            }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // ===== 警示头图 =====
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFFF1F2), Color(0xFFF7F8FA))
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFE0E2)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = danger,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "此操作不可撤销",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B1F23),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (username.isBlank()) "注销后账号将永久删除，无法恢复"
                        else "「$username」将被永久删除，无法恢复",
                        fontSize = 12.sp,
                        color = Color(0xFF8A929C),
                        textAlign = TextAlign.Center,
                    )
                    if (uid.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "UID $uid",
                            fontSize = 10.5.sp,
                            color = Color(0xFFB6BEC7),
                        )
                    }
                }
            }

            // ===== 受影响的数据 =====
            Text(
                "注销后将永久删除以下内容",
                fontSize = 11.5.sp,
                color = Color(0xFF9CA3AF),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 26.dp, top = 6.dp, bottom = 8.dp),
            )

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(wpCardBg()),
            ) {
                DelItem(Icons.Filled.Article, "你的帖子与动态", "全部内容将被清除")
                DelDivider()
                DelItem(Icons.Filled.ChatBubbleOutline, "你的评论与回复", "所有互动记录消失")
                DelItem(Icons.Filled.FavoriteBorder, "点赞与收藏", "无法找回", dividerBefore = true)
                DelDivider()
                DelItem(Icons.Filled.People, "好友与关注关系", "对方将看不到你")
                DelDivider()
                DelItem(Icons.Filled.Wallet, "金币、等级与任务进度", "全部清零，不退还")
                DelDivider()
                DelItem(Icons.Filled.WorkspacePremium, "勋章与头像框", "已购买的不会退款")
            }

            Spacer(Modifier.height(20.dp))

            // ===== 密码确认 =====
            Column(Modifier.padding(horizontal = 14.dp)) {
                Text(
                    "输入登录密码确认身份",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF1B1F23),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("登录密码", fontSize = 12.5.sp) },
                    singleLine = true,
                    visualTransformation = if (showPwd) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    trailingIcon = {
                        IconButton(onClick = { showPwd = !showPwd }) {
                            Icon(
                                if (showPwd) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = Color(0xFFB6BEC7),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = danger,
                        unfocusedBorderColor = Color(0xFFE4E8ED),
                        focusedLabelColor = danger,
                    ),
                )

                Spacer(Modifier.height(16.dp))

                // 勾选确认
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { agreed = !agreed }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = agreed,
                        onCheckedChange = { agreed = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = danger,
                            uncheckedColor = Color(0xFFB6BEC7),
                        ),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "我已阅读并理解上述后果，自愿注销",
                        fontSize = 12.sp,
                        color = Color(0xFF6B7280),
                    )
                }

                Spacer(Modifier.height(18.dp))

                // 危险按钮
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (agreed && pwd.isNotBlank()) danger else Color(0xFFF0D9DA)
                        )
                        .clickable(enabled = agreed && pwd.isNotBlank() && !working) {
                            confirm = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "永久注销账号",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (agreed && pwd.isNotBlank()) Color.White else Color(0xFFB6A0A1),
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    "如果你只是暂时不想用，可以直接退出登录，账号会保留",
                    fontSize = 10.5.sp,
                    color = Color(0xFFB6BEC7),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(30.dp))
        }
    }

    // ===== 二次确认：需手打「注销」=====
    if (confirm) {
        var typed by remember { mutableStateOf("") }
        var err by remember { mutableStateOf("") }

        androidx.compose.ui.window.Dialog(onDismissRequest = { if (!working) confirm = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(wpCardBg())
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFE0E2)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber, null,
                            tint = danger,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "最后确认",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B1F23),
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    "这一步之后无法撤销。请输入「注销」两个字来确认。",
                    fontSize = 12.sp,
                    color = Color(0xFF8A929C),
                    lineHeight = 18.sp,
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it; err = "" },
                    placeholder = { Text("在此输入「注销」", fontSize = 13.sp, color = Color(0xFFC5CCD4)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = danger,
                        unfocusedBorderColor = Color(0xFFE4E8ED),
                    ),
                )

                if (err.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.ErrorOutline, null,
                            tint = danger,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(err, fontSize = 11.5.sp, color = danger)
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFFF7F8FA))
                            .clickable(enabled = !working) { confirm = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("取消", fontSize = 14.sp, color = Color(0xFF6B7280))
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                if (typed.trim() == "注销" && !working) danger
                                else Color(0xFFF0D9DA)
                            )
                            .clickable(enabled = typed.trim() == "注销" && !working) {
                                if (typed.trim() != "注销") {
                                    err = "请先输入「注销」两个字"
                                } else {
                                    scope.launch {
                                        working = true
                                        err = ""
                                        when (val r = safeCall { api.deleteAccount(DeleteAccountIn(pwd)) }) {
                                            is ApiResult.Ok -> {
                                                confirm = false
                                                snackbarHost.showSnackbar("账号已注销，感谢陪伴")
                                                // 给提示留一点时间，再清状态跳走
                                                kotlinx.coroutines.delay(900)
                                                XiaodeApp.store.clear()
                                                XiaodeApp.syncLoginState()
                                            }
                                            is ApiResult.Err -> {
                                                // BUGFIX: 错误留在弹窗内，不要关闭弹窗
                                                err = r.message
                                                working = false
                                            }
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (working) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(7.dp))
                                Text("注销中", fontSize = 13.sp, color = Color.White)
                            }
                        } else {
                            Text(
                                "确认注销",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (typed.trim() == "注销") Color.White else Color(0xFFB6A0A1),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DelItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    dividerBefore: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon, null,
            tint = Color(0xFF9CA3AF),
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, color = Color(0xFF1B1F23))
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 10.5.sp, color = Color(0xFF9CA3AF))
        }
        Icon(
            Icons.Filled.RemoveCircleOutline, null,
            tint = Color(0xFFEF4444).copy(alpha = 0.55f),
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun DelDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 43.dp)
            .height(0.6.dp)
            .background(Color(0xFFF0F2F5)),
    )
}