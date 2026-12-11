# -*- coding: utf-8 -*-
"""详情页增强：收藏 / 评分分布 / 同类推荐 / 评论点赞"""
from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy import func, desc
from sqlalchemy.orm import Session
from typing import Optional
from ..database import get_db
from ..models import (User, AppItem, AppComment, ResourceItem, ResourceComment,
                      Bookmark, CommentLike)
from ..deps import get_current_user, get_current_user_optional

router = APIRouter(prefix="/api/detail", tags=["详情页增强"])

VALID_TYPES = {"app", "resource"}

# ==================== 收藏 ====================
@router.get("/bookmark", summary="查询收藏状态")
def get_bookmark(target_type: str, target_id: int,
                 db: Session = Depends(get_db),
                 current: Optional[User] = Depends(get_current_user_optional)):
    if target_type not in VALID_TYPES:
        raise HTTPException(status_code=400, detail="类型无效")
    if not current:
        return {"bookmarked": False, "count": 0}
    q = db.query(Bookmark).filter(
        Bookmark.user_id == current.id,
        Bookmark.target_type == target_type,
        Bookmark.target_id == target_id,
    ).first()
    cnt = db.query(Bookmark).filter(
        Bookmark.target_type == target_type,
        Bookmark.target_id == target_id,
    ).count()
    return {"bookmarked": q is not None, "count": cnt}

@router.post("/bookmark", summary="切换收藏")
def toggle_bookmark(data: dict, db: Session = Depends(get_db),
                    current: User = Depends(get_current_user)):
    tt = (data.get("target_type") or "").strip()
    tid = int(data.get("target_id") or 0)
    if tt not in VALID_TYPES:
        raise HTTPException(status_code=400, detail="类型无效")
    if tid <= 0:
        raise HTTPException(status_code=400, detail="缺少目标")
    q = db.query(Bookmark).filter(
        Bookmark.user_id == current.id,
        Bookmark.target_type == tt,
        Bookmark.target_id == tid,
    ).first()
    if q:
        db.delete(q)
        db.commit()
        return {"bookmarked": False, "msg": "已取消收藏"}
    db.add(Bookmark(user_id=current.id, target_type=tt, target_id=tid))
    db.commit()
    return {"bookmarked": True, "msg": "已收藏"}

# ==================== 评分分布 ====================
@router.get("/app/{app_id}/rating", summary="应用评分汇总 + 五星分布")
def app_rating(app_id: int, db: Session = Depends(get_db)):
    rows = db.query(AppComment.rating, func.count(AppComment.id)) \
             .filter(AppComment.app_id == app_id) \
             .group_by(AppComment.rating).all()
    dist = {1: 0, 2: 0, 3: 0, 4: 0, 5: 0}
    total = 0
    ssum = 0
    for r, c in rows:
        if r and 1 <= int(r) <= 5:
            dist[int(r)] = int(c)
            total += int(c)
            ssum += int(r) * int(c)
    avg = round(ssum / total, 1) if total else 0.0
    return {"avg": avg, "count": total,
            "dist": [{"star": i, "count": dist[i]} for i in (5, 4, 3, 2, 1)]}

# ==================== 同类推荐 ====================
@router.get("/app/{app_id}/similar", summary="同类应用推荐")
def app_similar(app_id: int, limit: int = Query(10, le=30),
                db: Session = Depends(get_db)):
    cur = db.query(AppItem).filter(AppItem.id == app_id).first()
    if not cur:
        return []
    q = db.query(AppItem).filter(AppItem.status == "approved", AppItem.id != app_id)
    if cur.category:
        q = q.filter(AppItem.category == cur.category)
    rows = q.order_by(desc(AppItem.download_count)).limit(limit).all()
    if not rows and cur.category:
        rows = db.query(AppItem).filter(
            AppItem.status == "approved", AppItem.id != app_id
        ).order_by(desc(AppItem.download_count)).limit(limit).all()
    return [{
        "id": a.id, "name": a.name or "", "icon": a.icon or "",
        "version": a.version or "", "download_count": a.download_count or 0,
    } for a in rows]

@router.get("/resource/{rid}/similar", summary="同类资源推荐")
def resource_similar(rid: int, limit: int = Query(10, le=30),
                     db: Session = Depends(get_db)):
    cur = db.query(ResourceItem).filter(ResourceItem.id == rid).first()
    if not cur:
        return []
    q = db.query(ResourceItem).filter(ResourceItem.id != rid)
    cat = getattr(cur, "category", "") or ""
    if cat:
        q = q.filter(ResourceItem.category == cat)
    rows = q.order_by(desc(ResourceItem.download_count)).limit(limit).all()
    if not rows:
        rows = db.query(ResourceItem).filter(
            ResourceItem.id != rid
        ).order_by(desc(ResourceItem.download_count)).limit(limit).all()
    return [{
        "id": r.id, "name": r.title or "", "icon": getattr(r, "cover", "") or "",
        "version": "", "download_count": r.download_count or 0,
    } for r in rows]

# ==================== 评论点赞 ====================
@router.get("/comment/like", summary="查询评论点赞状态")
def get_like(ctype: str, comment_id: int, db: Session = Depends(get_db),
             current: Optional[User] = Depends(get_current_user_optional)):
    cnt = db.query(CommentLike).filter(
        CommentLike.ctype == ctype,
        CommentLike.comment_id == comment_id,
    ).count()
    liked = False
    if current:
        liked = db.query(CommentLike).filter(
            CommentLike.user_id == current.id,
            CommentLike.ctype == ctype,
            CommentLike.comment_id == comment_id,
        ).first() is not None
    return {"liked": liked, "count": cnt}

@router.post("/comment/like", summary="点赞 / 取消点赞评论")
def toggle_like(data: dict, db: Session = Depends(get_db),
                current: User = Depends(get_current_user)):
    ctype = (data.get("ctype") or "app").strip()
    cid = int(data.get("comment_id") or 0)
    if ctype not in ("app", "resource", "moment"):
        raise HTTPException(status_code=400, detail="类型无效")
    if cid <= 0:
        raise HTTPException(status_code=400, detail="缺少评论")
    q = db.query(CommentLike).filter(
        CommentLike.user_id == current.id,
        CommentLike.ctype == ctype,
        CommentLike.comment_id == cid,
    ).first()
    if q:
        db.delete(q)
        db.commit()
        liked = False
    else:
        db.add(CommentLike(user_id=current.id, ctype=ctype, comment_id=cid))
        db.commit()
        liked = True
    cnt = db.query(CommentLike).filter(
        CommentLike.ctype == ctype,
        CommentLike.comment_id == cid,
    ).count()
    return {"liked": liked, "count": cnt}

@router.get("/comment/likes", summary="批量查询评论点赞数")
def batch_likes(ctype: str, ids: str = Query(""), db: Session = Depends(get_db)):
    if not ids:
        return {}
    try:
        id_list = [int(x) for x in ids.split(",") if x.strip().isdigit()]
    except Exception:
        return {}
    if not id_list:
        return {}
    rows = db.query(CommentLike.comment_id, func.count(CommentLike.id)) \
             .filter(CommentLike.ctype == ctype, CommentLike.comment_id.in_(id_list)) \
             .group_by(CommentLike.comment_id).all()
    return {str(k): int(v) for k, v in rows}
