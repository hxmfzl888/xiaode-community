package com.xiaode.community.ui.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * EDGE_SWIPE_DRAWER_V1: 左边缘右滑打开侧边栏
 *
 * 用户需求：「正常来说不是要点三条杠才能进侧边栏吗？加一个左滑也能进入」
 *
 * 为什么做成 Modifier 而不是独立的 Box：
 *   如果放一个 28dp 宽的 Box 盖在左边，只有正好按在那 28dp 里才生效，
 *   手指稍微往里一点就完全没反应。改成在根容器上挂手势，
 *   从边缘按下才开始认，更接近系统级抽屉的手感。
 *
 * 行为：
 *   - 按下点必须在屏幕左侧 [edgeDp] 内，否则完全不干预（不消费任何事件）
 *   - 右滑超过 [thresholdDp] 且横向位移 > 纵向位移 -> 打开侧边栏
 *   - 判定成功后 consume 事件，防止页面同时横移
 *   - 判定失败（滑太短/太斜）不 consume，页面照常滚动
 */
fun Modifier.edgeSwipeToOpenDrawer(
    enabled: Boolean = true,
    edgeDp: Int = 28,
    thresholdDp: Int = 56,
): Modifier = composed {
    if (!enabled) return@composed this

    val density = LocalDensity.current
    val edgePx = with(density) { edgeDp.dp.toPx() }
    val thresholdPx = with(density) { thresholdDp.dp.toPx() }

    this.pointerInput(enabled, edgePx, thresholdPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)

            // 不是从边缘起手 -> 完全不干预，交给页面
            if (down.position.x > edgePx) return@awaitEachGesture

            var totalX = 0f
            var totalY = 0f
            var decided = false
            var verticalGiveUp = false
            var openTriggered = false

            drag(down.id) { change ->
                if (openTriggered) {
                    change.consume()
                    return@drag
                }
                if (verticalGiveUp) {
                    // 判定为纵向滚动，什么都不做
                    return@drag
                }

                totalX += change.positionChange().x
                totalY += change.positionChange().y

                if (!decided) {
                    // 位移太小，方向未定
                    if (abs(totalX) < 12f && abs(totalY) < 12f) return@drag
                    // 纵向为主 -> 放弃这次手势，让页面滚动
                    if (abs(totalY) > abs(totalX)) {
                        verticalGiveUp = true
                        return@drag
                    }
                    decided = true
                }

                // 横向手势，消费防止页面横移
                change.consume()

                if (totalX > thresholdPx && totalX > abs(totalY)) {
                    openTriggered = true
                    GlobalDrawer.show()
                }
            }
        }
    }
}

/** 空实现，保留给可能的旧调用点 */
@Composable
fun EdgeSwipeToOpenDrawer(enabled: Boolean = true) {
}