package com.xiaode.community.ui.auth

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaode.community.MainActivity
import com.xiaode.community.R
import com.xiaode.community.ui.theme.BrandBlue
import com.xiaode.community.ui.theme.XiaodeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * SPLASH_PRO_V1 全新启动页
 *
 * 动画时间轴（总约 1800ms）：
 *   0   - 500ms  Logo 弹性放大 + 淡入
 *   200 - 900ms  中央紫色光晕扩散
 *   400 - 1100ms "小德社区" 淡入上浮
 *   700 - 1200ms 副标题淡入
 *   1000-1500ms 光带扫过
 *   1200-1700ms 底部 CADPA 适龄提示淡入 + 进度条走完
 *   1700-1800ms 整体淡出后跳转
 */
class SplashActivity : ComponentActivity() {

    private fun loadLogo(): ImageBitmap? = try {
        BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher_foreground)?.asImageBitmap()
    } catch (_: Throwable) {
        null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val logo = loadLogo()

        setContent {
            XiaodeTheme {
                SplashContent(
                    logo = logo,
                    onDone = {
                        startActivity(Intent(this@SplashActivity, MainActivity::class.java))
                        finish()
                        @Suppress("DEPRECATION")
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                    },
                )
            }
        }
    }
}

@Composable
private fun SplashContent(logo: ImageBitmap?, onDone: () -> Unit) {
    val logoScale = remember { Animatable(0.55f) }
    val logoAlpha = remember { Animatable(0f) }
    val glowScale = remember { Animatable(0.20f) }
    val glowAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffset = remember { Animatable(22f) }
    val subAlpha = remember { Animatable(0f) }
    val subOffset = remember { Animatable(14f) }
    val shineX = remember { Animatable(-1f) }
    val cadpaAlpha = remember { Animatable(0f) }
    val cadpaOffset = remember { Animatable(16f) }
    val barProgress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // ---- 阶段 1：Logo 弹性出现 ----
        launch { logoScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 340f)) }
        launch { logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }

        // ---- 阶段 2：光晕扩散 ----
        launch {
            delay(200)
            glowScale.animateTo(1.65f, tween(950, easing = FastOutSlowInEasing))
        }
        launch {
            delay(200)
            glowAlpha.animateTo(0.50f, tween(400))
            glowAlpha.animateTo(0.24f, tween(520))
        }

        // ---- 阶段 3：主标题 ----
        launch {
            delay(400)
            titleAlpha.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }
        launch {
            delay(400)
            titleOffset.animateTo(0f, tween(720, easing = FastOutSlowInEasing))
        }

        // ---- 阶段 4：副标题 ----
        launch {
            delay(700)
            subAlpha.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        }
        launch {
            delay(700)
            subOffset.animateTo(0f, tween(660, easing = FastOutSlowInEasing))
        }

        // ---- 阶段 5：光带扫过 ----
        launch {
            delay(1000)
            shineX.animateTo(2f, tween(820, easing = LinearEasing))
        }

        // ---- 阶段 6：CADPA 提示 + 进度条 ----
        launch {
            delay(1200)
            cadpaAlpha.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            delay(1200)
            cadpaOffset.animateTo(0f, tween(800, easing = FastOutSlowInEasing))
        }
        launch {
            delay(1150)
            barProgress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }

        // ---- 阶段 7：淡出跳转 ----
        delay(1800)
        exitAlpha.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0E1A), Color(0xFF131A2E), Color(0xFF0D1220))
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        // ==================== 背景层 ====================
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.40f
            val baseR = size.width * 0.42f

            // 外层大光晕
            val outerR = baseR * glowScale.value * 1.5f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrandBlue.copy(alpha = glowAlpha.value * 0.42f),
                        BrandBlue.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = outerR,
                ),
                radius = outerR,
                center = Offset(cx, cy),
            )

            // 内层亮核
            val innerR = baseR * glowScale.value * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF9D86FF).copy(alpha = glowAlpha.value * 0.55f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = innerR,
                ),
                radius = innerR,
                center = Offset(cx, cy),
            )

            // 光带扫过
            if (shineX.value > -1f) {
                val sx = size.width * shineX.value
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        startX = sx - size.width * 0.22f,
                        endX = sx + size.width * 0.22f,
                    ),
                )
            }

            // 星尘点
            for (i in 0 until 18) {
                val fx = (i * 137 % 100) / 100f * size.width
                val fy = (i * 271 % 100) / 100f * size.height
                val a = (0.05f + (i % 5) * 0.022f) * glowAlpha.value
                drawCircle(
                    color = Color.White.copy(alpha = a),
                    radius = 0.9f + (i % 3) * 0.7f,
                    center = Offset(fx, fy),
                )
            }
        }

        // ==================== 主体（SPLASH_QF_V1）====================
        // 照 activity_splash.xml 比例排布：
        //   0.42 留白 / 1.30 主视觉(margin 34dp) / 0.90 留白 / 文字块 / 16dp 底留白
        // 注意：主体直接作为外层 Box 的子项，不再额外套一层 Column，
        //       否则 align() 的 receiver 会变成内层 Column，编译报错。
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            Spacer(Modifier.weight(0.42f))
            // 主视觉（原 Logo，占清社插画区比例 1.30）
            Box(
                Modifier
                    .weight(1.30f)
                    .fillMaxWidth()
                    .padding(horizontal = 34.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (logo != null) {
                    Image(
                        bitmap = logo,
                        contentDescription = "小德社区",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = logoScale.value
                                scaleY = logoScale.value
                                alpha = logoAlpha.value
                            },
                    )
                } else {
                    Text(
                        "小德",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111111),
                        modifier = Modifier.graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        },
                    )
                }
            }
            Spacer(Modifier.weight(0.90f))
            // 文字块：Logo 30dp + 名称 + 版本（清社 17sp bold #111111）
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = titleAlpha.value },
            ) {
                if (logo != null) {
                    Image(
                        bitmap = logo,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    "小德社区",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF111111),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    com.xiaode.community.BuildConfig.VERSION_NAME,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF111111),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "景聚智途 · 发现有趣的人和事",
                fontSize = 12.sp,
                color = Color(0xFF9AA0A6),
                modifier = Modifier.graphicsLayer {
                    alpha = subAlpha.value
                    translationY = subOffset.value
                },
            )
            Spacer(Modifier.height(16.dp))
        }

        // ==================== 底部：适龄提示（原图） ====================
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 30.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.cadpa_notice_xxhdpi),
                contentDescription = "适龄提示",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(92.dp)
                    .graphicsLayer {
                        alpha = cadpaAlpha.value
                        translationY = cadpaOffset.value
                    },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "健康适度 · 合理安排时间",
                fontSize = 10.sp,
                color = Color(0xFF5C6887).copy(alpha = cadpaAlpha.value),
                textAlign = TextAlign.Center,
            )
        }
    }
}