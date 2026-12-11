# -*- coding: utf-8 -*-
"""FRAME_V1: 头像框接口

- 列表：公开，带 token 时返回 is_owned / is_wearing
- 购买：扣金币（balance_cents）
- 佩戴 / 摘下
- 官方管理：新增 / 下架
"""
from typing import List, Optional

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel
from sqlalchemy.orm import Session

from ..database import get_db
from ..models import AvatarFrame, UserFrame, User
from ..deps import get_current_user, get_current_user_optional, get_current_admin

router = APIRouter(prefix="/api/frames", tags=["头像框"])


class FrameOut(BaseModel):
    id: int
    name: str
    image: str
    price: int
    owned: bool = False
    wearing: bool = False


class FrameAdminIn(BaseModel):
    name: str
    image: str
    price: int = 0
    sort: int = 0


@router.get("", response_model=List[FrameOut], summary="头像框列表")
def list_frames(db: Session = Depends(get_db),
                current: Optional[User] = Depends(get_current_user_optional)):
    rows = (db.query(AvatarFrame)
            .filter(AvatarFrame.enabled == True)  # noqa: E712
            .order_by(AvatarFrame.sort.asc(), AvatarFrame.id.asc())
            .all())
    owned_ids = set()
    wearing_id = 0
    if current:
        owned_ids = {x.frame_id for x in
                     db.query(UserFrame).filter(UserFrame.user_id == current.id).all()}
        wearing_id = int(getattr(current, "wearing_frame_id", 0) or 0)
    return [
        FrameOut(
            id=f.id, name=f.name, image=f.image, price=f.price,
            owned=(f.id in owned_ids) or (f.price == 0),
            wearing=(f.id == wearing_id),
        )
        for f in rows
    ]


@router.post("/{fid}/buy", summary="购买头像框（扣金币）")
def buy_frame(fid: int, db: Session = Depends(get_db),
              current: User = Depends(get_current_user)):
    f = db.query(AvatarFrame).filter(AvatarFrame.id == fid,
                                     AvatarFrame.enabled == True).first()  # noqa: E712
    if not f:
        raise HTTPException(status_code=404, detail="头像框不存在")

    exists = (db.query(UserFrame)
              .filter(UserFrame.user_id == current.id, UserFrame.frame_id == fid)
              .first())
    if exists:
        raise HTTPException(status_code=400, detail="你已经拥有这个头像框了")

    price = int(f.price or 0)
    if price > 0:
        cents = int(getattr(current, "balance_cents", 0) or 0)
        need = price * 100          # 1 金币 = 100 分
        if cents < need:
            raise HTTPException(status_code=400, detail="金币不足")
        current.balance_cents = cents - need
        try:
            current.balance = current.balance_cents / 100.0
        except Exception:
            pass

    db.add(UserFrame(user_id=current.id, frame_id=fid))
    db.commit()
    return {"ok": True, "balance_cents": int(getattr(current, "balance_cents", 0) or 0)}


@router.post("/{fid}/wear", summary="佩戴头像框（fid=0 摘下）")
def wear_frame(fid: int, db: Session = Depends(get_db),
               current: User = Depends(get_current_user)):
    if fid == 0:
        current.wearing_frame_id = 0
        db.commit()
        return {"ok": True, "wearing_frame_id": 0}

    f = db.query(AvatarFrame).filter(AvatarFrame.id == fid,
                                     AvatarFrame.enabled == True).first()  # noqa: E712
    if not f:
        raise HTTPException(status_code=404, detail="头像框不存在")

    owned = (db.query(UserFrame)
             .filter(UserFrame.user_id == current.id, UserFrame.frame_id == fid)
             .first())
    if not owned and int(f.price or 0) > 0:
        raise HTTPException(status_code=403, detail="你还没有这个头像框")

    current.wearing_frame_id = fid
    db.commit()
    return {"ok": True, "wearing_frame_id": fid}


# ================= 官方管理 =================
@router.get("/admin/list", response_model=List[FrameOut], summary="官方：全部头像框")
def admin_list(db: Session = Depends(get_db), admin: User = Depends(get_current_admin)):
    rows = db.query(AvatarFrame).order_by(AvatarFrame.sort.asc(), AvatarFrame.id.asc()).all()
    return [FrameOut(id=f.id, name=f.name, image=f.image, price=f.price) for f in rows]


@router.post("/admin/add", summary="官方：新增头像框")
def admin_add(data: FrameAdminIn, db: Session = Depends(get_db),
              admin: User = Depends(get_current_admin)):
    name = (data.name or "").strip()
    image = (data.image or "").strip()
    if not name or not image:
        raise HTTPException(status_code=400, detail="名称和图片不能为空")
    f = AvatarFrame(name=name[:50], image=image[:300],
                    price=max(0, int(data.price or 0)), sort=int(data.sort or 0))
    db.add(f)
    db.commit()
    db.refresh(f)
    return {"ok": True, "id": f.id}


@router.delete("/admin/{fid}", summary="官方：下架头像框")
def admin_del(fid: int, db: Session = Depends(get_db),
              admin: User = Depends(get_current_admin)):
    f = db.query(AvatarFrame).filter(AvatarFrame.id == fid).first()
    if not f:
        raise HTTPException(status_code=404, detail="头像框不存在")
    # 下架后清掉所有佩戴者的状态
    db.query(User).filter(User.wearing_frame_id == fid).update(
        {User.wearing_frame_id: 0}, synchronize_session=False)
    db.delete(f)
    db.commit()
    return {"ok": True}
