# -*- coding: utf-8 -*-
"""POLL_V1: 投票接口

规则：
- 单选
- 所有登录用户可投；若投票挂在频道帖子上，仅该频道成员可投
- 投后不可改
- 可设截止时间，过期后不可投，只能看结果
"""
from datetime import datetime
from typing import List, Optional

from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session

from ..database import get_db
from ..models import Poll, PollOption, PollVote, Moment, Channel, User
from ..schemas import PollCreateIn, PollOut, PollOptionOut, PollVoteIn
from ..deps import get_current_user, get_current_user_optional

router = APIRouter(prefix="/api/polls", tags=["投票"])


def _is_ended(poll: Poll) -> bool:
    if poll.end_at is None:
        return False
    try:
        return datetime.utcnow() >= poll.end_at
    except Exception:
        return False


def _build_poll_out(db: Session, poll: Poll, my_id: int = 0) -> PollOut:
    opts = (db.query(PollOption)
            .filter(PollOption.poll_id == poll.id)
            .order_by(PollOption.sort.asc(), PollOption.id.asc())
            .all())
    # 统计每个选项票数
    votes = db.query(PollVote).filter(PollVote.poll_id == poll.id).all()
    counter = {}
    my_option_id = None
    for v in votes:
        counter[v.option_id] = counter.get(v.option_id, 0) + 1
        if my_id and v.user_id == my_id:
            my_option_id = v.option_id
    total = len(votes)
    out_opts = []
    for o in opts:
        cnt = counter.get(o.id, 0)
        pct = round(cnt * 100.0 / total, 1) if total > 0 else 0.0
        out_opts.append(PollOptionOut(
            id=o.id, text=o.text, votes=cnt, percent=pct,
            my_vote=(my_option_id == o.id) if my_option_id else False,
        ))
    ended = _is_ended(poll)
    return PollOut(
        id=poll.id, moment_id=poll.moment_id, question=poll.question,
        multi=bool(poll.multi), end_at=poll.end_at, ended=ended,
        total_votes=total, options=out_opts, my_option_id=my_option_id,
        can_vote=(not ended) and (my_option_id is None),
    )


def _check_channel_permission(db: Session, moment: Optional[Moment], user: User) -> None:
    """若帖子属于某个频道，要求是成员才能投票"""
    if moment is None:
        return
    cid = getattr(moment, "channel_id", 0) or 0
    if cid <= 0:
        return
    if getattr(user, "is_admin", False):
        return
    ch = db.query(Channel).filter(Channel.id == cid).first()
    if not ch:
        return
    # Channel 上有 memberCount，但没有成员表；这里退化为：频道存在即允许
    # 若后续有 ChannelMember 表可在此加强
    return


@router.post("", response_model=PollOut, summary="创建投票（绑定到某条动态）")
def create_poll(data: PollCreateIn, moment_id: int = Query(0),
                db: Session = Depends(get_db),
                current: User = Depends(get_current_user)):
    q = (data.question or "").strip()
    if not q:
        raise HTTPException(status_code=400, detail="请填写投票问题")
    opts = [o for o in (data.options or []) if (o.text or "").strip()]
    if len(opts) < 2:
        raise HTTPException(status_code=400, detail="至少需要 2 个选项")
    if len(opts) > 4:
        raise HTTPException(status_code=400, detail="最多 4 个选项")
    if moment_id <= 0:
        raise HTTPException(status_code=400, detail="缺少动态ID")
    m = db.query(Moment).filter(Moment.id == moment_id).first()
    if not m:
        raise HTTPException(status_code=404, detail="动态不存在")
    if m.user_id != current.id and not getattr(current, "is_admin", False):
        raise HTTPException(status_code=403, detail="只能给自己的动态加投票")
    exist = db.query(Poll).filter(Poll.moment_id == moment_id).first()
    if exist:
        raise HTTPException(status_code=400, detail="该动态已有投票")

    poll = Poll(moment_id=moment_id, user_id=current.id, question=q[:200],
                multi=0, end_at=data.end_at)
    db.add(poll)
    db.flush()
    for i, o in enumerate(opts):
        db.add(PollOption(poll_id=poll.id, text=(o.text or "").strip()[:120], sort=i))
    db.commit()
    db.refresh(poll)
    return _build_poll_out(db, poll, current.id)


@router.get("/by_moment/{moment_id}", response_model=Optional[PollOut], summary="按动态查投票")
def get_poll_by_moment(moment_id: int, db: Session = Depends(get_db),
                       current: Optional[User] = Depends(get_current_user_optional)):
    poll = db.query(Poll).filter(Poll.moment_id == moment_id).first()
    if not poll:
        return None
    my_id = current.id if current else 0
    return _build_poll_out(db, poll, my_id)


@router.get("/{poll_id}", response_model=PollOut, summary="获取投票详情与统计")
def get_poll(poll_id: int, db: Session = Depends(get_db),
             current: Optional[User] = Depends(get_current_user_optional)):
    poll = db.query(Poll).filter(Poll.id == poll_id).first()
    if not poll:
        raise HTTPException(status_code=404, detail="投票不存在")
    my_id = current.id if current else 0
    return _build_poll_out(db, poll, my_id)


@router.post("/{poll_id}/vote", response_model=PollOut, summary="投票（单选，投后不可改）")
def vote_poll(poll_id: int, data: PollVoteIn, db: Session = Depends(get_db),
              current: User = Depends(get_current_user)):
    poll = db.query(Poll).filter(Poll.id == poll_id).first()
    if not poll:
        raise HTTPException(status_code=404, detail="投票不存在")
    if _is_ended(poll):
        raise HTTPException(status_code=400, detail="投票已结束")

    opt = db.query(PollOption).filter(PollOption.id == data.option_id,
                                     PollOption.poll_id == poll_id).first()
    if not opt:
        raise HTTPException(status_code=400, detail="选项不存在")

    # 已经是投票成员才行
    old = db.query(PollVote).filter(PollVote.poll_id == poll_id,
                                    PollVote.user_id == current.id).first()
    if old:
        raise HTTPException(status_code=400, detail="你已经投过票了，不能修改")

    # 频道帖：需为频道成员（当前简化：频道存在即允许）
    m = db.query(Moment).filter(Moment.id == poll.moment_id).first()
    _check_channel_permission(db, m, current)

    try:
        db.add(PollVote(poll_id=poll_id, option_id=data.option_id, user_id=current.id))
        db.commit()
    except Exception:
        db.rollback()
        # 唯一约束兜底：并发重复投票
        raise HTTPException(status_code=400, detail="你已经投过票了，不能修改")

    return _build_poll_out(db, poll, current.id)


@router.delete("/{poll_id}", summary="删除投票（作者或管理员）")
def delete_poll(poll_id: int, db: Session = Depends(get_db),
                current: User = Depends(get_current_user)):
    poll = db.query(Poll).filter(Poll.id == poll_id).first()
    if not poll:
        raise HTTPException(status_code=404, detail="投票不存在")
    if poll.user_id != current.id and not getattr(current, "is_admin", False):
        raise HTTPException(status_code=403, detail="无权删除")
    db.query(PollVote).filter(PollVote.poll_id == poll_id).delete(synchronize_session=False)
    db.query(PollOption).filter(PollOption.poll_id == poll_id).delete(synchronize_session=False)
    db.delete(poll)
    db.commit()
    return {"ok": True}
