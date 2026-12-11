package com.xiaode.community.ui.common

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * ═══════════════ QF_DESIGN_V3 ═══════════════
 * 清风社区设计规范（全部从源码逐字提取，勿凭感觉改）
 *
 * 来源：colors.xml / item_app_row.xml / item_app_grid.xml / item_app.xml
 *      bg_app_icon.xml / bg_app_download.xml / bg_app_grid_btn.xml
 *      bg_recommend_card.xml / bg_tab_gradient.xml / activity_main.xml
 *      Anim.java / Ease.java
 */
object QfSpec {
    // ───── 颜色（colors.xml）─────
    val BRAND = Color(0xFF34C759)
    val BRAND_DARK = Color(0xFF229868)
    val BRAND_LIGHT = Color(0xFFE4F7EE)

    val PAGE_BG = Color(0xFFFFFFFF)
    val SURFACE = Color(0xFFFFFFFF)
    val DIVIDER = Color(0xFFECEFF2)
    val CHIP_BG = Color(0xFFF8F8F8)

    val TEXT_PRIMARY = Color(0xFF1B1F23)
    val TEXT_SECONDARY = Color(0xFF64707D)
    val TEXT_HINT = Color(0xFF9CA3AF)

    val NAV_UNSELECTED = Color(0xFF5F6368)

    val TAB_ORANGE = Color(0xFFF97316)

    val BTN_BG = Color(0xFFDCEBFF)
    val BTN_TEXT = Color(0xFF3A7BD5)

    val GRID_BTN_BG = Color(0xFFF0F0F0)
    val GRID_BTN_TEXT = Color(0xFF555555)

    val TITLE_BLACK = Color(0xFF111111)

    val LIKE_RED = Color(0xFFFF4D6D)
    val AUTHOR_RED = Color(0xFFD81E06)

    // ───── 尺寸（item_app_row.xml）─────
    const val ICON_ROW = 56
    const val ICON_ROW_RADIUS = 16
    const val ROW_PAD_V = 14
    const val ROW_PAD_H = 16
    const val ICON_TEXT_GAP = 10
    const val NAME_SP = 14f
    const val CHIP_SP = 10f
    const val CHIP_RADIUS = 6
    const val DESC_SP = 12f
    const val BTN_H = 30
    const val BTN_RADIUS = 15
    const val BTN_PAD_H = 16
    const val BTN_SP = 12f
    const val DIVIDER_INDENT = 82

    // ───── 尺寸（item_app_grid.xml）─────
    const val ICON_GRID = 44
    const val ICON_GRID_RADIUS = 20
    const val GRID_NAME_SP = 12f
    const val GRID_NAME_GAP = 6
    const val GRID_BTN_GAP = 5
    const val GRID_BTN_W = 50
    const val GRID_BTN_RADIUS = 12
    const val GRID_BTN_SP = 10f
    const val GRID_BTN_PAD_V = 3

    // ───── 尺寸（item_app.xml 推荐卡片）─────
    const val CARD_RADIUS = 13
    const val CARD_OUTER_V = 8
    const val CARD_OUTER_H = 12
    const val CARD_INNER_H = 14
    const val CARD_INNER_TOP = 10
    const val CARD_INNER_BOTTOM = 12
    const val SECTION_TITLE_SP = 18f
    const val SECTION_LETTER_SPACING = 0.02f

    // ───── 尺寸（activity_main.xml tab 条）─────
    const val BRAND_SP = 26f
    const val TOP_ICON = 52
    const val TOP_PAD_START = 16
    const val TOP_PAD_END = 10
    const val TOP_PAD_V = 6
    const val TAB_W = 72
    const val TAB_PAD_V = 12
    const val TAB_GAP = 6
    const val TAB_SEL_SP = 18f
    const val TAB_UNSEL_SP = 15f
    val TAB_UNSEL_COLOR = Color(0xFF666666)
    const val UNDERLINE_W = 72
    const val UNDERLINE_H = 14
    const val UNDERLINE_OFFSET = -4
}

/**
 * 清风社区 tab 选中渐变条
 * linear-gradient(to right, #F97316 0%, rgba(249,115,22,0) 100%)
 */
@Composable
fun QfTabUnderline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(QfSpec.UNDERLINE_W.dp, QfSpec.UNDERLINE_H.dp)
            .clip(RoundedCornerShape(topStart = 1.dp, topEnd = 1.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(QfSpec.TAB_ORANGE, Color(0x00F97316)),
                )
            )
    )
}

/**
 * 清风社区式 tab 文本：选中 18sp bold 黑，未选中 15sp normal 灰
 */
@Composable
fun QfTabText(text: String, selected: Boolean, modifier: Modifier = Modifier) {
    val size by animateFloatAsState(
        targetValue = if (selected) QfSpec.TAB_SEL_SP else QfSpec.TAB_UNSEL_SP,
        animationSpec = tween(200, easing = QfEase.STANDARD),
        label = "tabSize",
    )
    androidx.compose.material3.Text(
        text = text,
        modifier = modifier,
        fontSize = size.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = if (selected) QfSpec.TITLE_BLACK else QfSpec.TAB_UNSEL_COLOR,
        maxLines = 1,
    )
}

/**
 * 推荐卡片柔和阴影
 * 对齐 SoftShadowCard：模糊 14dp / 下移 3dp / 黑 12%
 * Compose shadow() 无法下移，用大小双层近似。
 */
fun Modifier.qfSoftShadow(cornerRadius: Int = QfSpec.CARD_RADIUS): Modifier {
    val shape = RoundedCornerShape(cornerRadius.dp)
    return this
        .shadow(6.dp, shape, ambientColor = Color(0x1F000000), spotColor = Color(0x1F000000))
        .shadow(2.dp, shape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
}