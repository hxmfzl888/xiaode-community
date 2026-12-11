# -*- coding: utf-8 -*-
"""小德日历 API - 请求 / 响应 数据模型"""
from datetime import datetime
from typing import Optional, List

import json
from pydantic import BaseModel, Field, field_validator


# ---------- 认证 ----------
class RegisterIn(BaseModel):
    username: str = Field(..., min_length=3, max_length=50)
    password: str = Field(..., min_length=6, max_length=100)
    nickname: Optional[str] = Field(None, max_length=50)
    email: Optional[str] = Field(None, max_length=120)
    code: Optional[str] = Field(None, max_length=10)

    @field_validator("username")
    @classmethod
    def _strip_username(cls, v: str) -> str:
        v = v.strip()
        if len(v) < 3:
            raise ValueError("用户名至少 3 个字符")
        return v

    @field_validator("nickname")
    @classmethod
    def _strip_nickname(cls, v):
        return v.strip() if isinstance(v, str) else v


class LoginIn(BaseModel):
    username: str
    password: str


class TokenOut(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: "UserOut"


class UserOut(BaseModel):
    id: int
    # UID_V1: 8 位对外唯一 ID
    # UID_FIX: models.py 里 uid 是 nullable=True，库里可能存 NULL。
    # uid 写死 str 时，遇到 None 会触发 Pydantic string_type 校验错误，
    # 使整个 /api/admin/users 响应 500 -> 后台用户管理永远卡在「加载中」。
    uid: Optional[str] = ""

    @field_validator("uid", "avatar", "email", "name_color", "text_effect", mode="before")
    @classmethod
    def _none_to_empty(cls, v):
        """脏数据兜底：数据库里的 NULL 归一成空串，避免整个列表挂掉"""
        return "" if v is None else v
    username: str
    nickname: str
    avatar: str = ""
    email: str = ""
    is_admin: bool = False
    exp: int = 0
    level: int = 1
    name_color: str = ""
    text_effect: str = ""
    is_vip: bool = False
    vip_expire: Optional[datetime] = None
    balance: float = 0.0
    balance_cents: int = 0

    @field_validator("balance", mode="before")
    @classmethod
    def _v_balance(cls, v):
        try:
            return float(v) if v is not None else 0.0
        except (TypeError, ValueError):
            return 0.0

    @field_validator("balance_cents", mode="before")
    @classmethod
    def _v_cents(cls, v):
        try:
            return int(v) if v is not None else 0
        except (TypeError, ValueError):
            return 0

    page_bg: str = ""
    chat_bubble: str = ""
    bio: str = ""
    # IP_REGION_V1: 归属地（隐藏时输出「未知」）
    ip_region: str = "未知"
    # IP_REGION_V1: 个人开关状态（1=已隐藏）
    ip_hidden: int = 0
    created_at: datetime

    class Config:
        from_attributes = True


class UserPublicOut(BaseModel):
    """公开的用户信息（头像 / 昵称）"""
    id: int
    username: str
    nickname: str
    avatar: str = ""

    class Config:
        from_attributes = True


class ProfileUpdateIn(BaseModel):
    nickname: Optional[str] = Field(None, max_length=50)
    bio: Optional[str] = Field(None, max_length=80)

    @field_validator("nickname")
    @classmethod
    def _strip_nickname(cls, v):
        return v.strip() if isinstance(v, str) else v


# ---------- 朋友圈 ----------
class MomentCreateIn(BaseModel):
    title: str = Field("", description="标题，超长自动截断")  # RELAX_V1: 不再 422

    @field_validator("title", mode="before")
    @classmethod
    def _title_cut(cls, v):
        return (str(v or ""))[:100]
    content: str = Field("", max_length=100000)  # RELAX_V1: 代码文件帖可能整份放入
    images: List[str] = Field(default_factory=list, description="图片 URL 列表，最多 3 张")
    videos: List[str] = Field(default_factory=list, description="视频 URL 列表")
    channel_id: int = 0
    lang: str = Field("", max_length=16, description="代码块语言；空=普通文字")
    allow_download: bool = Field(False, description="图片是否允许下载，默认不可下载")
    tags: Optional[List[str]] = Field(default_factory=list, description="标签，自由输入，最多5个")  # RELAX_V1: 允许 null

    @field_validator("tags", mode="before")
    @classmethod
    def _tags_none_to_list(cls, v):
        if v is None:
            return []
        return v
    # IP_REGION_V1: 本条帖子是否隐藏归属地（发帖页可单条关闭）
    hide_ip: bool = Field(False, description="隐藏本条帖子的 IP 归属地")
    # CODE_FILE_V1: 上传的代码文件（可选，空=纯粘贴代码）
    code_file_url: str = Field("", max_length=255, description="代码文件访问地址")
    code_file_name: str = Field("", max_length=120, description="代码文件原始名")
    code_file_size: int = Field(0, description="代码文件大小（字节）")  # RELAX_V1: 去掉 ge=0，负数归零

    @field_validator("code_file_size", mode="before")
    @classmethod
    def _size_non_negative(cls, v):
        try:
            v = int(v or 0)
        except Exception:
            return 0
        return v if v > 0 else 0
    @field_validator("tags")
    @classmethod
    def _clean_tags(cls, v):
        # TAG_FREE_V2: 允许自由标签
        out = []
        for t in (v or []):
            t = (t or "").strip().replace(",", "").replace(" ", "").strip("#")
            if not t:
                continue
            t = t[:20]
            if t not in out:
                out.append(t)
            if len(out) >= 5:
                break
        return out

    @field_validator("images")
    @classmethod
    def _check_images(cls, v):
        if len(v) > 3:
            raise ValueError("最多只能发 3 张图片")
        return v

    @field_validator("content")
    @classmethod
    def _check_content(cls, v):
        return v.strip() if isinstance(v, str) else v


class CommentOut(BaseModel):
    id: int
    content: str
    created_at: datetime
    user_id: int
    nickname: str
    username: str
    avatar: str
    parent_id: Optional[int] = None
    reply_to_id: Optional[int] = None
    reply_to_nickname: str = ""
    lang: str = ""
    like_count: int = 0
    liked: bool = False
    level: int = 1
    level_effect: str = "normal"
    is_vip: bool = False
    # FRAME_WIRE_V2: 评论者佩戴的头像框
    frame_image: str = ""

    # CMT_MEDAL: 评论展示身份V / 科技勋章 / 称呼
    role_tag: str = ""
    medals: List[str] = []
    honor: str = ""
    # CMT_IMG_V2: 评论图片
    images: List[str] = []
    # IP_REGION_V1: 评论归属地
    ip_region: str = "未知"

    @field_validator("images", mode="before")
    @classmethod
    def _parse_images(cls, v):
        """DB 里存的是 JSON 字符串，转成 list；兼容 content 里内嵌 URL 的旧数据"""
        if isinstance(v, list):
            return v
        if not v:
            return []
        if isinstance(v, str):
            try:
                r = json.loads(v)
                return r if isinstance(r, list) else []
            except Exception:
                return []
        return []

    class Config:
        from_attributes = True


class CommentTreeOut(CommentOut):
    replies: List["CommentTreeOut"] = []

CommentTreeOut.model_rebuild()


class CommentCreateIn(BaseModel):
    content: str = Field("", max_length=2000)  # CMT_IMG_V2: 允许纯图片（content 可空）
    parent_id: Optional[int] = None
    reply_to_id: Optional[int] = None
    lang: str = Field("", max_length=16, description="代码块语言；空=普通文字")
    images: List[str] = Field(default_factory=list, description="CMT_IMG_V2: 图片 URL 列表")

    @field_validator("content")
    @classmethod
    def _strip(cls, v):
        # CMT_IMG_V2: 内容可为空（纯图片评论），空值校验交给路由层
        return (v or "").strip()


class MomentOut(BaseModel):
    id: int
    title: str = ""
    content: str
    images: List[str] = []
    videos: List[str] = []
    status: str = "pending"
    created_at: datetime
    user_id: int
    nickname: str
    username: str
    avatar: str = ""
    comment_count: int = 0
    like_count: int = 0
    liked: bool = False
    level: int = 1
    level_effect: str = "normal"
    channel_id: int = 0
    channel_name: str = ""
    bio: str = ""
    lang: str = ""
    allow_download: bool = False
    is_vip: bool = False
    # FRAME_WIRE_V1: 作者佩戴的头像框图片地址（空=没戴框）
    frame_image: str = ""
    tags: List[str] = []
    # FAV_VIEW_V1: 浏览量 + 当前用户是否已收藏
    view_count: int = 0
    favorited: bool = False
    # IP_REGION_V1: 发帖归属地（如「湖南」/「未知」）
    ip_region: str = "未知"
    # CODE_FILE_V1: 代码文件帖（空=纯粘贴代码的老帖子）
    code_file_url: str = ""
    code_file_name: str = ""
    code_file_size: int = 0
    role_tag: str = ""
    medals: list[str] = []
    honor: str = ""
    # FRAME_WIRE_V2: 该用户佩戴的头像框
    frame_image: str = ""


class MomentDetailOut(MomentOut):
    comments: List[CommentTreeOut] = []


 # ---------- 日记 ----------
class DiaryCreateIn(BaseModel):
    title: str = Field("", max_length=120)
    content: str = Field(..., min_length=1)
    mood: Optional[str] = Field(None, max_length=20)
    weather: Optional[str] = Field(None, max_length=60)
    diary_date: Optional[str] = Field(None, max_length=10)  # YYYY-MM-DD
    images: List[str] = Field(default_factory=list, description="图片 URL 列表，最多 5 张")
    video: Optional[str] = Field(None, max_length=255, description="视频 URL（单个，最大 10MB）")
    save_mode: Optional[str] = Field("cloud", max_length=20, description="cloud/local/both")

    @field_validator("images")
    @classmethod
    def _check_images(cls, v):
        if len(v) > 5:
            raise ValueError("日记最多只能上传 5 张图片")
        return v

    @field_validator("diary_date")
    @classmethod
    def _check_date(cls, v):
        if v in (None, ""):
            return v
        import re
        if not re.match(r"^\d{4}-\d{2}-\d{2}$", v):
            raise ValueError("diary_date 格式应为 YYYY-MM-DD")
        return v


class DiaryUpdateIn(BaseModel):
    title: Optional[str] = Field(None, max_length=120)
    content: Optional[str] = None
    mood: Optional[str] = Field(None, max_length=20)
    weather: Optional[str] = Field(None, max_length=60)
    diary_date: Optional[str] = Field(None, max_length=10)
    images: Optional[List[str]] = Field(None, description="图片 URL 列表，最多 5 张")
    video: Optional[str] = Field(None, max_length=255)
    save_mode: Optional[str] = Field(None, max_length=20)

    @field_validator("images")
    @classmethod
    def _check_images(cls, v):
        if v is not None and len(v) > 5:
            raise ValueError("日记最多只能上传 5 张图片")
        return v

    @field_validator("diary_date")
    @classmethod
    def _check_date(cls, v):
        if v in (None, ""):
            return v
        import re
        if not re.match(r"^\d{4}-\d{2}-\d{2}$", v):
            raise ValueError("diary_date 格式应为 YYYY-MM-DD")
        return v


class DiaryOut(BaseModel):
    id: int
    title: str
    content: str
    mood: Optional[str] = None
    weather: Optional[str] = None
    diary_date: Optional[str] = None
    images: List[str] = []
    video: str = ""
    save_mode: str = "cloud"
    created_at: datetime
    updated_at: datetime

    class Config:
        from_attributes = True


class DiaryListOut(BaseModel):
    total: int
    items: List[DiaryOut]


# ---------- 公告 ----------
class AnnouncementIn(BaseModel):
    title: str = Field(..., min_length=1, max_length=120)
    content: str = Field(..., min_length=1, max_length=5000)
    target_version: str = Field("", max_length=20, description="指定版本，空=所有版本")


class AnnouncementOut(BaseModel):
    id: int
    title: str
    content: str
    target_version: str = ""
    created_at: datetime

    class Config:
        from_attributes = True


# ---------- 后台 ----------
class ReviewIn(BaseModel):
    status: str = Field(..., description="approved 或 rejected")


class SimpleOk(BaseModel):
    ok: bool = True


TokenOut.model_rebuild()

# ---------- 消息通知 ----------
class NotificationOut(BaseModel):
    id: int
    type: str
    moment_id: Optional[int] = None
    comment_id: Optional[int] = None
    content: str = ""
    is_read: bool = False
    is_pinned: bool = False
    created_at: datetime
    actor_id: int
    actor_nickname: str = ""
    actor_username: str = ""
    actor_avatar: str = ""
    class Config:
        from_attributes = True


class NotificationListOut(BaseModel):
    total: int
    unread: int
    items: List[NotificationOut]


# ---------- 等级 / 用户 ----------
class UserLevelOut(BaseModel):
    id: int
    uid: str = ""  # SEARCH_UID_V1
    username: str
    nickname: str = ""
    avatar: str = ""
    exp: int = 0
    level: int = 1
    level_effect: str = "normal"
    name_color: str = ""
    text_effect: str = ""
    next_exp: int = 0
    can_video: bool = False
    is_friend: bool = False
    friend_status: str = ""   # "" / pending / accepted / rejected / outgoing


class TaskItemOut(BaseModel):
    key: str
    name: str
    exp: int
    limit: int
    done: int
    desc: str = ""


class TaskListOut(BaseModel):
    exp: int
    level: int
    level_effect: str
    next_exp: int
    cur_level_exp: int
    signed_today: bool = False
    can_video: bool = False
    tasks: List[TaskItemOut] = []


class SignResultOut(BaseModel):
    ok: bool
    gained: int = 0
    exp: int = 0
    level: int = 1
    level_effect: str = "normal"
    msg: str = ""
    coin: float = 0.0            # 本次签到获得金币（支持小数）
    balance: float = 0.0         # 签到后金币余额
    balance_cents: int = 0       # 签到后余额（分）


# ---------- 排行榜（v2.1） ----------
class RankItemOut(BaseModel):
    rank: int = 0                  # 名次（从 1 开始）
    user_id: int
    username: str = ""
    nickname: str = ""
    avatar: str = ""
    level: int = 1
    level_effect: str = "normal"
    name_color: str = ""
    text_effect: str = ""
    is_vip: bool = False
    score: float = 0               # 计分：签到=天数，发帖=帖子数，富豪=金币
    is_me: bool = False            # 是否为当前登录用户
    followed: bool = False         # 当前用户是否已关注


class RankOut(BaseModel):
    type: str = "sign"            # sign=签到榜 / post=发帖榜
    range: str = "all"            # all=总榜 / day=日榜 / week=周榜
    updated_at: datetime = Field(default_factory=datetime.utcnow)
    my_rank: int = 0              # 我的名次（0=未上榜）
    my_score: float = 0           # 我的分数
    items: List[RankItemOut] = []


# ---------- 好友 ----------
class FriendRequestIn(BaseModel):
    username: str = Field(..., min_length=1, max_length=50)


class FriendOut(BaseModel):
    id: int
    username: str
    nickname: str = ""
    avatar: str = ""
    level: int = 1
    level_effect: str = "normal"
    unread: int = 0


class FriendReqOut(BaseModel):
    id: int          # friendship id
    user_id: int
    username: str
    nickname: str = ""
    avatar: str = ""
    level: int = 1
    level_effect: str = "normal"
    message: str = ""
    created_at: datetime


# ---------- 聊天 ----------
class ChatSendIn(BaseModel):
    kind: str = "text"          # text / image / video
    content: str = ""
    receiver_username: Optional[str] = None
    receiver_id: Optional[int] = None


class ChatMsgOut(BaseModel):
    id: int
    sender_id: int
    receiver_id: int
    kind: str = "text"
    content: str = ""
    is_read: bool = False
    is_recalled: bool = False
    created_at: datetime
    sender_name: str = ""
    sender_username: str = ""
    sender_avatar: str = ""
    sender_level: int = 1
    sender_effect: str = "normal"
    sender_is_vip: bool = False


class ChatConvOut(BaseModel):
    peer_id: int
    peer_username: str
    peer_nickname: str = ""
    peer_avatar: str = ""
    peer_level: int = 1
    peer_effect: str = "normal"
    last_kind: str = "text"
    last_content: str = ""
    last_at: Optional[datetime] = None
    unread: int = 0


# ---------- 邮箱验证码 / 账号安全 ----------
class SendCodeIn(BaseModel):
    """发送验证码：purpose = register / reset / bind"""
    email: str = Field(..., max_length=120)
    purpose: str = Field("register", max_length=20)
    # CAPTCHA_V1: 人机验证
    captcha_token: str = ""
    captcha_answer: int = 0


class ResetPasswordIn(BaseModel):
    """忘记密码：邮箱 + 验证码 + 新密码"""
    email: str = Field(..., max_length=120)
    code: str = Field(..., max_length=10)
    new_password: str = Field(..., min_length=6, max_length=100)


class ChangePasswordIn(BaseModel):
    old_password: str = Field(..., min_length=1, max_length=100)
    new_password: str = Field(..., min_length=6, max_length=100)


class ChangeUsernameIn(BaseModel):
    new_username: str = Field(..., min_length=3, max_length=50)
    password: str = Field(..., min_length=1, max_length=100)


class ChangeEmailIn(BaseModel):
    """换绑邮箱：新邮箱 + 验证码（发给新邮箱）"""
    new_email: str = Field(..., max_length=120)
    code: str = Field(..., max_length=10)


class ChatSettingIn(BaseModel):
    """聊天个性化：气泡主题 / 背景图 / 名字颜色 / 文字特效"""
    chat_theme: Optional[str] = Field(None, max_length=30)
    chat_bg: Optional[str] = Field(None, max_length=255)
    name_color: Optional[str] = Field(None, max_length=20)
    text_effect: Optional[str] = Field(None, max_length=20)


# ==================== 应用商店（v9.0 新增） ====================
class AppCreateIn(BaseModel):
    name: str
    package_name: str = ""
    version: str = ""
    summary: str = ""
    description: str = ""
    icon: str = ""
    screenshots: List[str] = []
    category: str = ""
    upload_type: str = "external"   # direct（会员直传）/ external（外链）
    ext_link: str = ""              # 外链下载地址
    apk_url: str = ""
    apk_size: int = 0
    is_paid: bool = False
    price: int = 0


class AppOut(BaseModel):
    id: int
    name: str = ""
    package_name: str = ""
    version: str = ""
    summary: str = ""
    description: str = ""
    icon: str = ""
    screenshots: List[str] = []
    category: str = ""
    upload_type: str = "external"
    apk_url: str = ""
    apk_size: int = 0
    ext_link: str = ""
    status: str = "pending"
    reject_reason: str = ""
    download_count: int = 0
    view_count: int = 0
    uploader_id: int = 0
    uploader_name: str = ""
    is_paid: bool = False
    price: int = 0
    tip_total: int = 0
    purchased: bool = False
    created_at: datetime


class AppCommentIn(BaseModel):
    content: str
    rating: int = 5


class AppCommentOut(BaseModel):
    id: int
    app_id: int
    user_id: int
    nickname: str = ""
    avatar: str = ""
    content: str = ""
    rating: int = 5
    created_at: datetime


# ==================== 社交：关注 / 个人详情 / 私信 ====================
class SocialUserOut(BaseModel):
    id: int
    uid: str = ""          # UID_FIX_V1: 个人主页展示 8 位 UID
    username: str
    nickname: str = ""
    avatar: str = ""
    exp: int = 0
    level: int = 1
    level_effect: str = "normal"
    is_vip: bool = False
    follower_count: int = 0
    following_count: int = 0
    followed: bool = False
    is_self: bool = False
    moment_count: int = 0
    app_count: int = 0
    page_bg: str = ""
    bio: str = ""
    role_tag: str = ""
    medals: list[str] = []
    honor: str = ""
    # FRAME_WIRE: 佩戴的头像框图片
    frame_image: str = ""
    # IP_REGION_V1: 归属地（隐藏时「未知」）
    ip_region: str = "未知"
    # TAG_REVIEW_V1: 个性标签 + 审核状态
    customize: str = ""
    customize_status: str = "ok"


class CardUserOut(BaseModel):
    id: int
    username: str
    nickname: str = ""
    avatar: str = ""
    level: int = 1
    level_effect: str = "normal"
    is_vip: bool = False
    followed: bool = False
    role_tag: str = ""
    medals: list[str] = []
    honor: str = ""


class PrivateMsgIn(BaseModel):
    content: str = Field(..., min_length=1, max_length=500)


class PrivateMsgOut(BaseModel):
    id: int
    sender_id: int
    receiver_id: int
    content: str = ""
    is_read: bool = False
    created_at: datetime
    msg_type: str = "text"
    packet_id: int = 0


class PrivateConvOut(BaseModel):
    user: CardUserOut
    last_msg: str = ""
    last_time: Optional[datetime] = None
    unread: int = 0



# ==================== Tools / Tools upload ====================
class ToolCreateIn(BaseModel):
    name: str
    cover: str = ""
    intro: str = ""
    url: str




class ToolOut(BaseModel):
    id: int
    name: str = ""
    cover: str = ""
    intro: str = ""
    url: str = ""
    status: str = "pending"
    reject_reason: str = ""
    use_count: int = 0
    uploader_id: int = 0
    uploader_name: str = ""
    created_at: datetime




# ==================== App paid / tip ====================
class AppTipIn(BaseModel):
    amount: int = 10




class AppTipSummary(BaseModel):
    app_id: int
    total: int = 0
    count: int = 0
    top: List[dict] = []




class AppPurchaseOut(BaseModel):
    ok: bool = True
    balance: float = 0.0
    message: str = ""


# ================= POLL_V1 =================
class PollOptionIn(BaseModel):
    text: str = ""


class PollCreateIn(BaseModel):
    question: str = ""
    options: List[PollOptionIn] = []
    end_at: Optional[datetime] = None


class PollOptionOut(BaseModel):
    id: int
    text: str
    votes: int = 0
    percent: float = 0.0
    my_vote: bool = False


class PollOut(BaseModel):
    id: int
    moment_id: int
    question: str
    multi: bool = False
    end_at: Optional[datetime] = None
    ended: bool = False
    total_votes: int = 0
    options: List[PollOptionOut] = []
    my_option_id: Optional[int] = None
    can_vote: bool = True


class PollVoteIn(BaseModel):
    option_id: int
