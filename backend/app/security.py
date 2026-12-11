# -*- coding: utf-8 -*-
"""SECURITY_V4: 违规词审查（用户指定词表，命中即封 3 天）

命中处理：
  · 注册（用户名/昵称）→ 拒绝，返回 400
  · 已登录用户（昵称/发帖/评论）→ 封禁 BAN_DAYS 天，并告知解封时间
"""
from fastapi import HTTPException
import datetime

# 用户提供的违规词表（大小写不敏感、忽略空格与常见分隔符）
BANNED_WORDS = [
    "1989.6.4", "1989 6 4",
    "习近平",
    "爆操",
    "操死你妈",
    "大鸡扒",
    "鸡吧",
    "鸡鸡",
    "操b",
    "中国共产党",
    "台独",
    "反攻大陆",
]

# TAIWAN 语境规则：单独出现不拦，和这些词同时出现才拦
#   放行：「台湾是中国的一部分」「台湾省」「台湾同胞」「去台湾旅游」「收复台湾」「台湾美食」
#   拦截：台湾独立 / 台独 / 台湾是一个国家 / 台湾不属于中国 ...
#   注意：不要用「独立」这种宽泛词 —— 「独立开发者」「独立完成」会被误伤，
#        所以只保留「台湾独立」「台独」这种明确组合。
TAIWAN_WORD = "台湾"
TAIWAN_BAD_CONTEXT = [
    "台湾独立", "台独", "台湾建国", "台湾共和国",
    "台湾是一个国家", "台湾是独立国家", "台湾不属于中国",
    "台湾不是中国的", "反攻大陆",
]

# 命中后封禁天数
BAN_DAYS = 3


def _normalize(text: str) -> str:
    """归一化：转小写、去掉空白和常见替换符号，防止用空格/符号绕过"""
    if not text:
        return ""
    t = str(text).lower()
    for ch in [" ", "\t", "\n", "\r", ".", "-", "_", "*", "#", "@", "·", "／", "/", "\\"]:
        t = t.replace(ch, "")
    return t


def find_banned(text: str):
    """返回命中的违规词；没命中返回 None

    WORD_FIX_V1: 「台湾」不再裸词匹配 —— 只在敏感语境下才算违规，
    避免把「台湾是中国的一部分」这种正常表达误伤。
    """
    norm = _normalize(text)
    if not norm:
        return None
    for w in BANNED_WORDS:
        if _normalize(w) in norm:
            return w
    # 台湾：必须同时出现敏感语境词才判违规
    if TAIWAN_WORD in norm:
        for ctx in TAIWAN_BAD_CONTEXT:
            if _normalize(ctx) in norm:
                return TAIWAN_WORD + "（" + ctx + "）"
    return None


class BannedContentError(Exception):
    """内容包含违规词"""

    def __init__(self, word: str):
        self.word = word
        super().__init__("内容包含违规词：%s" % word)


def ban_user(db, user, word: str, where: str = ""):
    """把用户封禁 BAN_DAYS 天，返回解封时间"""
    until = datetime.datetime.utcnow() + datetime.timedelta(days=BAN_DAYS)
    user.is_banned = True
    user.ban_until = until
    user.ban_reason = "发布违规内容（%s）：%s" % (word, where or "系统检测")
    db.commit()
    return until


def check_or_ban(db, user, text: str, where: str = ""):
    """检查文本；命中则封号并抛异常
    返回 None 表示通过
    """
    word = find_banned(text)
    if not word:
        return None
    until = ban_user(db, user, word, where)
    # BAN_HTTP_V1: 必须用 HTTPException，否则 FastAPI 会包成 500
    raise HTTPException(
        status_code=400,
        detail="内容包含违规词，账号已被封禁至 %s（封 3 天）"
        % until.strftime("%Y-%m-%d %H:%M"),
    )


def check_or_warn(text: str):
    """只检查不封号：命中返回违规词，未命中返回 None。
    用于发帖/评论/消息等正文内容 —— 用户要求「发消息提醒」而不是封号。
    """
    return find_banned(text)


def check_name_or_ban(db, user, name: str):
    """名字类内容（昵称）命中 → 封 3 天。用户名在注册时就拒绝了，走不到这里。"""
    return check_or_ban(db, user, name, where="昵称")
