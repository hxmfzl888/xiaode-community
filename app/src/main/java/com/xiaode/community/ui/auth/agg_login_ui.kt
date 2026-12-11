package com.xiaode.community.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.R

// ============================================================
// AGG_LOGIN_UI_V1: 第三方登录（QQ / GitHub）入口组件
// 插入位置：LoginScreen.kt 末尾（CaptchaDialog 之后）
// ============================================================

/**
 * 第三方登录区：分割线 + 两个图标按钮（竖排）
 * 点击后先弹人机验证，通过则换 pt，再用浏览器打开 /api/agg/start
 */
@Composable
internal fun AggLoginSection(
    snackbar: SnackbarHostState,
    onNeedCaptcha: (type: String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(22.dp))

        // ---- 分割线：—— 其他方式登录 ——
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f),
            )
            Text(
                "其他方式登录",
                modifier = Modifier.padding(horizontal = 12.dp),
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f),
            )
        }

        Spacer(Modifier.height(16.dp))

        // ---- 两个图标按钮（竖排，与需求一致） ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AggIconButton(
                iconRes = R.drawable.ic_login_qq,
                label = "QQ",
                onClick = { onNeedCaptcha("qq") },
            )
            AggIconButton(
                iconRes = R.drawable.ic_login_github,
                label = "GitHub",
                onClick = { onNeedCaptcha("github") },
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            "首次登录将自动创建账号",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        )
    }
}

/** 单个圆形图标按钮 */
@Composable
private fun AggIconButton(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
        )
    }
}

// ============================================================
// AGG_PROFILE_UI_V1: 完善资料页（首次 QQ/GitHub 登录必填用户名+密码）
// ============================================================

/**
 * 完善资料弹窗
 * - 头像：默认用第三方头像，可点击更换（相册选图）
 * - 用户名：3-20 位，中英文数字下划线，必填
 * - 密码：>=6 位，必填
 * - 昵称：可选，留空则用第三方昵称
 */
@Composable
internal fun AggProfileDialog(
    provider: String,              // "qq" / "github"
    thirdNick: String,             // 第三方昵称
    thirdAvatar: String,           // 第三方头像 URL
    loading: Boolean,
    error: String,
    onDismiss: () -> Unit,
    onSubmit: (username: String, password: String, nickname: String, avatarUrl: String) -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf(thirdNick) }
    var avatarUrl by remember { mutableStateOf(thirdAvatar) }
    var showPwd by remember { mutableStateOf(false) }

    val providerName = if (provider == "qq") "QQ" else "GitHub"

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) { Text("✨", fontSize = 15.sp) }
                Spacer(Modifier.width(9.dp))
                Text("完善资料", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(
                    "已通过 $providerName 验证，设置用户名和密码即可完成注册",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )

                Spacer(Modifier.height(16.dp))

                // ---- 头像（显示第三方头像，仅展示，可后续改） ----
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "头像",
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentScale = ContentScale.Crop,
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) { Text("✓", fontSize = 11.sp, color = Color.White) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "头像来自 $providerName，注册后可在个人主页更换",
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                )

                Spacer(Modifier.height(18.dp))

                // ---- 用户名 ----
                AggField(
                    label = "用户名（必填）",
                    value = username,
                    onValue = { if (it.length <= 20) username = it },
                    placeholder = "3-20 位，字母数字下划线",
                )
                Spacer(Modifier.height(12.dp))

                // ---- 密码 ----
                AggField(
                    label = "密码（必填）",
                    value = password,
                    onValue = { password = it },
                    placeholder = "至少 6 位",
                    isPassword = true,
                    trailing = {
                        TextButton(onClick = { showPwd = !showPwd }) {
                            Text(if (showPwd) "隐藏" else "显示", fontSize = 11.5.sp)
                        }
                    },
                    visible = showPwd,
                )
                Spacer(Modifier.height(12.dp))

                // ---- 昵称（可选） ----
                AggField(
                    label = "昵称（可选）",
                    value = nickname,
                    onValue = { if (it.length <= 20) nickname = it },
                    placeholder = "留空则使用 $providerName 昵称",
                )

                if (error.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        error,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (username.trim().length < 3) return@Button
                    if (password.length < 6) return@Button
                    onSubmit(username.trim(), password, nickname.trim(), avatarUrl)
                },
                enabled = !loading && username.trim().length >= 3 && password.length >= 6,
                shape = RoundedCornerShape(50),
            ) {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("完成注册", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !loading) {
                Text("取消", fontSize = 13.5.sp)
            }
        },
    )
}

/** 通用输入框（完善资料页用） */
@Composable
private fun AggField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false,
    visible: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text(placeholder, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            shape = RoundedCornerShape(12.dp),
            visualTransformation = when {
                isPassword && !visible -> PasswordVisualTransformation()
                else -> VisualTransformation.None
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Text,
            ),
            trailingIcon = trailing,
        )
    }
}