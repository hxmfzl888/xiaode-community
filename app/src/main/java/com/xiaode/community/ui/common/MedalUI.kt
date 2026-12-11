package com.xiaode.community.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaode.community.R
import com.xiaode.community.data.ApiClient
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.safeCall
import com.xiaode.community.data.Repo

/**
 * MEDAL_CLOUD_V2: 勋章改为云端下发
 *
 * 用户要求：「勋章是云端调用吗？不是的话就换（因为我后面要加勋章）」
 *          「取消现在的所有代码勋章」
 *          「VIP勋章我要的是全局显示的勋章」
 *
 * 改造要点：
 *   1. 删掉所有本地画法（MedalColors / VBadge 圆形渐变 + Text("V") / MedalArt 十种手绘）
 *   2. 勋章数据来自 GET /api/medal/list（medals 表），渲染 image_url
 *   3. 加新勋章 = 后台插入一行 + 上传图片，不用发版
 *   4. VIP 变成「全局显示」：MedalRow 只要有 isVip 就显示 VIP 图片，
 *      不再依赖调用方是否传 medals 列表
 *
 * 保留 MedalRow 的原函数签名，所以所有调用点不用改。
 */

// ============================================================
// 云端勋章缓存
// ============================================================

/** 单个勋章（与后端 /api/medal/list 对齐） */
data class CloudMedal(
    val code: String,
    val name: String = "",
    val imageUrl: String = "",
    val kind: String = "normal",
    val price: Int = 0,
    val animated: Boolean = false,
    val desc: String = "",
)

/**
 * 全局勋章目录：App 启动后拉一次，全局共享。
 * 为什么用 object：勋章到处都在显示（列表/详情/评论/榜单），
 * 每处都请求一次太浪费，缓存一份即可。
 */
object MedalStore {
    /** code -> 勋章 */
    private val _map = mutableStateMapOf<String, CloudMedal>()
    /** 是否已成功加载过 */
    private var _loaded = mutableStateOf(false)

    val loaded: Boolean
        get() = _loaded.value

    fun get(code: String): CloudMedal? = _map[code]

    fun all(): List<CloudMedal> = _map.values.toList()

    /** 从后端刷新（失败静默，保留旧缓存） */
    suspend fun refresh() {
        when (val r = safeCall { Repo.api.medalList() }) {
            is ApiResult.Ok -> {
                _map.clear()
                r.data.forEach { _map[it.code] = it }
                _loaded.value = true
            }
            is ApiResult.Err -> {
                // 静默失败：网络不好时继续用旧缓存，不影响已有徽章显示
            }
        }
    }

    /** 确保至少加载过一次（Composable 里调用） */
    suspend fun ensureLoaded() {
        if (!_loaded.value) refresh()
    }
}

// ============================================================
// 勋章渲染组件
// ============================================================

/** 内置兜底图片：云端 image_url 为空时用（兼容灰度期） */
private fun fallbackRes(code: String, kind: String): Int? = when (code) {
    "vip" -> R.drawable.badge_vip_new
    "official" -> R.drawable.badge_official
    "staff" -> R.drawable.tag_official
    else -> when (kind) {
        "vip" -> R.drawable.badge_vip_new
        "official" -> R.drawable.badge_official
        "staff" -> R.drawable.tag_official
        else -> null
    }
}

/**
 * 单个勋章：优先云端图片，其次内置图片，最后兜底空。
 * 高度固定，宽度自适应（保持原图比例，因为标签是长条形的）。
 */
@Composable
fun CloudMedalIcon(
    code: String,
    size: Dp = MEDAL_SIZE,
    modifier: Modifier = Modifier,
) {
    val m = MedalStore.get(code)
    // 触发一次加载（首次进入时）
    LaunchedEffect(Unit) { MedalStore.ensureLoaded() }

    val url = m?.imageUrl.orEmpty()
    val res = fallbackRes(code, m?.kind ?: "normal")

    when {
        url.isNotBlank() -> AsyncImage(
            model = ApiClient.absUrl(url),
            contentDescription = m?.name ?: code,
            contentScale = ContentScale.Fit,
            modifier = modifier.height(size),
        )
        res != null -> Image(
            painter = painterResource(id = res),
            contentDescription = m?.name ?: code,
            contentScale = ContentScale.Fit,
            modifier = modifier.height(size),
        )
        else -> {
            // 云端有数据但没图，也没内置图：显示一个小圆点占位，避免塌陷
            Box(
                modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            )
        }
    }
}

/**
 * 兼容旧调用点的 VBadge（原先是代码画圆形渐变 + Text("V")）。
 * 现在一律走云端图片，标识不再由代码生成。
 */
@Composable
fun VBadge(kind: String, size: Dp = MEDAL_SIZE, modifier: Modifier = Modifier) {
    CloudMedalIcon(kind, size, modifier)
}

/**
 * 兼容旧调用点的 TechMedal。动画交给云端 image_url（若为 GIF/WebP 动图就动，
 * 静态图就静），不再本地无限动画。
 */
@Composable
fun TechMedal(
    code: String,
    size: Dp = MEDAL_SIZE,
    animated: Boolean = false,
    modifier: Modifier = Modifier,
) {
    CloudMedalIcon(code, size, modifier)
}

// ============================================================
// 勋章行（所有地方都用这个）
// ============================================================

/**
 * 勋章行：最多 1 个称呼 + 身份 V + 最多 4 个佩戴勋章
 *
 * VIP 全局显示：只要 isVip=true 就会显示 VIP 图片，
 * 不再要求调用方额外把 "vip" 塞进 medals 列表。
 */
@Composable
fun MedalRow(
    roleTag: String = "",
    isVip: Boolean = false,
    medals: List<String> = emptyList(),
    honor: String = "",
    size: Dp = MEDAL_SIZE,
    gap: Dp = 3.dp,
    modifier: Modifier = Modifier,
) {
    val roleTags = roleTag.split(",").map { it.trim() }.filter { it.isNotBlank() }

    // 身份标识（云端图）
    val vList = mutableListOf<String>()
    if (roleTags.contains("official")) vList.add("official")
    if (roleTags.contains("staff")) vList.add("staff")
    if (roleTags.contains("tech")) vList.add("tech")
    if (isVip) vList.add("vip")

    // 佩戴的科技勋章（排除已作为身份显示的，避免重复）
    val shownMedals = medals
        .filter { it.isNotBlank() && it !in vList }
        .distinct()
        .take(4)

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        // 称呼
        if (honor.isNotBlank()) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    honor.take(6),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    lineHeight = 11.sp,
                )
            }
            Spacer(Modifier.width(gap))
        }
        // 身份标识
        vList.forEachIndexed { i, kind ->
            CloudMedalIcon(kind, size)
            if (i < vList.lastIndex) Spacer(Modifier.width(gap))
        }
        if (vList.isNotEmpty() && shownMedals.isNotEmpty()) Spacer(Modifier.width(gap))
        // 佩戴勋章
        shownMedals.forEachIndexed { i, code ->
            CloudMedalIcon(code, size)
            if (i < shownMedals.lastIndex) Spacer(Modifier.width(gap))
        }
    }
}

/** 勋章详情大图（弹窗用） */
@Composable
fun MedalBigPreview(code: String, size: Dp = 96.dp, animated: Boolean = true) {
    CloudMedalIcon(code, size)
}

/** 已拥有勾选角标（保留原样，纯 UI） */
@Composable
fun OwnedCheck(size: Dp = 18.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF22C55E)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "✓",
            fontSize = (size.value * 0.6f).sp,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 勋章标准尺寸 */
val MEDAL_SIZE: Dp = 15.dp

// ============================================================
// MEDAL_COMPAT_V1: MedalArt 兼容层
//
// 商城页 / 佩戴页原先用的是本地硬编码的 MedalArt.ALL，
// 现在改为「云端勋章的视图」，字段名保持不变，
// 所以那些页面不需要改一行代码，数据已经来自服务器。
// ============================================================

data class MedalArt(
    val code: String,
    val name: String,
    val price: Int = 0,
    val animated: Boolean = false,
    val desc: String = "",
) {
    companion object {
        /**
         * 全部可售勋章（云端目录，只取价格 > 0 的）
         * 用户加新勋章后，这里自动出现，不用发版。
         */
        val ALL: List<MedalArt>
            get() = MedalStore.all()
                .filter { it.price > 0 }
                .map { it.toArt() }

        /** 全部勋章（含身份勋章，后台配置用） */
        fun allIncludeIdentity(): List<MedalArt> =
            MedalStore.all().map { it.toArt() }

        /** 按 code 查，找不到时返回一个安全占位（避免 NPE） */
        fun of(code: String): MedalArt =
            MedalStore.get(code)?.toArt()
                ?: MedalArt(code = code, name = code, price = 0, animated = false)
    }
}

private fun CloudMedal.toArt() = MedalArt(
    code = code,
    name = name.ifBlank { code },
    price = price,
    animated = animated,
    desc = desc,
)
