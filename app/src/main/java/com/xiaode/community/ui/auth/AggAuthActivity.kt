package com.xiaode.community.ui.auth

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.xiaode.community.XiaodeApp
import com.xiaode.community.data.AggResultBus
import com.xiaode.community.data.AggUser
import com.xiaode.community.data.ApiResult
import com.xiaode.community.data.Repo
import com.xiaode.community.data.UserOut
import com.xiaode.community.data.safeCall
import kotlinx.coroutines.launch

/**
 * AGG_LOGIN_V1: 聚合登录（QQ / GitHub）回跳页。
 *
 * 接收 xiaode://agg?... 四种情况：
 *   1. token=xxx&user=&lt;b64&gt;          已绑定用户 -&gt; 直接登录
 *   2. ticket=xxx&nick=&lt;b64&gt;&amp;face=   未绑定 -&gt; 交给 LoginScreen 完善资料
 *   3. err=xxx                       登录失败
 *   4. bind_ok=1 / bind_err=xxx      绑定结果（回到安全设置页）
 */
class AggAuthActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uri: Uri? = intent?.data
        if (uri == null) {
            finish()
            return
        }
        val p: (String) -> String? = { name ->
            runCatching { uri.getQueryParameter(name) }.getOrNull()
        }

        // ===== 1 绑定结果 =====
        val bindOk = p("bind_ok")
        val bindErr = p("bind_err")
        if (bindOk == "1" || !bindErr.isNullOrBlank()) {
            val ok = bindOk == "1"
            AggResultBus.postBind(
                ok = ok,
                type = p("type").orEmpty(),
                nick = decodeB64(p("nick")),
                err = bindErr.orEmpty(),
            )
            Toast.makeText(
                this,
                if (ok) "绑定成功" else (bindErr ?: "绑定失败"),
                Toast.LENGTH_SHORT,
            ).show()
            finish()
            return
        }

        // ===== 2 登录失败 =====
        val err = p("err")
        if (!err.isNullOrBlank()) {
            AggResultBus.postLogin(err = err)
            Toast.makeText(this, err, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // ===== 3 已绑定，直接登录 =====
        val token = p("token")
        if (!token.isNullOrBlank()) {
            enterWithToken(token, decodeB64(p("user")), p("type").orEmpty())
            return
        }

        // ===== 4 未绑定，需要完善资料 =====
        val ticket = p("ticket")
        if (!ticket.isNullOrBlank()) {
            AggResultBus.postNeedProfile(
                ticket = ticket,
                type = p("type").orEmpty(),
                nickname = decodeB64(p("nick")),
                avatar = decodeB64(p("face")),
            )
            // 唤起主界面，LoginScreen 会消费 pendingProfile 弹出完善资料页
            val i = Intent(this, Class.forName("com.xiaode.community.MainActivity"))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivity(i)
            finish()
            return
        }

        finish()
    }

    /** 用后端签发的 token 直接登录 */
    private fun enterWithToken(token: String, userB64: String, type: String) {
        lifecycleScope.launch {
            // 先写入 token，后续接口需要鉴权
            XiaodeApp.store.token = token

            // 拉取完整用户资料（比后端回传的 brief 更全）
            val profile: UserOut? = when (val r = safeCall { Repo.api.profile() }) {
                is ApiResult.Ok -> r.data
                is ApiResult.Err -> null
            }

            if (profile != null) {
                XiaodeApp.store.currentUserJson = Gson().toJson(profile)
                AggResultBus.postLogin(ok = true, type = type)
                goMain("登录成功")
                return@launch
            }

            // 拉不到就用后端回传的 brief 兜底
            val brief = runCatching {
                if (userB64.isBlank()) null
                else Gson().fromJson(userB64, AggUser::class.java)
            }.getOrNull()

            if (brief != null && brief.id != 0) {
                val out = UserOut(
                    id = brief.id,
                    username = brief.username,
                    nickname = brief.nickname,
                    avatar = brief.avatar,
                    uid = brief.uid,
                )
                XiaodeApp.store.currentUserJson = Gson().toJson(out)
                AggResultBus.postLogin(ok = true, type = type)
                goMain("登录成功")
                return@launch
            }

            // 全部失败
            XiaodeApp.store.token = ""
            AggResultBus.postLogin(err = "获取账号信息失败，请重试")
            Toast.makeText(this@AggAuthActivity, "获取账号信息失败", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun goMain(tip: String) {
        Toast.makeText(this, tip, Toast.LENGTH_SHORT).show()
        val i = Intent(this, Class.forName("com.xiaode.community.MainActivity"))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(i)
        finish()
    }

    /** base64url 解码（自动补 padding） */
    private fun decodeB64(s: String?): String {
        if (s.isNullOrBlank()) return ""
        return runCatching {
            val pad = "=".repeat((4 - s.length % 4) % 4)
            String(Base64.decode(s + pad, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
        }.getOrDefault("")
    }
}