package com.xiaode.community.ui.common

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

// ============================================================
// QR_ZCODE_V1: 二维码显示（ZXing core 生成，纯 Java 无原生库）
// ============================================================

/**
 * 生成二维码 Bitmap
 *
 * @param content 内容
 * @param sizePx  像素边长
 */
fun generateQrBitmap(
    content: String,
    sizePx: Int = 640,
    dark: Int = 0xFF111111.toInt(),
    light: Int = 0xFFFFFFFF.toInt(),
): Bitmap? {
    return try {
        val hints = hashMapOf<EncodeHintType, Any>(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val off = y * w
            for (x in 0 until w) {
                pixels[off + x] = if (matrix.get(x, y)) dark else light
            }
        }
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    } catch (e: Throwable) {
        null
    }
}

/**
 * 二维码 Composable
 */
@Composable
fun QrCodeView(
    content: String,
    size: Dp = 200.dp,
    modifier: Modifier = Modifier,
    darkColor: Int = 0xFF111111.toInt(),
    lightColor: Int = 0xFFFFFFFF.toInt(),
) {
    val bmp = remember(content, darkColor, lightColor) {
        generateQrBitmap(content = content, sizePx = 720, dark = darkColor, light = lightColor)
    }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(lightColor)),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        bmp?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "二维码",
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        }
    }
}
