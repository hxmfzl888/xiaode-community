# -*- coding: utf-8 -*-
"""
AGG_BIND_V2：聚合登录 —— 注册（带用户名密码）+ 绑定管理

在 AGG_AUTH_V1 基础上追加：
  1. /api/agg/register2 注册（用户名+密码必填）
  2. /api/agg/binds     查询当前用户绑定了哪些平台
  3. /api/agg/bind      发起绑定（人机验证 + 限流 3 次）
  4. /api/agg/bindgo    绑定跳转智链
  5. /api/agg/bindcb    绑定回调
  6. /api/agg/unbind    解绑（需密码确认）
"""
from __future__ import annotations
from ..models import gen_uid

import json
import os
import re
from typing import Optional
from urllib.parse import urlencode

from fastapi import APIRouter, Depends, Query, Request
from fastapi.responses import HTMLResponse, RedirectResponse
from sqlalchemy import text
from sqlalchemy.orm import Session

from ..database import get_db
from ..auth import hash_password, verify_password
from .agg_auth import (
    make_ticket, read_ticket, _client_ip, _rate_hit,
    _ensure_table, _find_uid, _verify_captcha, _user_brief, _issue_token,
    _ziurl_login_url, _ziurl_userinfo, _page, _b64s,
    APP_SCHEME, ALLOWED_TYPES, RATE_LIMIT, RATE_WINDOW, PASS_TTL,
)

router = APIRouter(prefix="/api/agg", tags=["AGG_BIND_V2 聚合绑定"])

USERNAME_MIN = 3
USERNAME_MAX = 20
USERNAME_PATTERN = re.compile(r"^[A-Za-z0-9_\u4e00-\u9fa5]+$")
PASSWORD_MIN = 6


def _check_username(db: Session, username: str) -> Optional[str]:
    username = (username or "").strip()
    if len(username) < USERNAME_MIN:
        return "用户名至少 %d 个字符" % USERNAME_MIN
    if len(username) > USERNAME_MAX:
        return "用户名最多 %d 个字符" % USERNAME_MAX
    if not USERNAME_PATTERN.match(username):
        return "用户名只能包含中英文、数字和下划线"
    hit = db.execute(
        text("SELECT 1 FROM users WHERE username=:u LIMIT 1"), {"u": username}
    ).fetchone()
    if hit:
        return "该用户名已被占用，请换一个"
    return None


def _check_password(pwd: str) -> Optional[str]:
    if len(pwd or "") < PASSWORD_MIN:
        return "密码至少 %d 位" % PASSWORD_MIN
    if len(pwd) > 64:
        return "密码最多 64 位"
    return None


def _auth_uid(request: Request) -> Optional[int]:
    from ..auth import decode_token
    auth = (request.headers.get("authorization") or "").strip()
    if not auth.lower().startswith("bearer "):
        return None
    payload = decode_token(auth[7:].strip())
    if not payload:
        return None
    try:
        return int(payload.get("sub") or 0)
    except Exception:
        return None


# ══════════════ ① 注册（带用户名密码） ══════════════

@router.post("/register2")
async def agg_register2(request: Request, db: Session = Depends(get_db)):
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

    username = str(body.get("username") or "").strip()
    password = str(body.get("password") or "")

    err = _check_username(db, username)
    if err:
        return {"code": 2, "msg": err, "token": "", "user": {}}

    err = _check_password(password)
    if err:
        return {"code": 3, "msg": err, "token": "", "user": {}}

    nickname = str(body.get("nickname") or "").strip()[:20]
    if not nickname:
        nickname = str(data.get("nick") or "").strip()[:20]
    if not nickname:
        nickname = username

    avatar = str(body.get("avatar_url") or "").strip()
    if not avatar:
        avatar = str(data.get("face") or "").strip()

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
                "p": hash_password(password),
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
    return {
        "code": 0 if token else 1,
        "msg": "ok" if token else "签发凭证失败",
        "token": token or "",
        "user": _user_brief(db, user_id),
    }


# ══════════════ ② 查询绑定状态 ══════════════

@router.get("/binds")
async def agg_binds(request: Request, db: Session = Depends(get_db)):
    user_id = _auth_uid(request)
    if not user_id:
        return {"code": 401, "msg": "未登录", "binds": {}}

    _ensure_table(db)
    out = {}
    for t in ALLOWED_TYPES:
        row = db.execute(
            text(
                "SELECT social_uid, nickname, avatar, created_at, last_login "
                "FROM agg_bind WHERE type=:t AND user_id=:u LIMIT 1"
            ),
            {"t": t, "u": user_id},
        ).fetchone()
        if row:
            out[t] = {
                "bound": True,
                "nickname": row[1] or "",
                "avatar": row[2] or "",
                "created_at": str(row[3] or ""),
                "last_login": str(row[4] or ""),
            }
        else:
            out[t] = {"bound": False}

    return {"code": 0, "msg": "ok", "binds": out}


# ══════════════ ③ 发起绑定 ══════════════

@router.post("/bind")
async def agg_bind_start(request: Request, db: Session = Depends(get_db)):
    user_id = _auth_uid(request)
    if not user_id:
        return {"code": 401, "msg": "未登录", "pt": "", "bind_url": ""}

    ip = _client_ip(request)
    if _rate_hit("agg_bind:%s" % ip, RATE_LIMIT, RATE_WINDOW):
        return {"code": 429, "msg": "操作过于频繁，请 30 分钟后再试", "pt": "", "bind_url": ""}

    try:
        body = await request.json()
    except Exception:
        body = {}

    typ = str(body.get("type") or "").strip().lower()
    if typ not in ALLOWED_TYPES:
        return {"code": 1, "msg": "不支持的绑定平台", "pt": "", "bind_url": ""}

    if not _verify_captcha(db, str(body.get("token") or ""), str(body.get("answer") or "")):
        return {"code": 1, "msg": "人机验证失败，请重试", "pt": "", "bind_url": ""}

    pt = make_ticket({"t": "agg_bindpass", "uid": user_id, "typ": typ, "ip": ip}, PASS_TTL)
    bind_url = str(request.base_url).rstrip("/") + "/api/agg/bindgo?" + urlencode(
        {"pt": pt, "type": typ}
    )
    return {"code": 0, "msg": "ok", "pt": pt, "bind_url": bind_url}


# ══════════════ ④ 绑定跳转 ══════════════

@router.get("/bindgo", include_in_schema=False)
async def agg_bindgo(
    request: Request,
    typ: str = Query("qq", alias="type"),
    pt: str = Query(""),
):
    typ = typ.lower().strip()
    if typ not in ALLOWED_TYPES:
        return HTMLResponse(_page("不支持的绑定方式", "type=%s" % typ), status_code=400)

    pass_data = read_ticket(pt.strip())
    if not pass_data or pass_data.get("t") != "agg_bindpass":
        return HTMLResponse(
            _page("请先完成人机验证", "通行证无效或已过期，请返回 App 重新操作"),
            status_code=400,
        )

    cb = str(request.base_url).rstrip("/") + "/api/agg/bindcb?" + urlencode(
        {"pt": pt, "type": typ}
    )

    try:
        url = await _ziurl_login_url(typ, cb)
    except Exception as e:
        return HTMLResponse(_page("发起绑定失败", str(e)[:180]), status_code=502)

    return RedirectResponse(url, status_code=302)


# ══════════════ ⑤ 绑定回调 ══════════════

@router.get("/bindcb", include_in_schema=False)
async def agg_bindcb(
    request: Request,
    pt: str = Query(""),
    typ: str = Query("qq", alias="type"),
    code: str = Query(""),
    db: Session = Depends(get_db),
):
    typ = typ.lower().strip()

    pass_data = read_ticket(pt.strip())
    if not pass_data or pass_data.get("t") != "agg_bindpass":
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"bind_err": "通行证已失效，请重新操作"}),
            status_code=302,
        )

    user_id = int(pass_data.get("uid") or 0)
    if not user_id:
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"bind_err": "会话异常"}),
            status_code=302,
        )

    if not code:
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"bind_err": "用户取消了授权"}),
            status_code=302,
        )

    try:
        info = await _ziurl_userinfo(typ, code)
    except Exception as e:
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"bind_err": "绑定失败：%s" % str(e)[:100]}),
            status_code=302,
        )

    social_uid = str(info.get("social_uid") or "")
    nickname = str(info.get("nickname") or "").strip()
    faceimg = str(info.get("faceimg") or "").strip()

    _ensure_table(db)

    other = _find_uid(db, typ, social_uid)
    if other and other != user_id:
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({
                "bind_err": "该 %s 账号已被其他小德用户绑定"
                % ("QQ" if typ == "qq" else "GitHub")
            }),
            status_code=302,
        )

    mine = db.execute(
        text("SELECT id FROM agg_bind WHERE type=:t AND user_id=:u LIMIT 1"),
        {"t": typ, "u": user_id},
    ).fetchone()
    if mine:
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"bind_err": "你已经绑定过该平台了"}),
            status_code=302,
        )

    try:
        db.execute(
            text(
                "INSERT INTO agg_bind (type,social_uid,user_id,nickname,avatar,raw) "
                "VALUES (:t,:s,:u,:n,:a,:r)"
            ),
            {
                "t": typ, "s": social_uid, "u": user_id,
                "n": nickname, "a": faceimg,
                "r": json.dumps(info, ensure_ascii=False),
            },
        )
        db.commit()
    except Exception as e:
        db.rollback()
        return RedirectResponse(
            APP_SCHEME + "?" + urlencode({"bind_err": "保存失败：%s" % str(e)[:80]}),
            status_code=302,
        )

    return RedirectResponse(
        APP_SCHEME + "?" + urlencode({
            "bind_ok": "1",
            "type": typ,
            "nick": _b64s(nickname),
        }),
        status_code=302,
    )


# ══════════════ ⑥ 解绑 ══════════════

@router.post("/unbind")
async def agg_unbind(request: Request, db: Session = Depends(get_db)):
    user_id = _auth_uid(request)
    if not user_id:
        return {"code": 401, "msg": "未登录"}

    ip = _client_ip(request)
    if _rate_hit("agg_unbind:%s" % ip, RATE_LIMIT, RATE_WINDOW):
        return {"code": 429, "msg": "操作过于频繁，请 30 分钟后再试"}

    try:
        body = await request.json()
    except Exception:
        body = {}

    typ = str(body.get("type") or "").strip().lower()
    if typ not in ALLOWED_TYPES:
        return {"code": 1, "msg": "不支持的平台"}

    password = str(body.get("password") or "")
    if not password:
        return {"code": 1, "msg": "请输入当前密码"}

    row = db.execute(
        text("SELECT password_hash FROM users WHERE id=:i"), {"i": user_id}
    ).fetchone()
    if not row:
        return {"code": 1, "msg": "用户不存在"}
    if not verify_password(password, row[0] or ""):
        return {"code": 1, "msg": "密码错误"}

    _ensure_table(db)
    hit = db.execute(
        text("SELECT id FROM agg_bind WHERE type=:t AND user_id=:u LIMIT 1"),
        {"t": typ, "u": user_id},
    ).fetchone()
    if not hit:
        return {"code": 1, "msg": "你还没有绑定该平台"}

    total = db.execute(
        text("SELECT COUNT(*) FROM agg_bind WHERE user_id=:u"), {"u": user_id}
    ).fetchone()[0]
    if int(total) <= 1:
        return {"code": 1, "msg": "至少需要保留一种第三方绑定"}

    db.execute(
        text("DELETE FROM agg_bind WHERE type=:t AND user_id=:u"),
        {"t": typ, "u": user_id},
    )
    db.commit()
    return {"code": 0, "msg": "已解绑"}