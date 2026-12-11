package com.xiaode.community.ui.square

import com.xiaode.community.ui.common.PhKind
import com.xiaode.community.ui.common.KindPlaceholderFill
import com.xiaode.community.ui.common.wpCardBg
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.xiaode.community.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.xiaode.community.data.*

/**
 * 频道页 CHANNEL_SECTION_1TO1 —— 1:1 复刻 StarFree 板块页 section.vue
 *
 * 源码结构（section.vue）：
 *   ┌ cu-bar ─────────────────────────────────┐
 *   │  [←]    版块管理         [添加大类]      │
 *   └─────────────────────────────────────────┘
 *
 *   ┌ data-box（每个大类一张白卡）──────────┐
 *   │ cu-bar： 大类名    编辑 删除 添加版块  │
 *   │ section-page：                         │
 *   │   ┌ section-page-box ───────────────┐  │
 *   │   │ [ico] 版块名                    │  │
 *   │   │       X 帖子        [编辑][删除] │  │
 *   │   └─────────────────────────────────┘  │
 *   └────────────────────────────────────────┘
 *
 * 小德改造：
 *   - 「大类」用频道首字母/分类前缀模拟分组
 *   - 保留：搜索、创建频道
 *   - 管理按钮（编辑/删除/添加版块）对普通用户隐藏
 */

// 分组来源：Channel 没有分类字段，按「我加入的 / 热门 / 其他」做三个大类
private data class Section(
    val name: String,
    val subList: List<Channel>,
)

@Composable
fun ChannelsTab(nav: NavController) {
    var loading by remember { mutableStateOf(true) }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var keyword by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loading = true
        when (val r = safeCall { Repo.api.channels() }) {
            is ApiResult.Ok -> channels = r.data
            is ApiResult.Err -> channels = emptyList()
        }
        loading = false
    }

    // 搜索过滤
    val filtered = remember(channels, keyword) {
        if (keyword.isBlank()) channels
        else channels.filter {
            it.name.contains(keyword, true) || it.intro.contains(keyword, true)
        }
    }

    // 组装板块（搜索时合成单个「搜索结果」大类）
    val sections = remember(filtered, keyword) {
        if (keyword.isNotBlank()) {
            listOf(Section("搜索结果", filtered))
        } else {
            val joined = filtered.filter { it.joined }
            val hot = filtered.filter { !it.joined }.sortedByDescending { it.memberCount }.take(6)
            val hotIds = hot.map { it.id }.toSet()
            val rest = filtered.filter { !it.joined && it.id !in hotIds }
            buildList {
                if (joined.isNotEmpty()) add(Section("我加入的", joined))
                if (hot.isNotEmpty()) add(Section("热门板块", hot))
                if (rest.isNotEmpty()) add(Section("全部板块", rest))
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF2F3F5))) {

        // ══════ 顶栏（对应源码 cu-bar）══════
        Row(
            Modifier.fillMaxWidth().background(wpCardBg())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "板块",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF333333),
            )
            Spacer(Modifier.weight(1f))
            // 添加大类（源码右上角 bg-blue 圆角按钮）→ 小德：创建频道
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { nav.navigate("my_channels") }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("创建频道", fontSize = 12.5.sp, color = Color.White, fontWeight = FontWeight.Medium)
            }
        }

        // ══════ 搜索框（新增功能）══════
        Row(
            Modifier.fillMaxWidth().background(wpCardBg())
                .padding(horizontal = 12.dp).padding(bottom = 10.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFFF2F3F5))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = Color(0xFF999999), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            BasicTextField(
                value = keyword, onValueChange = { keyword = it }, singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = TextStyle(fontSize = 13.sp, color = Color(0xFF333333)),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                decorationBox = { inner ->
                    if (keyword.isEmpty()) Text(
                        "搜索频道", fontSize = 13.sp, color = Color(0xFF999999),
                    )
                    inner()
                },
            )
            if (keyword.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close, null, tint = Color(0xFF999999),
                    modifier = Modifier.size(15.dp).clickable { keyword = "" },
                )
            }
        }

        // ══════ 主体 ══════
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.5.dp,
                )
            }

            sections.isEmpty() -> EmptySection(keyword) { nav.navigate("my_channels") }

            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 90.dp),
            ) {
                items(sections, key = { it.name }) { sec ->
                    DataBox(sec, nav)
                }
            }
        }
    }
}

/**
 * 一个「大类」= 源码里的 data-box（白底卡片）
 */
@Composable
private fun DataBox(sec: Section, nav: NavController) {
    Column(
        Modifier.fillMaxWidth()
            .padding(top = 10.dp)
            .background(wpCardBg()),
    ) {
        // ── 大类标题栏（源码 cu-bar：类名 + 操作）──
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // data-box-title
            Text(
                sec.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF333333),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // 源码这里是「编辑 / 删除 / 添加版块」，普通用户不需要 → 只显示数量
            Text(
                "${sec.subList.size} 个",
                fontSize = 11.5.sp,
                color = Color(0xFF999999),
            )
        }

        // ── 版块列表（section-page）──
        sec.subList.forEachIndexed { idx, ch ->
            SectionBox(
                ch = ch,
                isLast = idx == sec.subList.lastIndex,
                onClick = { nav.navigate("channel_detail/" + ch.id) },
            )
        }
    }
}

/**
 * CH_ROW_V2: 单个频道行 —— 长方形卡片
 * 结构：[圆形头像] | 名称（上） / 帖子数 · 成员数（下） | [已加入][>]
 */
@Composable
private fun SectionBox(ch: Channel, isLast: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF7F8FA))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (ch.image.isNotBlank()) {
                AsyncImage(
                    model = ApiClient.absUrl(ch.image),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(
                            listOf(Color(0xFF5B8DEF), Color(0xFF7BA7F5))
                        )
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    KindPlaceholderFill(PhKind.CHANNEL, tintOverride = Color.White)
                }
            }
        }
        Spacer(Modifier.width(11.dp))

        Column(Modifier.weight(1f)) {
            Text(
                ch.name,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF23262D),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${ch.postCount ?: 0} 帖子",
                    fontSize = 11.5.sp,
                    color = Color(0xFF9096A3),
                )
                Text(
                    " · ",
                    fontSize = 11.5.sp,
                    color = Color(0xFFC5C9D2),
                )
                Text(
                    "${ch.memberCount} 人",
                    fontSize = 11.5.sp,
                    color = Color(0xFF9096A3),
                )
                if (ch.intro.isNotBlank()) {
                    Text(
                        " · " + ch.intro,
                        fontSize = 11.5.sp,
                        color = Color(0xFFC5C9D2),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }

        Spacer(Modifier.width(8.dp))

        if (ch.joined) {
            Box(
                Modifier.clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    "已加入",
                    fontSize = 9.5.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            Icons.Filled.ChevronRight, null,
            tint = Color(0xFFC5C9D2),
            modifier = Modifier.size(17.dp),
        )
    }

    if (!isLast) {
        Spacer(Modifier.height(2.dp))
    }
}

/** 空状态 */
@Composable
private fun EmptySection(keyword: String, onCreate: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Filled.Explore, null,
            tint = Color(0xFFCCCCCC),
            modifier = Modifier.size(52.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            if (keyword.isBlank()) "还没有板块" else "没有找到「$keyword」",
            fontSize = 13.5.sp, color = Color(0xFF999999),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "去创建频道 →", fontSize = 13.sp,
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable(onClick = onCreate),
        )
    }
}