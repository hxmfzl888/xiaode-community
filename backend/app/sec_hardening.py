# -*- coding: utf-8 -*-
"""
SEC_HARDEN_V1: 统一安全加固工具
- 全站限流（内存令牌桶，无需 Redis）
- 真实 IP 提取（兼容 nginx 反代）
- 上传文件二进制头校验（防伪装图片）
- XSS 转义 / 输入清洗
"""
import os
import re
import time
import threading
from collections import defaultdict
from typing import Optional

# ============================================================
# 一、真实 IP 提取
# ============================================================
# 本机反代地址，这些来源的 XFF 才是可信的
_TRUSTED_PROXIES = {"127.0.0.1", "::1", "localhost"}


def get_real_ip(request) -> str:
    """
    取用户真实 IP。
    nginx 反代会带 X-Forwarded-For / X-Real-IP，
    但必须只在**来自本机反代**时才信任，否则客户端可伪造。
    """
    try:
        peer = request.client.host if request.client else ""
        if peer in _TRUSTED_PROXIES:
            # 优先 X-Real-IP（nginx 设置的单一值，最可信）
            xri = (request.headers.get("x-real-ip") or "").strip()
            if xri:
                return xri[:64]
            xff = (request.headers.get("x-forwarded-for") or "").strip()
            if xff:
                # 取最后一个（最接近服务器的可信段），防止客户端伪造首段
                parts = [p.strip() for p in xff.split(",") if p.strip()]
                if parts:
                    return parts[-1][:64]
        return peer[:64] or "unknown"
    except Exception:
        return "unknown"


# ============================================================
# 二、全站限流（内存令牌桶）
# ============================================================
class RateLimiter:
    """
    线程安全的内存限流器。
    结构：{ key: [timestamp, timestamp, ...] }，滑动窗口。
    单进程够用；多进程需换 Redis。
    """

    def __init__(self):
        self._hits = defaultdict(list)
        self._lock = threading.Lock()
        self._last_clean = time.time()

    def hit(self, key: str, limit: int, window: int) -> bool:
        """记录一次请求。返回 True=超限(应拦截)，False=放行。"""
        now = time.time()
        with self._lock:
            bucket = self._hits[key]
            # 剔除窗口外的旧记录
            cutoff = now - window
            if bucket and bucket[0] < cutoff:
                self._hits[key] = bucket = [t for t in bucket if t >= cutoff]
            if len(bucket) >= limit:
                return True
            bucket.append(now)
            # 周期性清理，防内存膨胀
            if now - self._last_clean > 300:
                self._cleanup(now)
                self._last_clean = now
            return False

    def _cleanup(self, now):
        dead = [k for k, v in self._hits.items() if not v or v[-1] < now - 3600]
        for k in dead:
            self._hits.pop(k, None)

    def remaining(self, key: str, limit: int, window: int) -> int:
        now = time.time()
        with self._lock:
            bucket = [t for t in self._hits.get(key, []) if t >= now - window]
            return max(0, limit - len(bucket))


limiter = RateLimiter()

# 全站默认规则：300 次 / 60 秒
GLOBAL_LIMIT = int(os.getenv("RL_GLOBAL_LIMIT", "300"))
GLOBAL_WINDOW = int(os.getenv("RL_GLOBAL_WINDOW", "60"))

# 敏感接口单独规则：(limit, window)
SENSITIVE_RULES = {
    "/api/auth/login":          (10, 300),    # 登录：10 次 / 5 分钟
    "/api/auth/register":       (8, 300),    # 注册：8 次 / 5 分钟
    "/api/auth/send_code":      (5, 300),    # 发验证码：5 次 / 5 分钟
    "/api/auth/reset_password": (8, 300),    # 重置密码：8 次 / 5 分钟
    "/api/auth/captcha":        (60, 60),    # 取验证码：60 次 / 分钟
    "/api/apps/upload_apk":     (10, 600),    # 传 APK：10 次 / 10 分钟
    "/api/apps/upload_icon":    (40, 600),
    "/api/apps/upload_shot":    (60, 600),
    "/api/resources/upload_file": (10, 600),
    "/api/moments/upload_code_file": (20, 3600),   # CODE_FILE_V1: 代码文件上传 20 次/小时
    "/api/resources/upload_cover": (40, 600),
    "/api/resources/upload_shot": (60, 600),
    # ---- SEC_SETTING_RL_V1 安全设置页敏感操作：3 次 / 30 分钟 ----
    "/api/users/change_password": (3, 1800),   # 修改密码
    "/api/users/change_username": (3, 1800),   # 修改用户名
    "/api/users/change_email":    (3, 1800),   # 换绑邮箱
    "/api/users/delete_account":  (3, 1800),   # 注销账号
}


def check_rate(request, path: str) -> Optional[tuple]:
    """
    返回 (limit, retry_after) 表示超限；None 表示放行。
    """
    # 静态资源、文档、健康检查不限流
    if path.startswith(("/uploads", "/static", "/favicon", "/docs", "/redoc", "/openapi")):
        return None

    ip = get_real_ip(request)

    # 精确匹配敏感接口
    for rule_path, (limit, window) in SENSITIVE_RULES.items():
        if path == rule_path:
            if limiter.hit("S:%s:%s" % (rule_path, ip), limit, window):
                return (limit, window)
            return None

    # 全站兜底
    if limiter.hit("G:%s" % ip, GLOBAL_LIMIT, GLOBAL_WINDOW):
        return (GLOBAL_LIMIT, GLOBAL_WINDOW)
    return None


# ============================================================
# 三、上传文件二进制头校验
# ============================================================
# 各格式魔数（文件头）
_MAGIC = {
    "jpg":  [b"\xff\xd8\xff"],
    "jpeg": [b"\xff\xd8\xff"],
    "png":  [b"\x89PNG\r\n\x1a\n"],
    "gif":  [b"GIF87a", b"GIF89a"],
    "webp": [b"RIFF"],          # 需额外检查 8-12 字节为 WEBP
    "bmp":  [b"BM"],
    # 非图片
    "zip":  [b"PK\x03\x04", b"PK\x05\x06"],
    "apk":  [b"PK\x03\x04"],
    "pdf":  [b"%PDF"],
    "mp4":  [b"\x00\x00\x00\x18ftyp", b"\x00\x00\x00\x20ftyp"],
    "rar":  [b"Rar!\x1a\x07"],
    "7z":   [b"7z\xbc\xaf\x27\x1c"],
}

# 明确拒绝的危险内容（脚本/可执行）
_DANGEROUS = [
    b"<?php", b"<?=", b"<script", b"#!/bin/", b"#!/usr/bin",
    b"<%", b"MZ\x90\x00",       # PE 可执行
    b"\x7fELF",                  # Linux 可执行
]


def sniff_type(data: bytes) -> Optional[str]:
    """按二进制头判断真实类型，返回后缀名；无法识别返回 None。"""
    if not data or len(data) < 4:
        return None
    head = data[:32]

    # 危险内容优先判定
    low = head.lower()
    for sig in _DANGEROUS:
        if sig.lower() in low:
            return "DANGEROUS"

    for ext, sigs in _MAGIC.items():
        for sig in sigs:
            if head.startswith(sig):
                if ext == "webp":
                    # RIFF....WEBP
                    if len(data) >= 12 and data[8:12] == b"WEBP":
                        return "webp"
                    continue
                return ext
    return None


def validate_image(data: bytes, allowed=("jpg", "jpeg", "png", "gif", "webp", "bmp")) -> str:
    """
    校验是否为真正的图片。返回真实后缀；不合法抛 ValueError。
    """
    t = sniff_type(data)
    if t == "DANGEROUS":
        raise ValueError("文件内容包含危险代码，已拒绝")
    if not t:
        raise ValueError("无法识别的文件格式（不是有效图片）")
    if t not in allowed:
        raise ValueError("不允许的文件类型：%s" % t)
    return "jpg" if t == "jpeg" else t


def validate_archive(data: bytes, allowed=("zip", "apk", "rar", "7z")) -> str:
    """校验压缩包/APK，返回真实后缀；不合法抛 ValueError。"""
    t = sniff_type(data)
    if t == "DANGEROUS":
        raise ValueError("文件内容包含危险代码，已拒绝")
    if not t or t not in allowed:
        raise ValueError("不是有效的安装包/压缩包")
    return t


# ============================================================
# 四、安全文件名
# ============================================================
import uuid as _uuid


def safe_filename(real_ext: str) -> str:
    """
    生成绝对安全的新文件名。
    - 完全丢弃用户原名（防路径穿越 ../../etc/passwd）
    - 时间戳 + UUID，纯 ASCII，无特殊字符
    """
    ext = re.sub(r"[^a-z0-9]", "", (real_ext or "").lower())[:8]
    return "%s_%s%s" % (
        time.strftime("%Y%m%d%H%M%S"),
        _uuid.uuid4().hex,
        ("." + ext) if ext else "",
    )


# ============================================================
# 五、XSS 转义 / 输入清洗
# ============================================================
_HTML_ESCAPE = dict((c, e) for c, e in [
    (chr(38), chr(38) + 'amp;'),
    (chr(60), chr(38) + 'lt;'),
    (chr(62), chr(38) + 'gt;'),
    (chr(34), chr(38) + 'quot;'),
    (chr(39), chr(38) + '#x27;'),
    (chr(47), chr(38) + '#x2F;'),
])



def html_escape(s) -> str:
    """把 HTML 特殊字符全部转义。"""
    if s is None:
        return ""
    if not isinstance(s, str):
        s = str(s)
    out = []
    for ch in s:
        out.append(_HTML_ESCAPE.get(ch, ch))
    return "".join(out)


# 需要在入库前清理的事件属性/危险协议
_XSS_PATTERNS = [
    (re.compile(r"<\s*script[^>]*>.*?<\s*/\s*script\s*>", re.I | re.S), ""),
    (re.compile(r"<\s*script[^>]*/?>", re.I), ""),
    (re.compile(r"<\s*/\s*script\s*>", re.I), ""),
    (re.compile(r"<\s*iframe[^>]*>.*?<\s*/\s*iframe\s*>", re.I | re.S), ""),
    (re.compile(r"<\s*iframe[^>]*/?>", re.I), ""),
    (re.compile(r"<\s*object[^>]*>.*?<\s*/\s*object\s*>", re.I | re.S), ""),
    (re.compile(r"<\s*embed[^>]*/?>", re.I), ""),
    (re.compile(r"<\s*svg[^>]*>.*?<\s*/\s*svg\s*>", re.I | re.S), ""),
    (re.compile(r"<\s*svg[^>]*/?>", re.I), ""),
    # 事件属性：onerror= / onclick= / onload= ...
    (re.compile(r"\son[a-z]+\s*=\s*(\"[^\"]*\"|'[^']*'|[^\s>]+)", re.I), ""),
    # javascript: / vbscript: / data:text/html
    (re.compile(r"javascript\s*:", re.I), ""),
    (re.compile(r"vbscript\s*:", re.I), ""),
    (re.compile(r"data\s*:\s*text/html", re.I), ""),
    # 表达式注入
    (re.compile(r"expression\s*\(", re.I), ""),
]


# SANITIZE_V2: 匹配任意 HTML 标签
_TAG_RE = re.compile(r"<[^>]{0,200}>")


def sanitize_text(s, max_len: Optional[int] = None, strip: bool = True) -> str:
    """
    入库前清洗文本：
    1. 去掉标签/事件属性/危险协议
    2. 可选长度截断
    3. 可选去首尾空白
    """
    if s is None:
        return ""
    if not isinstance(s, str):
        s = str(s)
    for pat, rep in _XSS_PATTERNS:
        s = pat.sub(rep, s)
    # SANITIZE_V2: 彻底剥离残余 HTML 标签（保留纯文本）
    s = _TAG_RE.sub("", s)
    # SANITIZE_V2: 再把残留的裸尖括号转义，防止拼出标签
    s = s.replace("<", chr(38) + "lt;").replace(">", chr(38) + "gt;")
    if strip:
        s = s.strip()
    if max_len and max_len > 0 and len(s) > max_len:
        s = s[:max_len]
    return s


def clamp_len(s: str, max_len: int) -> str:
    """纯长度截断（不做内容处理）。"""
    if not isinstance(s, str):
        s = "" if s is None else str(s)
    return s[:max_len] if max_len > 0 else s
