package com.xiaode.community.ui.common

import coil.compose.SubcomposeAsyncImageContent
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.data.ApiClient

/**
 * ══════════════════════════════════════════════════════════════
 * QF_FRAME_AVATAR: 头像框 —— 1:1 移植清风社区 FrameLoader 机制
 * ══════════════════════════════════════════════════════════════
 *
 * 源码出处：清风社区 FrameLoader.java（915 行）
 *
 * 核心参数（逐字照抄）：
 *   HOLE_RATIO     = 0.543f   → 框中间圆洞占整个框的比例
 *   FRAME_SCALE    = 1.45f    → 框画布边长相对头像边长的倍数
 *   ANIMATE_MIN_PX = 150      → 小于此尺寸（px）不播动图，只解首帧
 *
 * ── 三条铁律（源码注释原话）──
 *   1) 头像框绝不能 circle() 裁剪 —— 裁了就只剩一个圈，花纹全没了
 *   2) 头像框绝不能设 background —— 有背景色会糊住头像
 *   3) 头像框不能走普通圆形头像加载器 —— 它会裁圆 + 只解静态首帧
 *
 * ── 为什么框要比头像大（源码原话）──
 *   让框的花纹露在头像外面一圈 —— 头像框本来就是「框」，本来就要比头像大。
 *   实现上不动 LayoutParams（改了就一定会溢出容器被裁），
 *   而是把绘制矩形放大并居中平移，靠父链 clipChildren=false 溢出显示。
 *
 * ── Compose 移植要点 ──
 *   · 外层容器给「框」的尺寸（avatar × 1.45），不裁剪
 *   · 头像按 size 居中
 *   · 框铺满 frameSize 并溢出绘制
 *   · 用 Box 而非 clip，天然不裁剪
 */

/** 框相对头像的放大倍数（源码 FRAME_SCALE） */
private const val FRAME_SCALE = 1.45f

/**
 * 清风社区式头像
 *
 * @param avatarUrl 头像地址（相对/绝对都行，内部会补全）
 * @param frameUrl  头像框地址（为空表示无框）
 * @param size      头像边长（不是框的边长！框会自动 × 1.45）
 * @param ringWidth 白边圆环宽度，0 表示不画
 * @param ringColor 圆环颜色
 * @param placeholderText 无头像时显示的占位字
 */
@Composable
fun QfFrameAvatar(
    avatarUrl: String?,
    frameUrl: String?,
    size: Dp = 56.dp,
    ringWidth: Dp = 2.dp,
    ringColor: Color = Color.White,
    placeholderText: String = "德",
    onClick: (() -> Unit)? = null,
) {
    val hasFrame = !frameUrl.isNullOrBlank()
    // 框的画布边长 = 头像 × 1.45（源码 frameBoxSize）
    val frameSize = size * FRAME_SCALE
    // 容器：有框时用框的尺寸，无框时用头像尺寸
    val boxSize = if (hasFrame) frameSize else size

    val src = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(boxSize)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = src,
                        indication = null,
                        onClick = onClick,
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        // ── 1. 白边圆环（在头像下层）──
        if (ringWidth > 0.dp) {
            Box(
                Modifier
                    .size(size + ringWidth * 2)
                    .clip(CircleShape)
                    .background(ringColor),
            )
        }

        // ── 2. 头像本体（严格 size，居中）──
        // DEFAULT_AVATAR_V341: 统一走默认头像图
        //   有 URL -> 尝试加载，失败自动回退默认图
        //   无 URL -> 直接默认图
        // 之前没头像时显示「首字母文字」，用户提供的 avatar_default.png 根本没被用上。
        if (!avatarUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(ApiClient.absUrl(avatarUrl))
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
                loading = {
                    Box(
                        Modifier
                            .size(size)
                            .clip(CircleShape)
                            .background(QfSpec.BRAND_LIGHT),
                    )
                },
                error = {
                    // 头像地址失效时的兜底
                    Image(
                        painter = painterResource(id = com.xiaode.community.R.drawable.avatar_default),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(size).clip(CircleShape),
                    )
                },
            )
        } else {
            Image(
                painter = painterResource(id = com.xiaode.community.R.drawable.avatar_default),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )
        }

        // ── 3. 头像框（盖在最上层，放大 1.45 倍绘制）──
        // 关键：不 clip、不设 background，超出部分自然溢出显示
        if (hasFrame) {
            AsyncImage(
                model = ApiClient.absUrl(frameUrl),
                contentDescription = "头像框",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(frameSize),
            )
        }
    }
}

/**
 * 便捷：算框的边长（给外部布局预留空间用）
 * 对应源码 FrameLoader.frameBoxSize()
 */
fun qfFrameBoxSize(avatarSize: Dp): Dp = avatarSize * FRAME_SCALE