package com.xiaode.community.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * QF_COMPONENTS_V3: 清风社区组件 1:1 复刻
 *
 * 每个组件都严格对应一份 XML，参数见 QfSpec。
 * 组件不持有任何业务数据，只负责「长得像清风社区」。
 */

// ══════════════════ 顶栏（activity_main.xml headerBar）══════════════════
/**
 * 清风社区首页顶部栏：品牌大字 + 右侧图标
 * 品牌 26sp bold #111111，图标 52dp
 * padding: start 16 / end 10 / 上下 6
 */
@Composable
fun QfTopBar(
    brand: String,
    modifier: Modifier = Modifier,
    onSearchClick: (() -> Unit)? = null,
    onExtraClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(QfSpec.SURFACE)
            .padding(
                start = QfSpec.TOP_PAD_START.dp,
                end = QfSpec.TOP_PAD_END.dp,
                top = QfSpec.TOP_PAD_V.dp,
                bottom = QfSpec.TOP_PAD_V.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = brand,
            modifier = Modifier.weight(1f),
            fontSize = QfSpec.BRAND_SP.sp,
            fontWeight = FontWeight.Bold,
            color = QfSpec.TITLE_BLACK,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onExtraClick != null) {
            QfIconButton(onExtraClick) { QfSearchGlyph(false) }
        }
        if (onSearchClick != null) {
            QfIconButton(onSearchClick) { QfSearchGlyph(true) }
        }
    }
}

@Composable
private fun QfIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressMod = qfPressModifier(src)
    Box(
        Modifier
            .size(QfSpec.TOP_ICON.dp)
            .then(pressMod)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** 内置矢量放大镜（避免依赖 drawable 资源） */
@Composable
private fun QfSearchGlyph(stroke: Boolean) {
    androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
        val c = if (stroke) QfSpec.TEXT_PRIMARY else QfSpec.TEXT_PRIMARY
        val r = size.minDimension * 0.30f
        val cx = size.width * 0.44f
        val cy = size.height * 0.44f
        drawCircle(
            color = c, radius = r, center = androidx.compose.ui.geometry.Offset(cx, cy),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * 0.09f),
        )
        val sx = cx + r * 0.72f
        val sy = cy + r * 0.72f
        drawLine(
            color = c,
            start = androidx.compose.ui.geometry.Offset(sx, sy),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.94f, size.height * 0.94f),
            strokeWidth = size.minDimension * 0.09f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

// ══════════════════ Tab 条（activity_main.xml feedTabRow）══════════════════
/**
 * 清风社区横滑 tab 条
 * 每格 72dp 宽，选中 18sp bold 黑 + 底部橙色渐变条，未选中 15sp 灰
 */
@Composable
fun QfTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        tabs.forEachIndexed { i, t ->
            val sel = i == selectedIndex
            val src = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .width(QfSpec.TAB_W.dp)
                    .padding(start = if (i == 0) 0.dp else QfSpec.TAB_GAP.dp)
                    .clickable(interactionSource = src, indication = null) { onSelect(i) },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    Modifier.padding(vertical = QfSpec.TAB_PAD_V.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    QfTabText(t, sel)
                    Spacer(Modifier.height(2.dp))
                    // QF_PEN_UNDERLINE: 换成清社的「画笔感」下划线
                    //   7dp 粗 / 倾斜 12% / 方头 / 橙色渐变 / 由左往右画出来
                    Box(Modifier.height(QfSpec.UNDERLINE_H.dp)) {
                        if (sel) {
                            QfPenUnderlineAnimated(
                                play = true,
                                width = QfSpec.UNDERLINE_W.dp,
                                height = QfSpec.UNDERLINE_H.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ══════════════════ 应用行（item_app_row.xml）══════════════════
/**
 * 清风社区应用列表行
 *
 * 图标 56dp 圆角 16dp → 名称 14sp bold + 分类 chip 10sp
 * → 简介 12sp hint → 下载按钮 30dp 高 / 圆角 15dp / 淡蓝底深蓝字
 * 底部 1px #0F000000 分割线，左缩进 82dp
 */
@Composable
fun QfAppRow(
    name: String,
    desc: String,
    iconUrl: String?,
    category: String?,
    meta: String? = null,
    onDownload: () -> Unit,
    onClick: () -> Unit,
    iconPlaceholder: @Composable () -> Unit = {},
) {
    val src = remember { MutableInteractionSource() }
    val pressMod = qfPressModifier(src)

    Column(Modifier.fillMaxWidth().background(QfSpec.PAGE_BG)) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(pressMod)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .padding(horizontal = QfSpec.ROW_PAD_H.dp, vertical = QfSpec.ROW_PAD_V.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 图标 56dp / 圆角 16dp
            Box(
                Modifier
                    .size(QfSpec.ICON_ROW.dp)
                    .clip(RoundedCornerShape(QfSpec.ICON_ROW_RADIUS.dp))
                    .background(QfSpec.BRAND_LIGHT),
                contentAlignment = Alignment.Center,
            ) {
                if (!iconUrl.isNullOrBlank()) {
                    coil.compose.AsyncImage(
                        model = iconUrl,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    iconPlaceholder()
                    Text(
                        name.take(1),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = QfSpec.BRAND,
                    )
                }
            }
            Spacer(Modifier.width(QfSpec.ICON_TEXT_GAP.dp))

            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name,
                        fontSize = QfSpec.NAME_SP.sp,
                        fontWeight = FontWeight.Bold,
                        color = QfSpec.TEXT_PRIMARY,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!category.isNullOrBlank()) {
                        Spacer(Modifier.width(6.dp))
                        QfCategoryChip(category)
                    }
                }
                if (desc.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        desc,
                        fontSize = QfSpec.DESC_SP.sp,
                        color = QfSpec.TEXT_HINT,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!meta.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        meta,
                        fontSize = 11.sp,
                        color = QfSpec.TEXT_HINT,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.width(10.dp))
            // 下载按钮 30dp / 圆角 15dp
            val btnSrc = remember { MutableInteractionSource() }
            val btnPress = qfPressModifier(btnSrc)
            Box(
                Modifier
                    .height(QfSpec.BTN_H.dp)
                    .then(btnPress)
                    .clip(RoundedCornerShape(QfSpec.BTN_RADIUS.dp))
                    .background(QfSpec.BTN_BG)
                    .clickable(interactionSource = btnSrc, indication = null, onClick = onDownload)
                    .padding(horizontal = QfSpec.BTN_PAD_H.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "下载",
                    fontSize = QfSpec.BTN_SP.sp,
                    fontWeight = FontWeight.Bold,
                    color = QfSpec.BTN_TEXT,
                )
            }
        }
        // 分割线：1px #0F000000，左缩进 82dp
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = QfSpec.DIVIDER_INDENT.dp, end = QfSpec.ROW_PAD_H.dp)
                .height(1.dp)
                .background(Color(0x0F000000)),
        )
    }
}

/** 分类 chip：10sp bold 白字 + 彩色圆角盒 6dp */
@Composable
fun QfCategoryChip(text: String, color: Color = Color(0xFF7A8794)) {
    Box(
        Modifier
            .clip(RoundedCornerShape(QfSpec.CHIP_RADIUS.dp))
            .background(color)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            text,
            fontSize = QfSpec.CHIP_SP.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
        )
    }
}

// ══════════════════ 应用格（item_app_grid.xml）══════════════════
/**
 * 清风社区横向滑动网格单格
 * 图标 44dp 圆角 20dp → 名称 12sp bold 居中 → 下载按钮 50dp 宽 / 圆角 12dp / 灰底灰字
 */
@Composable
fun QfAppGridCell(
    name: String,
    iconUrl: String?,
    onDownload: () -> Unit,
    onClick: () -> Unit,
    cellWidth: androidx.compose.ui.unit.Dp = 60.dp,
) {
    val src = remember { MutableInteractionSource() }
    val pressMod = qfPressModifier(src)
    Column(
        Modifier
            .width(cellWidth)
            .then(pressMod)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(QfSpec.ICON_GRID.dp)
                .clip(RoundedCornerShape(QfSpec.ICON_GRID_RADIUS.dp))
                .background(QfSpec.BRAND)
                .padding(0.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!iconUrl.isNullOrBlank()) {
                coil.compose.AsyncImage(
                    model = iconUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    name.take(1),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
        Spacer(Modifier.height(QfSpec.GRID_NAME_GAP.dp))
        Text(
            name,
            modifier = Modifier.fillMaxWidth(),
            fontSize = QfSpec.GRID_NAME_SP.sp,
            fontWeight = FontWeight.Bold,
            color = QfSpec.TEXT_PRIMARY,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(QfSpec.GRID_BTN_GAP.dp))
        val btnSrc = remember { MutableInteractionSource() }
        val btnPress = qfPressModifier(btnSrc)
        Box(
            Modifier
                .width(QfSpec.GRID_BTN_W.dp)
                .then(btnPress)
                .clip(RoundedCornerShape(QfSpec.GRID_BTN_RADIUS.dp))
                .background(QfSpec.GRID_BTN_BG)
                .clickable(interactionSource = btnSrc, indication = null, onClick = onDownload)
                .padding(vertical = QfSpec.GRID_BTN_PAD_V.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "下载",
                fontSize = QfSpec.GRID_BTN_SP.sp,
                fontWeight = FontWeight.Bold,
                color = QfSpec.GRID_BTN_TEXT,
            )
        }
    }
}

// ══════════════════ 推荐卡片（item_app.xml）══════════════════
/**
 * 清风社区「推荐」区块：白底圆角 13dp 卡片 + 柔和阴影
 * 标题 18sp bold + HOT 标签 → 横向滑动应用网格
 * 卡片外 padding 上下 8dp 左右 12dp（给阴影落脚）
 */
@Composable
fun QfRecommendCard(
    title: String,
    showHot: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(
                horizontal = QfSpec.CARD_OUTER_H.dp,
                vertical = QfSpec.CARD_OUTER_V.dp,
            ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .qfSoftShadow()
                .clip(RoundedCornerShape(QfSpec.CARD_RADIUS.dp))
                .background(QfSpec.SURFACE)
                .padding(
                    start = QfSpec.CARD_INNER_H.dp,
                    end = QfSpec.CARD_INNER_H.dp,
                    top = QfSpec.CARD_INNER_TOP.dp,
                    bottom = QfSpec.CARD_INNER_BOTTOM.dp,
                ),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    fontSize = QfSpec.SECTION_TITLE_SP.sp,
                    fontWeight = FontWeight.Bold,
                    color = QfSpec.TITLE_BLACK,
                    letterSpacing = QfSpec.SECTION_LETTER_SPACING.sp,
                )
                if (showHot) {
                    Spacer(Modifier.width(5.dp))
                    QfHotTag()
                }
            }
            content()
        }
    }
}

/** HOT 标签：红橙渐变小胶囊 */
@Composable
fun QfHotTag() {
    Box(
        Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(
                androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(Color(0xFFFF4D4D), Color(0xFFFF7A00))
                )
            )
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            "HOT",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 0.5.sp,
        )
    }
}

// ══════════════════ 骨架屏（view_skeleton_feed.xml 风格）══════════════════
/**
 * 列表加载骨架：灰条呼吸动画，对齐清风社区 skeleton
 */
@Composable
fun QfSkeletonRow(index: Int) {
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (index % 2 == 0) 0.45f else 0.8f,
        animationSpec = androidx.compose.animation.core.tween(
            700,
            easing = QfEase.SOFT,
        ),
        label = "sk",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = QfSpec.ROW_PAD_H.dp, vertical = QfSpec.ROW_PAD_V.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(QfSpec.ICON_ROW.dp)
                .clip(RoundedCornerShape(QfSpec.ICON_ROW_RADIUS.dp))
                .background(Color(0xFFF0F2F5).copy(alpha = alpha)),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Box(
                Modifier
                    .fillMaxWidth(0.45f)
                    .height(13.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFF0F2F5).copy(alpha = alpha)),
            )
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth(0.75f)
                    .height(11.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFF5F6F8).copy(alpha = alpha)),
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .width(58.dp)
                .height(QfSpec.BTN_H.dp)
                .clip(RoundedCornerShape(QfSpec.BTN_RADIUS.dp))
                .background(Color(0xFFF0F2F5).copy(alpha = alpha)),
        )
    }
}