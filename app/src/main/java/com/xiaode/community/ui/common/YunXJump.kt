package com.xiaode.community.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * YUNX_JUMP_V1 —— 云析 YunX 网盘快速下载 跳转工具
 *
 * 原作者：CYQawa  https://github.com/CYQawa/YunX
 * 协议：GNU AGPL-3.0
 *
 * 本文件不含 YunX 任何源码，仅做「检测安装 / 启动 / 引导下载」的跳转封装，
 * 小德社区本体仍为 MIT 协议，不受 AGPL 传染。
 *
 * 交互流程：
 *   点击「云析 YunX」
 *      ├── 已安装 → 直接启动 YunX
 *      └── 未安装 → 打开官网下载页
 */
object YunXJump {

    /** YunX 包名（来自 app/build.gradle.kts: applicationId） */
    const val PKG = "com.yunx.app"

    /** 官网仓库 */
    const val HOMEPAGE = "https://github.com/CYQawa/YunX"

    /** 最新版下载页（稳定入口，永远指向 latest） */
    const val DOWNLOAD_URL = "https://github.com/CYQawa/YunX/releases/latest"

    /**
     * 检测 YunX 是否已安装
     * 用 getLaunchIntentForPackage 判断，最可靠（比 queryIntentActivities 省权限）
     */
    fun isInstalled(ctx: Context): Boolean {
        return try {
            ctx.packageManager.getLaunchIntentForPackage(PKG) != null
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * 打开 YunX
     * @return true 表示成功启动
     */
    fun launch(ctx: Context): Boolean {
        return try {
            val it = ctx.packageManager.getLaunchIntentForPackage(PKG)
            if (it == null) {
                false
            } else {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(it)
                true
            }
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * 打开 YunX 官网下载页
     * 优先走浏览器，失败则用备用地址兜底
     */
    fun openHomepage(ctx: Context): Boolean {
        return try {
            val it = Intent(Intent.ACTION_VIEW, Uri.parse(DOWNLOAD_URL))
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(it)
            true
        } catch (e: Throwable) {
            try {
                val it = Intent(Intent.ACTION_VIEW, Uri.parse(HOMEPAGE))
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(it)
                true
            } catch (e2: Throwable) {
                Toast.makeText(ctx, "无法打开下载页，请手动访问\n$HOMEPAGE", Toast.LENGTH_LONG).show()
                false
            }
        }
    }

    /**
     * 一键智能跳转：装了就直接开，没装就去官网
     * @return "launched" / "download" / "failed"
     */
    fun smartOpen(ctx: Context): String {
        if (isInstalled(ctx)) {
            if (launch(ctx)) return "launched"
        }
        if (openHomepage(ctx)) return "download"
        return "failed"
    }

    /**
     * 复制网址到剪贴板
     * 用于「从确认跳转页进入」场景：自动带上原下载链接
     */
    fun copyUrl(ctx: Context, url: String) {
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                    as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("下载链接", url))
            Toast.makeText(ctx, "网址已复制，可在云析中粘贴解析", Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {
            Toast.makeText(ctx, "复制失败", Toast.LENGTH_SHORT).show()
        }
    }
}