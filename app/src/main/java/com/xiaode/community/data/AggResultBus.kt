package com.xiaode.community.data

import androidx.compose.runtime.mutableStateOf
import com.google.gson.Gson

/**
 * AGG_LOGIN_V1: 聚合登录结果总线。
 *
 * 为什么需要它：
 *   AggAuthActivity 处理 xiaode://agg 回跳时，LoginScreen / SecurityScreenV2
 *   可能不在前台（浏览器抢了焦点），无法直接把结果传给它。
 *   所以这里用全局单例暂存结果，界面 onCreate/resume 时消费。
 */
object AggResultBus {

    // ---------- 登录结果 ----------
    val loginOk = mutableStateOf(false)
    val loginErr = mutableStateOf("")
    val loginType = mutableStateOf("")

    // ---------- 待完善资料（首次用 QQ/GitHub 登录的未绑定用户） ----------
    data class PendingProfile(
        val ticket: String,
        val type: String,
        val nickname: String,
        val avatar: String,
    )

    val pendingProfile = mutableStateOf<PendingProfile?>(null)

    // ---------- 绑定结果 ----------
    val bindOk = mutableStateOf(false)
    val bindErr = mutableStateOf("")
    val bindType = mutableStateOf("")
    val bindNick = mutableStateOf("")

    fun postLogin(ok: Boolean = false, type: String = "", err: String = "") {
        loginOk.value = ok
        loginType.value = type
        loginErr.value = err
    }

    fun postNeedProfile(ticket: String, type: String, nickname: String, avatar: String) {
        pendingProfile.value = PendingProfile(ticket, type, nickname, avatar)
    }

    fun postBind(ok: Boolean, type: String, nick: String, err: String) {
        bindOk.value = ok
        bindType.value = type
        bindNick.value = nick
        bindErr.value = err
    }

    fun clearLogin() {
        loginOk.value = false
        loginErr.value = ""
        loginType.value = ""
    }

    fun clearBind() {
        bindOk.value = false
        bindErr.value = ""
        bindType.value = ""
        bindNick.value = ""
    }

    fun clearPending() {
        pendingProfile.value = null
    }
}