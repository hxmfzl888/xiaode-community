# -*- coding: utf-8 -*-
"""小德日历 API - 广场路由：发动态 / 广场(仅审核通过) / 我的 / 详情 / 删除 / 评论 / 点赞"""
from datetime import datetime
from typing import List, Optional
import json
import os
import re
import uuid
from fastapi import Request, APIRouter, Depends, HTTPException, Query, status, UploadFile, File
from sqlalchemy.orm import Session
from sqlalchemy import func, or_, and_, text
from ..database import get_db
from ..models import User, Moment, Comment, MomentLike, CommentLike, Notification, MomentFavorite, Friendship
from ..security import check_or_warn
from ..schemas import (
    CommentTreeOut,
    MomentCreateIn, MomentOut, MomentDetailOut, CommentOut, CommentCreateIn
)
from ..deps import get_current_user, get_current_user_optional
from .task_router import grant_exp
from ..levels import level_for_exp, level_effect, moment_image_limit, moment_video_limit

router = APIRouter(prefix="/api/moments", tags=["广场"])


def _images_list(raw: str) -> List[str]:
    if not raw:
        return []
    return [x for x in raw.split(",") if x]


def _moment_like_counts(db: Session, moment_ids):
    if not moment_ids:
        return {}
    rows = (db.query(MomentLike.moment_id, func.count(MomentLike.id))
            .filter(MomentLike.moment_id.in_(moment_ids))
            .group_by(MomentLike.moment_id).all())
    return {mid: cnt for mid, cnt in rows}


def _my_moment_likes(db: Session, user_id, moment_ids):
    if not user_id or not moment_ids:
        return set()
    rows = (db.query(MomentLike.moment_id)
            .filter(MomentLike.user_id == user_id, MomentLike.moment_id.in_(moment_ids)).all())
    return {r[0] for r in rows}


def _comment_like_counts(db: Session, comment_ids):
    if not comment_ids:
        return {}
    rows = (db.query(CommentLike.comment_id, func.count(CommentLike.id))
            .filter(CommentLike.comment_id.in_(comment_ids))
            .group_by(CommentLike.comment_id).all())
    return {cid: cnt for cid, cnt in rows}


def _my_comment_likes(db: Session, user_id, comment_ids):
    if not user_id or not comment_ids:
        return set()
    rows = (db.query(CommentLike.comment_id)
            .filter(CommentLike.user_id == user_id, CommentLike.comment_id.in_(comment_ids)).all())
    return {r[0] for r in rows}


def _my_channel_ids(db, uid):
    if not uid:
        return set()
    try:
        from ..models import ChannelMember
        rows = db.query(ChannelMember).filter(ChannelMember.user_id == uid).all()
        return set(r.channel_id for r in rows)
    except Exception:
        return set()


# ═══════════════════════════════════════════════════════════════
# FRAME_WIRE_V1: 取用户当前佩戴的头像框图片
# ═══════════════════════════════════════════════════════════════
_FRAME_CACHE = {}


def _frame_image_of(user) -> str:
    """返回用户佩戴的头像框图片地址；没戴返回空串"""
    if user is None:
        return ""
    fid = int(getattr(user, "wearing_frame_id", 0) or 0)
    if fid <= 0:
        return ""
    if fid in _FRAME_CACHE:
        return _FRAME_CACHE[fid]
    try:
        from ..models import AvatarFrame
        from ..database import SessionLocal
        db2 = SessionLocal()
        try:
            f = db2.query(AvatarFrame).filter(AvatarFrame.id == fid).first()
            img = (f.image or "") if f else ""
        finally:
            db2.close()
        _FRAME_CACHE[fid] = img
        return img
    except Exception:
        return ""


def _moment_region(m) -> str:
    """IP_REGION_V1: 计算帖子展示用的归属地

    优先级：帖子自身隐藏 > 作者全局隐藏 > 帖子记录的归属地 > 未知
    """
    try:
        from ..ip_region import UNKNOWN
        if int(getattr(m, "ip_hidden", 0) or 0) == 1:
            return UNKNOWN
        author = getattr(m, "author", None)
        if author is not None and int(getattr(author, "ip_hidden", 0) or 0) == 1:
            return UNKNOWN
        return (getattr(m, "ip_region", "") or "").strip() or UNKNOWN
    except Exception:
        return "未知"


def _to_out(m, comment_count=None, like_count=0, liked=False, favorited=False):
    if comment_count is None:
        comment_count = len(m.comments) if m.comments is not None else 0
    return MomentOut(
        channel_id=(m.channel_id or 0), channel_name="",
        is_vip=(m.author.vip_expire is not None and m.author.vip_expire > __import__("datetime").datetime.utcnow()) if m.author else False,
        id=m.id, title=(getattr(m, "title", "") or ""), content=m.content, images=_images_list(m.images),
        videos=_images_list(getattr(m, "videos", "")),
        lang=(getattr(m, "lang", "") or ""),
        allow_download=bool(getattr(m, "allow_download", 0)),
        status=m.status, created_at=m.created_at, user_id=m.user_id,
        nickname=m.author.nickname if m.author else "",
        username=m.author.username if m.author else "",
        avatar=m.author.avatar if m.author else "",
        comment_count=comment_count, like_count=like_count, liked=liked,
        level=level_for_exp(m.author.exp or 0) if m.author else 1,
        level_effect=level_effect(level_for_exp(m.author.exp or 0)) if m.author else "normal",
        name_color=(getattr(m.author, "name_color", "") or "") if m.author else "",
        text_effect=(getattr(m.author, "text_effect", "") or "") if m.author else "",
        bio=(getattr(m.author, "bio", "") or "") if m.author else "",
        role_tag=(getattr(m.author, "role_tag", "") or "") if m.author else "",
        frame_image=_frame_image_of(m.author) if m.author else "",
        medals=(lambda s: [c for c in s.split(chr(44)) if c][:4])(getattr(m.author, chr(119)+chr(101)+chr(97)+chr(114)+chr(105)+chr(110)+chr(103)+chr(95)+chr(109)+chr(101)+chr(100)+chr(97)+chr(108)+chr(115), chr(0)*0) or chr(0)*0) if m.author else [],
        honor=((getattr(m.author, "honor", "") or "") if getattr(m.author, "honor_status", "none") == "approved" else "") if m.author else "",
        tags=[t for t in (getattr(m, "tags", "") or "").split(",") if t],
        # FAV_VIEW_API_V1
        view_count=int(getattr(m, "view_count", 0) or 0),
        favorited=bool(favorited),
        # IP_REGION_V1: 归属地
        #   优先级：本条帖子隐藏 > 作者全局隐藏 > 实际归属地
        #   任一隐藏即显示「未知」，所有人（含作者本人）看到的一致
        ip_region=_moment_region(m),
        # CODE_FILE_V1
        code_file_url=(getattr(m, "code_file_url", "") or ""),
        code_file_name=(getattr(m, "code_file_name", "") or ""),
        code_file_size=int(getattr(m, "code_file_size", 0) or 0))


def _parse_imgs(raw):
    """CMT_IMG_V2: 把 DB 里的 JSON 字符串解析成 list；兼容纯文本旧数据"""
    if isinstance(raw, list):
        return raw
    if not raw:
        return []
    try:
        v = json.loads(raw)
        return v if isinstance(v, list) else []
    except Exception:
        return []

def _comment_region(c) -> str:
    """IP_REGION_V1: 评论展示用的归属地（作者全局隐藏则未知）"""
    try:
        from ..ip_region import UNKNOWN
        author = getattr(c, "author", None)
        if author is not None and int(getattr(author, "ip_hidden", 0) or 0) == 1:
            return UNKNOWN
        return (getattr(c, "ip_region", "") or "").strip() or UNKNOWN
    except Exception:
        return "未知"


def _comment_out(c, like_count=0, liked=False):
    return CommentOut(
        id=c.id, content=c.content, created_at=c.created_at, user_id=c.user_id,
        reply_to_id=getattr(c, "reply_to_id", None),
        reply_to_nickname=(getattr(c, "reply_to_nickname", "") or ""),
        nickname=c.author.nickname if c.author else "",
        username=c.author.username if c.author else "",
        avatar=c.author.avatar if c.author else "",
        parent_id=c.parent_id, lang=(getattr(c, "lang", "") or ""),
        like_count=like_count, liked=liked,
        level=level_for_exp(c.author.exp or 0) if c.author else 1,
        level_effect=level_effect(level_for_exp(c.author.exp or 0)) if c.author else "normal",
        name_color=(getattr(c.author, "name_color", "") or "") if c.author else "",
        text_effect=(getattr(c.author, "text_effect", "") or "") if c.author else "",
        # CMT_MEDAL: 评论也带身份V / 科技勋章 / 称呼
        role_tag=(getattr(c.author, "role_tag", "") or "") if c.author else "",
        # FRAME_WIRE_V2: 评论者佩戴的头像框
        frame_image=_frame_image_of(c.author) if c.author else "",
        medals=(lambda s: [x for x in (s or "").split(chr(44)) if x and x.strip()][:4])(
            getattr(c.author, "wearing_medals", "") or ""),
        honor=(getattr(c.author, "honor", "") or "") if c.author else "",
        # CMT_IMG_V2: 评论图片（从 images 字段 JSON 解析）
        images=_parse_imgs(getattr(c, "images", "")),
        # IP_REGION_V1: 评论归属地（作者隐藏则「未知」）
        ip_region=_comment_region(c))


def _add_notify(db, user_id, actor_id, ntype, moment_id=None, comment_id=None, content=""):
    if user_id == actor_id:
        return
    db.add(Notification(user_id=user_id, actor_id=actor_id, type=ntype,
                        moment_id=moment_id, comment_id=comment_id,
                        content=(content or "")[:255]))


# ==================== RATE_LIMIT_V1: 频率限制 ====================
# 发帖间隔（秒）与评论间隔（秒）。管理员豁免。
POST_INTERVAL_SEC = 300   # 5 分钟
COMMENT_INTERVAL_SEC = 60  # 1 分钟


def _is_admin(u: User) -> bool:
    """管理员豁免频率限制（自己发公告/测试不用等）"""
    return bool(getattr(u, "is_admin", False))


def _check_interval(db, model, time_col, user: User, seconds: int, action: str, extra_filter=None):
    """检查该用户最近一条记录距今是否够 seconds 秒。
    不够则抛 429，detail 里给出还需等待的秒数/分钟数。
    """
    if _is_admin(user):
        return
    import datetime as _dt
    q = db.query(time_col).filter(model.user_id == user.id)
    if extra_filter is not None:
        q = q.filter(extra_filter)
    last = q.order_by(time_col.desc()).first()
    if not last or not last[0]:
        return
    elapsed = (_dt.datetime.utcnow() - last[0]).total_seconds()
    if elapsed >= seconds:
        return
    left = int(seconds - elapsed)
    if left >= 60:
        msg = "%s太频繁啦，请等 %d 分 %d 秒后再试" % (action, left // 60, left % 60)
    else:
        msg = "%s太频繁啦，请等 %d 秒后再试" % (action, left)
    raise HTTPException(status_code=status.HTTP_429_TOO_MANY_REQUESTS, detail=msg)



def _region_of(request) -> str:
    """IP_REGION_V1: 取本次请求的归属地"""
    try:
        from ..ip_region import get_request_region
        return get_request_region(request)
    except Exception:
        return "未知"

@router.post("", response_model=MomentOut, summary="发布一条动态（默认待审核）")
def create_moment(data: MomentCreateIn, request: Request, db: Session = Depends(get_db),
                  current: User = Depends(get_current_user)):
    if not (data.content or data.images or data.videos or getattr(data, "code_file_url", "")):
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="内容、图片、视频或代码文件至少填一项")
    # RATE_LIMIT_V1: 发帖 5 分钟一次（管理员豁免）
    _check_interval(db, Moment, Moment.created_at, current, POST_INTERVAL_SEC, "发帖")
    # BAN_FIX_V2: 正文/标题含违规词 → 只拦截提醒，不封号（用户要求）
    _words = [(data.content or ""), (getattr(data, "title", "") or "")]
    _words += [str(t) for t in (getattr(data, "tags", None) or [])]
    for _w in _words:
        if check_or_warn(_w):
            raise HTTPException(
                status_code=400,
                detail="内容包含违规词汇，请修改后再发布。多次发布违规内容将被封禁账号。",
            )
    lv = level_for_exp(current.exp or 0)
    max_img = moment_image_limit(lv)
    if len(data.images) > max_img:
        raise HTTPException(status_code=400,
            detail="当前 Lv.%d 最多可发 %d 张图片（升级可解锁更多）" % (lv, max_img))
    # 视频权限：会员可发 1~2 个，非会员 0
    from datetime import datetime as _dt
    _vip = current.vip_expire is not None and current.vip_expire > _dt.utcnow()
    if len(data.videos) > 0 and not _vip:
        raise HTTPException(status_code=400, detail="发布视频为会员专属功能，开通会员后可用")
    if len(data.videos) > 2:
        raise HTTPException(status_code=400, detail="最多可发 2 个视频")
    cid = getattr(data, "channel_id", 0) or 0
    if cid > 0 and cid not in _my_channel_ids(db, current.id):
        raise HTTPException(status_code=400, detail="请先加入该频道再发帖")
    ttl = (getattr(data, "title", "") or "").strip()
    # 标题可选：不填时自动取正文前 20 字作为标题
    if not ttl:
        _plain = (data.content or "").strip()
        ttl = _plain[:20] if _plain else "无标题"
    ttl = ttl[:100]
    # TAG_FREE_V1: 允许自由标签，每个最长 20 字，最多 5 个，去掉 # 与空白
    _raw_tags = getattr(data, "tags", None) or []
    _clean = []
    for _t in _raw_tags:
        _t = str(_t).strip().lstrip("#").replace(",", "").replace(" ", "")[:20]
        if _t and _t not in _clean:
            _clean.append(_t)
        if len(_clean) >= 5:
            break
    _tags = ",".join(_clean)
    # IP_REGION_V1: 发帖时记录归属地（写完不变）；发帖页可单条关闭
    _ip_hidden = 1 if getattr(data, "hide_ip", False) else 0
    _ip_region = "" if _ip_hidden else _region_of(request)
    # CODE_FILE_V1: 代码文件信息（上传过文件才有；纯粘贴代码走老流程，字段留空）
    _cf_url = (getattr(data, "code_file_url", "") or "").strip()
    _cf_name = (getattr(data, "code_file_name", "") or "").strip()
    _cf_size = int(getattr(data, "code_file_size", 0) or 0)
    if _cf_url:
        if not _cf_url.startswith("/uploads/code_files/"):
            raise HTTPException(status_code=400, detail="代码文件地址非法")
        _cf_fs = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))),
                              _cf_url.lstrip("/").replace("/", os.sep))
        if not os.path.isfile(_cf_fs):
            raise HTTPException(status_code=400, detail="代码文件不存在，请重新上传")
        _cf_name = _cf_name[:120] or os.path.basename(_cf_fs)
        if _cf_size <= 0:
            try:
                _cf_size = os.path.getsize(_cf_fs)
            except Exception:
                _cf_size = 0

    m = Moment(user_id=current.id, title=ttl, content=data.content or "",
               images=",".join(data.images), videos=",".join(data.videos),
               channel_id=cid, lang=(getattr(data, "lang", "") or "")[:16], status="pending",
               tags=_tags,
               ip_region=_ip_region, ip_hidden=_ip_hidden,
               code_file_url=_cf_url, code_file_name=_cf_name, code_file_size=_cf_size,
               allow_download=(1 if getattr(data, "allow_download", False) else 0))
    db.add(m)
    grant_exp(db, current, "post")
    db.commit(); db.refresh(m)
    return _to_out(m, 0, 0, False)


# ==================== 推荐机制 RECO_V1 ====================
import random as _random
from datetime import timedelta as _timedelta

# 新鲜度窗口：多少天内算"新帖"
FRESH_DAYS = 10
# 新帖与老帖混排比例：每 N 条新帖插入 1 条老帖
MIX_RATIO = 4


def _ensure_reads_table(db: Session):
    """RECO_V12: 已读流水表（用于「看过的不再推荐」）"""
    try:
        db.execute(text(
            "CREATE TABLE IF NOT EXISTS moment_reads ("
            "  id INTEGER PRIMARY KEY AUTOINCREMENT,"
            "  user_id INTEGER NOT NULL,"
            "  moment_id INTEGER NOT NULL,"
            "  read_at DATETIME DEFAULT CURRENT_TIMESTAMP"
            ")"
        ))
        db.execute(text(
            "CREATE INDEX IF NOT EXISTS idx_moment_reads_user "
            "ON moment_reads(user_id, read_at DESC)"
        ))
        db.execute(text(
            "CREATE UNIQUE INDEX IF NOT EXISTS uniq_moment_reads "
            "ON moment_reads(user_id, moment_id)"
        ))
        db.commit()
    except Exception:
        db.rollback()


def _reco_order(db: Session, base_q, current_id, offset: int, limit: int,
                page_seed: int = 0, refresh_seed: str = "", exclude_ids=None):
    """
    RECO_V12: 每次刷新必换一批 + 已看过的不再推荐

    与旧版（RECO_V10）的关键差异：
      1. refresh_seed 参与**全量打乱** —— 旧版第0档（2天内新帖）用固定时间戳排序，
         刷新多少次顺序都一样，这是「刷了等于没刷」的直接原因。
      2. 新增 exclude_ids —— 客户端上报「已看过」的帖子 id，直接剔除。
         服务端另有一道兜底：查 moment_reads 表里该用户最近读过的。
      3. 关注的人的帖子仍然置顶到最前（用户主动关注，不该被刷新冲掉）。

    exclude_ids 优先级最高：就算热度再高、再新，看过就不推。
    """
    import random as _random
    import math as _math

    now = datetime.utcnow()

    # ── 已看过集合：客户端上报 + 服务端兜底记录 ──
    seen = set()
    if exclude_ids:
        for x in exclude_ids:
            try:
                seen.add(int(x))
            except Exception:
                pass

    if current_id:
        try:
            rows_read = db.execute(
                text(
                    "SELECT moment_id FROM moment_reads "
                    "WHERE user_id = :u ORDER BY read_at DESC LIMIT 500"
                ),
                {"u": current_id},
            ).fetchall()
            seen |= {r[0] for r in rows_read}
        except Exception:
            # 表可能还没建，忽略；不影响主流程
            pass

    # ── 关注列表 ──
    follow_ids = set()
    if current_id:
        try:
            rows_f = (db.query(Friendship.friend_id)
                      .filter(Friendship.user_id == current_id,
                              Friendship.status == "accepted").all())
            follow_ids = {r[0] for r in rows_f}
        except Exception:
            follow_ids = set()

    # ── 点赞 / 评论数 ──
    like_cnt = dict(db.query(MomentLike.moment_id, func.count(MomentLike.id))
                    .group_by(MomentLike.moment_id).all())
    cmt_cnt = dict(db.query(Comment.moment_id, func.count(Comment.id))
                   .group_by(Comment.moment_id).all())

    # ── 候选集 ──
    all_rows = base_q.with_entities(
        Moment.id, Moment.user_id, Moment.created_at).all()
    if not all_rows:
        return []

    # ── 剔除已看过的 ──
    # 关键：如果全被看完了，就清空 seen 重新循环（避免列表永远空白）
    fresh = [r for r in all_rows if r[0] not in seen]
    if not fresh:
        # 全看过了 -> 允许重复，但仍按刷新种子换顺序
        fresh = list(all_rows)

    # ── 热度归一化 ──
    raw_hot = {}
    for mid, uid_, c_at in fresh:
        h = like_cnt.get(mid, 0) * 3.0 + cmt_cnt.get(mid, 0) * 5.0
        if uid_ in follow_ids:
            h *= 1.15
        raw_hot[mid] = h

    h_max = max(raw_hot.values()) if raw_hot else 0.0

    def _hot(mid):
        if h_max <= 0:
            return 0.0
        h = raw_hot.get(mid, 0.0)
        if h <= 0:
            return 0.0
        return max(0.0, min(1.0, _math.log1p(h) / _math.log1p(h_max)))

    # ── 刷新种子：每次刷新必须产生不同顺序 ──
    seed_str = (refresh_seed or "").strip()
    if seed_str:
        # 用字符串哈希做种，保证同一次刷新内分页稳定
        seed_val = (hash(seed_str) & 0x7FFFFFFF) ^ ((current_id or 0) * 7919)
    else:
        seed_val = (current_id or 0) * 7919 + page_seed
    rnd = _random.Random(seed_val)

    # ── 分档：只用于「新帖优先」的粗粒度分层，档内全量打乱 ──
    TIER_EDGES = [2, 7, 15, 30, 60]

    def _tier(created_at):
        if created_at is None:
            return len(TIER_EDGES)
        age_d = max(0, (now - created_at).days)
        for idx, edge in enumerate(TIER_EDGES):
            if age_d <= edge:
                return idx
        return len(TIER_EDGES)

    # ── RECO_V14: 新帖分段 + 老帖全随机 ──
    # 为什么这样改（实测数据）：
    #   库里绝大多数帖子是 50-60 天前的老帖，热度分几乎全是 0。
    #   旧版老帖排序 = -(hot + jitter)，hot 全 0 时只剩 0~0.45 的 jitter，
    #   极易碰撞，稳定排序直接保留原顺序 -> 刷新多少次都一样。
    #
    # 新规则：
    #   今天发的      -> 第 0 组，组内随机
    #   昨天发的      -> 第 1 组，组内随机
    #   前天及更早    -> 第 2 组，整组完全随机（这就是「每次刷新都换」的来源）
    #
    # 热度仅作为微弱的组内参考，取整后避免浮点碰撞。
    scored = []
    for mid, uid_, c_at in fresh:
        if c_at is None:
            age_days = 99
        else:
            age_days = max(0, (now - c_at).days)

        if age_days == 0:
            grp = 0          # 今天
        elif age_days == 1:
            grp = 1          # 昨天
        else:
            grp = 2          # 更早 —— 全部同一组

        if grp < 2:
            # 新帖：组内随机，保证刷新有变化但仍在最前
            key = (grp, rnd.random())
        else:
            # 老帖：完全随机打乱；热度作为次级参考（保留 2 位，避免碰撞）
            hot_key = round(_hot(mid) * 0.5 + rnd.random(), 6)
            key = (grp, -hot_key)

        scored.append((key, mid))

    scored.sort(key=lambda x: x[0])
    merged_ids = [x[1] for x in scored]

    # ── 关注的人置顶（保留，这是用户主动关注的结果）──
    if follow_ids:
        follow_items = []
        for mid, uid_, c_at in fresh:
            if uid_ in follow_ids:
                follow_items.append((c_at.timestamp() if c_at else 0.0, mid))
        if follow_items:
            follow_items.sort(key=lambda x: x[0], reverse=True)
            follow_order = [mid for _, mid in follow_items]
            follow_set = set(follow_order)
            rest = [mid for mid in merged_ids if mid not in follow_set]
            merged_ids = follow_order + rest

    # ── 分页 ──
    page_ids = merged_ids[offset:offset + limit]
    if not page_ids:
        return []

    rows = db.query(Moment).filter(Moment.id.in_(page_ids)).all()
    order = {mid: i for i, mid in enumerate(page_ids)}
    rows.sort(key=lambda m: order.get(m.id, 99999))
    return rows


@router.post("/read", summary="上报已看过（RECO_V12）")
def report_read(ids: str = Query("", description="逗号分隔的帖子 id"),
                db: Session = Depends(get_db),
                current: User = Depends(get_current_user)):
    """客户端把看过的帖子 id 上报，之后推荐会剔除。"""
    _ensure_reads_table(db)
    n = 0
    for s in (ids or "").split(","):
        s = s.strip()
        if not s.isdigit():
            continue
        try:
            db.execute(
                text(
                    "INSERT OR REPLACE INTO moment_reads(user_id, moment_id, read_at) "
                    "VALUES (:u, :m, CURRENT_TIMESTAMP)"
                ),
                {"u": current.id, "m": int(s)},
            )
            n += 1
        except Exception:
            pass
    db.commit()
    return {"ok": True, "count": n}


@router.get("", response_model=List[MomentOut], summary="广场（仅审核通过的，所有人可见，倒序）")
def list_moments(limit: int = Query(20, ge=1, le=100), offset: int = Query(0, ge=0),
                 tag: str = Query("", description="按标签筛选，空=全部"),
                 refresh: str = Query("", description="刷新令牌，传入新值可换一批内容"),
                 exclude: str = Query("", description="已看过的帖子 id，逗号分隔"),
                 db: Session = Depends(get_db),
                 current: Optional[User] = Depends(get_current_user_optional)):
    mych = _my_channel_ids(db, current.id if current else None)
    from sqlalchemy import or_ as _or, and_ as _and
    # REJECTFIX_V1: 自己的「待审」帖子可见，但「已驳回」的不可见
    # 之前是「自己的帖子不论状态都可见」，导致被驳回的帖子仍出现在列表里，
    # 而详情接口只认 approved，点开就报「不存在或未通过审核」。
    if current:
        q = db.query(Moment).filter(
            _or(
                Moment.status == "approved",
                _and(Moment.user_id == current.id, Moment.status == "pending"),
            )
        )
    else:
        q = db.query(Moment).filter(Moment.status == "approved")
    if mych:
        q = q.filter(_or(Moment.channel_id == 0, Moment.channel_id.in_(list(mych))))
    else:
        q = q.filter(Moment.channel_id == 0)
    # v2.1: 按标签筛选
    _tag = (tag or "").strip()
    if _tag:
        q = q.filter(Moment.tags.like("%" + _tag + "%"))
    # RECO_V1: 推荐排序（新帖优先 + 混老帖 + 轮转曝光）
    page_seed = offset // max(limit, 1)
    # RECO_V12: 解析 exclude，并确保已读表存在
    _ensure_reads_table(db)
    _exclude = [x for x in (exclude or "").split(",") if x.strip()]
    rows = _reco_order(db, q, current.id if current else None, offset, limit, page_seed,
                       refresh_seed=refresh, exclude_ids=_exclude)
    ids = [m.id for m in rows]
    counts = _moment_like_counts(db, ids)
    mylikes = _my_moment_likes(db, current.id if current else None, ids)
    return [_to_out(m, None, counts.get(m.id, 0), m.id in mylikes) for m in rows]


@router.get("/mine", response_model=List[MomentOut], summary="我发布的动态")
def my_moments(limit: int = Query(20, ge=1, le=100), offset: int = Query(0, ge=0),
               db: Session = Depends(get_db), current: User = Depends(get_current_user)):
    rows = (db.query(Moment).filter(Moment.user_id == current.id)
            .order_by(Moment.created_at.desc()).offset(offset).limit(limit).all())
    ids = [m.id for m in rows]
    counts = _moment_like_counts(db, ids)
    mylikes = _my_moment_likes(db, current.id, ids)
    return [_to_out(m, None, counts.get(m.id, 0), m.id in mylikes) for m in rows]


@router.get("/liked", response_model=List[MomentOut], summary="我点赞过的动态")
def liked_moments(limit: int = Query(20, ge=1, le=100), offset: int = Query(0, ge=0),
                  db: Session = Depends(get_db), current: User = Depends(get_current_user)):
    likes = (db.query(MomentLike).filter(MomentLike.user_id == current.id)
             .order_by(MomentLike.created_at.desc()).offset(offset).limit(limit).all())
    ids = [lk.moment_id for lk in likes]
    rows = db.query(Moment).filter(Moment.id.in_(ids)).all() if ids else []
    order = {mid: i for i, mid in enumerate(ids)}
    rows.sort(key=lambda m: order.get(m.id, 9999))
    counts = _moment_like_counts(db, ids)
    mylikes = _my_moment_likes(db, current.id, ids)
    return [_to_out(m, None, counts.get(m.id, 0), m.id in mylikes) for m in rows]



# ============================================================
# FAV_VIEW_API_V1: 收藏接口
# 注意：/favorites 必须定义在 /{moment_id} 之前，否则会被当作 moment_id 解析
# ============================================================

@router.get("/favorites", response_model=List[MomentOut], summary="我收藏的帖子")
def my_favorites(limit: int = Query(20, ge=1, le=100), offset: int = Query(0, ge=0),
                 db: Session = Depends(get_db), current: User = Depends(get_current_user)):
    favs = (db.query(MomentFavorite)
            .filter(MomentFavorite.user_id == current.id)
            .order_by(MomentFavorite.created_at.desc())
            .offset(offset).limit(limit).all())
    ids = [f.moment_id for f in favs]
    if not ids:
        return []
    rows = db.query(Moment).filter(Moment.id.in_(ids)).all()
    byid = {m.id: m for m in rows}
    ordered = []
    for mid in ids:
        m = byid.get(mid)
        if not m:
            continue
        if m.status != "approved" and m.user_id != current.id:
            continue
        ordered.append(m)
    oids = [m.id for m in ordered]
    counts = _moment_like_counts(db, oids) if oids else {}
    mylikes = _my_moment_likes(db, current.id, oids) if oids else set()
    return [_to_out(m, None, counts.get(m.id, 0), m.id in mylikes, favorited=True)
            for m in ordered]


@router.post("/{moment_id}/favorite", summary="收藏帖子（幂等）")
def fav_moment(moment_id: int, db: Session = Depends(get_db),
               current: User = Depends(get_current_user)):
    m = db.query(Moment).filter(Moment.id == moment_id).first()
    if not m:
        raise HTTPException(status_code=404, detail="动态不存在")
    if m.status != "approved" and m.user_id != current.id:
        raise HTTPException(status_code=404, detail="动态不存在或未通过审核")
    exists = db.query(MomentFavorite).filter(
        MomentFavorite.moment_id == moment_id,
        MomentFavorite.user_id == current.id).first()
    if exists:
        return {"ok": True, "favorited": True, "changed": False}
    try:
        db.add(MomentFavorite(moment_id=moment_id, user_id=current.id))
        db.commit()
    except Exception:
        db.rollback()
        return {"ok": True, "favorited": True, "changed": False}
    return {"ok": True, "favorited": True, "changed": True}


@router.delete("/{moment_id}/favorite", summary="取消收藏（幂等）")
def unfav_moment(moment_id: int, db: Session = Depends(get_db),
                 current: User = Depends(get_current_user)):
    try:
        n = db.query(MomentFavorite).filter(
            MomentFavorite.moment_id == moment_id,
            MomentFavorite.user_id == current.id
        ).delete(synchronize_session=False)
        db.commit()
    except Exception:
        db.rollback()
        n = 0
    return {"ok": True, "favorited": False, "changed": n > 0}


@router.get("/{moment_id}/favorite", summary="查询是否已收藏")
def get_fav_moment(moment_id: int, db: Session = Depends(get_db),
                   current: User = Depends(get_current_user)):
    exists = db.query(MomentFavorite).filter(
        MomentFavorite.moment_id == moment_id,
        MomentFavorite.user_id == current.id).first() is not None
    return {"favorited": bool(exists)}


@router.get("/channel/{cid}", response_model=List[MomentOut], summary="频道帖子")
def channel_moments(cid: int, limit: int = Query(20, ge=1, le=100), offset: int = Query(0, ge=0),
                    db: Session = Depends(get_db),
                    current: Optional[User] = Depends(get_current_user_optional)):
    if cid not in _my_channel_ids(db, current.id if current else None):
        raise HTTPException(status_code=403, detail="请先加入该频道")
    rows = (db.query(Moment).filter(Moment.status == "approved", Moment.channel_id == cid)
            .order_by(Moment.created_at.desc()).offset(offset).limit(limit).all())
    ids = [m.id for m in rows]
    counts = _moment_like_counts(db, ids)
    mylikes = _my_moment_likes(db, current.id if current else None, ids)
    return [_to_out(m, None, counts.get(m.id, 0), m.id in mylikes) for m in rows]


@router.get("/{moment_id}", response_model=MomentDetailOut, summary="动态详情（含评论）")
def get_moment(moment_id: int, db: Session = Depends(get_db),
               current: Optional[User] = Depends(get_current_user_optional)):
    m = db.query(Moment).filter(Moment.id == moment_id).first()
    if not m:
        raise HTTPException(status_code=404, detail="动态不存在")
    if m.status != "approved":
        # REJECTFIX_V1:
        # - 作者本人看自己的「待审」帖子：允许，返回带 status 的详情（前端可显示"审核中"）
        # - 作者本人看自己的「已驳回」帖子：明确告知已驳回，而不是含糊的"不存在"
        # - 其他任何人：一律 404，避免泄露
        if current and current.id == m.user_id:
            if m.status == "rejected":
                raise HTTPException(status_code=403, detail="该帖子未通过审核，已不予展示")
            # pending：放行给作者自己看
        else:
            raise HTTPException(status_code=404, detail="动态不存在或未通过审核")
    # FAV_VIEW_API_V1: 浏览量 +1（作者本人查看不计数，避免自己刷量）
    try:
        if not (current and current.id == m.user_id):
            m.view_count = int(getattr(m, "view_count", 0) or 0) + 1
            db.commit()
    except Exception:
        db.rollback()
    cs = (db.query(Comment).filter(Comment.moment_id == moment_id)
          .order_by(Comment.created_at.asc()).all())
    cids = [c.id for c in cs]
    likecounts = _moment_like_counts(db, [moment_id])
    mylike = _my_moment_likes(db, current.id if current else None, [moment_id])
    # FAV_VIEW_API_V1: 当前用户是否已收藏
    _isfav = False
    if current:
        try:
            _isfav = db.query(MomentFavorite).filter(
                MomentFavorite.moment_id == m.id,
                MomentFavorite.user_id == current.id).first() is not None
        except Exception:
            _isfav = False
    ccnt = _comment_like_counts(db, cids)
    cmine = _my_comment_likes(db, current.id if current else None, cids)
    base = _to_out(m, len(cs), likecounts.get(moment_id, 0), moment_id in mylike, favorited=_isfav)
    outs = {c.id: _comment_out(c, ccnt.get(c.id, 0), c.id in cmine) for c in cs}
    tree = {c.id: CommentTreeOut(**outs[c.id].model_dump(), replies=[]) for c in cs if not c.parent_id}
    for c in cs:
        if c.parent_id and c.parent_id in tree:
            tree[c.parent_id].replies.append(CommentTreeOut(**outs[c.id].model_dump(), replies=[]))
    return MomentDetailOut(**base.model_dump(), comments=[tree[k] for k in tree])


@router.delete("/{moment_id}", summary="删除我发的一条动态")
def delete_moment(moment_id: int, db: Session = Depends(get_db),
                  current: User = Depends(get_current_user)):
    m = db.query(Moment).filter(Moment.id == moment_id).first()
    if not m:
        raise HTTPException(status_code=404, detail="动态不存在")
    if m.user_id != current.id and not current.is_admin:
        raise HTTPException(status_code=403, detail="只能删除自己的动态")
    db.delete(m); db.commit()
    return {"ok": True}


@router.post("/{moment_id}/comments", response_model=CommentOut, summary="评论一条动态")
def create_comment(moment_id: int, data: CommentCreateIn, request: Request,
                   db: Session = Depends(get_db),
                   current: User = Depends(get_current_user)):
    # RATE_LIMIT_V1: 评论 1 分钟一次（管理员豁免）
    _check_interval(db, Comment, Comment.created_at, current, COMMENT_INTERVAL_SEC, "评论")
    # BAN_FIX_V2: 评论含违规词 → 只拦截提醒，不封号
    if check_or_warn(getattr(data, "content", "") or ""):
        raise HTTPException(
            status_code=400,
            detail="评论包含违规词汇，请修改后再发送。多次发布违规内容将被封禁账号。",
        )
    m = db.query(Moment).filter(Moment.id == moment_id).first()
    if not m:
        raise HTTPException(status_code=404, detail="动态不存在")
    if m.status != "approved":
        raise HTTPException(status_code=400, detail="该动态不可评论")
    parent_id = getattr(data, "parent_id", None)
    reply_to_id = getattr(data, "reply_to_id", None)
    # CMT_TREE: 两级树
    #   parent_id  → 永远指向「顶层评论」，决定挂在谁下面
    #   reply_to_id → 真正被回复的那条（可能是楼中楼）
    #   reply_to_nickname → 前端渲染 @用户名 用
    root_id = parent_id
    reply_nick = ""
    if reply_to_id:
        rc = db.query(Comment).filter(Comment.id == reply_to_id).first()
        if rc:
            # 若被回复的是楼中楼，root 取其 parent_id；否则 parent 就是它自己
            root_id = rc.parent_id or rc.id
            reply_nick = (rc.author.nickname or rc.author.username or "") if rc.author else ""
            if not reply_nick:
                reply_nick = rc.nickname or ""
    # 保险：如果只给了 parent_id 没给 reply_to_id，也把 @ 补上（回复顶层评论）
    if not reply_to_id and root_id:
        p = db.query(Comment).filter(Comment.id == root_id).first()
        if p and p.user_id != current.id:
            reply_nick = (p.author.nickname or p.author.username or "") if p.author else ""
            if not reply_nick:
                reply_nick = p.nickname or ""
    # CMT_IMG_V2: 图片存独立字段，不再拼进 content
    _imgs = [u for u in (getattr(data, "images", None) or []) if isinstance(u, str) and u][:9]
    _content = (data.content or "").strip()
    if not _content and not _imgs:
        raise HTTPException(status_code=400, detail="评论内容不能为空")
    c = Comment(moment_id=moment_id, user_id=current.id, content=_content, parent_id=root_id,
                reply_to_id=reply_to_id, reply_to_nickname=reply_nick,
                lang=(getattr(data, "lang", "") or "")[:16], status="pending",
                ip_region=_region_of(request),
                images=json.dumps(_imgs, ensure_ascii=False))
    db.add(c); db.commit(); db.refresh(c)
    _add_notify(db, m.user_id, current.id, "comment", moment_id=moment_id,
                comment_id=c.id, content=data.content)
    if reply_to_id:
        rc2 = db.query(Comment).filter(Comment.id == reply_to_id).first()
        if rc2:
            _add_notify(db, rc2.user_id, current.id, "reply", moment_id=moment_id,
                        comment_id=c.id, content=data.content)
    grant_exp(db, current, "comment")
    db.commit()
    return _comment_out(c, 0, False)


@router.get("/{moment_id}/comments", summary="查看评论（默认两级树；flat=1 平铺）")
def list_comments(moment_id: int, flat: bool = Query(False),
                  db: Session = Depends(get_db),
                  current: Optional[User] = Depends(get_current_user_optional)):
    m = db.query(Moment).filter(Moment.id == moment_id).first()
    if not m:
        raise HTTPException(status_code=404, detail="动态不存在")
    my_id = current.id if current else 0
    cs = (db.query(Comment)
          .filter(Comment.moment_id == moment_id,
                  or_(Comment.status == "approved",
                      and_(Comment.status == "pending", Comment.user_id == my_id)))
          .order_by(Comment.created_at.asc()).all())
    cids = [c.id for c in cs]
    ccnt = _comment_like_counts(db, cids)
    cmine = _my_comment_likes(db, current.id if current else None, cids)
    outs = {c.id: _comment_out(c, ccnt.get(c.id, 0), c.id in cmine) for c in cs}
    if flat:
        return [outs[c.id] for c in cs]
    # 组两级树：顶层 + replies
    tree = {c.id: CommentTreeOut(**outs[c.id].model_dump(), replies=[]) for c in cs if not c.parent_id}
    for c in cs:
        if c.parent_id and c.parent_id in tree:
            tree[c.parent_id].replies.append(CommentTreeOut(**outs[c.id].model_dump(), replies=[]))
    return [tree[k] for k in tree]


@router.delete("/comments/{comment_id}", summary="删除一条评论")
def delete_comment(comment_id: int, db: Session = Depends(get_db),
                   current: User = Depends(get_current_user)):
    c = db.query(Comment).filter(Comment.id == comment_id).first()
    if not c:
        raise HTTPException(status_code=404, detail="评论不存在")
    if c.user_id != current.id and not current.is_admin:
        raise HTTPException(status_code=403, detail="只能删除自己的评论")
    db.delete(c); db.commit()
    return {"ok": True}


@router.post("/{moment_id}/like", summary="点赞/取消点赞 一条动态（切换）")
def toggle_moment_like(moment_id: int, db: Session = Depends(get_db),
                       current: User = Depends(get_current_user)):
    m = db.query(Moment).filter(Moment.id == moment_id).first()
    if not m:
        raise HTTPException(status_code=404, detail="动态不存在")
    exist = (db.query(MomentLike).filter(MomentLike.moment_id == moment_id,
             MomentLike.user_id == current.id).first())
    if exist:
        db.delete(exist); db.commit(); liked = False
    else:
        db.add(MomentLike(moment_id=moment_id, user_id=current.id))
        _add_notify(db, m.user_id, current.id, "moment_like",
                    moment_id=moment_id, content="赞了你的动态")
        grant_exp(db, current, "like")
        db.commit(); liked = True
    cnt = db.query(MomentLike).filter(MomentLike.moment_id == moment_id).count()
    return {"liked": liked, "like_count": cnt}


@router.post("/comments/{comment_id}/like", summary="点赞/取消点赞 一条评论（切换）")
def toggle_comment_like(comment_id: int, db: Session = Depends(get_db),
                        current: User = Depends(get_current_user)):
    c = db.query(Comment).filter(Comment.id == comment_id).first()
    if not c:
        raise HTTPException(status_code=404, detail="评论不存在")
    exist = (db.query(CommentLike).filter(CommentLike.comment_id == comment_id,
             CommentLike.user_id == current.id).first())
    if exist:
        db.delete(exist); db.commit(); liked = False
    else:
        db.add(CommentLike(comment_id=comment_id, user_id=current.id))
        _add_notify(db, c.user_id, current.id, "comment_like", moment_id=c.moment_id,
                    comment_id=c.id, content="赞了你的评论")
        db.commit(); liked = True
    cnt = db.query(CommentLike).filter(CommentLike.comment_id == comment_id).count()
    return {"liked": liked, "like_count": cnt}


# ==================== CODE_FILE_V1: 代码文件上传 ====================
_CODE_UPLOAD_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), "uploads", "code_files")
_CODE_MAX_BYTES = 2 * 1024 * 1024
_CODE_ALLOW_EXT = {
    "html", "htm", "css", "js", "mjs", "ts", "jsx", "tsx",
    "json", "xml", "svg", "md", "txt",
    "py", "java", "kt", "c", "cpp", "h", "hpp", "cs", "go", "rs", "rb", "php",
    "sql", "sh", "bat", "vue", "yml", "yaml", "ini", "toml", "lua",
}
_CODE_BLOCK_EXT = {"php", "jsp", "asp", "aspx", "cgi", "pl", "pyc", "exe", "dll", "so", "jar",
                   "war", "apk", "sh", "bat", "cmd", "ps1", "vbs", "htaccess"}
_CODE_BAD_PATTERNS = [
    rb"<\?php", rb"<\?=", rb"<%\s*@", rb"<%\s*=", rb"<jsp:",
    rb"^#!\s*/", rb"eval\s*\(",
]


@router.post("/upload_code_file", summary="上传代码文件（发帖用）")
async def upload_code_file(
    file: UploadFile = File(...),
    db: Session = Depends(get_db),
    current: User = Depends(get_current_user),
):
    """CODE_FILE_UPLOAD_V1：只收单个代码文本文件。

    防护：扩展名白名单、危险扩展名黑名单、双扩展名拦截、2MB 上限、
    NUL 字节检测、UTF-8/GBK 解码校验、脚本头特征扫描、随机重命名、
    落盘后 realpath 越界复核。
    """
    raw_name = os.path.basename((file.filename or "").replace("\\", "/"))
    if not raw_name or "." not in raw_name:
        raise HTTPException(status_code=400, detail="文件缺少扩展名")

    parts = raw_name.split(".")
    if len(parts) > 2:
        last = parts[-1].lower()
        prev = parts[-2].lower()
        if prev in _CODE_BLOCK_EXT or last in _CODE_BLOCK_EXT:
            raise HTTPException(status_code=400, detail="不允许双扩展名或危险扩展名")

    ext = parts[-1].lower()
    if ext in _CODE_BLOCK_EXT:
        raise HTTPException(status_code=400, detail="该类型文件不允许上传")
    if ext not in _CODE_ALLOW_EXT:
        raise HTTPException(status_code=400,
                            detail="不支持的文件类型，仅允许代码/文本类（如 html、css、js、py、java 等）")

    data = file.file.read()
    if not data:
        raise HTTPException(status_code=400, detail="文件内容为空")
    if len(data) > _CODE_MAX_BYTES:
        raise HTTPException(status_code=400, detail="文件过大，最大 2MB")

    if b"\x00" in data:
        raise HTTPException(status_code=400, detail="检测到二进制内容，请上传纯文本代码文件")

    try:
        text = data.decode("utf-8")
    except UnicodeDecodeError:
        try:
            text = data.decode("gbk")
        except UnicodeDecodeError:
            raise HTTPException(status_code=400, detail="文件编码不支持，请使用 UTF-8 编码")

    head = data[:4096]
    for pat in _CODE_BAD_PATTERNS:
        if re.search(pat, head, re.IGNORECASE | re.MULTILINE):
            raise HTTPException(status_code=400,
                                detail="检测到可疑脚本内容，已拒绝，请勿上传含服务端执行代码的文件")

    os.makedirs(_CODE_UPLOAD_DIR, exist_ok=True)
    fname = "%s_%s.%s" % (datetime.utcnow().strftime("%Y%m%d%H%M%S"), uuid.uuid4().hex[:10], ext)
    dst = os.path.join(_CODE_UPLOAD_DIR, fname)
    with open(dst, "wb") as f:
        f.write(data)

    real = os.path.realpath(dst)
    if not real.startswith(os.path.realpath(_CODE_UPLOAD_DIR) + os.sep):
        try:
            os.remove(dst)
        except Exception:
            pass
        raise HTTPException(status_code=400, detail="非法文件路径")

    return {
        "ok": True,
        "url": "/uploads/code_files/%s" % fname,
        "name": raw_name[:100],
        "size": len(data),
        "ext": ext,
        "chars": len(text),
    }
