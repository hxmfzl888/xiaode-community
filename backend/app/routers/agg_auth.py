# -*- coding: utf-8 -*-
"""
AGG_AUTH_V1：智链聚合登录 —— App 端授权接口

流程：

    App 点「QQ 登录」
        ↓ ① POST /api/agg/pass  （人机验证通过后拿通行证 pt）
        ↓ ② 打开 /api/agg/start?type=qq&pt=xxx
        ↓ ③ 302 到智链授权页，用户在网页完成 QQ / GitHub 授权
        ↓ ④ 智链回调 /api/agg/appcb?pt=xxx&type=qq&code=xxx
        ↓ ⑤ 后端判断：
              已绑定 → 302 xiaode://agg?token=xxx&user=<b64>
              未绑定 → 302 xiaode://agg?ticket=xxx&nick=<b64>&face=<b64>
        ↓ ⑥ App 收到：
              token  → 直接写入登录态，进入主页
              ticket → 进入「完善资料」页（头像默认第三方头像，可改）
                        → 调 /api/agg/register 建号 → 返回 token

安全：
    - pt / ticket 均为 HMAC 签名，含过期时间，客户端无法伪造
    - 人机验证复用 captcha_challenges 表（与登录注册同一套）
    - 限流：同 IP 30 分钟内最多 3 次发起
"""
from __future__ import annotations
from ..models import gen_uid

import base64
import hashlib
import hmac
import json
import os
import time
from typing import Optional
from urllib.parse import urlencode

import httpx
from fastapi import APIRouter, Depends, Query, Request
from fastapi.responses import HTMLResponse, RedirectResponse
from sqlalchemy import text
from sqlalchemy.orm import Session

from ..database import get_db
from ..auth import create_access_token, hash_password

router = APIRouter(prefix="/api/agg", tags=["AGG_AUTH_V1 聚合登录"])

# ══════════════ 常量 ══════════════

ZIURL_BASE = "https://ww.ziurl.cc/connect.php"

TICKET_TTL = 1800        # 注册票据 30 分钟
PASS_TTL   = 600         # 通行证 10 分钟
RATE_LIMIT = 3           # 30 分钟内最多 3 次
RATE_WINDOW = 1800

APP_SCHEME = "xiaode://agg"
ALLOWED_TYPES = ("qq", "github")

# 智链凭证（与网页端 config.php 保持一致）
AGG_APPID  = os.getenv("AGG_APPID",  "1002")
AGG_APPKEY = os.getenv("AGG_APPKEY", "bcc1e7fe150602995e1ca2aab7c41e3a")


def _secret() -> str:
    base = os.getenv("SECRET_KEY")
    if not base:
        raise RuntimeError("必须设置环境变量 SECRET_KEY")
    return hashlib.sha256(("agg_ticket:" + base).encode()).hexdigest()


# ══════════════ 签名票据 ══════════════

def _b64e(raw: bytes) -> str:
    return base64.urlsafe_b64encode(raw).decode().rstrip("=")


def _b64d(txt: str) -> bytes:
    pad = "=" * (-len(txt) % 4)
    return base64.urlsafe_b64decode(txt + pad)


def make_ticket(payload: dict, ttl: int = TICKET_TTL) -> str:
    body = dict(payload)
    body["exp"] = int(time.time()) + ttl
    body["n"] = os.urandom(6).hex()
    raw = json.dumps(body, separators=(",", ":"), ensure_ascii=False).encode()
    sig = hmac.new(_secret().encode(), raw, hashlib.sha256).digest()[:16]
    return _b64e(raw) + "." + _b64e(sig)


def read_ticket(ticket: str) -> Optional[dict]:
    try:
        left, right = ticket.split(".", 1)
        raw = _b64d(left)
        sig = _b64d(right)
        expect = hmac.new(_secret().encode(), raw, hashlib.sha256).digest()[:16]
        if not hmac.compare_digest(sig, expect):
            return None
        data = json.loads(raw)
        if int(data.get("exp", 0)) < int(time.time()):
            return None
        return data
    except Exception:
        return None


# ══════════════ 工具 ══════════════

_RATE_BUCKET: dict[str, list] = {}


def _client_ip(request: Request) -> str:
    fwd = request.headers.get("x-forwarded-for", "")
    if fwd:
        return fwd.split(",")[0].strip()
    real = request.headers.get("x-real-ip", "")
    if real:
        return real.strip()
    return request.client.host if request.client else "unknown"


def _rate_hit(key: str, limit: int, window: int) -> bool:
    now = time.time()
    bucket = _RATE_BUCKET.setdefault(key, [])
    bucket[:] = [t for t in bucket if now - t < window]
    if len(bucket) >= limit:
        return True
    bucket.append(now)
    return False


def _ensure_table(db: Session) -> None:
    db.execute(text("""
        CREATE TABLE IF NOT EXISTS agg_bind (
            id          INTEGER PRIMARY KEY AUTOINCREMENT,
            type        TEXT NOT NULL,
            social_uid  TEXT NOT NULL,
            user_id     INTEGER NOT NULL,
            nickname    TEXT DEFAULT '',
            avatar      TEXT DEFAULT '',
            raw         TEXT DEFAULT '',
            created_at  TEXT DEFAULT CURRENT_TIMESTAMP,
            last_login  TEXT DEFAULT CURRENT_TIMESTAMP,
            UNIQUE(type, social_uid)
        )
    """))
    db.commit()


def _find_uid(db: Session, typ: str, social_uid: str) -> Optional[int]:
    row = db.execute(
        text("SELECT user_id FROM agg_bind WHERE type=:t AND social_uid=:s LIMIT 1"),
        {"t": typ, "s": social_uid},
    ).fetchone()
    return int(row[0]) if row else None


def _verify_captcha(db: Session, token: str, answer: str) -> bool:
    """复用 qq_relay 的验证码校验逻辑（同一张 captcha_challenges 表）"""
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
            row.used = True
        db.commit()
        return ok
    except Exception:
        try:
            db.rollback()
        except Exception:
            pass
        return False


async def _ziurl_login_url(typ: str, redirect_uri: str) -> str:
    params = {
        "act": "login", "appid": AGG_APPID, "appkey": AGG_APPKEY,
        "type": typ, "redirect_uri": redirect_uri,
    }
    async with httpx.AsyncClient(timeout=15.0, verify=False) as cli:
        r = await cli.get(ZIURL_BASE, params=params)
        data = r.json()
    if int(data.get("code", -1)) != 0 or not data.get("url"):
        raise RuntimeError("智链返回异常：%s" % (data.get("msg") or r.text[:200]))
    return data["url"]


async def _ziurl_userinfo(typ: str, code: str) -> dict:
    params = {
        "act": "callback", "appid": AGG_APPID, "appkey": AGG_APPKEY,
        "type": typ, "code": code,
    }
    async with httpx.AsyncClient(timeout=15.0, verify=False) as cli:
        r = await cli.get(ZIURL_BASE, params=params)
        data = r.json()
    if int(data.get("code", -1)) != 0:
        raise RuntimeError("智链换用户信息失败：%s" % (data.get("msg") or r.text[:200]))
    if not data.get("social_uid"):
        raise RuntimeError("智链没有返回 social_uid")
    return data


def _user_brief(db: Session, uid: int) -> dict:
    row = db.execute(
        text("SELECT id,nickname,username,avatar,uid,bio FROM users WHERE id=:i"),
        {"i": uid},
    ).fetchone()
    if not row:
        return {}
    return {
        "id": row[0], "nickname": row[1] or "", "username": row[2] or "",
        "avatar": row[3] or "", "uid": row[4], "bio": row[5] or "",
    }


def _issue_token(db: Session, uid: int) -> Optional[str]:
    """签发正式 token（必须带 username，与项目 create_access_token 一致）"""
    try:
        row = db.execute(
            text("SELECT username FROM users WHERE id=:i"), {"i": uid}
        ).fetchone()
        username = (row[0] if row else "") or ""
        return create_access_token(uid, username)
    except Exception:
        return None


def _b64s(s: str) -> str:
    return base64.urlsafe_b64encode(s.encode()).decode().rstrip("=")


# ══════════════ ① 申请通行证 ══════════════

@router.post("/pass")
async def agg_pass(request: Request, db: Session = Depends(get_db)):
    """
    人机验证通过后换取通行证 pt。
    请求体：{ "token": "<captcha token>", "answer": "<答案>" }
    返回：  { "code":0, "pt":"...", "msg":"ok" }
    """
    ip = _client_ip(request)

    if _rate_hit("agg_pass:%s" % ip, RATE_LIMIT, RATE_WINDOW):
        return {"code": 429, "msg": "操作过于频繁，请 30 分钟后再试", "pt": ""}

    try:
        body = await request.json()
    except Exception:
        body = {}

    token = str(body.get("token") or "").strip()
    answer = str(body.get("answer") or "").strip()

    if not _verify_captcha(db, token, answer):
        return {"code": 1, "msg": "人机验证失败，请重试", "pt": ""}

    pt = make_ticket({"t": "agg_pass", "ip": ip}, PASS_TTL)
    return {"code": 0, "msg": "ok", "pt": pt}


# ══════════════ ② 发起授权 ══════════════

@router.get("/start", include_in_schema=False)
async def agg_start(
    request: Request,
    typ: str = Query("qq", alias="type"),
    pt: str = Query(""),
):
    """
    App 打开本地址 → 302 到智链授权页。
    """
    typ = typ.lower().strip()
    if typ not in ALLOWED_TYPES:
        return HTMLResponse(_page("不支持的登录方式", "type=%s" % typ), status_code=400)

    pass_data = read_ticket(pt.strip())
    if not pass_data or pass_data.get("t") != "agg_pass":
        return HTMLResponse(
            _page("请先完成人机验证", "通行证无效或已过期，请返回 App 重新操作"),
            status_code=400,
        )

    ip = _client_ip(request)
    if _rate_hit("agg_start:%s" % ip, RATE_LIMIT, RATE_WINDOW):
        return HTMLResponse(
            _page("操作过于频繁", "30 分钟内最多尝试 %d 次，请稍后再试" % RATE_LIMIT),
            status_code=429,
        )

    cb = str(request.base_url).rstrip("/") + "/api/agg/appcb?" + urlencode(
        {"pt": pt, "type": typ}
    )

    try:
        url = await _ziurl_login_url(typ, cb)
    except Exception as e:
        return HTMLResponse(_page("发起登录失败", str(e)[:180]), status_code=502)

    return RedirectResponse(url, status_code=302)


# ══════════════ ③ 智链回调 ══════════════

@router.get("/appcb", include_in_schema=False)
async def agg_appcb(
    request: Request,
    pt: str = Query(""),
    typ: str = Query("qq", alias="type"),
    code: str = Query(""),
    db: Session = Depends(get_db),
):
    typ = typ.lower().strip()
    code = code.strip()

    pass_data = read_ticket(pt.strip())
    if not pass_data or pass_data.get("t") != "agg_pass":
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"err": "通行证已失效，请重新登录"}),
            status_code=302,
        )

    if not code:
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"err": "用户取消了授权"}),
            status_code=302,
        )

    if typ not in ALLOWED_TYPES:
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"err": "不支持的登录方式"}),
            status_code=302,
        )

    try:
        info = await _ziurl_userinfo(typ, code)
    except Exception as e:
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"err": "登录失败：%s" % str(e)[:100]}),
            status_code=302,
        )

    social_uid = str(info.get("social_uid") or "")
    nickname   = str(info.get("nickname") or "").strip()
    faceimg    = str(info.get("faceimg") or "").strip()

    _ensure_table(db)
    uid = _find_uid(db, typ, social_uid)

    # ═══ 已绑定 → 直接发 token ═══
    if uid:
        ban = db.execute(
            text("SELECT is_banned, ban_reason FROM users WHERE id=:i"), {"i": uid}
        ).fetchone()
        if ban and ban[0]:
            reason = ban[1] or ""
            return RedirectResponse(
                APP_SCHEME + "?" + urlencode({
                    "err": "账号已被封禁" + ("：" + reason if reason else "")
                }),
                status_code=302,
            )

        token = _issue_token(db, uid)
        if not token:
            return RedirectResponse(
                APP_SCHEME + "?" + urlencode({"err": "签发登录凭证失败，请重试"}),
                status_code=302,
            )

        db.execute(
            text(
                "UPDATE agg_bind SET last_login=CURRENT_TIMESTAMP, nickname=:n, "
                "avatar=:a, raw=:r WHERE type=:t AND social_uid=:s"
            ),
            {"n": nickname, "a": faceimg,
             "r": json.dumps(info, ensure_ascii=False), "t": typ, "s": social_uid},
        )
        db.commit()

        user = _user_brief(db, uid)

        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({
                "token": token,
                "user": _b64s(json.dumps(user, ensure_ascii=False)),
                "type": typ,
            }),
            status_code=302,
        )

    # ═══ 未绑定 → 发注册票据 ═══
    ticket = make_ticket({
        "t": "agg_reg", "typ": typ, "uid": social_uid,
        "nick": nickname, "face": faceimg,
    })

    return RedirectResponse(
        APP_SCHEME + "?" + urlencode({
            "ticket": ticket,
            "type": typ,
            "nick": _b64s(nickname),
            "face": _b64s(faceimg),
        }),
        status_code=302,
    )


# ══════════════ ④ 用票据建号 ══════════════

@router.post("/register")
async def agg_register(request: Request, db: Session = Depends(get_db)):
    """
    App 完善资料后调用。
    请求体：
      { "ticket":"...", "nickname":"可选", "avatar":"可选头像URL" }
    返回：
      { "code":0, "token":"...", "user":{...} }
    """
    try:
        body = await request.json()
    except Exception:
        body = {}

    data = read_ticket(str(body.get("ticket") or "").strip())
    if not data or data.get("t") != "agg_reg":
        return {"code": 1, "msg": "票据无效或已过期，请重新登录", "token": "", "user": {}}

    typ = str(data.get("typ") or "")
    social_uid = str(data.get("uid") or "")
    if typ not in ALLOWED_TYPES or not social_uid:
        return {"code": 1, "msg": "票据内容异常", "token": "", "user": {}}

    _ensure_table(db)

    exist = _find_uid(db, typ, social_uid)
    if exist:
        token = _issue_token(db, exist)
        return {
            "code": 0 if token else 1,
            "msg": "ok" if token else "签发失败",
            "token": token or "",
            "user": _user_brief(db, exist),
        }

    # 昵称：用户填的 > 第三方昵称 > 兜底
    nickname = str(body.get("nickname") or "").strip()[:20]
    if not nickname:
        nickname = str(data.get("nick") or "").strip()[:20]
    if not nickname:
        nickname = ("QQ用户" if typ == "qq" else "GitHub用户") + social_uid[:6]

    # 头像：用户选的 > 第三方头像
    avatar = str(body.get("avatar") or "").strip()
    if not avatar:
        avatar = str(data.get("face") or "").strip()

    # 昵称去重
    base_nick = nickname
    n = 1
    while db.execute(
        text("SELECT 1 FROM users WHERE nickname=:n LIMIT 1"), {"n": nickname}
    ).fetchone():
        suffix = "_%d" % n
        nickname = base_nick[:max(1, 20 - len(suffix))] + suffix
        n += 1
        if n > 999:
            nickname = base_nick[:16] + "_" + os.urandom(2).hex()
            break

    # 用户名去重
    username = "%s_%s" % (typ, hashlib.md5((typ + ":" + social_uid).encode()).hexdigest()[:12])
    base_user = username
    k = 1
    while db.execute(
        text("SELECT 1 FROM users WHERE username=:u LIMIT 1"), {"u": username}
    ).fetchone():
        username = "%s_%d" % (base_user, k)
        k += 1

    # UID_FIX_V1: 随机生成 1xxxxxxx 的 8 位 UID（并检查占用）
    new_uid = None
    for _ in range(50):
        cand = gen_uid()
        taken = db.execute(
            text("SELECT 1 FROM users WHERE uid=:u LIMIT 1"), {"u": cand}
        ).fetchone()
        if not taken:
            new_uid = cand
            break
    if new_uid is None:
        new_uid = "1" + str(int(__import__("time").time() * 1000))[-7:]

    try:
        db.execute(
            text(
                "INSERT INTO users (username,nickname,password_hash,created_at,uid,avatar,"
                "is_admin,is_banned,avatar_status,honor_status) "
                "VALUES (:u,:n,:p,CURRENT_TIMESTAMP,:uid,:a,0,0,'approved','none')"
            ),
            {
                "u": username, "n": nickname,
                "p": hash_password(os.urandom(16).hex()),
                "uid": new_uid, "a": avatar,
            },
        )
        row = db.execute(
            text("SELECT id FROM users WHERE username=:u"), {"u": username}
        ).fetchone()
        user_id = int(row[0])

        db.execute(
            text(
                "INSERT INTO agg_bind (type,social_uid,user_id,nickname,avatar,raw) "
                "VALUES (:t,:s,:u,:n,:a,:r)"
            ),
            {
                "t": typ, "s": social_uid, "u": user_id,
                "n": nickname, "a": avatar,
                "r": json.dumps(data, ensure_ascii=False),
            },
        )
        db.commit()
    except Exception as e:
        db.rollback()
        return {"code": 1, "msg": "创建账号失败：%s" % str(e)[:100], "token": "", "user": {}}

    token = _issue_token(db, user_id)
    if not token:
        return {
            "code": 1, "msg": "签发凭证失败",
            "token": "", "user": _user_brief(db, user_id),
        }

    return {"code": 0, "msg": "ok", "token": token, "user": _user_brief(db, user_id)}


# ══════════════ ⑤ 页面 ══════════════

def _page(title: str, detail: str = "") -> str:
    return """<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>%s</title>
<style>
body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;
background:#0B0A10;color:#F5F3FF;padding:24px;
font-family:-apple-system,"PingFang SC","Microsoft YaHei",sans-serif}
.c{max-width:340px;background:#15121F;border:1px solid #2A2440;border-radius:18px;
padding:32px 26px;text-align:center}
.i{font-size:42px;margin-bottom:14px}
h1{font-size:18px;margin:0 0 10px;color:#F87171}
p{font-size:13px;color:#8B84A8;line-height:1.7;margin:0;word-break:break-all}
</style></head><body>
<div class="c"><div class="i">⚠️</div><h1>%s</h1><p>%s</p></div>
</body></html>""" % (title, title, detail or "请返回 App 重试")