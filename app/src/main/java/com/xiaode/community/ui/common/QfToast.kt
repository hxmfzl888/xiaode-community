package com.xiaode.community.ui.common

import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import com.xiaode.community.CrashCatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * QF_TOAST_V4: 黑色胶囊轻提示 + 紫罗兰描边环绕
 *
 * V4 修复（v3.4.0 用户反馈「没有轻提示」）：
 *   1. 宿主被 Scaffold 白底遮住 -> 已移到 Scaffold 之后声明（XiaodeRoot）
 *   2. 首帧 active=false 直接 return，导致宿主尺寸为 0、
 *      第一次 show 时布局来不及建立，动画看不到 -> 改为始终渲染外层 Box，
 *      只对内部胶囊做 if 判断
 *   3. Box(Modifier.fillMaxSize()) 在无约束父容器里可能尺寸为 0
 *      -> 保持 fillMaxSize，但不再提前 return，保证首帧就有布局
 *
 * 时间线（2140ms）：
 *   0-620ms   描边从 12 点起跑，顺时针围住胶囊
 *   620-900ms 合拢，亮一次
 *   900-1160ms 文字淡入
 *   1160-1620ms 停留
 *   1620-2140ms 整体坠落 + 淡出
 */
object QfToast {

    enum class Tone { OK, FAIL }

    private val _msg = mutableStateOf<String?>(null)
    val msg: String?
        get() = _msg.value

    private val _seq = mutableStateOf(0)
    val seq: Int
        get() = _seq.value

    private val _tone = mutableStateOf(Tone.OK)
    val tone: Tone
        get() = _tone.value

    private const val TAG = "XD_TOAST"

    @Volatile
    private var appCtx: Context? = null

    fun show(text: String) = ok(text)

    fun ok(text: String) {
        _tone.value = Tone.OK
        _msg.value = text
        _seq.value = _seq.value + 1
        Log.i(TAG, "OK  $text")
    }

    fun fail(text: String, detail: String? = null) {
        _tone.value = Tone.FAIL
        _msg.value = text
        _seq.value = _seq.value + 1
        val d = detail?.trim().orEmpty()
        val line = if (d.isEmpty()) "FAIL $text" else "FAIL $text | $d"
        Log.w(TAG, line)
        appendDiag(line)
    }

    private fun appendDiag(line: String) {
        val ctx = appCtx ?: return
        try {
            val ts = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                .format(java.util.Date())
            val f = CrashCatcher.logFile(ctx)
            if (f.exists() && f.length() > 512 * 1024) {
                val tail = f.readText().takeLast(200 * 1024)
                f.writeText("...(日志已截断)\n" + tail)
            }
            f.appendText("\n[$ts] TOAST $line\n")
        } catch (_: Throwable) {
        }
    }

    fun bind(ctx: Context) {
        appCtx = ctx.applicationContext
    }
}

// ===== 时间轴（毫秒）=====
private const val T_DRAW = 620L
private const val T_SETTLE = 280L
private const val T_TEXT = 260L
private const val T_HOLD = 1200L
private const val T_DROP = 520L

private val VIOLET_DEEP = Color(0xFF7C3AED)
private val VIOLET = Color(0xFF3CC9A4)
private val VIOLET_LIGHT = Color(0xFFC4A6FF)

private val ROSE_DEEP = Color(0xFFE11D48)
private val ROSE = Color(0xFFF43F5E)
private val ROSE_LIGHT = Color(0xFFFDA4AF)

@Composable
fun QfToastHost() {
    val text = QfToast.msg
    val seq = QfToast.seq
    val tone = QfToast.tone

    val ctx = LocalContext.current
    LaunchedEffect(ctx) { QfToast.bind(ctx) }

    var active by remember { mutableStateOf(false) }
    var shownText by remember { mutableStateOf("") }
    var shownTone by remember { mutableStateOf(QfToast.Tone.OK) }

    val ring = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val textIn = remember { Animatable(0f) }
    val drop = remember { Animatable(0f) }

    LaunchedEffect(seq) {
        if (text.isNullOrBlank()) return@LaunchedEffect
        shownText = text
        shownTone = tone

        active = true
        ring.snapTo(0f)
        glow.snapTo(0f)
        textIn.snapTo(0f)
        drop.snapTo(0f)

        ring.animateTo(1f, tween(T_DRAW.toInt(), easing = LinearEasing))

        launch {
            glow.animateTo(1f, tween((T_SETTLE / 2).toInt()))
            glow.animateTo(0.3f, tween((T_SETTLE / 2).toInt()))
        }
        delay(T_SETTLE)

        textIn.animateTo(1f, tween(T_TEXT.toInt()))
        delay(T_HOLD)
        drop.animateTo(1f, tween(T_DROP.toInt(), easing = LinearEasing))
        active = false
    }

    // 外层始终存在，保证宿主有尺寸；只有 active 时才画可见内容
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(100f),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (!active) return@Box

        val d = drop.value
        val riseY = -110f * d * d
        val fade = (1f - d).coerceIn(0f, 1f)

        val deep = if (shownTone == QfToast.Tone.FAIL) ROSE_DEEP else VIOLET_DEEP
        val mid = if (shownTone == QfToast.Tone.FAIL) ROSE else VIOLET
        val light = if (shownTone == QfToast.Tone.FAIL) ROSE_LIGHT else VIOLET_LIGHT

        Box(
            Modifier
                .padding(top = 76.dp)
                .offset(y = riseY.dp)
                .toastFade(fade)
                .toastRing(ring.value, glow.value, deep, mid, light),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .widthIn(max = 280.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xE61A1A1A))
                    .padding(horizontal = 20.dp, vertical = 11.dp),
            ) {
                Text(
                    shownText,
                    color = Color.White.copy(alpha = textIn.value),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun Modifier.toastFade(a: Float): Modifier = this.drawWithContent {
    if (a >= 0.999f) {
        drawContent()
    } else if (a > 0.001f) {
        drawContext.canvas.saveLayer(
            Rect(Offset.Zero, size),
            Paint().apply { alpha = a },
        )
        drawContent()
        drawContext.canvas.restore()
    }
}

private fun Modifier.toastRing(
    progress: Float,
    glow: Float,
    deep: Color,
    mid: Color,
    light: Color,
): Modifier = this.padding(5.dp).drawWithContent {
    drawContent()

    if (progress <= 0.001f) return@drawWithContent

    val sw = 1.6.dp.toPx()
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@drawWithContent

    val r = 22.dp.toPx().coerceAtMost(minOf(w, h) / 2f)

    val iw = (w - r * 2f).coerceAtLeast(0f)
    val ih = (h - r * 2f).coerceAtLeast(0f)
    val perimeter = (iw + ih) * 2f + 2f * PI.toFloat() * r

    val startPhase = iw / 2f + r * (PI.toFloat() / 2f)

    val len = (perimeter * progress).coerceAtLeast(0.01f)
    val lineCol = lerp(mid, light, glow.coerceIn(0f, 1f))
    val corner = CornerRadius(r, r)

    drawRoundRect(
        color = deep.copy(alpha = 0.20f * progress),
        size = Size(w, h),
        cornerRadius = corner,
        style = Stroke(width = sw),
    )

    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(deep, lineCol, light),
            start = Offset.Zero,
            end = Offset(w, h),
        ),
        size = Size(w, h),
        cornerRadius = corner,
        style = Stroke(
            width = sw,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(len, perimeter * 4f),
                startPhase,
            ),
        ),
    )

    if (glow > 0.01f) {
        drawRoundRect(
            color = light.copy(alpha = 0.10f * glow),
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(width = sw * 5f),
        )
    }

    if (progress < 0.997f) {
        val traveled = startPhase + len
        val p = pointOnRoundRect(traveled % perimeter, w, h, r, iw, ih)
        drawCircle(
            color = light.copy(alpha = 0.9f),
            radius = sw * 1.4f,
            center = p,
        )
        drawCircle(
            color = mid.copy(alpha = 0.25f),
            radius = sw * 3.2f,
            center = p,
        )
    }
}

private fun pointOnRoundRect(
    dist: Float, w: Float, h: Float, r: Float, iw: Float, ih: Float,
): Offset {
    var d = dist
    val arc = r * (PI.toFloat() / 2f)

    if (d <= iw) return Offset(r + d, 0f)
    d -= iw

    if (d <= arc) {
        val t = d / arc
        val ang = -PI.toFloat() / 2f + t * (PI.toFloat() / 2f)
        return Offset(w - r + r * cos(ang), r + r * sin(ang))
    }
    d -= arc

    if (d <= ih) return Offset(w, r + d)
    d -= ih

    if (d <= arc) {
        val t = d / arc
        val ang = t * (PI.toFloat() / 2f)
        return Offset(w - r + r * cos(ang), h - r + r * sin(ang))
    }
    d -= arc

    if (d <= iw) return Offset(w - r - d, h)
    d -= iw

    if (d <= arc) {
        val t = d / arc
        val ang = PI.toFloat() / 2f + t * (PI.toFloat() / 2f)
        return Offset(r + r * cos(ang), h - r + r * sin(ang))
    }
    d -= arc

    if (d <= ih) return Offset(0f, h - r - d)
    d -= ih

    val t = (d / arc).coerceIn(0f, 1f)
    val ang = PI.toFloat() + t * (PI.toFloat() / 2f)
    return Offset(r + r * cos(ang), r + r * sin(ang))
}

private fun lerp(a: Color, b: Color, t: Float): Color {
    val tt = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * tt,
        green = a.green + (b.green - a.green) * tt,
        blue = a.blue + (b.blue - a.blue) * tt,
        alpha = a.alpha + (b.alpha - a.alpha) * tt,
    )
}