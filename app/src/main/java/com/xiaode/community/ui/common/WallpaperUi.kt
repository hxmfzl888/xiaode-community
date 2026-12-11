package com.xiaode.community.ui.common

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.xiaode.community.data.Wallpaper

/**
 * WALLPAPER_UI_V2: 全局背景容器 + 卡片底色扩展
 *
 * 性能要点（重要）：
 *   wpCardBg() 全项目被调用 70+ 次，每次重组都会执行。
 *   如果每次都解析 currentUserJson（Gson），滚动列表会明显掉帧。
 *   所以做两层缓存：
 *     1. JSON 字符串 -> UID，只在 JSON 变化时重算
 *     2. UID -> 是否设了背景，只在 version 变化时重算
 */

/** 背景状态版本号，设置/清除/调暗度时 +1，触发重组 */
object WallpaperState {
    var version by mutableStateOf(0)
        private set

    fun bump() { version += 1 }
}

// ===== 缓存 =====
private var uidJsonCache: String? = null
private var uidValueCache: String = ""

private var hasUidCache: String = ""
private var hasVerCache: Int = -1
private var hasValueCache: Boolean = false

private var cachedBitmap: ImageBitmap? = null
private var cachedPath: String? = null

/** 当前登录用户 UID（带缓存，不重复解析 JSON） */
fun currentUid(): String {
    val json = try {
        com.xiaode.community.XiaodeApp.store.currentUserJson.orEmpty()
    } catch (_: Throwable) {
        ""
    }
    if (json == uidJsonCache) return uidValueCache
    uidJsonCache = json
    uidValueCache = try {
        if (json.isBlank()) ""
        else {
            val u = com.google.gson.Gson()
                .fromJson(json, com.xiaode.community.data.UserOut::class.java)
            when {
                u == null -> ""
                u.uid.isNotBlank() -> u.uid
                u.id > 0 -> u.id.toString()
                else -> ""
            }
        }
    } catch (_: Throwable) {
        ""
    }
    return uidValueCache
}

/** 是否设了背景（带缓存） */
private fun hasWallpaperCached(ctx: android.content.Context, uid: String): Boolean {
    val ver = WallpaperState.version
    if (uid == hasUidCache && ver == hasVerCache) return hasValueCache
    val v = Wallpaper.has(ctx, uid)
    hasUidCache = uid
    hasVerCache = ver
    hasValueCache = v
    return v
}

/**
 * 全局背景容器：把背景图铺在最底层。
 */
@Composable
fun WallpaperRoot(uid: String, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val ver = WallpaperState.version

    var bg by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uid, ver) {
        val f = Wallpaper.file(ctx, uid)
        if (f == null) {
            bg = null
            cachedBitmap = null
            cachedPath = null
            return@LaunchedEffect
        }
        val path = f.absolutePath
        if (cachedPath == path && cachedBitmap != null) {
            bg = cachedBitmap
            return@LaunchedEffect
        }
        val bmp = runCatching {
            BitmapFactory.decodeFile(path)?.asImageBitmap()
        }.getOrNull()
        cachedBitmap = bmp
        cachedPath = path
        bg = bmp
    }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        val img = bg
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            val dim = remember(uid, ver) { Wallpaper.dim(ctx, uid) }
            if (dim > 0.001f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
            }
        }
        content()
    }
}

/**
 * 卡片 / 页面底色。
 * - 未设背景：纯白（与改动前完全一致）
 * - 已设背景：92% 白色，磨砂，能隐约透出背景
 */
@Composable
fun wpCardBg(): Color {
    val ctx = LocalContext.current
    val uid = currentUid()
    return if (hasWallpaperCached(ctx, uid)) Color.White.copy(alpha = 0.92f) else Color.White
}

/**
 * 顶栏 / 底栏底色。
 * - 未设背景：纯白
 * - 已设背景：88% 白色，比卡片更透一点
 */
@Composable
fun wpBarBg(): Color {
    val ctx = LocalContext.current
    val uid = currentUid()
    return if (hasWallpaperCached(ctx, uid)) Color.White.copy(alpha = 0.88f) else Color.White
}