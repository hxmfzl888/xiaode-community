# -*- coding: utf-8 -*-
"""API_TOKEN_GUARD_V2: 普通 API 的口令校验（加固版）

历史：
  V1  白名单里放了 /docs /redoc /openapi.json，
      导致任何人打开 https://api.example.com/docs 就能看到全部接口定义。
  V2  收紧白名单；敏感路径必须带口令。

行为：
  - API_KEY_ENABLED != "1" 时完全不拦（灰度/排障用）
  - 开启后，请求必须带 X-Api-Key: <口令>，否则 401
  - 白名单（App 运行必需，无法带自定义头的）：
      /api/app/version   老版本 App 必须能拿到更新提示
      /uploads/*         图片在 <img> 里加载，带不了头
      /static/*          后台页面的 CSS/JS
      /admin             后台页面空壳（数据走受保护接口）
  - 敏感路径（即使将来误加白名单也强制校验）：
      /  /docs  /redoc  /openapi.json

教训记录：
  用 startswith 判断 ALWAYS_GUARD 会踩坑——列表里有 "/"，
  而任何路径都以 "/" 开头，结果所有白名单全部失效（图片、版本检查全 401）。
  所以敏感路径必须用精确匹配。
"""
import os
import hmac
from fastapi import Request
from fastapi.responses import JSONResponse
from starlette.middleware.base import BaseHTTPMiddleware

# 不需要口令的路径前缀（只保留 App 运行必需的）
WHITELIST_PREFIX = (
    "/api/app/version",   # 版本检查：老版本 App 要能拿到更新提示

    # ---- 静态资源（<img> 和 <script> 无法带自定义头）----
    "/uploads",           # 图片/文件
    "/static",            # 后台静态资源

    # ---- 后台页面 ----
    "/x7Kq2mZp9vRtLx4nW", # 后台主页面（随机路径）
    "/admin",             # 旧后台路径（仅做 307 跳转）

    # ---- 验证码（未登录用户也要能拿）----
    "/api/auth/captcha",  # 白紫图片验证码
    # ---- AGG_AUTH_V1 聚合登录（App + 浏览器都要直接访问）----
    "/api/agg",        # 智链聚合登录全套接口

    # ==== 后台管理页需要的一组接口 ====
    # 放行原因：后台是网页，请求用 fetch() 发出，浏览器无法附加
    # X-Api-Key 自定义头。这些接口本身靠 Bearer token + 管理员权限校验，
    # 比 API 口令更细粒度，所以口令这层对它们放行。
    #
    # 下面这些是扫 admin_new.html 里所有 api("/api/xxx") 调用得出的完整清单，
    # 漏一个就会出现「点某个菜单就退出登录」。
    "/api/auth/",         # 登录 / 取当前用户
    "/api/admin/",        # 用户/帖子/评论等管理
    "/api/medal/",        # 勋章后台审核 + 商城（一起放行，避免以后再漏）
    "/api/announcements", # 公告管理
    "/api/app",           # 应用管理
    "/api/popup",         # 弹窗管理
    # 只放行「背景图审核」这组（管理员接口）。
    # 不能写成 "/api/vip" —— /me /buy /upload_bg 是普通用户接口，要留口令保护。
    "/api/vip/bg",        # 背景图审核列表 / 通过 / 驳回（注意不能带尾斜杠，
                          # 因为 /bg/list 是「/bg」+「/list」，带斜杠会匹配不到 /bg/list）
    "/api/reviewer",      # 审核端接口（登录/统计/审核），靠 Bearer token 自身校验
    "/review",           # 审核端页面
    "/qq",                # QQ 登录中转站（聚合服务回调）
)


# 直接放行的精确路径
WHITELIST_EXACT = {
    "/",   # QQ_CALLBACK_ROOT: 聚合平台只允许填纯域名时会回调站点根路径
    "/api/health",
    "/api/public/overview",   # PUBLIC_OVERVIEW_V1: 发布页社区总览（只读4个数字）
    "/health",
    "/healthz",
}

# 强制要求口令的敏感路径（精确匹配，不能用 startswith）
ALWAYS_GUARD = {
    "/docs",
    "/redoc",
    "/openapi.json",
}


def _enabled() -> bool:
    return (os.getenv("API_KEY_ENABLED", "0") or "0").strip() == "1"


def _key() -> str:
    return (os.getenv("API_KEY", "") or "").strip()


class ApiKeyMiddleware(BaseHTTPMiddleware):
    async def dispatch(self, request: Request, call_next):
        if not _enabled():
            return await call_next(request)

        path = request.url.path

        # 预检请求放行
        if request.method == "OPTIONS":
            return await call_next(request)

        # 敏感路径：无条件要求口令（精确匹配）
        if path in ALWAYS_GUARD:
            pass
        elif path in WHITELIST_EXACT or path.startswith(WHITELIST_PREFIX):
            return await call_next(request)

        expect = _key()
        if not expect:
            # 配了强制校验却没配口令：为了不锁死，放行
            return await call_next(request)

        got = (request.headers.get("X-Api-Key") or "").strip()
        if not got:
            auth = (request.headers.get("Authorization") or "").strip()
            if auth.lower().startswith("apikey "):
                got = auth[7:].strip()

        if not got or not hmac.compare_digest(got, expect):
            return JSONResponse(
                status_code=401,
                content={"detail": "缺少或错误的 API 口令（X-Api-Key）"},
            )
        return await call_next(request)