# -*- coding: utf-8 -*-
"""小德日历 API - 程序入口

启动：
    uvicorn app.main:app --host 0.0.0.0 --port 8000
或：
    python -m app.main

文档（浏览器打开）：
    http://127.0.0.1:8000/docs
网页后台：
    http://127.0.0.1:8000/admin
"""
import os
# SEC_FIX: 自动加载 .env（必须在其他模块读取环境变量之前）
try:
    from dotenv import load_dotenv as _ld
    _ld(os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), ".env"))
except Exception:
    pass

from fastapi import FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse, FileResponse
from fastapi.staticfiles import StaticFiles

from .database import Base, engine
from app.routers import detail_router, medal_router
from .routers import (
    red_packet_router,
    coins_router,
    auth_router,
    moments_router,
    diaries_router,
    users_router,
    announcements_router,
    notifications_router,
    chat_router,
    chat_ext_router,
    channels_router,
    version_router,
    vip_router,
    weather_router,
    task_router,
    admin_router,
    polls_router,
    frames_router,
    game_router,
    apps_router,
    resources_router,
    qq_relay,
    agg_auth,  # AGG_AUTH_V1
    agg_bind,  # AGG_BIND_V2
    tools_router,
    search_router,
    ai_router,
    qr_router,
    social_router,
    reviewer_router,
    ads_router,
    redeem_router,
    tip_router,
    splash_router,
)

# 首次启动自动建表
Base.metadata.create_all(bind=engine)

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UPLOAD_DIR = os.path.join(BASE_DIR, "uploads")
os.makedirs(os.path.join(UPLOAD_DIR, "avatars"), exist_ok=True)
os.makedirs(os.path.join(UPLOAD_DIR, "images"), exist_ok=True)
STATIC_DIR = os.path.join(BASE_DIR, "static")
os.makedirs(STATIC_DIR, exist_ok=True)

app = FastAPI(
    title="小德日历 API",
    description="为「小德日历」App 提供 账号登录 / 朋友圈 / 日记 / 头像 / 评论 / 公告 的云端接口，并带网页后台。",
    version="2.0.0",
)

# API_TOKEN_GUARD_V1: 普通 API 口令校验（灰度期默认关闭）
from .api_guard import ApiKeyMiddleware  # noqa: E402
app.add_middleware(ApiKeyMiddleware)

# SEC_CORS_WHITELIST: 跨域白名单（不再使用 *）
# App 使用 Bearer Token（非 Cookie），跨域风险本来就低；这里进一步收紧。
import os as _os2
_DEFAULT_ORIGINS = [
    "https://example.com",
    "https://example.com",
    "https://api.example.com",
    "https://bank.example.com",
    "https://jlb.example.com",
    "https://example.com",
    "https://xiaode.i520.gay",
]
_env_origins = (_os2.environ.get("XIAODE_CORS_ORIGINS") or "").strip()
if _env_origins:
    CORS_ORIGINS = [x.strip() for x in _env_origins.split(",") if x.strip()]
else:
    CORS_ORIGINS = _DEFAULT_ORIGINS
# 安卓原生 App 请求不带 Origin（或为 null），CORS 不生效，无需放行
app.add_middleware(
    CORSMiddleware,
    allow_origins=CORS_ORIGINS,
    allow_origin_regex=r"^https?://(localhost|127\.0\.0\.1)(:\d+)?$",
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)

# 静态：上传的图片
app.mount("/uploads", StaticFiles(directory=UPLOAD_DIR), name="uploads")
# 静态：网页后台前端资源
# 静态：后台前端资源（禁止直接下载 .html 源码，防止后台被拷贝）
from starlette.responses import PlainTextResponse as _PTR


class _GuardedStatic(StaticFiles):
    async def get_response(self, path, scope):
        if path.lower().endswith(".html"):
            return _PTR("403 Forbidden", status_code=403)
        return await super().get_response(path, scope)


app.mount("/static", _GuardedStatic(directory=STATIC_DIR), name="static")

# 路由注册
from .routers import popup_router
from .routers import public_overview  # PUBLIC_OVERVIEW_V1

# ================= SEC_RATELIMIT_V1 =================
# 全站 API 限流：同 IP 60 次/分钟；登录注册 5 次/5 分钟
# 超限返回 429 Too Many Requests
from .sec_hardening import check_rate, get_real_ip  # noqa: E402


@app.middleware("http")
async def _sec_ratelimit(request, call_next):
    path = request.url.path or ""
    hit = check_rate(request, path)
    if hit:
        limit, window = hit
        from fastapi.responses import JSONResponse
        return JSONResponse(
            status_code=429,
            content={
                "detail": "请求过于频繁，请稍后再试",
                "limit": limit,
                "window": window,
            },
            headers={
                "Retry-After": str(window),
                "X-RateLimit-Limit": str(limit),
                "X-RateLimit-Window": str(window),
            },
        )
    response = await call_next(request)
    # 回写剩余额度，方便客户端自适应
    try:
        response.headers["X-Real-IP"] = get_real_ip(request)
    except Exception:
        pass
    return response


# ================= /SEC_RATELIMIT_V1 =================
# ================= SEC_ADMIN_OPLOG =================
# 记录所有 /api/admin 下的写操作（POST/PUT/PATCH/DELETE），用于事后溯源
@app.middleware("http")
async def _sec_admin_oplog(request, call_next):
    response = await call_next(request)
    try:
        p = request.url.path or ""
        m = request.method.upper()
        if p.startswith("/api/admin/") and m in ("POST", "PUT", "PATCH", "DELETE"):
            from .database import SessionLocal
            from .models import AdminOpLog
            from .auth import decode_token
            aid, aname = 0, ""
            auth = request.headers.get("authorization") or ""
            if auth.lower().startswith("bearer "):
                payload = decode_token(auth[7:].strip())
                if payload:
                    try:
                        aid = int(payload.get("sub") or 0)
                    except Exception:
                        aid = 0
                    aname = str(payload.get("username") or "")
            xff = request.headers.get("x-forwarded-for") or ""
            ip = xff.split(",")[0].strip() if xff else (request.client.host if request.client else "")
            db = SessionLocal()
            try:
                db.add(AdminOpLog(
                    admin_id=aid, admin_name=aname[:80], method=m,
                    path=p[:300], query=str(request.url.query or "")[:400],
                    ip=ip[:64], status_code=int(response.status_code),
                ))
                db.commit()
            finally:
                db.close()
    except Exception:
        pass
    return response
# ================= /SEC_ADMIN_OPLOG =================


# ================= SEC_SECURITY_HEADERS =================
# 安全响应头：防点击劫持 / MIME 嗅探 / XSS + 敏感接口禁缓存
@app.middleware("http")
async def _sec_security_headers(request, call_next):
    response = await call_next(request)
    try:
        h = response.headers
        # 防点击劫持
        if "x-frame-options" not in h:
            h["X-Frame-Options"] = "DENY"
        # 防 MIME 嗅探
        if "x-content-type-options" not in h:
            h["X-Content-Type-Options"] = "nosniff"
        # 防 XSS：只作用于接口，静态页面用较宽松策略避免误伤
        p = request.url.path or ""
        if "content-security-policy" not in h:
            if p.startswith("/api/"):
                h["Content-Security-Policy"] = "default-src 'none'; frame-ancestors 'none'"
            else:
                h["Content-Security-Policy"] = "frame-ancestors 'none'"
        # Referrer 策略
        if "referrer-policy" not in h:
            h["Referrer-Policy"] = "no-referrer-when-downgrade"
        # 敏感接口禁止缓存（防退出后按后退键看到数据）
        if p.startswith("/api/"):
            h["Cache-Control"] = "no-store, no-cache, must-revalidate, max-age=0"
            h["Pragma"] = "no-cache"
    except Exception:
        pass
    return response
# ================= /SEC_SECURITY_HEADERS =================

app.include_router(popup_router.router)
app.include_router(auth_router.router)
app.include_router(moments_router.router)
app.include_router(diaries_router.router)
app.include_router(users_router.router)
app.include_router(announcements_router.router)
app.include_router(notifications_router.router)
app.include_router(chat_router.router)
app.include_router(chat_ext_router.router)
app.include_router(channels_router.router)
app.include_router(version_router.router)
app.include_router(vip_router.router)
app.include_router(weather_router.router)
app.include_router(task_router.router)
app.include_router(admin_router.router)
app.include_router(public_overview.router)  # PUBLIC_OVERVIEW_V1 发布页公开统计
app.include_router(polls_router.router)
app.include_router(frames_router.router)
app.include_router(game_router.router)
app.include_router(apps_router.router)
app.include_router(resources_router.router)
app.include_router(qq_relay.router)  # QQ_AUTH_V1 QQ 登录中转站
app.include_router(agg_auth.router)  # AGG_AUTH_V1 智链聚合登录
app.include_router(agg_bind.router)  # AGG_BIND_V2 聚合绑定管理
app.include_router(tools_router.router)
app.include_router(splash_router.router)
app.include_router(detail_router.router)
app.include_router(medal_router.router)
app.include_router(search_router.router)
app.include_router(ai_router.router)
app.include_router(qr_router.router)
app.include_router(red_packet_router.router)
app.include_router(social_router.router)
app.include_router(reviewer_router.router)
app.include_router(ads_router.router)
app.include_router(redeem_router.router)
app.include_router(tip_router.router)
app.include_router(coins_router.router)


@app.get("/", tags=["系统"], summary="服务信息")
async def root(request: Request,
               code: str = "",
               type: str = "qq",
               error: str = "",
               state: str = ""):  # QQ_ROOT_DISPATCH_V1
    """打开网址首页时返回的服务概览。"""
    # QQ_ROOT_DISPATCH_V1: 平台只允许填纯域名时会回调 /?code=xxx，
    # 这里先分流给 QQ 回调处理器，避免被首页 JSON 吃掉。
    if code or error:
        try:
            from .routers.qq_relay import qq_callback
            from .database import get_db as _get_db
            _gen = _get_db()
            _db = next(_gen)
            try:
                return await qq_callback(
                    request=request, code=code, type=type,
                    error=error, db=_db,
                )
            finally:
                try:
                    _gen.close()
                except Exception:
                    pass
        except Exception:
            import logging; logging.getLogger("uvicorn").warning("QQ_ROOT_DISPATCH_ERR: %r", __import__("sys").exc_info())
    return {
        "ok": True,
        "service": "小德日历 API",
        "version": "2.0.0",
        "status": "running",
        "description": "为「小德日历」App 提供 账号登录 / 朋友圈(动态) / 日记(云端) / 头像 / 评论 / 公告 接口",
        "docs": "/docs",
        "redoc": "/redoc",
        "admin_page": "/x7Kq2mZp9vRtLx4nW",
        "health": "/api/health",
        "modules": {
            "认证": {
                "POST /api/auth/register": "注册",
                "POST /api/auth/login": "登录",
                "GET /api/auth/me": "获取当前用户",
            },
            "用户资料": {
                "GET /api/users/me": "我的资料",
                "PUT /api/users/me": "修改昵称/头像",
                "POST /api/users/avatar": "上传头像(<=2MB)",
                "POST /api/users/images": "上传动态图片(<=5MB, 单张)",
            },
            "动态": {
                "POST /api/moments": "发布动态(最多3图, 默认待审核)",
                "GET /api/moments": "广场(仅显示已通过)",
                "GET /api/moments/mine": "我的动态",
                "GET /api/moments/{id}": "动态详情(含评论)",
                "DELETE /api/moments/{id}": "删除我的动态",
                "POST /api/moments/{id}/comments": "发表评论",
                "GET /api/moments/{id}/comments": "评论列表",
                "DELETE /api/moments/comments/{cid}": "删除评论(本人/管理员)",
            },
            "日记": {
                "POST /api/diaries": "写日记",
                "GET /api/diaries": "日记列表(分页+搜索)",
                "GET /api/diaries/{id}": "日记详情",
                "PUT /api/diaries/{id}": "修改日记",
                "DELETE /api/diaries/{id}": "删除日记",
            },
            "公告": {
                "GET /api/announcements": "公告列表(所有人)",
                "POST /api/announcements": "发布公告(管理员)",
                "DELETE /api/announcements/{id}": "删除公告(管理员)",
            },
            "后台": {
                "GET /api/admin/stats": "概览统计",
                "GET /api/admin/users": "用户列表",
                "POST /api/admin/users/{id}/reset-password": "重置密码",
                "POST /api/admin/users/{id}/toggle-admin": "设置/取消管理员",
                "DELETE /api/admin/users/{id}": "删除用户",
                "GET /api/admin/moments": "动态审核列表",
                "POST /api/admin/moments/{id}/review": "审核动态通过/驳回",
            },
        },
    }




def _serve(name):
    path = os.path.join(STATIC_DIR, name)
    if not os.path.isfile(path):
        raise HTTPException(status_code=404, detail="页面不存在")
    # HTML_NOCACHE_V1: 后台页面禁止缓存，避免浏览器拿到旧版卡住
    return FileResponse(
        path,
        headers={
            "Cache-Control": "no-store, no-cache, must-revalidate, max-age=0",
            "Pragma": "no-cache",
            "Expires": "0",
        },
    )


@app.get("/web", include_in_schema=False)
def web_page():
    """社区网页版（纯文字，仅浏览帖子）"""
    return _serve("web.html")


@app.get("/terms", include_in_schema=False)
def terms_page():
    """用户使用规范与免责声明"""
    return _serve("terms.html")


# ADMIN_OBSCURE_V1: 旧 /admin 跳到新地址（防自己忘记，确认后可删）
@app.get("/admin", include_in_schema=False)
@app.get("/admin/lite", include_in_schema=False)
@app.get("/admin/old", include_in_schema=False)
def _admin_legacy_redirect():
    from fastapi.responses import RedirectResponse
    return RedirectResponse(url="/x7Kq2mZp9vRtLx4nW", status_code=307)

@app.get("/x7Kq2mZp9vRtLx4nW", include_in_schema=False)
def admin_page():
    """主后台（新）"""
    return _serve("admin_new.html")


@app.get("/x7Kq2mZp9vRtLx4nW/lite", include_in_schema=False)
def admin_lite_page():
    """精简版审核台（兼容 Android 4.4）"""
    return _serve("admin_lite.html")


@app.get("/x7Kq2mZp9vRtLx4nW/old", include_in_schema=False)
def admin_old_page():
    """旧版管理后台（兼容保留）"""
    return _serve("admin.html")


@app.get("/hrlzhk", include_in_schema=False)
def hrlzhk_page():
    return _serve("admin.html")


@app.get("/review", include_in_schema=False)
def review_page():
    """审核端"""
    return _serve("reviewer.html")


@app.get("/api/health", tags=["系统"], summary="服务健康检查")
def health():
    return {"status": "healthy"}


@app.exception_handler(Exception)
async def unhandled_exception_handler(request, exc):
    return JSONResponse(status_code=500, content={"detail": "服务器内部错误：%s" % str(exc)})


if __name__ == "__main__":
    import uvicorn

    uvicorn.run("app.main:app", host="0.0.0.0", port=8000, reload=False)
