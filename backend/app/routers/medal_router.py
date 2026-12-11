# -*- coding: utf-8 -*-
"""勋章系统：商城 / 佩戴 / 称呼申请 / 后台审核"""
from datetime import datetime
from typing import Optional
from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session
from ..database import get_db
from ..models import User, UserMedal, HonorApply, BalanceLog, Medal
from ..deps import get_current_user
from ..avatar_guard import pub_avatar  # AVATAR_REVIEW_V1

router = APIRouter(prefix="/api/medal", tags=["勋章"])


# ============================================================
# MEDAL_CLOUD_V1: 勋章目录（客户端拉这个，不再本地硬编码画法）
# ============================================================
@router.get("/list", summary="全部可用勋章（云端下发）")
def medal_list(db: Session = Depends(get_db)):
    rows = (db.query(Medal)
            .filter(Medal.enabled == True)  # noqa: E712
            .order_by(Medal.sort.asc(), Medal.id.asc())
            .all())
    return [{
        "code": r.code,
        "name": r.name or "",
        "image_url": r.image_url or "",
        "kind": r.kind or "normal",
        "price": int(r.price or 0),
        "animated": bool(r.animated),
        "desc": r.desc or "",
    } for r in rows]


# 勋章价格表（与前端 MedalArt.ALL 保持一致）
MEDAL_PRICE = {
    "nuclear": 10, "signal": 10, "node": 12, "prism": 20, "chip": 18,
    "satellite": 20, "binary": 10, "datastream": 15, "cursor": 12, "vortex": 20,
}
MAX_WEAR = 4


def _owned_codes(db: Session, uid: int):
    rows = db.query(UserMedal).filter(UserMedal.user_id == uid).all()
    return [r.code for r in rows]


def _wearing(u: User):
    raw = (getattr(u, "wearing_medals", "") or "").strip()
    if not raw:
        return []
    return [c for c in raw.split(",") if c][:MAX_WEAR]


@router.get("/mine", summary="我的勋章（已拥有 + 佩戴中 + 身份 + 称呼）")
def medal_mine(db: Session = Depends(get_db), current: User = Depends(get_current_user)):
    return {
        "owned": _owned_codes(db, current.id),
        "wearing": _wearing(current),
        "role_tag": getattr(current, "role_tag", "") or "",
        "honor": getattr(current, "honor", "") or "",
        "honor_status": getattr(current, "honor_status", "none") or "none",
    }


@router.get("/user/{uid}", summary="查看某用户的勋章（公开）")
def medal_of_user(uid: int, db: Session = Depends(get_db),
                  current: Optional[User] = Depends(get_current_user)):
    u = db.query(User).filter(User.id == uid).first()
    if not u:
        raise HTTPException(status_code=404, detail="用户不存在")
    return {
        "wearing": _wearing(u),
        "role_tag": getattr(u, "role_tag", "") or "",
        "is_vip": bool(u.is_vip and (u.vip_expire and u.vip_expire > datetime.utcnow())) if u.vip_expire else False,
        "honor": (getattr(u, "honor", "") or "") if (getattr(u, "honor_status", "none") == "approved") else "",
    }


@router.post("/buy", summary="用金币兑换勋章")
def medal_buy(data: dict, db: Session = Depends(get_db),
              current: User = Depends(get_current_user)):
    code = (data.get("code") or "").strip()
    if code not in MEDAL_PRICE:
        raise HTTPException(status_code=400, detail="勋章不存在")
    price = MEDAL_PRICE[code]
    # 已拥有
    has = db.query(UserMedal).filter(
        UserMedal.user_id == current.id, UserMedal.code == code
    ).first()
    if has:
        raise HTTPException(status_code=400, detail="你已拥有该勋章")
    # 金币余额（balance_cents 以「分」存储，1 金币 = 1 单位）
    bal = int(current.balance_cents or 0)
    if bal < price:
        raise HTTPException(status_code=400, detail="金币不足，还差 %d" % (price - bal))
    current.balance_cents = bal - price
    db.add(UserMedal(user_id=current.id, code=code))
    try:
        db.add(BalanceLog(
            user_id=current.id, delta=-price,
            kind="medal_buy", detail="兑换勋章 %s" % code,
            balance_after=int(current.balance_cents or 0),
        ))
    except Exception:
        pass
    db.commit()
    return {"ok": True, "balance": int(current.balance_cents or 0), "message": "兑换成功"}


@router.post("/wear", summary="设置佩戴的勋章（最多4个）")
def medal_wear(data: dict, db: Session = Depends(get_db),
               current: User = Depends(get_current_user)):
    codes = data.get("codes") or []
    if not isinstance(codes, list):
        raise HTTPException(status_code=400, detail="参数错误")
    owned = set(_owned_codes(db, current.id))
    clean = []
    for c in codes:
        c = str(c).strip()
        if c and c in owned and c not in clean:
            clean.append(c)
    if len(clean) > MAX_WEAR:
        raise HTTPException(status_code=400, detail="最多佩戴 4 个勋章")
    current.wearing_medals = ",".join(clean)
    db.commit()
    return {"wearing": clean}


@router.post("/honor", summary="申请专属称呼（需审核）")
def honor_apply(data: dict, db: Session = Depends(get_db),
                current: User = Depends(get_current_user)):
    txt = (data.get("honor") or "").strip()
    if not txt:
        raise HTTPException(status_code=400, detail="请输入称呼")
    if len(txt) > 6:
        raise HTTPException(status_code=400, detail="称呼最多 6 个字")
    bad = ["广告", "色情", "赌博", "诈骗", "代刷", "外挂", "官方", "管理"]
    for b in bad:
        if b in txt:
            raise HTTPException(status_code=400, detail="称呼包含违规或冒用词")
    if (getattr(current, "honor_status", "none") == "pending"):
        raise HTTPException(status_code=400, detail="已有申请在审核中，请等待")
    # 作废旧申请
    db.query(HonorApply).filter(
        HonorApply.user_id == current.id,
        HonorApply.status == "pending",
    ).delete()
    db.add(HonorApply(user_id=current.id, honor=txt, status="pending"))
    current.honor = txt
    current.honor_status = "pending"
    db.commit()
    return {"ok": True, "message": "已提交，等待审核"}


# ==================== 后台审核 ====================
def _need_admin(current: User):
    if not getattr(current, "is_admin", False):
        raise HTTPException(status_code=403, detail="需要管理员权限")


@router.get("/admin/honors", summary="称呼申请列表（管理员）")
def admin_honors(status: str = Query("pending"), db: Session = Depends(get_db),
                 current: User = Depends(get_current_user)):
    _need_admin(current)
    q = db.query(HonorApply)
    if status and status != "all":
        q = q.filter(HonorApply.status == status)
    rows = q.order_by(HonorApply.id.desc()).limit(200).all()
    out = []
    for r in rows:
        u = db.query(User).filter(User.id == r.user_id).first()
        out.append({
            "id": r.id, "user_id": r.user_id,
            "nickname": (u.nickname or u.username) if u else "",
            "avatar": pub_avatar(u),
            "honor": r.honor, "status": r.status, "reason": r.reason,
            "created_at": r.created_at.isoformat() if r.created_at else "",
        })
    return {"items": out, "total": len(out)}


@router.post("/admin/honors/{hid}/review", summary="审核称呼（管理员）")
def admin_review_honor(hid: int, data: dict, db: Session = Depends(get_db),
                       current: User = Depends(get_current_user)):
    _need_admin(current)
    r = db.query(HonorApply).filter(HonorApply.id == hid).first()
    if not r:
        raise HTTPException(status_code=404, detail="申请不存在")
    verdict = (data.get("verdict") or "approve").strip()
    reason = (data.get("reason") or "").strip()[:200]
    u = db.query(User).filter(User.id == r.user_id).first()
    if verdict == "approve":
        r.status = "approved"
        if u:
            u.honor = r.honor
            u.honor_status = "approved"
    else:
        r.status = "rejected"
        r.reason = reason
        if u:
            u.honor_status = "rejected"
    r.reviewed_at = datetime.utcnow()
    db.commit()
    return {"ok": True}


@router.post("/admin/role/{uid}", summary="设置用户身份V（管理员，支持多V并存）")
def admin_set_role(uid: int, data: dict, db: Session = Depends(get_db),
                   current: User = Depends(get_current_user)):
    """三种用法：
    - role_tag="official"      覆盖设置（兼容旧版）
    - role_tag=""              清空全部
    - add=["tech"], remove=["official"]  增量增删（多V并存用这个）
    """
    _need_admin(current)
    u = db.query(User).filter(User.id == uid).first()
    if not u:
        raise HTTPException(status_code=404, detail="用户不存在")

    VALID = ("official", "tech")

    def _cur_set():
        raw = (getattr(u, "role_tag", "") or "")
        return set(x.strip() for x in raw.split(",") if x.strip() in VALID)

    adds = data.get("add")
    removes = data.get("remove")

    if adds is not None or removes is not None:
        cur_set = _cur_set()
        for a in (adds or []):
            a = (a or "").strip()
            if a not in VALID:
                raise HTTPException(status_code=400, detail="身份只能是 official / tech")
            cur_set.add(a)
        for rm in (removes or []):
            rm = (rm or "").strip()
            if rm in VALID:
                cur_set.discard(rm)
        result = ",".join(x for x in VALID if x in cur_set)
        u.role_tag = result
        db.commit()
        return {"ok": True, "role_tag": result}

    tag = (data.get("role_tag") or "").strip()
    if tag == "":
        u.role_tag = ""
        db.commit()
        return {"ok": True, "role_tag": ""}
    parts = [x.strip() for x in tag.split(",") if x.strip()]
    for p in parts:
        if p not in VALID:
            raise HTTPException(status_code=400, detail="身份只能是 official / tech / 空")
    result = ",".join(x for x in VALID if x in parts)
    u.role_tag = result
    db.commit()
    return {"ok": True, "role_tag": result}


@router.post("/admin/grant/{uid}", summary="直接赠送勋章（管理员）")
def admin_grant(uid: int, data: dict, db: Session = Depends(get_db),
                current: User = Depends(get_current_user)):
    _need_admin(current)
    code = (data.get("code") or "").strip()
    if code not in MEDAL_PRICE:
        raise HTTPException(status_code=400, detail="勋章不存在")
    u = db.query(User).filter(User.id == uid).first()
    if not u:
        raise HTTPException(status_code=404, detail="用户不存在")
    has = db.query(UserMedal).filter(
        UserMedal.user_id == uid, UserMedal.code == code
    ).first()
    if has:
        raise HTTPException(status_code=400, detail="该用户已拥有")
    db.add(UserMedal(user_id=uid, code=code))
    db.commit()
    return {"ok": True}
