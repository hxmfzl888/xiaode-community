package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.scale
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * ══════════════════════════════════════════════════════════════
 * QF_CAT_PICKER: 分区选择器 —— 1:1 移植清风社区 CatPickerMenu
 * ══════════════════════════════════════════════════════════════
 *
 * 源码出处：
 *   · activity_publish_app.xml  分区选择器整行
 *   · CatPickerMenu.java        自绘下拉菜单
 *   · PublishAppActivity.java   catChipBg() 分区配色
 *
 * ── 四个分区 + 配色（逐字照抄 catChipBg）──
 *   游戏辅助 / 游戏  → #FF7A59（橙红）
 *   硬核编程 / 编程  → #5B6BF0（靛蓝）
 *   实用工具 / 工具  → #2FB57C（品牌绿）
 *   综合            → #7A8794（灰蓝）
 *
 * ── 选择器整行 ──
 *   高 46dp / 白底 / 圆角 12dp / 1dp 边框 #E3E7EC / 左右 padding 14dp
 *
 * ── 当前分区胶囊 ──
 *   高 26dp / 圆角 6dp / 白字 12sp / 左右 padding 12dp
 */

/** 可选分区（源码 CATEGORIES，顺序即展示顺序） */
val QF_CATEGORIES = listOf("游戏辅助", "硬核编程", "实用工具", "综合")

/**
 * 分区 → 颜色（源码 catChipBg 的 contains 匹配规则）
 */
fun qfCategoryColor(category: String?): Color {
    if (category.isNullOrBlank()) return Color(0xFF7A8794)
    return when {
        category.contains("游戏") -> Color(0xFFFF7A59)
        category.contains("编程") || category.contains("硬核") -> Color(0xFF5B6BF0)
        category.contains("工具") || category.contains("实用") -> Color(0xFF34C759)
        category.contains("综合") -> Color(0xFF7A8794)
        else -> Color(0xFF7A8794)
    }
}

/**
 * 分区选择器
 */
@Composable
fun QfCategoryPicker(
    selected: String,
    onSelect: (String) -> Unit,
    options: List<String> = QF_CATEGORIES,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val src = remember { MutableInteractionSource() }

    // 箭头旋转（源码 Anim.rotateArrow）
    val arrowAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(380),   // 源码 rotateArrow: setDuration(380L)
        label = "arrow",
    )

    Box(modifier) {
        // 选择器整行
        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(wpCardBg())
                .border(1.dp, Color(0xFFE3E7EC), RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = src,
                    indication = null,
                ) { expanded = !expanded }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 当前分区胶囊（叠化切换，源码 applyCategoryChip）
            // CRASH_FIX_V2: AnimatedContent 包内容在某些布局里会触发 SlotTable 越界，
            // 换 Crossfade（纯透明度过渡，效果一致但更稳）
            androidx.compose.animation.Crossfade(
                targetState = selected,
                animationSpec = tween(120),
                label = "chip",
            ) { cat ->
                // 源码 applyCategoryChip 末尾调 Anim.playNavBounce：
                // SCALE_X/Y 1 → 1.28 → 1，420ms，Overshoot 插值
                val bounce = remember { Animatable(1f) }
                LaunchedEffect(cat) {
                    bounce.snapTo(1f)
                    bounce.animateTo(
                        targetValue = 1f,
                        animationSpec = keyframes {
                            durationMillis = 420
                            1f at 0
                            1.28f at 168   // 40% 处到顶（420 × 0.4）
                            1f at 420
                        },
                    )
                }
                Box(
                    Modifier
                        .scale(bounce.value)
                        .height(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(qfCategoryColor(cat))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        cat,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                "▾",
                fontSize = 16.sp,
                color = Color(0xFF9AA4AF),
                modifier = Modifier.rotate(arrowAngle),
            )
        }

        // 下拉面板
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 200.dp)
                .background(wpCardBg()),
        ) {
            Column(Modifier.padding(vertical = 6.dp)) {
                options.forEach { cat ->
                    QfCategoryMenuItem(
                        name = cat,
                        color = qfCategoryColor(cat),
                        selected = cat == selected,
                    ) {
                        onSelect(cat)
                        expanded = false
                    }
                }
            }
        }
    }
}

/**
 * 下拉菜单单项（源码 item_cat_menu）
 */
@Composable
private fun QfCategoryMenuItem(
    name: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = src,
                indication = null,
                onClick = onClick,
            )
            .background(if (selected) color.copy(alpha = 0.08f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            name,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) color else Color(0xFF333333),
        )
        Spacer(Modifier.weight(1f))
        if (selected) {
            Text(
                "✓",
                fontSize = 14.sp,
                color = color,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * 分区标签胶囊（展示用，如应用列表里名称旁）
 */
@Composable
fun QfCategoryTag(
    category: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(qfCategoryColor(category))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            category,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
        )
    }
}