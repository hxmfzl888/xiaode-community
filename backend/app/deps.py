# -*- coding: utf-8 -*-
"""小德日历 API - 登录态依赖（从 Authorization: Bearer <token> 解析当前用户）"""
from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPBearer, HTTPAuthorizationCredentials
from sqlalchemy.orm import Session

from .database import get_db
from .auth import decode_token
from .models import User

bearer_scheme = HTTPBearer(auto_error=False)


def get_current_user(
    credentials: HTTPAuthorizationCredentials = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> User:
    if credentials is None or not credentials.credentials:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="未登录或缺少令牌",
            headers={"WWW-Authenticate": "Bearer"},
        )
    payload = decode_token(credentials.credentials)
    if not payload:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="令牌无效或已过期",
            headers={"WWW-Authenticate": "Bearer"},
        )
    user_id = payload.get("sub")
    user = db.query(User).filter(User.id == int(user_id)).first()
    if not user:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="用户不存在")
    # BAN_FIX_V1: 封禁统一在这里处理 —— 任何请求都会走到，不依赖重新登录
    _apply_ban_state(db, user)
    return user


def _apply_ban_state(db: Session, user: User):
    """BAN_FIX_V1: 自动解封 + 封禁拦截（统一入口）

    为什么放这里：之前只有 /auth/login 里检查 ban_until，
    用户一直保持登录态的话永远不会解封，也不会被拦。
    放在 get_current_user 里，任何一次接口调用都必然经过。
    """
    import datetime as _dt

    banned = bool(getattr(user, "is_banned", False))
    until = getattr(user, "ban_until", None)

    # ① 自动解封：已过期的限时封禁，静默恢复
    if banned and until is not None and _dt.datetime.utcnow() >= until:
        user.is_banned = False
        user.ban_reason = ""
        user.ban_until = None
        db.commit()
        db.refresh(user)
        return

    # ② 仍在封禁中：403 拦下，并把剩余时间告诉客户端，UI 才能正确显示
    if banned:
        if until is None:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="您的账号已被永久封禁：%s" % (getattr(user, "ban_reason", "") or "违反社区规范"),
            )
        left = int((until - _dt.datetime.utcnow()).total_seconds())
        if left < 0:
            left = 0
        days, rem = divmod(left, 86400)
        hours, rem = divmod(rem, 3600)
        mins = rem // 60
        if days > 0:
            left_txt = "%d 天 %d 小时" % (days, hours)
        elif hours > 0:
            left_txt = "%d 小时 %d 分钟" % (hours, mins)
        else:
            left_txt = "%d 分钟" % max(mins, 1)
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="账号已被封禁，剩余 %s 解封（解封时间 %s）" % (
                left_txt, until.strftime("%Y-%m-%d %H:%M")),
        )

def get_current_admin(current: User = Depends(get_current_user)) -> User:
    """仅管理员可通过；普通用户 403"""
    if not getattr(current, "is_admin", False):
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="需要管理员权限")
    return current


from typing import Optional

def get_current_user_optional(
    credentials: HTTPAuthorizationCredentials = Depends(bearer_scheme),
    db: Session = Depends(get_db),
):
    """可选的登录态：没带 token 返回 None，带了但无效也返回 None（不报 401）。"""
    if credentials is None or not credentials.credentials:
        return None
    payload = decode_token(credentials.credentials)
    if not payload:
        return None
    try:
        user_id = int(payload.get("sub"))
    except (TypeError, ValueError):
        return None
    return db.query(User).filter(User.id == user_id).first()
