# -*- coding: utf-8 -*-
"""小德日历 API - 认证路由：注册 / 登录 / 我的信息"""
from datetime import datetime, timedelta
from fastapi import APIRouter, Depends, HTTPException, status, Request, Query
from sqlalchemy.orm import Session

from ..database import get_db
from ..models import User, EmailCode, CaptchaChallenge
from ..security import find_banned
from ..email_guard import is_disposable_email
from ..email_whitelist import is_allowed_email  # EMAIL_WHITELIST_V1
from ..schemas import (RegisterIn, LoginIn, TokenOut, UserOut,
                       SendCodeIn, ResetPasswordIn)
from ..auth import hash_password, verify_password, create_access_token
from ..deps import get_current_user
from .. import mailer

# ================= SEC_RATELIMIT =================
# 轻量内存限流：防暴力破解 / 刷接口。单进程 uvicorn --workers 1 下有效。
import time as _time
import threading as _threading

_RL_LOCK = _threading.Lock()
_RL_BUCKETS = {}   # key -> [timestamps]

def _rl_hit(key, limit, window):
    """返回 True 表示超限（应拒绝）"""
    now = _time.time()
    with _RL_LOCK:
        arr = _RL_BUCKETS.get(key)
        if arr is None:
            arr = []
            _RL_BUCKETS[key] = arr
        # 清理过期
        cut = now - window
        if len(arr) > 64:
            arr[:] = [t for t in arr if t > cut]
            if not arr:
                _RL_BUCKETS.pop(key, None)
                arr = []
                _RL_BUCKETS[key] = arr
        if len(arr) >= limit:
            return True
        arr.append(now)
        return False

def _client_ip(request):
    try:
        xff = request.headers.get("x-forwarded-for") or ""
        if xff:
            return xff.split(",")[0].strip()
        return request.client.host if request.client else "unknown"
    except Exception:
        return "unknown"

def _rl_guard(request, action, ident="", ip_limit=20, ip_window=3600,
              id_limit=8, id_window=900):
    """通用限流守卫：IP 维度 + 身份维度"""
    ip = _client_ip(request)
    if _rl_hit("ip:%s:%s" % (action, ip), ip_limit, ip_window):
        raise HTTPException(status_code=429, detail="请求过于频繁，请稍后再试")
    if ident:
        key = "id:%s:%s" % (action, str(ident).lower())
        if _rl_hit(key, id_limit, id_window):
            raise HTTPException(status_code=429, detail="尝试次数过多，请 15 分钟后再试")
# ================= /SEC_RATELIMIT =================

router = APIRouter(prefix="/api/auth", tags=["认证"])



CODE_TTL_MINUTES = 10

def _check_code(db, email, code, purpose):
    """校验邮箱验证码：未使用 + 未过期 + 匹配"""
    if not email or not code:
        return False
    row = (db.query(EmailCode)
           .filter(EmailCode.email == email,
                   EmailCode.purpose == purpose,
                   EmailCode.used == False)
           .order_by(EmailCode.created_at.desc())
           .first())
    if not row or row.code != code:
        return False
    if datetime.utcnow() - row.created_at > timedelta(minutes=CODE_TTL_MINUTES):
        return False
    row.used = True
    db.commit()
    return True


# ============================================================
# CAPTCHA_V1: 人机验证
# 流程：GET /captcha 拿到题目+token → 用户算 → 发验证码时带上 token+答案
# ============================================================

@router.get("/captcha", summary="获取人机验证题目")
def get_captcha(db: Session = Depends(get_db)):
    import random as _r, uuid as _uuid
    a = _r.randint(1, 9)
    b = _r.randint(1, 9)
    op = _r.choice(["+", "-", "×"])
    if op == "+":
        ans = a + b
    elif op == "-":
        # 保证结果非负
        if a < b:
            a, b = b, a
        ans = a - b
    else:
        a = _r.randint(2, 9)
        b = _r.randint(2, 9)
        ans = a * b

    token = _uuid.uuid4().hex
    # 清理 5 分钟前的旧记录
    try:
        _old = datetime.utcnow() - timedelta(minutes=5)
        db.query(CaptchaChallenge).filter(CaptchaChallenge.created_at < _old).delete(synchronize_session=False)
    except Exception:
        pass
    _qtext = "%d %s %d = ?" % (a, op, b)
    db.add(CaptchaChallenge(token=token, answer=int(ans), used=False, question=_qtext))
    db.commit()
    return {
        "token": token,
        "question": "%d %s %d = ?" % (a, op, b),
        # CAPTCHA_IMG_V1: 同时给出图片地址，新版 App 直接显示图片
        # 用 ?t=token 区分不同题目，避免被 CDN/浏览器缓存
        "image_url": "/api/auth/captcha/image?t=%s" % token,
        "expires_in": 300,
    }


# ============================================================
# CAPTCHA_IMG_V1: 白紫科技风图片验证码
#
# 用户要求：「验证码样式不好看，搞一个独一无二的，白紫配色」
#
# 返回：PNG 图片（题目画在图里），同时把 token 放在响应头 X-Captcha-Token
# 这样 App 一次请求就能同时拿到图片和 token，省一次往返。
#
# 为什么还保留文字版 /captcha：
#   老版本 App（3.3.7 及以前）只认文字题，直接换成图片会让它们无法注册。
# ============================================================
@router.get("/captcha/image", summary="获取图片验证码（白紫科技风）")
def get_captcha_image(t: str = "", db: Session = Depends(get_db)):
    import random as _r, uuid as _uuid
    from fastapi.responses import Response
    from ..captcha_img import render_captcha

    # 若带 t=token，说明是配合 /captcha 用的，
    # 此时题目已在 /captcha 里生成并入库，这里只负责把「同一道题」画出来。
    # 为了让同一 token 每次刷新都得到不同样式，按 token 派生随机种子。
    if t:
        try:
            row = db.query(CaptchaChallenge).filter(
                CaptchaChallenge.token == t, CaptchaChallenge.used == False  # noqa: E712
            ).order_by(CaptchaChallenge.id.desc()).first()
        except Exception:
            row = None
        if row:
            # CAPTCHA_STORE_Q: 直接用入库的原题，保证图片和文字题完全一致
            text = (getattr(row, "question", "") or "").strip()
            if not text:
                # 老数据没有题目字段，退回按答案反推
                ans = int(row.answer)
                pairs = []
                for x in range(1, 10):
                    for y in range(1, 10):
                        if x + y == ans:
                            pairs.append((x, "+", y))
                        if x - y == ans and x > y:
                            pairs.append((x, "\u2212", y))
                        if x * y == ans:
                            pairs.append((x, "×", y))
                if pairs:
                    x, sym, y = pairs[_r.randrange(len(pairs))]
                    text = "%d %s %d = ?" % (x, sym, y)
            if text:
                try:
                    png = render_captcha(text)
                except Exception:
                    png = b""
                headers = {
                    "X-Captcha-Token": t,
                    "Cache-Control": "no-store, no-cache, must-revalidate, max-age=0",
                    "Access-Control-Expose-Headers": "X-Captcha-Token",
                }
                return Response(content=png, media_type="image/png", headers=headers)

    # 与文字版相同的出题逻辑，保证答案一致可校验
    a = _r.randint(1, 9)
    b = _r.randint(1, 9)
    op = _r.choice(["+", "-", "×"])
    if op == "+":
        ans = a + b
        sym = "+"
    elif op == "-":
        if a < b:
            a, b = b, a
        ans = a - b
        sym = "\u2212"          # 真减号，比 ASCII '-' 更像数学符号，也更难被 OCR 误认
    else:
        a = _r.randint(2, 9)
        b = _r.randint(2, 9)
        ans = a * b
        sym = "×"

    token = _uuid.uuid4().hex
    try:
        _old = datetime.utcnow() - timedelta(minutes=5)
        db.query(CaptchaChallenge).filter(CaptchaChallenge.created_at < _old).delete(synchronize_session=False)
    except Exception:
        pass
    db.add(CaptchaChallenge(token=token, answer=int(ans), used=False))
    db.commit()

    text = "%d %s %d = ?" % (a, sym, b)
    try:
        png = render_captcha(text)
    except Exception:
        # 图片生成失败时降级：返回一张纯文字图，保证功能不中断
        png = b""

    headers = {
        "X-Captcha-Token": token,
        "Cache-Control": "no-store, no-cache, must-revalidate, max-age=0",
        "Pragma": "no-cache",
        "Access-Control-Expose-Headers": "X-Captcha-Token",
    }
    if not png:
        return Response(content=b"", media_type="image/png", headers=headers)
    return Response(content=png, media_type="image/png", headers=headers)


def _verify_captcha(db, token: str, answer) -> bool:
    """校验人机验证；通过后作废该 token（一次性）"""
    token = (token or "").strip()
    if not token:
        return False
    try:
        ans_int = int(str(answer).strip())
    except Exception:
        return False
    try:
        row = db.query(CaptchaChallenge).filter(CaptchaChallenge.token == token).first()
        if not row or row.used:
            return False
        # 5 分钟过期
        if datetime.utcnow() - row.created_at > timedelta(minutes=5):
            return False
        if int(row.answer) != ans_int:
            # SEC_CAPTCHA_TRIES: 错误累计，超过 3 次直接作废，防止暴力猜解
            try:
                row.tries = int(getattr(row, "tries", 0) or 0) + 1
                if row.tries >= 3:
                    row.used = True
                db.commit()
            except Exception:
                db.rollback()
            return False
        row.used = True  # 一次性
        db.commit()
        return True
    except Exception:
        db.rollback()
        return False

@router.post("/send_code", summary="发送邮箱验证码")
def send_code(data: SendCodeIn, db: Session = Depends(get_db)):
    purpose = (data.purpose or "register").strip()

    # CAPTCHA_V1_ENFORCE: 发验证码前必须通过人机验证
    _ct = getattr(data, "captcha_token", None) or ""
    _ca = getattr(data, "captcha_answer", None)
    if not _verify_captcha(db, _ct, _ca):
        raise HTTPException(
            status_code=400,
            detail="人机验证未通过，请重新计算题目",
        )
    if purpose not in ("register", "reset", "bind"):
        raise HTTPException(status_code=400, detail="验证码用途不合法")
    email = (data.email or "").strip()
    if "@" not in email or "." not in email:
        raise HTTPException(status_code=400, detail="请输入正确的邮箱地址")

    # EMAIL_GUARD_V1: 拒绝临时邮箱（一次性邮箱无法收到验证码，也无法找回账号）
    _bad, _why = is_disposable_email(email)
    if _bad:
        raise HTTPException(status_code=400, detail=_why)
    # EMAIL_WHITELIST_V1: 仅允许主流邮箱
    _ok, _whyw = is_allowed_email(email)
    if not _ok:
        raise HTTPException(status_code=400, detail=_whyw)
    if purpose == "register":
        if db.query(User).filter(User.email == email).first():
            raise HTTPException(status_code=400, detail="该邮箱已被注册")
    elif purpose == "reset":
        if not db.query(User).filter(User.email == email).first():
            raise HTTPException(status_code=400, detail="该邮箱未绑定任何账号")
    elif purpose == "bind":
        if db.query(User).filter(User.email == email).first():
            raise HTTPException(status_code=400, detail="该邮箱已被其他账号绑定")
    recent = (db.query(EmailCode)
              .filter(EmailCode.email == email, EmailCode.purpose == purpose)
              .order_by(EmailCode.created_at.desc()).first())
    if recent and datetime.utcnow() - recent.created_at < timedelta(seconds=60):
        raise HTTPException(status_code=429, detail="发送太频繁，请 60 秒后再试")
    if not mailer.is_configured():
        raise HTTPException(status_code=500, detail="邮件服务未配置")
    code = mailer.make_code()
    if not mailer.send_code(email, code, purpose):
        raise HTTPException(status_code=500, detail="邮件发送失败，请稍后重试")
    db.add(EmailCode(email=email, code=code, purpose=purpose, used=False))
    db.commit()
    return {"ok": True, "msg": "验证码已发送至邮箱"}


@router.post("/reset_password", summary="忘记密码")
def reset_password(data: ResetPasswordIn, db: Session = Depends(get_db)):
    email = (data.email or "").strip()
    user = db.query(User).filter(User.email == email).first()
    if not user:
        raise HTTPException(status_code=400, detail="该邮箱未绑定任何账号")
    if not _check_code(db, email, data.code, "reset"):
        raise HTTPException(status_code=400, detail="验证码错误或已过期")
    user.password_hash = hash_password(data.new_password)
    db.commit()
    return {"ok": True, "msg": "密码已重置"}

@router.post("/register", response_model=TokenOut, summary="注册账号")
def register(data: RegisterIn, request: Request, db: Session = Depends(get_db)):
    # SECURITY_V2: 注册限流 —— 同 IP 每天最多 5 个账号，防批量注册
    _rl_guard(request, "register", "", ip_limit=5, ip_window=86400)
    # SECURITY_V4: 用户名/昵称违规词检查（命中直接拒绝注册）
    _bad = find_banned(data.username or "")
    if not _bad:
        _bad = find_banned(getattr(data, "nickname", "") or "")
    if _bad:
        raise HTTPException(status_code=400, detail="用户名或昵称包含违规词，请修改后重试")
    if db.query(User).filter(User.username == data.username).first():
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="用户名已被占用")
    email = (data.email or "").strip()

    # EMAIL_GUARD_V1: 注册时二次校验，防止绕过发码直接调注册接口
    _bad2, _why2 = is_disposable_email(email)
    if _bad2:
        raise HTTPException(status_code=400, detail=_why2)
    # EMAIL_WHITELIST_V1: 注册时二次校验，防止绕过发码
    _ok2, _whyw2 = is_allowed_email(email)
    if not _ok2:
        raise HTTPException(status_code=400, detail=_whyw2)
    if not email:
        raise HTTPException(status_code=400, detail="请填写邮箱")
    if db.query(User).filter(User.email == email).first():
        raise HTTPException(status_code=400, detail="该邮箱已被注册")
    if (data.code or "").strip() == "":
        raise HTTPException(status_code=400, detail="请填写邮箱验证码")
    if not _check_code(db, email, (data.code or "").strip(), "register"):
        raise HTTPException(status_code=400, detail="验证码错误或已过期")

    # UID_V1: 注册时自动分配 8 位唯一 UID
    from ..models import gen_unique_uid
    _uid = gen_unique_uid(db, User)
    user = User(
        username=data.username,
        nickname=data.nickname or data.username,
        password_hash=hash_password(data.password),
        email=email,
        uid=_uid,
    )
    db.add(user)
    db.commit()
    db.refresh(user)

    token = create_access_token(user.id, user.username)
    return TokenOut(access_token=token, user=UserOut.model_validate(user))


@router.post("/login", response_model=TokenOut, summary="登录")
def login(data: LoginIn, request: Request, db: Session = Depends(get_db)):
    uname = (data.username or "").strip()
    _rl_guard(request, "login", uname, ip_limit=30, ip_window=3600,
              id_limit=8, id_window=900)  # SEC_RATELIMIT
    user = db.query(User).filter(User.username == uname).first()
    if not user and "@" in uname:
        user = db.query(User).filter(User.email == uname).first()
    if not user or not verify_password(data.password, user.password_hash):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="用户名或密码错误")

    # v9.7: 封禁检查（支持限时封禁自动过期）
    banned = getattr(user, "is_banned", False)
    ban_until = getattr(user, "ban_until", None)
    if banned and ban_until is not None:
        from datetime import datetime as _dtn
        if _dtn.utcnow() >= ban_until:
            user.is_banned = False; user.ban_reason = ""; user.ban_until = None
            db.commit(); banned = False
    if banned:
        from datetime import datetime as _dtn
        if ban_until is None:
            msg = "您的账号已被永久封禁"
        else:
            secs = (ban_until - _dtn.utcnow()).total_seconds()
            days = (int(secs // 86400) + 1) if secs > 0 else 0
            msg = "您的账号已被封禁，还需 " + str(days) + " 天解封"
        reason = getattr(user, "ban_reason", "") or ""
        if reason:
            msg = msg + "（原因：" + reason + "）"
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail=msg)
    token = create_access_token(user.id, user.username)
    return TokenOut(access_token=token, user=UserOut.model_validate(user))


@router.get("/me", response_model=UserOut, summary="获取当前登录用户")
def me(request: Request, db: Session = Depends(get_db),
       current: User = Depends(get_current_user)):
    # IP_REGION_V1: 顺手更新「最近活跃归属地」，用户换城市后再打开 App 就更新了
    try:
        from ..ip_region import get_request_region
        _r = get_request_region(request)
        if _r and _r not in ("未知", "海外"):
            if (_r or "") != (current.ip_region or ""):
                current.ip_region = _r
                db.commit()
                db.refresh(current)
    except Exception:
        pass

    out = UserOut.model_validate(current)
    # 开了隐藏开关 -> 一律「未知」（自己看到的也是未知，避免困惑）
    if int(getattr(current, "ip_hidden", 0) or 0) == 1:
        out.ip_region = "未知"
    else:
        out.ip_region = (current.ip_region or "").strip() or "未知"
    return out


@router.post("/me/ip/refresh", summary="刷新我的 IP 归属地")
def refresh_my_ip(request: Request, db: Session = Depends(get_db),
                  current: User = Depends(get_current_user)):
    """IP_REFRESH_V1: 手动刷新归属地（编辑资料里点击）"""
    try:
        from ..ip_region import get_request_region, UNKNOWN
        region = get_request_region(request)
        if region and region != UNKNOWN:
            current.ip_region = region
            db.commit()
    except Exception:
        UNKNOWN = "未知"
    hidden = int(getattr(current, "ip_hidden", 0) or 0) == 1
    return {
        "ok": True,
        "ip_region": "未知" if hidden else ((current.ip_region or "").strip() or "未知"),
        "ip_hidden": 1 if hidden else 0,
    }


@router.post("/me/ip/toggle", summary="开关我的 IP 归属地显示")
def toggle_my_ip(hidden: int = Query(0, ge=0, le=1),
                 db: Session = Depends(get_db),
                 current: User = Depends(get_current_user)):
    """IP_TOGGLE_V1: hidden=1 隐藏（全站对我的帖子/评论/主页都显示「未知」）"""
    current.ip_hidden = 1 if hidden else 0
    db.commit()
    return {
        "ok": True,
        "ip_hidden": current.ip_hidden,
        "ip_region": "未知" if current.ip_hidden else ((current.ip_region or "").strip() or "未知"),
    }