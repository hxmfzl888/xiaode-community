package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaode.community.data.PollOut

/**
 * POLL_UI_V2: 投票卡片（极简风，对齐应用页/资源页）
 *
 * 设计要点：
 *  - 无卡片阴影，纯白底 + 1px 淡分割线（与应用页统一）
 *  - 未投票：单选圈，选中时圈放大 + 底色渐变为浅紫
 *  - 已投票：进度条宽度动画 + 百分比数字动画
 *  - 已截止：整体降透明度，标签变灰
 *
 * 三种状态自动切换：
 *  - 未投票（canVote=true, myOptionId=null）
 *  - 已投票（myOptionId != null）
 *  - 已截止（ended=true）
 */

private val PollPurple = Color(0xFF7C5CFC)
private val PollPurpleDeep = Color(0xFF6A46F5)
private val PollPurpleLight = Color(0xFFF3F0FF)
private val PollGrayBg = Color(0xFFF7F8FA)
private val PollDivider = Color(0x0F000000)
private val PollTextMain = Color(0xFF1C1E23)
private val PollTextSub = Color(0xFF8A90A0)

@Composable
fun PollCard(
    poll: PollOut,
    onVote: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showResult = poll.myOptionId != null || poll.ended
    var selected by remember(poll.id) { mutableStateOf<Int>(poll.myOptionId ?: -1) }
    var submitting by remember(poll.id) { mutableStateOf(false) }

    Column(modifier.fillMaxWidth().background(wpCardBg()).padding(18.dp, 16.dp, 18.dp, 16.dp)) {

        // ═══ 顶部：问题 + 状态标签 ═══
        Row(verticalAlignment = Alignment.Top) {
            Text(
                poll.question,
                fontSize = 15.5.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                color = PollTextMain,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            val tag = when {
                poll.ended -> "已结束"
                poll.myOptionId != null -> "已投票"
                else -> "单选"
            }
            val tagFg = when {
                poll.ended -> PollTextSub
                poll.myOptionId != null -> PollPurple
                else -> PollPurple
            }
            val tagBg = when {
                poll.ended -> PollGrayBg
                else -> PollPurpleLight
            }
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(tagBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(tag, fontSize = 10.5.sp, color = tagFg, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(Modifier.height(14.dp))

        // ═══ 选项 ═══
        if (showResult) {
            poll.options.forEachIndexed { i, o ->
                val mine = poll.myOptionId != null && o.id == poll.myOptionId
                PollResultBar(text = o.text, percent = o.percent, mine = mine, ended = poll.ended)
                if (i != poll.options.lastIndex) Spacer(Modifier.height(9.dp))
            }
        } else {
            poll.options.forEachIndexed { i, o ->
                PollOptionRow(
                    text = o.text,
                    checked = selected == o.id,
                    onClick = { if (!submitting) selected = o.id },
                )
                if (i != poll.options.lastIndex) Spacer(Modifier.height(9.dp))
            }
        }

        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(PollDivider))
        Spacer(Modifier.height(11.dp))

        // ═══ 底部：参与人数 + 提交按钮 ═══
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (poll.totalVotes > 0) "共 ${poll.totalVotes} 人参与" else "暂无参与",
                fontSize = 11.5.sp,
                color = PollTextSub,
                modifier = Modifier.weight(1f),
            )
            if (!showResult) {
                val canSubmit = selected > 0 && !submitting
                Box(
                    Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (canSubmit) PollPurpleDeep else Color(0xFFD9D5F2))
                        .clickable(enabled = canSubmit) {
                            submitting = true
                            onVote(selected)
                        }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (submitting) "提交中…" else "提交投票",
                        fontSize = 12.5.sp,
                        color = if (canSubmit) Color.White else Color(0xFF9C98C0),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** 未投票态的可选行 */
@Composable
private fun PollOptionRow(text: String, checked: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.88f,
        animationSpec = tween(170),
        label = "pollRadioScale",
    )
    val bg by animateColorAsState(
        targetValue = if (checked) PollPurpleLight else PollGrayBg,
        animationSpec = tween(170),
        label = "pollRowBg",
    )
    val fg by animateColorAsState(
        targetValue = if (checked) PollPurple else PollTextMain,
        animationSpec = tween(170),
        label = "pollRowFg",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(19.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(if (checked) PollPurple else Color.White)
                .border(
                    width = if (checked) 0.dp else 1.5.dp,
                    color = if (checked) PollPurple else Color(0xFFC9CED8),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = fg,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 已投票 / 已截止的进度条 */
@Composable
private fun PollResultBar(text: String, percent: Float, mine: Boolean, ended: Boolean) {
    val frac = (percent / 100f).coerceIn(0f, 1f)
    val anim by animateFloatAsState(
        targetValue = frac,
        animationSpec = tween(520),
        label = "pollBarFill",
    )
    val pctAnim by animateFloatAsState(
        targetValue = percent,
        animationSpec = tween(520),
        label = "pollBarPct",
    )
    val fillColor = when {
        mine -> PollPurple
        ended -> Color(0xFFD8D8E0)
        else -> Color(0x337C5CFC)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(PollGrayBg),
    ) {
        // 填充层（带圆角裁剪动画）
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(anim)
                .clip(RoundedCornerShape(9.dp))
                .background(fillColor),
        )
        // 文字层
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (mine) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = PollPurple,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = PollTextMain,
                fontWeight = if (mine) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${fmtPct(pctAnim)}%",
                fontSize = 12.5.sp,
                color = if (mine) PollPurple else PollTextSub,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun fmtPct(p: Float): String =
    if (kotlin.math.abs(p - p.toInt()) < 0.05f) p.toInt().toString()
    else String.format("%.1f", p)