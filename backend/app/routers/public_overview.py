# -*- coding: utf-8 -*-
"""
PUBLIC_OVERVIEW_V1 —— 公开只读统计接口
给发布页 example.com 的「社区总览」用

只返回 4 个数字，无任何敏感信息：
  用户数量 / 帖子数量 / 应用数量 / 资源数量

无需登录，允许跨域（发布页是独立域名）
"""
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
from ..database import get_db
from ..models import User, Moment, AppItem, ResourceItem, Diary

router = APIRouter(prefix="/api/public", tags=["公开统计"])


@router.get("/overview", summary="社区总览（公开）")
def public_overview(db: Session = Depends(get_db)):
    """
    社区总览统计 —— 发布页专用，无需鉴权
    """
    try:
        users = db.query(User).filter(User.is_banned == False).count()
    except Exception:
        users = db.query(User).count()

    try:
        moments = db.query(Moment).count()
    except Exception:
        moments = 0

    try:
        apps = db.query(AppItem).count()
    except Exception:
        apps = 0

    try:
        resources = db.query(ResourceItem).count()
    except Exception:
        resources = 0

    try:
        diaries = db.query(Diary).count()
    except Exception:
        diaries = 0

    return {
        "users": users,
        "moments": moments,
        "apps": apps,
        "resources": resources,
        "diaries": diaries,
        "updated_at": __import__("datetime").datetime.now().strftime("%Y-%m-%d %H:%M"),
    }