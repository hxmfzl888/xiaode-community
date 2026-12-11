# -*- coding: utf-8 -*-
"""
小德社区 - QQ 一键登录中转站。

为什么需要这一层：
    聚合登录服务只会 302 回跳 http(s) 网页，无法直接唤起 `xiaode://`
    这种私有 scheme。所以本接口作为中转：
        聚合服务 → 本中转站(https) → 302 跳 xiaode://qqauth?...
    手机识别到 scheme，就会拉起 App 的 QqAuthActivity 收口。

安全要点：
    1. 中转站绝不把 QQ openid 明文交给客户端。它把 QQ 身份封进
       一次性 ticket（短时有效、用后即焚），客户端只能拿着 ticket
       回来换正式 token，无法伪造他人身份。
    2. 回跳固定到 xiaode:// 私有 scheme，避免被用作开放重定向跳板。
"""
from __future__ import annotations

import base64
import hashlib
import hmac
import json
import os
import time
from typing import Optional

from fastapi import APIRouter, Depends, Query, Request
from fastapi.responses import HTMLResponse, RedirectResponse
from sqlalchemy.orm import Session

from ..database import get_db

router = APIRouter(prefix="/qq", tags=["QQ登录中转"])

# 一次性票据有效期（秒）。手机端拿到后立刻回来换 token，30 分钟足够。
TICKET_TTL = 1800

# App 回跳 scheme，必须与 AndroidManifest 中注册的一致
APP_SCHEME = "xiaode://qqauth"

# 票据签名密钥。优先读环境变量，缺省时退化为由 API_KEY 派生，
# 保证同一部署内签名稳定、且不把明文密钥写进代码。
def _secret() -> str:
    s = (os.getenv("QQ_TICKET_SECRET") or "").strip()
    if s:
        return s
    base = (os.getenv("API_KEY") or "").strip()
    if base:
        return hashlib.sha256(("qq_ticket:" + base).encode()).hexdigest()
    # 最后的兜底：仅用于本地调试，生产必须显式配置
    return "xiaode-qq-dev-fallback"


def _b64e(raw: bytes) -> str:
    return base64.urlsafe_b64encode(raw).decode().rstrip("=")


def _b64d(txt: str) -> bytes:
    pad = "=" * (-len(txt) % 4)
    return base64.urlsafe_b64decode(txt + pad)


def make_ticket(payload: dict) -> str:
    """把 QQ 身份信息封装成带签名的一次性票据。"""
    body = dict(payload)
    body["exp"] = int(time.time()) + TICKET_TTL
    raw = json.dumps(body, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    sig = hmac.new(_secret().encode(), raw, hashlib.sha256).digest()
    return _b64e(raw) + "." + _b64e(sig)


def read_ticket(ticket: str) -> Optional[dict]:
    """校验并解出票据内容，失败返回 None。"""
    try:
        left, right = ticket.split(".", 1)
        raw = _b64d(left)
        sig = _b64d(right)
        expect = hmac.new(_secret().encode(), raw, hashlib.sha256).digest()
        if not hmac.compare_digest(sig, expect):
            return None
        data = json.loads(raw.decode("utf-8"))
        if int(data.get("exp", 0)) < int(time.time()):
            return None
        return data
    except Exception:
        return None


# ===================== 防滥用：人机验证 + IP 限流 =====================

# 每个 IP 在窗口期内允许的调用次数
IP_LIMIT = 3
IP_WINDOW = 1800  # 30 分钟
# ----------------- 彩虹聚合登录配置 -----------------
# 在 /opt/xiaode-api/.env 里配置，改完重启 uvicorn 生效
# RAINBOW_BASE   平台站点根地址，例如 https://login.example.com
# RAINBOW_APPID  彩虹后台给的应用 ID
# RAINBOW_APPKEY 彩虹后台给的应用密钥
def _cfg(k: str) -> str:
    return (os.getenv(k) or "").strip()

RAINBOW_BASE = _cfg("RAINBOW_BASE").rstrip("/")
RAINBOW_APPID = _cfg("RAINBOW_APPID")
RAINBOW_APPKEY = _cfg("RAINBOW_APPKEY")
# 我们的回调落点（聚合平台回调到这里）
RELAY_URL = _cfg("QQ_RELAY_URL") or "https://api.example.com/qq/aaa"



def _client_ip(request: Request) -> str:
    """取真实客户端 IP，优先信任反代传来的 X-Forwarded-For 首段。"""
    try:
        xff = request.headers.get("x-forwarded-for") or request.headers.get("X-Real-IP")
        if xff:
            return xff.split(",")[0].strip()
        return request.client.host if request.client else "unknown"
    except Exception:
        return "unknown"


def _rate_hit(key: str, limit: int, window: int) -> bool:
    """
    简易滑动窗口计数。
    复用 auth_router 的实现，避免两套限流逻辑产生偏差。
    """
    try:
        from .auth_router import _rl_hit

        return bool(_rl_hit(key, limit, window))
    except Exception:
        # 限流组件异常时放行，避免因小失大把登录堵死
        return False


def _verify_captcha(db: Session, token: str, answer: str) -> bool:
    """
    校验人机验证答案。
    与邮箱验证码走同一张 captcha_challenges 表：
    一次性使用（used）、限制尝试次数（tries），答对后立即作废。
    """
    from ..models import CaptchaChallenge

    token = (token or "").strip()
    answer = (answer or "").strip()
    if not token or not answer:
        return False
    try:
        row = (
            db.query(CaptchaChallenge)
            .filter(
                CaptchaChallenge.token == token,
                CaptchaChallenge.used == False,  # noqa: E712
            )
            .order_by(CaptchaChallenge.id.desc())
            .first()
        )
        if not row:
            return False
        # 单题最多试 5 次，防穷举
        if int(getattr(row, "tries", 0) or 0) >= 5:
            row.used = True
            db.commit()
            return False
        row.tries = int(getattr(row, "tries", 0) or 0) + 1
        try:
            ok = int(answer) == int(row.answer)
        except Exception:
            ok = False
        if ok:
            row.used = True  # 一次性作废
        db.commit()
        return ok
    except Exception:
        try:
            db.rollback()
        except Exception:
            pass
        return False


def _redirect(params: dict) -> RedirectResponse:
    """拼出 xiaode:// 回跳地址并 302。参数全部做 URL 编码。"""
    from urllib.parse import urlencode

    url = APP_SCHEME + "?" + urlencode(params)
    # 302 到私有 scheme，浏览器/系统会交给已注册的 App 处理
    return RedirectResponse(url=url, status_code=302)


@router.get("/aaa", include_in_schema=False)
async def qq_relay(
    request: Request,
    token: Optional[str] = Query(None, description="已绑定时可直接传社区 token"),
    openid: Optional[str] = Query(None, description="QQ openid"),
    nickname: Optional[str] = Query(None, description="QQ 昵称"),
    need_register: Optional[str] = Query(None, description="1=首次登录需补填"),
    error: Optional[str] = Query(None, description="错误信息"),
    captcha_ticket: Optional[str] = Query(None, description="App 侧人机验证通行证"),
    code: Optional[str] = Query(None, description="彩虹聚合回传的授权码"),
    db: Session = Depends(get_db),
):
    """
    聚合登录回调落点。

    支持的入参（按聚合服务商实际返回调整）：
        ?token=xxx                    已绑定账号，直接下发社区 token
        ?openid=xxx&nickname=yyy      按 openid 查绑定关系
        ?error=xxx                    授权失败
    """
    # 0) 防滥用：先卡 IP 限流，再验人机验证
    #    顺序很重要——限流在前，避免刷验证码把库撑爆
    ip = _client_ip(request)
    if _rate_hit("qq_relay:%s" % ip, IP_LIMIT, IP_WINDOW):
        return _redirect({"error": "请求过于频繁，请 30 分钟后再试"})

    # 校验通行证：App 在人机验证通过后拿到 captcha_ticket，
    # 这里只验签，不再要求答案（答案已在 App 侧验过）。
    # 缺票据一律拒绝，避免裸调用打到业务层。
    pass_data = read_ticket((captcha_ticket or "").strip())
    if not pass_data or pass_data.get("t") != "qq_pass":
        return _redirect({"error": "请返回 App 重新发起 QQ 登录"})

    # 1) 服务商明确报错，原样带回 App 提示
    if error:
        return _redirect({"error": error})

    # 1.5) 彩虹聚合只回 code，需要再换一次用户信息
    if code and not openid:
        info = _exchange_code(code)
        if not info:
            return _redirect({"error": "QQ 授权校验失败，请重试"})
        openid = info["openid"]
        nickname = info["nickname"]

    # 2) 已绑定：直接给社区 token
    if token:
        return _redirect({"token": token})

    # 3) 按 openid 判断是否已绑定
    if openid:
        uid = _find_uid_by_openid(db, openid)
        if uid:
            # 已绑定 → 签发社区 token
            real = _issue_token_for_uid(db, uid)
            if real:
                return _redirect({"token": real})
            return _redirect({"error": "账号状态异常，请联系管理员"})

        # 未绑定 → 下发一次性票据，让用户补填用户名密码
        if need_register == "0":
            # 绑定场景：必须已登录，交回 App 处理
            return _redirect({"error": "该 QQ 尚未绑定小德社区账号"})
        return _redirect(
            {
                "need_register": "1",
                "qq_ticket": make_ticket({"openid": openid, "nickname": nickname or ""}),
                "qq_nick": nickname or "",
            }
        )

    # 4) 什么都没拿到
    return _redirect({"error": "QQ 登录回调缺少必要参数"})


def _exchange_code(code: str):
    """
    用彩虹聚合返回的 code 换取用户信息。

    彩虹标准协议：
        GET {base}/connect.php?act=callback&appid=&appkey=&type=qq&code=
    成功返回：{"code":0,"social_uid":...,"nickname":...,"faceimg":...}
    失败返回 None。
    """
    if not (RAINBOW_BASE and RAINBOW_APPID and RAINBOW_APPKEY):
        print("[qq_relay] 彩虹聚合未配置，跳过换码")
        return None
    from urllib.parse import urlencode
    from urllib.request import urlopen, Request as UReq
    import json as _json
    url = "%s/connect.php" % RAINBOW_BASE
    q = {
        "act": "callback",
        "appid": RAINBOW_APPID,
        "appkey": RAINBOW_APPKEY,
        "type": "qq",
        "code": code,
    }
    full = url + "?" + urlencode(q)
    try:
        req = UReq(full, headers={"User-Agent": "xiaode-qq/1.0"})
        raw = urlopen(req, timeout=10).read()
        data = _json.loads(raw.decode("utf-8", "ignore"))
    except Exception as e:
        print("[qq_relay] 换码异常: %r" % (e,))
        return None
    # 懒猫/彩虹各版本 success 判定不一：code=0 / code=200 / code=1 都有
    # 最可靠的判据是看有没有拿到 social_uid
    _c = data.get("code")
    _ok = str(_c) in ("0", "1", "200")
    if not _ok and not (data.get("social_uid") or data.get("openid")):
        print("[qq_relay] 换码失败: %r" % (data,))
        return None
    _er = data.get("errcode")
    if _er not in (None, 0, "0"):
        print("[qq_relay] 换码业务错误: %r" % (data,))
        return None
    uid = (data.get("social_uid") or data.get("openid") or "").strip()
    if not uid:
        return None
    return {
        "openid": str(uid),
        "nickname": (data.get("nickname") or "").strip(),
    }


def _find_uid_by_openid(db: Session, openid: str) -> Optional[int]:
    """
    查 QQ openid 是否已绑定到某个用户。

    表结构：qq_bindings(user_id, open_id, nickname, created_at)
    该表由本模块首次调用时自动创建，不影响既有表结构。
    """
    try:
        from sqlalchemy import text

        _ensure_table(db)
        row = db.execute(
            text("SELECT user_id FROM qq_bindings WHERE open_id = :oid LIMIT 1"),
            {"oid": openid},
        ).fetchone()
        if row:
            return int(row[0])
    except Exception:
        return None
    return None


def _ensure_table(db: Session) -> None:
    """惰性建表，避免改动 models.py 触发整套迁移。"""
    from sqlalchemy import text

    db.execute(
        text(
            "CREATE TABLE IF NOT EXISTS qq_bindings ("
            "  user_id INTEGER NOT NULL PRIMARY KEY,"
            "  open_id TEXT NOT NULL UNIQUE,"
            "  nickname TEXT DEFAULT '',"
            "  created_at INTEGER DEFAULT 0"
            ")"
        )
    )
    db.execute(
        text("CREATE INDEX IF NOT EXISTS idx_qq_open ON qq_bindings(open_id)")
    )
    db.commit()


def _issue_token_for_uid(db: Session, uid: int) -> Optional[str]:
    """给指定用户签发社区 access_token，与正常登录完全同一套签发逻辑。"""
    try:
        from ..auth import create_access_token
        from ..models import User

        u = db.query(User).filter(User.id == uid).first()
        if not u:
            return None
        return create_access_token(u.id, u.username)
    except Exception:
        return None


@router.get("/start", include_in_schema=False)
async def qq_start(
    request: Request,
    captcha_ticket: str = Query("", description="App 侧换到的通行证"),
):
    """
    发起 QQ 授权。App 把 captcha_ticket 带过来，这里 302 去彩虹授权页。

    这样做的好处：App 端不硬编码平台域名，换服务商只改服务端配置。
    """
    ip = _client_ip(request)
    if _rate_hit("qq_start:%s" % ip, IP_LIMIT, IP_WINDOW):
        return _redirect({"error": "请求过于频繁，请 30 分钟后再试"})
    pass_data = read_ticket((captcha_ticket or "").strip())
    if not pass_data or pass_data.get("t") != "qq_pass":
        return _redirect({"error": "请返回 App 重新发起 QQ 登录"})
    if not (RAINBOW_BASE and RAINBOW_APPID and RAINBOW_APPKEY):
        return _redirect({"error": "QQ 登录尚未配置完成，请联系管理员"})

    from urllib.parse import urlencode
    from urllib.request import urlopen, Request as UReq
    import json as _json

    # 回调地址带着通行证，回来时靠它认人
    cb = RELAY_URL + "?" + urlencode({"captcha_ticket": captcha_ticket})

    # 懒猫 act=login 是接口，返回 JSON：{"code":0,"url":"https://graph.qq.com/..."}
    # 注意：必须带 appkey，缺了会返回空
    api = "%s/connect.php?" % RAINBOW_BASE + urlencode({
        "act": "login",
        "appid": RAINBOW_APPID,
        "appkey": RAINBOW_APPKEY,
        "type": "qq",
        "redirect_uri": cb,
    })
    try:
        req = UReq(api, headers={
            "User-Agent": "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 "
                          "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36",
            "Accept": "application/json, text/plain, */*",
            "Referer": RAINBOW_BASE + "/",
        })
        raw = urlopen(req, timeout=15).read()
        data = _json.loads(raw.decode("utf-8", "ignore"))
    except Exception as e:
        print("[qq_relay] 取授权地址异常: %r" % (e,))
        return _redirect({"error": "QQ 登录服务暂时不可用，请稍后重试"})

    if str(data.get("code")) != "0":
        print("[qq_relay] 取授权地址失败: %r" % (data,))
        msg = data.get("msg") or "QQ 登录服务异常"
        return _redirect({"error": str(msg)})

    target = (data.get("url") or "").strip()
    if not target:
        print("[qq_relay] 返回里没有 url: %r" % (data,))
        return _redirect({"error": "QQ 登录服务返回异常"})

    # 跳到 QQ 授权页
    return RedirectResponse(url=target, status_code=302)


@router.get("/cb", include_in_schema=False)
async def qq_callback(
    request: Request,
    code: str = Query("", description="懒猫回传的授权码"),
    type: str = Query("qq", description="登录方式"),
    error: str = Query("", description="错误信息"),
    db: Session = Depends(get_db),
):
    """
    懒猫后台配置的回调地址落点。

    与 /aaa 的区别：这里不要求 captcha_ticket（懒猫不会带），
    依靠 IP 限流 + code 一次性 来防刷。
    """
    ip = _client_ip(request)
    if _rate_hit("qq_cb:%s" % ip, 10, 1800):
        return _redirect({"error": "请求过于频繁，请稍后再试"})

    if error:
        return _redirect({"error": error})

    code = (code or "").strip()
    if not code:
        return _redirect({"error": "QQ 授权未完成，请重试"})

    info = _exchange_code(code)
    if not info:
        return _redirect({"error": "QQ 授权校验失败，请重试"})

    openid = info["openid"]
    nickname = info["nickname"]

    uid = _find_uid_by_openid(db, openid)
    if uid:
        real = _issue_token_for_uid(db, uid)
        if real:
            return _redirect({"token": real})
        return _redirect({"error": "账号状态异常，请联系管理员"})

    return _redirect({
        "need_register": "1",
        "qq_ticket": make_ticket({"openid": openid, "nickname": nickname}),
        "qq_nick": nickname,
    })


@router.get("/help", response_class=HTMLResponse, include_in_schema=False)
async def qq_help():
    """中转站说明页，便于排查配置。"""
    return """
    <!doctype html><meta charset="utf-8">
    <title>QQ 登录中转站</title>
    <style>body{font-family:system-ui;padding:28px;max-width:640px;line-height:1.75;color:#222}
    code{background:#f4f4f6;padding:2px 6px;border-radius:4px}</style>
    <h2>QQ 一键登录 · 中转站</h2>
    <p>本页用于把聚合登录的 https 回调，转跳回 App 私有协议。</p>
    <p><b>回跳地址：</b><code>xiaode://qqauth?...</code></p>
    <p><b>支持参数：</b></p>
    <ul>
      <li><code>token</code> — 已绑定时直接下发的社区 token</li>
      <li><code>openid</code> — QQ 唯一标识，用于查绑定关系</li>
      <li><code>nickname</code> — QQ 昵称</li>
      <li><code>need_register=1</code> — 强制走注册补填流程</li>
      <li><code>error</code> — 错误信息，原样带回 App</li>
    </ul>
    <p>未绑定用户会收到一次性 <code>qq_ticket</code>，由 App 交回后端换取正式账号。</p>
    """


# ===================== App 侧通行证签发 =====================

@router.get("/pass", include_in_schema=False)
async def qq_pass(
    request: Request,
    captcha_token: str = Query("", description="人机验证 token"),
    captcha_answer: str = Query("", description="人机验证答案"),
    db: Session = Depends(get_db),
):
    """
    App 人机验证通过后换取通行证。

    限流：同一 IP 30 分钟内最多 3 次，含答错次数，
          防止暴力猜题把验证码表刷爆。
    """
    ip = _client_ip(request)
    if _rate_hit("qq_pass:%s" % ip, IP_LIMIT, IP_WINDOW):
        return {"code": 429, "msg": "请求过于频繁，请 30 分钟后再试", "ticket": ""}

    if not _verify_captcha(db, captcha_token, captcha_answer):
        return {"code": 1, "msg": "人机验证失败", "ticket": ""}

    # 验证通过，签发 10 分钟有效的通行证
    ticket = make_ticket({"t": "qq_pass", "ip": ip})
    return {"code": 0, "msg": "ok", "ticket": ticket}


# ================= ALIAS_ROUTES_V1 =================
# 平台（懒猫/yuucn 等）在只允许填纯域名时，会把回调拼成站点根路径。
# 这里把常见落点全部映射到 qq_callback，避免"code 到了却 401/404"。
@router.get("/", include_in_schema=False)
async def qq_callback_root(
    request: Request,
    code: str = Query("", description="平台回传的授权码"),
    type: str = Query("qq", description="登录方式"),
    error: str = Query("", description="错误信息"),
    db: Session = Depends(get_db),
):
    return await qq_callback(request=request, code=code, type=type, error=error, db=db)

