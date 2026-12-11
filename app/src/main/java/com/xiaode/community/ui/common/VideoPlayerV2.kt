package com.xiaode.community.ui.common

import android.widget.MediaController
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.xiaode.community.data.ApiClient
import kotlinx.coroutines.delay

/**
 * VIDEO_PLAYER_V2 —— 自定义视频播放器
 *
 * 特点：
 *  - 未播放时显示封面 + 大播放按钮（不自动开始，省流量）
 *  - 播放中点击画面显示/隐藏控件（3 秒自动隐藏）
 *  - 底部渐变遮罩 + 自定义进度条 + 时间
 *  - 右上角全屏切换
 *  - 圆角、纯黑底，和卡片风格统一
 */
@Composable
fun VideoPlayerV2(
    url: String,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 210.dp,
    autoPlay: Boolean = false,
    showFullscreenButton: Boolean = true,
) {
    val ctx = LocalContext.current
    var vv by remember { mutableStateOf<android.widget.VideoView?>(null) }

    var prepared by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }   // 是否已开始过（决定显示封面还是画面）

    var position by remember { mutableStateOf(0) }
    var duration by remember { mutableStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }

    var controlsVisible by remember { mutableStateOf(true) }
    var fullscreen by remember { mutableStateOf(false) }
    var ended by remember { mutableStateOf(false) }
    var errMsg by remember { mutableStateOf("") }

    val abs = remember(url) { ApiClient.absUrl(url) }

    // 播放中自动隐藏控件
    LaunchedEffect(controlsVisible, playing, started) {
        if (controlsVisible && playing) {
            delay(3000)
            controlsVisible = false
        }
    }

    // 进度轮询
    LaunchedEffect(started, playing) {
        while (started) {
            val v = vv
            if (v != null && !dragging) {
                try {
                    position = v.currentPosition
                    duration = v.duration
                } catch (_: Throwable) {}
            }
            delay(if (playing) 400 else 900)
        }
    }

    fun togglePlay() {
        val v = vv ?: return
        if (playing) {
            v.pause(); playing = false
        } else {
            if (ended) { v.seekTo(0); ended = false }
            started = true
            v.start(); playing = true
        }
    }

    DisposableEffect(url) {
        onDispose {
            try { vv?.stopPlayback() } catch (_: Throwable) {}
        }
    }

    val containerMod = if (fullscreen) {
        Modifier.fillMaxSize().background(Color.Black)
    } else {
        modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(14.dp)).background(Color.Black)
    }

    Box(containerMod) {
        // ===== 播放器本体 =====
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                android.widget.VideoView(c).apply {
                    setVideoURI(android.net.Uri.parse(abs))
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        duration = try { mp.duration } catch (_: Throwable) { 0 }
                        prepared = true
                        if (autoPlay) { started = true; start(); playing = true }
                    }
                    setOnCompletionListener {
                        playing = false; ended = true; controlsVisible = true
                        try { position = duration } catch (_: Throwable) {}
                    }
                    setOnErrorListener { _, _, _ ->
                        errMsg = "视频加载失败，请检查网络"; playing = false; true
                    }
                    vv = this
                }
            },
            update = { if (vv == null) vv = it },
        )

        // ===== 未开始：封面遮罩（点击播放）=====
        if (!started) {
            Box(
                Modifier.fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF2A2A2E), Color(0xFF141416))
                        )
                    )
                    .pointerInput(Unit) { detectTapGestures { togglePlay() } },
                contentAlignment = Alignment.Center,
            ) {
                // 大播放按钮
                Box(
                    Modifier.size(62.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.PlayArrow, "播放",
                        tint = Color(0xFF1A1A1A),
                        modifier = Modifier.size(38.dp).padding(start = 3.dp),
                    )
                }
                if (errMsg.isNotBlank()) {
                    Text(errMsg, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp))
                } else {
                    Text("点击播放", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp))
                }
            }
        }

        // ===== 播放中：点击显隐控件 =====
        if (started) {
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { controlsVisible = !controlsVisible } }
            )
            // 中央大按钮（暂停时显示）
            if (!playing) {
                Box(
                    Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .pointerInput(Unit) { detectTapGestures { togglePlay() } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(58.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow, "继续播放",
                            tint = Color(0xFF1A1A1A),
                            modifier = Modifier.size(34.dp).padding(start = 3.dp),
                        )
                    }
                }
            }
        }

        // ===== 底部控制条 =====
        AnimatedVisibility(
            visible = started && controlsVisible,
            enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
                    .padding(start = 8.dp, end = 8.dp, top = 22.dp, bottom = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 播放/暂停
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).clickable { togglePlay() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (playing) "暂停" else "播放",
                            tint = Color.White, modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    // 时间
                    Text(
                        "${fmtTime(if (dragging) dragValue.toInt() else position)} / ${fmtTime(duration)}",
                        color = Color.White, fontSize = 11.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    // 全屏
                    if (showFullscreenButton) {
                        Box(
                            Modifier.size(30.dp).clip(CircleShape)
                                .clickable { fullscreen = !fullscreen },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                "全屏", tint = Color.White, modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                // 进度条
                Slider(
                    value = if (dragging) dragValue else position.toFloat(),
                    onValueChange = {
                        dragging = true; dragValue = it
                    },
                    onValueChangeFinished = {
                        try { vv?.seekTo(dragValue.toInt()) } catch (_: Throwable) {}
                        position = dragValue.toInt()
                        dragging = false
                    },
                    valueRange = 0f..(if (duration > 0) duration.toFloat() else 1f),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.32f),
                    ),
                    modifier = Modifier.fillMaxWidth().height(22.dp),
                )
            }
        }
    }
}

/** 毫秒 → mm:ss / h:mm:ss */
private fun fmtTime(ms: Int): String {
    if (ms <= 0) return "00:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}

/**
 * 全屏视频播放页（大图播放器用）
 */
@Composable
fun FullscreenVideo(url: String, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VideoPlayerV2(
            url = url,
            modifier = Modifier.fillMaxSize(),
            autoPlay = true,
            showFullscreenButton = false,
        )
        // 关闭按钮
        Box(
            Modifier.align(Alignment.TopStart).padding(14.dp).size(34.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)).clickable { onClose() },
            contentAlignment = Alignment.Center,
        ) {
            Text("✕", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}