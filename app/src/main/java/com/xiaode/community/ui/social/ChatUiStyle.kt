package com.xiaode.community.ui.social

import androidx.compose.ui.graphics.Color

/** CHAT_UI_V2: 气泡配色 */
internal object ChatStyle {
    val myBubbleStart = Color(0xFF3CC9A4)
    val myBubbleEnd = Color(0xFF6C5CE7)
    val otherBubbleLight = Color(0xFFF2F3F7)
    val otherBubbleDark = Color(0xFF2A2F38)
    val redStart = Color(0xFFF5573C)
    val redEnd = Color(0xFFE8362A)
    val redDeep = Color(0xFFC42B20)
    val gold = Color(0xFFFFD54F)
    val readGreen = Color(0xFF4CAF50)
}

/** 从 "[红包] 12 金币" 解析金额 */
internal fun parseRedAmount(content: String): Int {
    val m = Regex("(\\d+)").find(content)
    return m?.groupValues?.get(1)?.toIntOrNull() ?: 0
}

/** 解析后端时间串为毫秒 */
internal fun parseTimeMillis(s: String): Long = try {
    if (s.length >= 19) {
        val n = s.replace("-", "").replace("T", "").replace(":", "").replace(" ", "")
        val y = n.substring(0, 4).toInt()
        val mo = n.substring(4, 6).toInt()
        val d = n.substring(6, 8).toInt()
        val h = n.substring(8, 10).toInt()
        val mi = n.substring(10, 12).toInt()
        val se = n.substring(12, 14).toInt()
        java.util.Calendar.getInstance().apply { set(y, mo - 1, d, h, mi, se) }.timeInMillis
    } else 0L
} catch (_: Throwable) { 0L }

/** 间隔超过 5 分钟需要时间分割线 */
internal fun needTimeDivider(prevMs: Long, curMs: Long): Boolean {
    if (prevMs == 0L || curMs == 0L) return false
    return (curMs - prevMs) > 5 * 60 * 1000
}

/** 格式化：今天 14:32 / 昨天 14:32 / 11-06 14:32 */
internal fun fmtChatTime(s: String): String {
    val ms = parseTimeMillis(s)
    if (ms == 0L) return ""
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    val now = java.util.Calendar.getInstance()
    val hh = String.format(
        "%02d:%02d",
        cal.get(java.util.Calendar.HOUR_OF_DAY),
        cal.get(java.util.Calendar.MINUTE)
    )
    val sameDay = cal.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR) &&
            cal.get(java.util.Calendar.DAY_OF_YEAR) == now.get(java.util.Calendar.DAY_OF_YEAR)
    if (sameDay) return hh

    val yd = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
    val isYd = cal.get(java.util.Calendar.YEAR) == yd.get(java.util.Calendar.YEAR) &&
            cal.get(java.util.Calendar.DAY_OF_YEAR) == yd.get(java.util.Calendar.DAY_OF_YEAR)
    if (isYd) return "昨天 $hh"

    return String.format(
        "%02d-%02d %s",
        cal.get(java.util.Calendar.MONTH) + 1,
        cal.get(java.util.Calendar.DAY_OF_MONTH),
        hh
    )
}

/** 复制文字 */
internal fun copyPmText(ctx: android.content.Context, text: String) {
    try {
        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("xiaode", text))
        android.widget.Toast.makeText(ctx, "已复制", android.widget.Toast.LENGTH_SHORT).show()
    } catch (_: Throwable) { }
}