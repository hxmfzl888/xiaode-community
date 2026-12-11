/** FOLLOW_SF_V1: 关注/粉丝页 —— 照抄 StarFree fanList.vue / followList.vue 风格 */
package com.xiaode.community.ui.social

import com.xiaode.community.ui.common.wpBarBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.CardUserOut
import com.xiaode.community.data.Repo
import com.xiaode.community.data.safeCall
import com.xiaode.community.ui.common.EmptyBox
import com.xiaode.community.ui.common.LoadingBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowScreen(nav: NavController, type: String) {
    val isFollowers = type == "followers"
    var list by remember { mutableStateOf<List<CardUserOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(type) {
        loading = true
        val r = if (isFollowers) safeCall { Repo.api.myFollowers() } else safeCall { Repo.api.myFollowing() }
        when (r) {
            is ApiResult.Ok -> list = r.data
            is ApiResult.Err -> {}
        }
        loading = false
    }

    val bg = Color(0xFFF5F6F8)

    Scaffold(
        containerColor = bg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            if (isFollowers) "粉丝" else "关注",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color(0xFF1A1C22),
                        )
                        Text(
                            "${list.size} 人",
                            fontSize = 11.sp,
                            color = Color(0xFF8A90A0),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = Color(0xFF23262D))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = wpBarBg()),
            )
        },
    ) { pad ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(pad)) { LoadingBox() }
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(pad)) {
                EmptyBox(if (isFollowers) "还没有粉丝" else "还没有关注任何人")
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                items(list, key = { it.id }) { u ->
                    SfUserRow(u) { nav.navigate("user/${u.id}") }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

/** 单条用户 —— 圆形头像 + VIP名变色 + 勋章 + 简介 + 右侧「主页」按钮 */
@Composable
private fun SfUserRow(u: CardUserOut, onOpen: () -> Unit) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 圆形头像
            AsyncImage(
                model = com.xiaode.community.data.ApiClient.absUrl(u.avatar),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE6E8EE)),
            )

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // VIP 名字用渐变金色，普通用户深色
                    if (u.isVip) {
                        Text(
                            text = u.nickname.ifBlank { u.username },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 150.dp),
                            style = androidx.compose.ui.text.TextStyle(
                                brush = Brush.linearGradient(
                                    listOf(Color(0xFFFF9A3C), Color(0xFFFF5C7A)),
                                ),
                            ),
                        )
                    } else {
                        Text(
                            u.nickname.ifBlank { u.username },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = Color(0xFF23262D),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 150.dp),
                        )
                    }

                    if (u.isVip) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFB020),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))

                Text(
                    "Lv.${u.level}　${u.username}",
                    fontSize = 11.5.sp,
                    color = Color(0xFF9AA0AD),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(10.dp))

            // 右侧「主页」按钮（源码 goUserIndex）
            Surface(
                color = Color(0xFFEDEAFF),
                shape = RoundedCornerShape(50),
                modifier = Modifier.clickable(onClick = onOpen),
            ) {
                Text(
                    "主页",
                    fontSize = 11.5.sp,
                    color = Color(0xFF6C4CF1),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
        }
    }
}