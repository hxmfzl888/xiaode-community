package com.xiaode.community.ui.common
import android.content.Context
import com.xiaode.community.XiaodeApp
/**
 * SEARCH_HISTORY_V1: 本地搜索历史
 *
 * 存在 SharedPreferences（xiaode_store），与 TokenStore 同一份文件，
 * 不联网、不上云，最多保留 [MAX] 条，最新的在最前，重复关键词自动去重。
 */
object SearchHistory {
    private const val KEY_PREFIX = "search_history_"
    private const val MAX = 12
    private fun sp(ctx: Context) =
        ctx.getSharedPreferences("xiaode_store", Context.MODE_PRIVATE)
    private fun key(scope: String) = KEY_PREFIX + scope
    /** 读取某个分类的历史（scope 如 posts / channels / users） */
    fun list(scope: String): List<String> {
        val raw = sp(XiaodeApp.context).getString(key(scope), "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").filter { it.isNotBlank() }.take(MAX)
    }
    /** 写入一条（去重、置顶、截断） */
    fun add(scope: String, kw: String) {
        val w = kw.trim()
        if (w.isEmpty()) return
        val cur = list(scope).toMutableList()
        cur.remove(w)
        cur.add(0, w)
        while (cur.size > MAX) cur.removeAt(cur.size - 1)
        sp(XiaodeApp.context).edit().putString(key(scope), cur.joinToString("\n")).apply()
    }
    /** 删除单条 */
    fun remove(scope: String, kw: String) {
        val cur = list(scope).toMutableList()
        cur.remove(kw)
        sp(XiaodeApp.context).edit().putString(key(scope), cur.joinToString("\n")).apply()
    }
    /** 清空 */
    fun clear(scope: String) {
        sp(XiaodeApp.context).edit().remove(key(scope)).apply()
    }
}
