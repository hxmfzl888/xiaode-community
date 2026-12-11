package com.xiaode.community.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * GLOBAL_DRAWER_V1: 全局侧边栏开关
 *
 * 三条杠在 SquareTab 顶栏，抽屉要覆盖整屏（含底部导航），
 * 只能在 XiaodeRoot 这一层渲染，用单例状态桥接。
 */
object GlobalDrawer {
    private var _open by mutableStateOf(false)

    /** 读它会自动参与重组 */
    val open: Boolean
        get() = _open

    fun show() {
        _open = true
    }

    fun hide() {
        _open = false
    }
}