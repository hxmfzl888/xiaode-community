package com.xiaode.community.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * WALLPAPER_V1: 本地全局背景图（仅自己可见）
 *
 * 与「个性背景」（云端 page_bg）完全独立：
 *   - 云端背景 -> 别人看你主页时看到的门面，存服务器
 *   - 本地背景 -> 只有自己看得到的整个 App 底色，存手机本地
 *
 * 存储策略：
 *   - 图片文件：filesDir/wallpaper/<uid>.jpg
 *   - 路径与暗度：SharedPreferences，key 带 UID 实现「跟账号」
 *
 * 行为：
 *   - 账号 A 设了图 -> 退出换账号 B -> B 看到白底
 *   - 切回 A -> A 的图还在
 *   - 未设背景 -> 所有读取返回 null，界面保持纯白，与改动前一致
 */
object Wallpaper {

    private const val SP = "wallpaper_prefs"
    private const val KEY_PATH = "wp_path_"
    private const val KEY_DIM = "wp_dim_"

    /** 压缩后最大宽度 */
    private const val MAX_W = 1440

    /** 默认暗度（0..1） */
    const val DEFAULT_DIM = 0.25f
    /** 暗度上限 */
    const val MAX_DIM = 0.60f

    private fun sp(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(SP, Context.MODE_PRIVATE)

    private fun dir(ctx: Context): File =
        File(ctx.applicationContext.filesDir, "wallpaper").apply { if (!exists()) mkdirs() }

    /** 当前账号的背景图文件（不存在返回 null） */
    fun file(ctx: Context, uid: String): File? {
        if (uid.isBlank()) return null
        val p = sp(ctx).getString(KEY_PATH + uid, null) ?: return null
        val f = File(p)
        return if (f.exists() && f.length() > 0) f else null
    }

    /** 是否已设置背景 */
    fun has(ctx: Context, uid: String): Boolean = file(ctx, uid) != null

    /** 读取暗度 */
    fun dim(ctx: Context, uid: String): Float =
        sp(ctx).getFloat(KEY_DIM + uid, DEFAULT_DIM).coerceIn(0f, MAX_DIM)

    /** 保存暗度 */
    fun setDim(ctx: Context, uid: String, v: Float) {
        if (uid.isBlank()) return
        sp(ctx).edit().putFloat(KEY_DIM + uid, v.coerceIn(0f, MAX_DIM)).apply()
    }

    /**
     * 从相册 Uri 导入背景
     * @return true 表示成功
     */
    fun save(ctx: Context, uid: String, uri: Uri): Boolean {
        if (uid.isBlank()) return false
        return try {
            val bmp = decodeScaled(ctx, uri) ?: return false
            val target = File(dir(ctx), "$uid.jpg")
            // 先写临时文件再改名，避免写一半崩溃留下坏图
            val tmp = File(dir(ctx), "$uid.tmp")
            FileOutputStream(tmp).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            bmp.recycle()
            if (target.exists()) target.delete()
            val ok = tmp.renameTo(target)
            if (!ok) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            sp(ctx).edit().putString(KEY_PATH + uid, target.absolutePath).apply()
            target.exists() && target.length() > 0
        } catch (e: Throwable) {
            false
        }
    }

    /** 清除当前账号背景 */
    fun clear(ctx: Context, uid: String) {
        if (uid.isBlank()) return
        try {
            file(ctx, uid)?.delete()
            File(dir(ctx), "$uid.tmp").delete()
        } catch (_: Throwable) {
        }
        sp(ctx).edit().remove(KEY_PATH + uid).apply()
    }

    /**
     * 解码 + 按长边压缩到 MAX_W 以内 + 按 EXIF 摆正方向
     */
    private fun decodeScaled(ctx: Context, uri: Uri): Bitmap? {
        // 1. 先只读尺寸
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        val w = opts.outWidth
        val h = opts.outHeight
        if (w <= 0 || h <= 0) return null

        // 2. 算采样率
        var sample = 1
        val longSide = maxOf(w, h)
        while (longSide / sample > MAX_W * 2) sample *= 2

        // 3. 真正解码
        val real = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, real)
        } ?: return null

        // 4. 再精确缩到 MAX_W
        val lw = maxOf(bmp.width, bmp.height)
        if (lw > MAX_W) {
            val scale = MAX_W.toFloat() / lw
            val nw = (bmp.width * scale).toInt().coerceAtLeast(1)
            val nh = (bmp.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(bmp, nw, nh, true)
            if (scaled != bmp) bmp.recycle()
            bmp = scaled
        }

        // 5. EXIF 方向修正
        bmp = applyExif(ctx, uri, bmp)

        return bmp
    }

    private fun applyExif(ctx: Context, uri: Uri, src: Bitmap): Bitmap {
        return try {
            val orient = ctx.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val m = Matrix()
            when (orient) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                else -> return src
            }
            val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
            if (out != src) src.recycle()
            out
        } catch (_: Throwable) {
            src
        }
    }
}