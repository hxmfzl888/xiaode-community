package com.xiaode.community.ui.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * ══════════════════════════════════════════════════════════════
 * QF_FONT: 清风社区字体系统 —— 1:1 移植 FontHelper.java
 * ══════════════════════════════════════════════════════════════
 *
 * 源码出处：清风社区 FontHelper.java
 *
 * 三个字体（resources 来自清社 assets/fonts）：
 *   simhei.ttf      → 黑体，帖子正文/发帖页/详情页/首页卡片（主力）
 *   Ex_GameFont.ttf → 游戏体，「应用」页专用
 *   tuijian.ttf     → 推荐体，首页「推荐」区块标题专用
 *
 * ── 源码的使用规则（逐条照搬）──
 *   · 帖子卡片所有文字统一套黑体
 *   · 【例外1】用户名：不用自定义字体，系统默认粗体
 *   · 【例外2】「x 分钟前」：系统默认字体（非粗体）+ 浅灰 #B0B7BF
 *
 * ── 为什么用 Compose 资源而非 assets ──
 *   Compose 的 Font() 需要 R.font 资源。assets 里的 ttf 需要用
 *   AndroidFont + AssetFont 读取。这里用后者，直接指向 assets/fonts/，
 *   与清社的文件结构保持一致，方便以后替换字体。
 */
object QfFont {

    /** 黑体：帖子正文主力字体 */
    private var hei: FontFamily? = null
    /** 游戏体：应用页 */
    private var game: FontFamily? = null
    /** 推荐体：「推荐」区块标题 */
    private var tuijian: FontFamily? = null

    /**
     * 从 assets 加载字体
     *
     * 清社路径：assets/fonts/simhei.ttf
     * 我们同样放：app/src/main/assets/fonts/simhei.ttf
     */
    private fun loadFromAsset(ctx: Context, path: String): FontFamily? {
        return try {
            val tf = android.graphics.Typeface.createFromAsset(ctx.assets, path)
            FontFamily(tf)
        } catch (e: Exception) {
            // 字体缺失/损坏 → 返回 null，调用方保持系统默认（清社同样做法）
            null
        }
    }

    /** 黑体（帖子正文、卡片、详情页） */
    fun hei(ctx: Context): FontFamily? {
        if (hei == null) hei = loadFromAsset(ctx, "fonts/simhei.ttf")
        return hei
    }

    /** 游戏体（应用页） */
    fun game(ctx: Context): FontFamily? {
        if (game == null) game = loadFromAsset(ctx, "fonts/Ex_GameFont.ttf")
        return game
    }

    /** 推荐体（「推荐」区块标题） */
    fun tuijian(ctx: Context): FontFamily? {
        if (tuijian == null) tuijian = loadFromAsset(ctx, "fonts/tuijian.ttf")
        return tuijian
    }
}

/**
 * 便捷：拿黑体（Composable 内用）
 *
 * 用法：
 * ```
 * val hei = qfHeiFont()
 * Text("正文", fontFamily = hei)
 * ```
 */
@Composable
fun qfHeiFont(): FontFamily? {
    val ctx = LocalContext.current
    return remember(ctx) { QfFont.hei(ctx) }
}

/** 便捷：游戏体 */
@Composable
fun qfGameFont(): FontFamily? {
    val ctx = LocalContext.current
    return remember(ctx) { QfFont.game(ctx) }
}

/** 便捷：推荐体 */
@Composable
fun qfTuijianFont(): FontFamily? {
    val ctx = LocalContext.current
    return remember(ctx) { QfFont.tuijian(ctx) }
}

/**
 * ══════════════════════════════════════════════════════════════
 * QF_EMPHASIS: 帖子文字的「强调规则」
 * ══════════════════════════════════════════════════════════════
 *
 * 清社的做法（PostAdapter 末尾）：
 *   1. 整卡先统一套黑体
 *   2. 用户名单独覆盖成「系统默认粗体」
 *   3. 时间单独覆盖成「系统默认非粗体」+ 浅灰
 *
 * 这样用户名在黑体背景里显得更「扎实」，时间则退到背景里。
 */

/** 时间文字颜色（源码 COLOR_META_LIGHT_GRAY = 0xFFB0B7BF） */
val QF_META_LIGHT_GRAY = androidx.compose.ui.graphics.Color(0xFFB0B7BF)

/** 点赞数颜色（源码 LikeIcon.COLOR_OFF = 0xFF64707D，不随点赞变红） */
val QF_LIKE_COUNT = androidx.compose.ui.graphics.Color(0xFF64707D)

/** 已赞红（源码 LikeIcon.COLOR_ON） */
val QF_LIKE_ON = androidx.compose.ui.graphics.Color(0xFFE53935)