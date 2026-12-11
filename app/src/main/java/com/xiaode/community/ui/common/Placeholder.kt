package com.xiaode.community.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * PLACEHOLDER_V1: 无封面时的矢量占位图
 *
 * 背景：
 *   原来应用/资源/工具/频道没上传封面时，各处都渲染「名字首字」，
 *   一个孤零零的字压在浅色方块里，观感很差。
 *
 * 为什么不下载网络图片：
 *   1. 图库素材有授权条款，商用需署名或付费
 *   2. 网络图要联网加载，断网时又变空白，问题没解决
 *   3. 会额外增大 APK 体积
 * 所以改用「代码画矢量图」：零体积、永远不失败、无版权风险。
 *
 * 设计：
 *   每个类别一套图标 + 渐变底色，视觉上能区分业务类型，
 *   比「一个字」信息量更高，也不会让人误以为是加载失败。
 */
enum class PhKind {
    APP,        // 应用
    RESOURCE,   // 资源
    TOOL,       // 工具
    CHANNEL,    // 频道
    CATEGORY,   // 分类
}

@Composable
fun KindPlaceholder(
    kind: PhKind,
    size: Dp,
    corner: Dp = size * 0.28f,
    modifier: Modifier = Modifier,
) {
    val icon: ImageVector = when (kind) {
        PhKind.APP -> Icons.Filled.Apps
        PhKind.RESOURCE -> Icons.Filled.FolderOpen
        PhKind.TOOL -> Icons.Filled.Build
        PhKind.CHANNEL -> Icons.Filled.Tag
        PhKind.CATEGORY -> Icons.Filled.Tag
    }

    // 每类一套配色：柔和双色渐变 + 同色系深一点的图标
    val (c1, c2, ic) = when (kind) {
        PhKind.APP -> Triple(Color(0xFFE8E4FD), Color(0xFFF3EFFF), Color(0xFF3CC9A4))
        PhKind.RESOURCE -> Triple(Color(0xFFE1F0FE), Color(0xFFEFF7FF), Color(0xFF4A90D9))
        PhKind.TOOL -> Triple(Color(0xFFFFF0E2), Color(0xFFFFF7EE), Color(0xFFE08840))
        PhKind.CHANNEL -> Triple(Color(0xFFE2F6EC), Color(0xFFF0FBF5), Color(0xFF35A06A))
        PhKind.CATEGORY -> Triple(Color(0xFFEDEFF2), Color(0xFFF6F8FA), Color(0xFF8A939D))
    }

    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(c1, c2))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, null,
            tint = ic.copy(alpha = 0.85f),
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

/**
 * 简易占位：只有图标，圆角与底色由外层负责。
 * 用于已经有 Box 包裹（自带渐变底色）的场景，此时图标应传 White 之类的高对比色。
 */
@Composable
fun KindPlaceholderFill(
    kind: PhKind,
    iconRatio: Float = 0.46f,
    tintOverride: Color? = null,
) {
    val icon: ImageVector = when (kind) {
        PhKind.APP -> Icons.Filled.Apps
        PhKind.RESOURCE -> Icons.Filled.FolderOpen
        PhKind.TOOL -> Icons.Filled.Build
        PhKind.CHANNEL -> Icons.Filled.Tag
        PhKind.CATEGORY -> Icons.Filled.Tag
    }
    val defaultTint = when (kind) {
        PhKind.APP -> Color(0xFF3CC9A4)
        PhKind.RESOURCE -> Color(0xFF4A90D9)
        PhKind.TOOL -> Color(0xFFE08840)
        PhKind.CHANNEL -> Color(0xFF35A06A)
        PhKind.CATEGORY -> Color(0xFF8A939D)
    }
    Icon(
        icon, null,
        tint = tintOverride ?: defaultTint.copy(alpha = 0.85f),
        modifier = Modifier.fillMaxSize(iconRatio),
    )
}