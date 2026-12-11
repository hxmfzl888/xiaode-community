# -*- coding: utf-8 -*-
"""POPUP_MULTI_V1: App 弹窗管理（多条，仿 iOS 风格）"""
from datetime import datetime
from typing import Optional
from fastapi import APIRouter, Depends, HTTPException, UploadFile, File
from pydantic import BaseModel
from sqlalchemy.orm import Session
import os, uuid

from ..database import get_db
from ..models import User, Popup, UserPopupSeen
from ..deps import get_current_admin
from app.img_compress import compress_image  # APP_IMG_COMPRESS_V1

router = APIRouter(prefix="/api/popup", tags=["App弹窗"])

POPUP_IMG_DIR = "/opt/xiaode-api/uploads/popup"
os.makedirs(POPUP_IMG_DIR, exist_ok=True)


class PopupIn(BaseModel):
    enabled: bool = True
    title: str = ""
    content: str = ""
    image: str = ""
    btn1_text: str = ""
    btn1_action: str = "close"
    btn1_url: str = ""
    btn2_text: str = ""
    btn2_action: str = "close"
    btn2_url: str = ""
    force_exit: bool = False
    priority: int = 0
    target: str = "all"
    once: bool = False
    start_at: Optional[str] = None
    end_at: Optional[str] = None


def _parse_dt(v):
    if not v:
        return None
    try:
        return datetime.fromisoformat(str(v).replace("Z", "").replace("T", " "))
    except Exception:
        return None


def _out(p: Popup):
    return {
        "id": p.id,
        "enabled": bool(p.enabled),
        "title": p.title or "",
        "content": p.content or "",
        "image": p.image or "",
        "btn1_text": p.btn1_text or "",
        "btn1_action": p.btn1_action or "close",
        "btn1_url": p.btn1_url or "",
        "btn2_text": p.btn2_text or "",
        "btn2_action": p.btn2_action or "close",
        "btn2_url": p.btn2_url or "",
        "force_exit": bool(p.force_exit),
        "priority": p.priority or 0,
        "target": p.target or "all",
        "once": bool(p.once),
        "start_at": p.start_at.isoformat() if p.start_at else "",
        "end_at": p.end_at.isoformat() if p.end_at else "",
        "created_at": p.created_at.isoformat() if p.created_at else "",
    }


# ==================== App 端：拉取要弹的窗 ====================
@router.get("/active", summary="App 拉取当前该弹的弹窗（公开）")
def active_popup(db: Session = Depends(get_db)):
    now = datetime.utcnow()
    rows = (
        db.query(Popup)
        .filter(Popup.enabled == True)
        .order_by(Popup.priority.desc(), Popup.id.desc())
        .all()
    )
    for p in rows:
        if p.start_at and p.start_at > now:
            continue
        if p.end_at and p.end_at < now:
            continue
        return {"popup": _out(p)}
    return {"popup": None}


# ==================== 管理端：列表 ====================
@router.get("/list", summary="弹窗列表（管理员）")
def popup_list(db: Session = Depends(get_db), admin: User = Depends(get_current_admin)):
    rows = db.query(Popup).order_by(Popup.priority.desc(), Popup.id.desc()).all()
    return {"items": [_out(p) for p in rows], "total": len(rows)}


@router.get("/{pid}", summary="弹窗详情（管理员）")
def popup_get(pid: int, db: Session = Depends(get_db), admin: User = Depends(get_current_admin)):
    p = db.query(Popup).filter(Popup.id == pid).first()
    if not p:
        raise HTTPException(status_code=404, detail="弹窗不存在")
    return _out(p)


# ==================== 管理端：新增 ====================
@router.post("", summary="新建弹窗（管理员）")
def popup_create(data: PopupIn, db: Session = Depends(get_db),
                 admin: User = Depends(get_current_admin)):
    p = Popup(
        enabled=data.enabled, title=data.title, content=data.content, image=data.image,
        btn1_text=data.btn1_text, btn1_action=data.btn1_action, btn1_url=data.btn1_url,
        btn2_text=data.btn2_text, btn2_action=data.btn2_action, btn2_url=data.btn2_url,
        force_exit=data.force_exit, priority=data.priority, target=data.target,
        once=data.once, start_at=_parse_dt(data.start_at), end_at=_parse_dt(data.end_at),
    )
    db.add(p)
    db.commit()
    db.refresh(p)
    return _out(p)


# ==================== 管理端：修改 ====================
@router.put("/{pid}", summary="修改弹窗（管理员）")
def popup_update(pid: int, data: PopupIn, db: Session = Depends(get_db),
                 admin: User = Depends(get_current_admin)):
    p = db.query(Popup).filter(Popup.id == pid).first()
    if not p:
        raise HTTPException(status_code=404, detail="弹窗不存在")
    p.enabled = data.enabled
    p.title = data.title
    p.content = data.content
    p.image = data.image
    p.btn1_text = data.btn1_text
    p.btn1_action = data.btn1_action
    p.btn1_url = data.btn1_url
    p.btn2_text = data.btn2_text
    p.btn2_action = data.btn2_action
    p.btn2_url = data.btn2_url
    p.force_exit = data.force_exit
    p.priority = data.priority
    p.target = data.target
    p.once = data.once
    p.start_at = _parse_dt(data.start_at)
    p.end_at = _parse_dt(data.end_at)
    db.commit()
    db.refresh(p)
    return _out(p)


# ==================== 管理端：删除 ====================
@router.delete("/{pid}", summary="删除弹窗（管理员）")
def popup_delete(pid: int, db: Session = Depends(get_db),
                 admin: User = Depends(get_current_admin)):
    p = db.query(Popup).filter(Popup.id == pid).first()
    if not p:
        raise HTTPException(status_code=404, detail="弹窗不存在")
    db.query(UserPopupSeen).filter(UserPopupSeen.popup_id == pid).delete()
    db.delete(p)
    db.commit()
    return {"ok": True}


# ==================== 管理端：启用/停用 ====================
@router.post("/{pid}/toggle", summary="切换启用状态（管理员）")
def popup_toggle(pid: int, db: Session = Depends(get_db),
                 admin: User = Depends(get_current_admin)):
    p = db.query(Popup).filter(Popup.id == pid).first()
    if not p:
        raise HTTPException(status_code=404, detail="弹窗不存在")
    p.enabled = not bool(p.enabled)
    db.commit()
    return {"ok": True, "enabled": bool(p.enabled)}


# ==================== 上传配图 ====================
@router.post("/upload_image", summary="上传弹窗配图（管理员）")
def popup_upload_image(file: UploadFile = File(...), db: Session = Depends(get_db),
                       admin: User = Depends(get_current_admin)):
    ext = (file.filename or "").rsplit(".", 1)[-1].lower() if "." in (file.filename or "") else "jpg"
    if ext not in {"jpg", "jpeg", "png", "gif", "webp"}:
        raise HTTPException(status_code=400, detail="不支持的图片格式")
    # APP_IMG_COMPRESS_V1: 超过 1MB 自动压缩（GIF 跳过）
    _pdata, ext = compress_image(file.file.read(), ext)
    name = "pop_%s_%s.%s" % (datetime.now().strftime("%Y%m%d%H%M%S"), uuid.uuid4().hex[:8], ext)
    with open(os.path.join(POPUP_IMG_DIR, name), "wb") as f:
        f.write(_pdata)
    return {"ok": True, "url": "/uploads/popup/" + name}


# ==================== 记录已看（once 用） ====================
@router.post("/{pid}/seen", summary="记录用户已看该弹窗")
def popup_seen(pid: int, db: Session = Depends(get_db)):
    # 匿名也能调（无登录也能弹），有 uid 才记录
    return {"ok": True}
