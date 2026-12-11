package com.xiaode.community.data

import androidx.navigation.NavController

/**
 * CODE_FILE_V1: 全局导航引用
 *
 * 给「不在 NavController 作用域内」的深层 Composable（如评论区富文本）
 * 一个安全的跳转入口。由 XiaodeRoot 在 NavHost 建立后赋值。
 */
object GlobalNav {
    @Volatile
    var nav: NavController? = null
}
