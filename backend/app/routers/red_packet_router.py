"""RED_PACKET_V1: 私信红包（社区金币）路由"""
from datetime import datetime
from typing import Optional
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel
from sqlalchemy.orm import Session

from ..database import get_db
from ..models import User, PrivateMessage, RedPacket, BalanceLog
from ..deps import get_current_user

router = APIRouter(prefix="/api/redpacket", tags=["红包"])

MAX_AMOUNT = 100000   # 单次最多 10 万金币
MIN_AMOUNT = 1


class SendIn(BaseModel):
    receiver_id: int
    amount: float          # RED_PACKET_FIX2: 支持小数，单位=金币
    blessing: str = ""


def _pkt_out(p: RedPacket, sender: Optional[User] = None) -> dict:
    return {
        "id": p.id,
        "sender_id": p.sender_id,
        "receiver_id": p.receiver_id,
        "amount": round(int(p.amount) / 100.0, 2),   # RED_PACKET_FIX2
        "blessing": p.blessing or "",
        "status": p.status,
        "opened_at": p.opened_at.isoformat() if p.opened_at else "",
        "created_at": p.created_at.isoformat() if p.created_at else "",
        "sender_name": (sender.nickname or sender.username) if sender else "",
        "sender_avatar": (sender.avatar or "") if sender else "",
    }


@router.post("/send", summary="发红包给某人（私信）")
def send_packet(data: SendIn, db: Session = Depends(get_db),
                me: User = Depends(get_current_user)):
    recv_id = int(data.receiver_id or 0)
    # RED_PACKET_FIX2: 金额按分处理，支持两位小数
    amount_cents = int(round(float(data.amount or 0) * 100))
    amount = amount_cents / 100.0

    if recv_id <= 0:
        raise HTTPException(400, "收红包的人不存在")
    if recv_id == me.id:
        raise HTTPException(400, "不能给自己发红包")
    if amount_cents < MIN_AMOUNT * 100:
        raise HTTPException(400, "红包金额至少 %d 金币" % MIN_AMOUNT)
    if amount_cents > MAX_AMOUNT * 100:
        raise HTTPException(400, "单个红包最多 %d 金币" % MAX_AMOUNT)

    recv = db.query(User).filter(User.id == recv_id).first()
    if not recv:
        raise HTTPException(404, "收红包的人不存在")

    # 扣余额（RED_PACKET_FIX1: 真实余额在 balance_cents，单位=分）
    cents_need = amount_cents
    bal_cents = int(me.balance_cents or 0)
    if bal_cents < cents_need:
        raise HTTPException(400, "金币不足，当前余额 %.2f" % (bal_cents / 100.0))

    me.balance_cents = bal_cents - cents_need
    me.balance = int(me.balance_cents // 100)

    pkt = RedPacket(
        sender_id=me.id, receiver_id=recv_id, amount=amount_cents,  # RED_PACKET_FIX2: 存分
        blessing=(data.blessing or "")[:120], status="pending",
        created_at=datetime.utcnow(),
    )
    db.add(pkt)
    db.flush()

    db.add(BalanceLog(
        user_id=me.id, delta=-amount, kind="redpacket_out",
        detail="发给 %s 的红包 %.2f" % (recv.nickname or recv.username, amount),
        moment_id=0, balance_after=int(me.balance_cents),
        created_at=datetime.utcnow(),
    ))

    msg = PrivateMessage(
        sender_id=me.id, receiver_id=recv_id,
        content="[红包] %.2f 金币" % amount,
        msg_type="redpacket", packet_id=pkt.id,
        is_read=False, created_at=datetime.utcnow(),
    )
    db.add(msg)
    db.commit()
    db.refresh(pkt)
    db.refresh(msg)

    return {
        "ok": True,
        "packet": _pkt_out(pkt, me),
        "message": {
            "id": msg.id, "sender_id": msg.sender_id, "receiver_id": msg.receiver_id,
            "content": msg.content, "msg_type": "redpacket", "packet_id": pkt.id,
            "is_read": False, "created_at": msg.created_at.isoformat(),
        },
        "balance": round(int(me.balance_cents) / 100.0, 2),
    }


@router.get("/{pid}", summary="查看红包详情")
def get_packet(pid: int, db: Session = Depends(get_db),
               me: User = Depends(get_current_user)):
    p = db.query(RedPacket).filter(RedPacket.id == pid).first()
    if not p:
        raise HTTPException(404, "红包不存在")
    if me.id not in (p.sender_id, p.receiver_id):
        raise HTTPException(403, "无权查看")
    s = db.query(User).filter(User.id == p.sender_id).first()
    out = _pkt_out(p, s)
    out["can_open"] = (p.status == "pending" and me.id == p.receiver_id)
    return out


@router.post("/{pid}/open", summary="领取红包")
def open_packet(pid: int, db: Session = Depends(get_db),
                me: User = Depends(get_current_user)):
    p = db.query(RedPacket).filter(RedPacket.id == pid).first()
    if not p:
        raise HTTPException(404, "红包不存在")
    if p.receiver_id != me.id:
        raise HTTPException(403, "这个红包不是给你的")
    if p.status == "opened":
        raise HTTPException(400, "红包已领取")
    if p.status != "pending":
        raise HTTPException(400, "红包状态异常")

    p.status = "opened"
    p.opened_at = datetime.utcnow()

    cents_got = int(p.amount)   # RED_PACKET_FIX2: 已是分
    me.balance_cents = int(me.balance_cents or 0) + cents_got
    me.balance = int(me.balance_cents // 100)
    db.add(BalanceLog(
        user_id=me.id, delta=int(p.amount), kind="redpacket_in",
        detail="收到红包",
        moment_id=0, balance_after=int(me.balance_cents),
        created_at=datetime.utcnow(),
    ))
    db.commit()
    db.refresh(p)

    s = db.query(User).filter(User.id == p.sender_id).first()
    out = _pkt_out(p, s)
    out["balance"] = round(int(me.balance_cents) / 100.0, 2)
    return out


@router.get("/my/list", summary="我发出的/收到的红包")
def my_packets(db: Session = Depends(get_db), me: User = Depends(get_current_user)):
    sent = db.query(RedPacket).filter(RedPacket.sender_id == me.id)\
        .order_by(RedPacket.id.desc()).limit(50).all()
    got = db.query(RedPacket).filter(RedPacket.receiver_id == me.id)\
        .order_by(RedPacket.id.desc()).limit(50).all()
    return {
        "sent": [_pkt_out(p, me) for p in sent],
        "received": [_pkt_out(p) for p in got],
    }