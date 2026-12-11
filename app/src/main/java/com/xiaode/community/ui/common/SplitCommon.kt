package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val SL_PRI = Color(0xFF3CC9A4)
val SL_SOFT = Color(0xFFF0FBF7)
val SL_T1 = Color(0xFF111827)
val SL_T2 = Color(0xFF6B7280)
val SL_T3 = Color(0xFF9CA3AF)
val SL_DIV = Color(0xFFF3F4F6)
val SL_SIDEBG = Color(0xFFF7F8FA)

/**
 * MARQUEE_V1: 跑马灯名称
 * 超过 9 个字符自动横向滚动，手指按下时暂停
 */
@Composable
fun MarqueeName(
    text: String,
    color: Color = SL_T1,
    fontSize: TextUnit = 16.sp,
) {
    if (text.length <= 9) {
        Text(
            text,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
        )
        return
    }
    val scroll = rememberScrollState()
    var paused by remember { mutableStateOf(false) }

    LaunchedEffect(text) {
        while (true) {
            kotlinx.coroutines.delay(1500)
            if (paused) {
                kotlinx.coroutines.delay(200)
                continue
            }
            val target = scroll.maxValue
            if (target <= 0) {
                kotlinx.coroutines.delay(300)
                continue
            }
            try {
                scroll.animateScrollTo(
                    target,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = (target * 20).coerceIn(1200, 9000),
                        easing = androidx.compose.animation.core.LinearEasing,
                    ),
                )
            } catch (_: Exception) {
            }
            kotlinx.coroutines.delay(800)
            if (paused) continue
            scroll.scrollTo(0)
        }
    }

    Text(
        text,
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .horizontalScroll(scroll, enabled = false)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        paused = true
                        tryAwaitRelease()
                        paused = false
                    }
                )
            },
    )
}

/**
 * SPLIT_PAGE_V1: 左右分栏页面骨架
 * 顶部 56dp（返回 + 标题 + 圆形搜索），左栏 26% 分类，右栏内容
 */
@Composable
fun SplitPageScaffold(
    title: String,
    nav: androidx.navigation.NavController,
    searchRoute: String,
    categories: List<String>,
    selectedIdx: Int,
    onSelect: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(wpCardBg())) {
        Row(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clickable { nav.popBackStack() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.ArrowBackIosNew,
                    contentDescription = "返回",
                    tint = SL_T1,
                    modifier = Modifier.size(19.dp),
                )
            }
            Text(
                title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = SL_T1,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.size(38.dp)
                    .background(Color(0xFFF7F8FA), CircleShape)
                    .clickable { nav.navigate(searchRoute) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = "搜索",
                    tint = SL_T2,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(SL_DIV))

        Row(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxHeight()) {
                val sideW = maxWidth * 0.26f
                Column(
                    Modifier.width(sideW).fillMaxHeight().background(SL_SIDEBG)
                        .verticalScroll(rememberScrollState()),
                ) {
                    categories.forEachIndexed { i, name ->
                        val sel = i == selectedIdx
                        Box(
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) SL_SOFT else Color.Transparent)
                                .clickable { onSelect(i) }
                                .padding(horizontal = 10.dp, vertical = 11.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                name,
                                fontSize = 13.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (sel) SL_PRI else Color(0xFF4B5563),
                                maxLines = 2,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
            Box(Modifier.width(0.5.dp).fillMaxHeight().background(SL_DIV))
            Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        }
    }
}