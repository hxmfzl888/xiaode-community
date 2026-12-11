package com.xiaode.community.ui.common

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf

/**
 * GLOBAL_REFRESH_V2: 全局下拉刷新信号 + 真实加载状态
 *
 * REFRESH_FIX_V1 修复说明：
 *   原实现把 tick / inflight 暴露成普通 Int getter：
 *       val tick: Int get() = _tick.intValue
 *   这在 Composable 里直接读没问题，但一旦被拿去当
 *   `val x = GlobalRefresh.inflight` 这种「先求值再传给 LaunchedEffect」
 *   的写法使用时，就变成了不可观察的普通值 —— begin()/end() 变化不会
 *   触发重组，LaunchedEffect 永远不会重跑。
 *
 *   现改为同时暴露 Compose State：
 *       val tickState: State<Int>
 *       val inflightState: State<Int>
 *   需要响应变化的地方读 xxxState.value 即可获得真正的订阅。
 */
object GlobalRefresh {

    private val _tick = mutableIntStateOf(0)
    /** 每次下拉刷新 +1（Compose 可观察） */
    val tickState: State<Int> get() = _tick
    /** 兼容旧调用：本轮具体值（在组合期读同样会登记依赖） */
    val tick: Int get() = _tick.intValue

    /** 正在加载的 tab 数量（Compose 可观察） */
    private val _inflight = mutableIntStateOf(0)
    val inflightState: State<Int> get() = _inflight
    /** 兼容旧调用 */
    val inflight: Int get() = _inflight.intValue

    /** 是否有 tab 正在刷新 */
    val busyState: State<Boolean>
        get() = androidx.compose.runtime.derivedStateOf { _inflight.intValue > 0 }
    val busy: Boolean get() = _inflight.intValue > 0

    fun trigger() {
        _tick.intValue += 1
    }

    /** 某个 tab 开始加载 */
    fun begin() {
        _inflight.intValue += 1
    }

    /** 某个 tab 加载结束 */
    fun end() {
        if (_inflight.intValue > 0) _inflight.intValue -= 1
    }
}
