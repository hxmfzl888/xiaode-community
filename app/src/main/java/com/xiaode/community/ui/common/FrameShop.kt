package com.xiaode.community.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiClient
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.FrameOut
import com.xiaode.community.data.Repo
import com.xiaode.community.data.safeCall

/** FRAME_V1: 头像 + 头像框叠加（框不设背景，保住透明通道） */
@Composable
fun FramedAvatar(
    avatarUrl: String,
    frameImage: String?,
    size: androidx.compose.ui.unit.Dp = 42.dp,
    onClick: (() -> Unit)? = null,
) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .background(Color(0xFFE9E5FF)),
            contentAlignment = Alignment.Center,
        ) {
            if (avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = ApiClient.absUrl(avatarUrl),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text("?", color = Color(0xFF7C5CFC), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (!frameImage.isNullOrBlank()) {
            AsyncImage(
                model = ApiClient.absUrl(frameImage),
                contentDescription = null,
                modifier = Modifier.size(size * 1.42f),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

private val FPurple = Color(0xFF7C5CFC)
private val FGray = Color(0xFFF5F6FA)
private val FTextMain = Color(0xFF1C1E23)
private val FTextSub = Color(0xFF8A90A0)

/** FRAME_V1: 头像框商店 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrameShopScreen(
    onBack: () -> Unit,
    onChanged: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var list by remember { mutableStateOf<List<FrameOut>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    suspend fun reload() {
        when (val r = safeCall { Repo.api.frames() }) {
            is ApiResult.Ok -> list = r.data
            is ApiResult.Err -> snackbar.showSnackbar(r.message)
            else -> {}
        }
        loading = false
    }

    LaunchedEffect(Unit) { reload() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("头像框", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(list, key = { it.id }) { f ->
                        FrameItem(
                            f = f,
                            busy = busy,
                            onBuy = {
                                scope.launch {
                                    busy = true
                                    when (val r = safeCall { Repo.api.buyFrame(f.id) }) {
                                        is ApiResult.Ok -> {
                                            snackbar.showSnackbar("购买成功")
                                            reload(); onChanged()
                                        }
                                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                        else -> {}
                                    }
                                    busy = false
                                }
                            },
                            onWear = {
                                scope.launch {
                                    busy = true
                                    val target = if (f.wearing) 0 else f.id
                                    when (val r = safeCall { Repo.api.wearFrame(target) }) {
                                        is ApiResult.Ok -> {
                                            snackbar.showSnackbar(if (target == 0) "已摘下" else "已佩戴")
                                            reload(); onChanged()
                                        }
                                        is ApiResult.Err -> snackbar.showSnackbar(r.message)
                                        else -> {}
                                    }
                                    busy = false
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FrameItem(
    f: FrameOut,
    busy: Boolean,
    onBuy: () -> Unit,
    onWear: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(74.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(FGray),
                contentAlignment = Alignment.Center,
            ) {
                Text("头", fontSize = 18.sp, color = FTextSub)
            }
            if (f.image.isNotBlank()) {
                AsyncImage(
                    model = ApiClient.absUrl(f.image),
                    contentDescription = null,
                    modifier = Modifier.size(74.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            if (f.wearing) {
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(FPurple),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            f.name,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = FTextMain,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))

        val label = when {
            f.wearing -> "佩戴中"
            f.owned -> "佩戴"
            else -> "${f.price} 金币"
        }
        val bg = when {
            f.wearing -> FPurple.copy(alpha = 0.12f)
            f.owned -> FPurple
            else -> FGray
        }
        val fg = when {
            f.wearing -> FPurple
            f.owned -> Color.White
            else -> FTextMain
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .clickable(enabled = !busy) {
                    if (f.owned || f.wearing) onWear() else onBuy()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(label, fontSize = 11.5.sp, color = fg, fontWeight = FontWeight.SemiBold)
        }
    }
}