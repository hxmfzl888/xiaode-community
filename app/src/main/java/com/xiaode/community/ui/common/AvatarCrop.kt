package com.xiaode.community.ui.common

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream

/**
 * AVATAR_CROP_V2: 修复「大图无法缩小」
 *
 * ==== 上一版的错误 ====
 *   baseScale = box / 图片短边
 *   Image 用 Modifier.size(box, box) + ContentScale.Fit 绘制，
 *   再叠加 graphicsLayer.scaleX = scale（初始值 = baseScale）。
 *
 *   问题：ContentScale.Fit 已经把图片自动缩进 box 了，
 *   此时它「刚好铺满」对应的 scale 就是 1f。
 *   我却又乘了 baseScale（4000px 大图算出来约 0.08），
 *   等于把已经缩好的图再缩一次，显示变得极小；
 *   而缩放上下限 (0.9*baseScale, 6*baseScale) 也是按错位基准算的，
 *   手指怎么划都在极小范围内，看起来就是「大图缩不动」。
 *
 * ==== 这一版 ====
 *   1. Image 保持 ContentScale.Fit + 固定 size(box)，不参与缩放计算
 *   2. scale 从 1f 起（1f = 图片刚好铺满裁剪框）
 *   3. 上限 4f、下限 1f —— 下限锁 1f 保证不出现黑边，
 *      因为头像裁剪只需要「放大后取局部」，不需要缩小
 *   4. 拖动范围按 scale 反算，超出就夹住
 */
@Composable
fun AvatarCropScreen(
    sourceBytes: ByteArray,
    onCancel: () -> Unit,
    onCropped: (ByteArray) -> Unit,
) {
    // 解码（限制最大边 1600，避免大图 OOM）
    val srcBitmap = remember(sourceBytes) {
        try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, opts)
            val maxSide = maxOf(opts.outWidth, opts.outHeight)
            var sample = 1
            while (maxSide / sample > 1600) sample *= 2
            BitmapFactory.decodeByteArray(
                sourceBytes, 0, sourceBytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        } catch (e: Exception) {
            null
        }
    }

    if (srcBitmap == null) {
        // 解码失败：直接返回原字节交给服务端
        LaunchedEffect(Unit) { onCropped(sourceBytes) }
        return
    }

    // scale: 1f = 图片刚好铺满裁剪框；>1f = 放大
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    // FIX_SCOPE: box 在内层 BoxWithConstraints 里算出来，存到外层状态供裁剪按钮使用
    var boxPx by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0A10)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val screenW = with(density) { maxWidth.toPx() }
            val screenH = with(density) { maxHeight.toPx() }
            // 裁剪框边长（屏幕短边 * 0.82）
            val box = minOf(screenW, screenH) * 0.82f
            // FIX_SCOPE: 同步到外层，供底部按钮裁剪时使用
            androidx.compose.runtime.SideEffect { boxPx = box }

            Image(
                bitmap = srcBitmap.asImageBitmap(),
                contentDescription = "待裁剪头像",
                // Fit：保证图片完整显示在 box 内，短边贴合
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(with(density) { box.toDp() })
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .pointerInput(box) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            // 缩放：1f ~ 4f。下限锁 1f 防止出现黑边
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            // 可拖动范围：放大多少就能拖多少
                            val maxOff = box * (newScale - 1f) / 2f
                            scale = newScale
                            offset = Offset(
                                (offset.x + pan.x).coerceIn(-maxOff, maxOff),
                                (offset.y + pan.y).coerceIn(-maxOff, maxOff),
                            )
                        }
                    }
            )

            // 遮罩：中间挖圆形
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                drawRect(Color(0xCC000000))
                drawCircle(
                    color = Color.Transparent,
                    radius = box / 2f,
                    center = center,
                    blendMode = BlendMode.Clear,
                )
            }

            // 圆形紫色边框
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color(0x663CC9A4),
                    radius = box / 2f,
                    center = center,
                    style = Stroke(width = 2.5f),
                )
            }
        }

        // 标题
        Text(
            "调整头像",
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp),
        )

        // 关闭
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 44.dp, start = 16.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0x33FFFFFF)),
        ) {
            Icon(Icons.Filled.Close, "取消", tint = Color.White)
        }

        // 提示
        Text(
            "双指缩放 · 单指拖动",
            color = Color(0x88FFFFFF),
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 110.dp),
        )

        // 底部按钮
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier
                    .width(130.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(Color(0x22FFFFFF)),
            ) {
                Text("取消", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
            }
            Button(
                onClick = {
                    val out = cropToSquare(srcBitmap, scale, offset, boxPx)
                    val bos = ByteArrayOutputStream()
                    out.compress(Bitmap.CompressFormat.JPEG, 92, bos)
                    onCropped(bos.toByteArray())
                },
                modifier = Modifier
                    .width(130.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(23.dp)),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3CC9A4)),
            ) {
                Text("完成", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * 按当前缩放/位移把原图裁成正方形。
 *
 * 【推导】
 *   图片以 ContentScale.Fit 画在一个 box×box 的方形区域内（居中）。
 *   设原图 w×h，Fit 后显示尺寸：
 *       fitScale = min(box/w, box/h)
 *       dispW = w * fitScale
 *       dispH = h * fitScale
 *   叠加 scale 后实际显示尺寸：
 *       realW = dispW * scale
 *       realH = dispH * scale
 *   图片中心 = 裁剪框中心 + offset。
 *   裁剪框边长 box，居中。要把裁剪框映射回原图像素坐标：
 *       cropSizeInSrc = box / (fitScale * scale)
 *       cropLeftInSrc = (w/2) + (offset.x - box/2) / (fitScale * scale)
 */
private fun cropToSquare(
    src: Bitmap,
    scale: Float,
    offset: Offset,
    box: Float,
): Bitmap {
    val fitScale = minOf(box / src.width, box / src.height)
    val total = fitScale * scale   // 原图 → 屏幕 的总倍率

    // 裁剪框左上角在「原图坐标系」中的位置
    val halfBoxInSrc = (box / 2f) / total
    val centerXInSrc = src.width / 2f - offset.x / total
    val centerYInSrc = src.height / 2f - offset.y / total

    var left = (centerXInSrc - halfBoxInSrc).toInt()
    var top = (centerYInSrc - halfBoxInSrc).toInt()
    var size = (box / total).toInt()

    // 边界保护：不能超出原图
    size = size.coerceIn(1, minOf(src.width, src.height))
    left = left.coerceIn(0, maxOf(0, src.width - size))
    top = top.coerceIn(0, maxOf(0, src.height - size))

    val cropped = Bitmap.createBitmap(src, left, top, size, size)
    return if (cropped.width == 512) cropped
    else Bitmap.createScaledBitmap(cropped, 512, 512, true)
}

/**
 * AvatarCropDialog: Uri 版裁剪弹窗
 * MinePages.kt 调用过这个名字，但函数从未定义（幽灵调用），这里补上。
 */
@Composable
fun AvatarCropDialog(
    uri: android.net.Uri,
    onDismiss: () -> Unit,
    onCropped: (java.io.File) -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val bytes = remember(uri) {
        try {
            ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
    }
    if (bytes == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
        ),
    ) {
        AvatarCropScreen(
            sourceBytes = bytes,
            onCancel = onDismiss,
            onCropped = { cropped ->
                try {
                    val f = java.io.File(ctx.cacheDir, "avatar_crop_${System.currentTimeMillis()}.jpg")
                    f.writeBytes(cropped)
                    onCropped(f)
                } catch (e: Exception) {
                    onDismiss()
                }
            },
        )
    }
}