# -*- coding: utf-8 -*-
"""
AVATAR_REVIEW_V1 —— 头像静默审核

设计原则（用户明确要求）：
    * 用户上传头像后，**自己立刻能看到**，不提示"审核中"
    * 其他人看不到，直到管理员审核通过
    * 前端无需做任何特殊处理，用户完全无感知

对外规则：
    avatar_status == "approved"  ->  返回真实 avatar
    其它（pending / rejected）   ->  返回空串（前端自动回退默认头像）

因此所有「返回别人的头像」的地方，都应改用 pub_avatar(u)；
只有「返回自己的头像」的地方继续用 u.avatar。

历史数据兼容：新增字段默认值 = "approved"，
所以已存在的老用户头像全部立即可见，不受影响。
"""

from typing import Any

DEFAULT_STATUS = "approved"


def avatar_status_of(u: Any) -> str:
    """安全读取审核状态，兼容字段缺失/None。"""
    if u is None:
        return DEFAULT_STATUS
    st = getattr(u, "avatar_status", None)
    if not st:
        return DEFAULT_STATUS
    return str(st)


def pub_avatar(u: Any) -> str:
    """对外可见的头像 URL —— 未通过审核时返回空串。"""
    if u is None:
        return ""
    if avatar_status_of(u) != "approved":
        return ""
    return (getattr(u, "avatar", "") or "")


def self_avatar(u: Any) -> str:
    """自己的头像 —— 无论是否审核都返回真实值（自己看得到）。"""
    if u is None:
        return ""
    return (getattr(u, "avatar", "") or "")


def is_pending(u: Any) -> bool:
    return avatar_status_of(u) == "pending"