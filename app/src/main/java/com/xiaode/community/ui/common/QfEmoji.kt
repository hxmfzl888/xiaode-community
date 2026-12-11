package com.xiaode.community.ui.common

import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/**
 * ══════════════════════════════════════════════════════════════
 * QF_EMOJI: 表情面板 + 文本内联渲染 —— 1:1 移植清风社区
 * ══════════════════════════════════════════════════════════════
 *
 * 源码出处：EmojiPanel.java（373 行）+ EmojiUtil.java（461 行）
 *
 * ── 核心约定（源码注释原话）──
 *   「文本中用方括号标签表示表情，例如 [生气]、[点赞]。」
 *   存储的是 [标签] 文本，渲染时替换成 PNG 图片。
 *
 * ── 面板参数（逐条照抄）──
 *   COLS = 7              每行 7 个表情
 *   SHOW_ANIM_MS = 180    滑入动画 180ms
 *   贴底、全宽、高度约屏高 40%
 *   竖向滚动（v45 改版：原为「3 行 + 左右滑」，现改向下滑）
 *   点遮罩 / 再点入口 → 收起
 *   点选插入 [标签]，面板不收起、不弹键盘、可连续选
 */

private const val EMOJI_COLS = 7
private const val EMOJI_ANIM_MS = 180

/** 全部表情标签（照 EmojiUtil.put() 声明顺序，共 199 个） */
val EMOJI_LABELS: List<String> = listOf(
    "生气", "愤怒", "笑哭", "色眯眯", "微笑", "大笑", "开心", "呲牙", "得意", "难过",
    "哭", "大哭", "惊恐", "害羞", "酷", "尴尬", "坏笑", "馋", "可爱", "翻白眼",
    "无语", "生气脸", "爆粗", "骷髅", "鬼", "外星人", "捂脸猴", "不敢看猴", "点赞", "鼓掌",
    "OK", "挥手", "合十", "肌肉", "火", "庆祝", "气球", "便便", "红心", "心碎",
    "心心", "玫瑰", "花", "星星", "睡觉", "困", "打哈欠", "书呆子", "羊", "狗",
    "猫", "猪", "蛙", "独角兽", "奶牛", "兔子", "熊猫", "企鹅", "鸟", "蜜蜂",
    "鱼", "鲸", "树", "仙人掌", "苹果", "西瓜", "披萨", "汉堡", "甜甜圈", "曲奇",
    "咖啡", "啤酒", "干杯", "蛋糕", "礼物", "火箭", "足球", "篮球", "游戏", "手机",
    "灯泡", "钱", "锁", "对勾", "叉", "感叹号", "问号", "星", "闪电", "送心",
    "星星眼", "亲亲", "亲吻", "调皮", "安心", "吃惊", "呆住", "爆炸头", "派对脸", "融化",
    "含泪", "可怜", "平淡", "疑惑", "担心", "微皱眉", "疲惫", "想睡", "挑眉", "无表情",
    "无口", "夹嘴", "捂嘴", "举手", "拳头", "握手", "挡手", "摇滚", "眼睛", "单眼",
    "满分", "狮子", "老虎", "马", "狐狸", "熊", "考拉", "仓鼠", "刺猬", "蝙蝠",
    "猫头鹰", "老鹰", "鸭子", "面条", "热狗", "玉米卷", "纸杯蛋糕", "巧克力", "糖果", "棒棒糖",
    "鸡蛋", "牛角包", "香蕉", "橘子", "草莓", "樱桃", "葡萄", "猕猴桃", "奖杯", "金牌",
    "奖章", "靶心", "音符", "音符们", "爆炸", "眩晕", "愤怒符号", "炸弹", "疾跑", "汗滴",
    "太阳脸", "月亮", "云", "彩虹", "水滴", "雪花", "吉他", "思考", "沉默", "小丑",
    "天使", "汽车", "出租车", "公交", "飞机", "火车", "轮船", "自行车", "摩托车", "房子",
    "学校", "医院", "银行", "酒店", "城堡", "月亮牙", "阴天", "下雨", "下雪", "电脑",
    "相机", "时钟", "钥匙", "书堆", "钢笔", "邮件", "电话", "大脑", "飞钱",
)

/** 标签 → assets 路径 */
fun emojiAssetPath(label: String): String = "file:///android_asset/emoji_qf/$label.png"

/** 标签正则（源码 TAG） */
private val EMOJI_TAG = Regex("""\[([^\[\]\n]{1,10})\]""")

/** 把含 [图片] 占位符的文本转成 AnnotatedString 所需的原始字符 */
private const val EMOJI_PLACEHOLDER = "\uFFFC"

/** 表情文本片段：emoji 非空表示为表情标签 */
private data class QfEmojiSeg(val txt: String, val emoji: String?)

/**
 * 表情面板（贴底全宽 / 屏高 40% / 每行 7 个 / 竖向滚动）
 */
@Composable
fun QfEmojiPanel(
    onPick: (String) -> Unit,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current
    val panelHeight = (LocalConfiguration.current.screenHeightDp * 0.40f).dp

    // 180ms 滑入
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val prog by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(EMOJI_ANIM_MS),
        label = "emojiSlide",
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.18f * prog))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClose() },
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(panelHeight)
                .offset(y = with(density) { ((1f - prog) * panelHeight.toPx()).toDp() })
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(wpCardBg())
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { /* 吞点击，防穿透 */ },
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFF0F2F5)),
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(EMOJI_COLS),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(EMOJI_LABELS) { label ->
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onPick(label) },
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = emojiAssetPath(label),
                            contentDescription = label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 内联渲染含 [标签] 的文本（等价源码 toSpannable + ImageSpan）
 *
 * 关键：inlineContent 的 key 必须是「占位符字符在 AnnotatedString 里的序号」，
 * 不是 parts 列表下标 —— 这是 Compose 的硬性要求。
 */
@Composable
fun QfEmojiText(
    text: String,
    fontSize: TextUnit = 15.sp,
    color: Color = Color(0xFF1B1F23),
    emojiSize: TextUnit = 18.sp,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    // 逐段扫描，同时记录占位符序号
    // 先切成「文字 / 表情」片段，再一次性构建（buildAnnotatedString 返回 AnnotatedString，
    // 不能在外层继续 append；data class 也不能声明在 remember lambda 内）
    val (annotated, inlineMap) = remember(text, emojiSize) {
        val segs = ArrayList<QfEmojiSeg>()
        var last = 0
        EMOJI_TAG.findAll(text).forEach { m ->
            val label = m.groupValues[1]
            if (label in EMOJI_LABELS) {
                if (m.range.first > last) {
                    segs.add(QfEmojiSeg(text.substring(last, m.range.first), null))
                }
                segs.add(QfEmojiSeg("", label))
                last = m.range.last + 1
            }
        }
        if (last < text.length) segs.add(QfEmojiSeg(text.substring(last), null))

        val map = LinkedHashMap<String, InlineTextContent>()
        var idx = 0
        val built = buildAnnotatedString {
            segs.forEach { seg ->
                val em = seg.emoji
                if (em == null) {
                    append(seg.txt)
                } else {
                    append(EMOJI_PLACEHOLDER)
                    map[idx.toString()] = InlineTextContent(
                        Placeholder(
                            width = emojiSize,
                            height = emojiSize,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                        ),
                    ) {
                        AsyncImage(
                            model = emojiAssetPath(em),
                            contentDescription = em,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    idx++
                }
            }
        }
        built to map
    }

    BasicText(
        text = annotated,
        style = TextStyle(
            fontSize = fontSize,
            color = color,
            lineHeight = fontSize * 1.45f,
        ),
        maxLines = maxLines,
        modifier = modifier,
        inlineContent = inlineMap,
    )
}