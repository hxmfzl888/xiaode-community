# -*- coding: utf-8 -*-
"""
EMAIL_WHITELIST_V1 —— 注册仅允许主流邮箱

需求：注册时只接受主流邮箱服务商，其他自建/小众/临时邮箱一律拒绝。
（与 email_guard.py 的黑名单是互补关系：黑名单继续生效，白名单从严把关）

规则：
    * 精确匹配域名
    * 支持子域：例如 mail.qq.com 视为 qq.com 通过
    * 大小写不敏感
"""

# 允许的邮箱域名（精确匹配 + 子域放行）
ALLOWED_DOMAINS = {
    # ---- 腾讯 ----
    "qq.com",
    "foxmail.com",
    "vip.qq.com",
    # ---- 网易 ----
    "163.com",
    "126.com",
    "yeah.net",
    "188.com",
    "vip.163.com",
    "vip.126.com",
    # ---- 阿里 ----
    "aliyun.com",
    "alibaba.com",
    # ---- 新浪 / 搜狐 ----
    "sina.com",
    "sina.cn",
    "sohu.com",
    # ---- 运营商 ----
    "139.com",
    "189.cn",
    "wo.cn",
    # ---- 国际主流 ----
    "gmail.com",
    "googlemail.com",
    "outlook.com",
    "hotmail.com",
    "live.com",
    "msn.com",
    "icloud.com",
    "me.com",
    "mac.com",
    "yahoo.com",
    "yahoo.co.jp",
    "protonmail.com",
    "proton.me",
    "yandex.com",
}

# 给用户看的友好提示
ALLOWED_HINT = "qq.com、163.com、126.com、gmail.com、outlook.com、icloud.com 等"


def _domain_of(email: str) -> str:
    e = (email or "").strip().lower()
    if "@" not in e:
        return ""
    return e.rsplit("@", 1)[-1].strip().rstrip(".")


def is_allowed_email(email: str) -> tuple:
    """
    返回 (是否允许, 拒绝原因)
    允许 -> (True, "")
    拒绝 -> (False, "仅支持主流邮箱（...）")
    """
    domain = _domain_of(email)
    if not domain:
        return False, "请输入正确的邮箱地址"

    if domain in ALLOWED_DOMAINS:
        return True, ""

    # 子域放行：mail.163.com / m.qq.com
    for d in ALLOWED_DOMAINS:
        if domain.endswith("." + d):
            return True, ""

    return False, f"仅支持主流邮箱（{ALLOWED_HINT}）"


def allowed_domains_list() -> list:
    """给前端下拉/提示用"""
    return sorted(ALLOWED_DOMAINS)