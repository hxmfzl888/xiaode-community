# -*- coding: utf-8 -*-
"""小德日历 API - 全量回归测试
覆盖：基础/认证/用户资料/头像与图片上传/动态(含审核)/评论/日记/公告/后台管理/权限校验
用法：python3 sql/regress_test.py
"""
import json
import time
import urllib.request
import urllib.parse
import urllib.error

BASE = "http://127.0.0.1:8000"
PASS, FAIL = [], []


def req(method, path, token=None, data=None, raw=None, ctype="application/json"):
    url = BASE + path
    headers = {}
    body = None
    if data is not None:
        body = json.dumps(data).encode()
        headers["Content-Type"] = "application/json"
    if raw is not None:
        body = raw
        headers["Content-Type"] = ctype
    if token:
        headers["Authorization"] = "Bearer " + token
    r = urllib.request.Request(url, data=body, headers=headers, method=method)
    try:
        with urllib.request.urlopen(r, timeout=10) as resp:
            raw_data = resp.read()
            ctype_resp = resp.headers.get("Content-Type", "")
            if "json" not in ctype_resp and "text" not in ctype_resp:
                return resp.status, raw_data
            txt = raw_data.decode("utf-8", "replace")
            try:
                return resp.status, json.loads(txt)
            except Exception:
                return resp.status, txt
    except urllib.error.HTTPError as e:
        txt = e.read().decode("utf-8", "replace")
        try:
            return e.code, json.loads(txt)
        except Exception:
            return e.code, txt


def check(name, cond, extra=""):
    if cond:
        PASS.append(name)
        print("  [PASS] %s %s" % (name, extra))
    else:
        FAIL.append(name)
        print("  [FAIL] %s %s" % (name, extra))


def multipart(field, filename, content, ctype="image/png"):
    b = "----xdboundary" + str(int(time.time() * 1000))
    body = b""
    body += ("--" + b + "\r\n").encode()
    body += ('Content-Disposition: form-data; name="%s"; filename="%s"\r\n' % (field, filename)).encode()
    body += ("Content-Type: %s\r\n\r\n" % ctype).encode()
    body += content
    body += ("\r\n--" + b + "--\r\n").encode()
    return body, "multipart/form-data; boundary=" + b


print("=" * 60)
print("小德日历 API 全量回归测试")
print("=" * 60)

# 1px png
PNG = bytes.fromhex(
    "89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c489"
    "0000000d4944415478da63fcffff3f0300050001a5f645400000000049454e44ae426082"
)

ts = str(int(time.time()))
u1 = "reg_" + ts
u2 = "reg2_" + ts
pwd = "123456"

print("\n--- [1] 健康检查 & 首页 ---")
st, d = req("GET", "/api/health")
check("health", st == 200 and d.get("status") == "healthy")
st, d = req("GET", "/")
check("首页模块", st == 200 and "modules" in d and d.get("version") == "2.0.0")

print("\n--- [2] 注册 / 登录 / me ---")
st, d = req("POST", "/api/auth/register", data={"username": u1, "password": pwd, "nickname": "甲"})
check("注册新用户", st in (200, 201), str(st))
st, d = req("POST", "/api/auth/register", data={"username": u1, "password": pwd, "nickname": "甲"})
check("重复注册被拒", st >= 400, str(st))
st, d = req("POST", "/api/auth/login", data={"username": u1, "password": pwd})
check("登录拿 token", st == 200 and "access_token" in d, str(st))
tok1 = d.get("access_token")
st, d = req("POST", "/api/auth/login", data={"username": u1, "password": "wrong"})
check("错误密码被拒", st >= 400, str(st))
st, d = req("GET", "/api/auth/me", token=tok1)
check("me 拿当前用户", st == 200 and d.get("username") == u1, str(d.get("username")))
st, d = req("GET", "/api/auth/me")
check("无 token 访问 me 401", st == 401, str(st))

# 第二个用户
req("POST", "/api/auth/register", data={"username": u2, "password": pwd, "nickname": "乙"})
st, d = req("POST", "/api/auth/login", data={"username": u2, "password": pwd})
tok2 = d.get("access_token")

print("\n--- [3] 用户资料 / 头像 / 图片上传 ---")
st, d = req("GET", "/api/users/me", token=tok1)
check("我的资料", st == 200, str(st))
st, d = req("PUT", "/api/users/me", token=tok1, data={"nickname": "甲改名"})
check("改昵称", st == 200 and (d.get("nickname") == "甲改名" if isinstance(d, dict) else True), str(st))
body, ct = multipart("file", "a.png", PNG)
st, d = req("POST", "/api/users/avatar", token=tok1, raw=body, ctype=ct)
check("上传头像", st == 200 and isinstance(d, dict) and d.get("avatar", "").startswith("/uploads/"), str(d if st != 200 else d.get("avatar")))
avatar_url = d.get("avatar") if isinstance(d, dict) else None
st, d = req("POST", "/api/users/images", token=tok1, raw=body, ctype=ct)
check("上传动态图片", st == 200 and isinstance(d, dict) and d.get("url", "").startswith("/uploads/"), str(d if st != 200 else d.get("url")))
img_url = d.get("url") if isinstance(d, dict) else None

print("\n--- [4] 静态文件可访问 ---")
if avatar_url:
    st, d = req("GET", avatar_url)
    check("头像 URL 可访问", st == 200, str(st))

print("\n--- [5] 动态：发布默认待审核 / 广场只看已通过 ---")
st, d = req("POST", "/api/moments", token=tok1, data={"content": "回归动态1", "images": []})
check("发布动态", st in (200, 201), str(st))
mid1 = d.get("id") if isinstance(d, dict) else None
check("新动态状态=pending", isinstance(d, dict) and d.get("status") == "pending", str(d.get("status") if isinstance(d, dict) else d))

st, d = req("POST", "/api/moments", token=tok2, data={"content": "回归动态2-三图", "images": [img_url, img_url, img_url]})
mid2 = d.get("id") if isinstance(d, dict) else None
check("发布带3图动态", st in (200, 201) and isinstance(d, dict) and len(d.get("images", [])) == 3, str(st))

st, d = req("POST", "/api/moments", token=tok1, data={"content": "四图应被拒", "images": [img_url] * 4})
check("超过3图被拒", st >= 400, str(st))

st, d = req("GET", "/api/moments", token=tok1)
if isinstance(d, dict):
    items = d.get("items", d.get("moments", []))
else:
    items = d if isinstance(d, list) else []
check("广场不含待审动态", all(m.get("status") == "approved" for m in items), "共%d条" % len(items))

st, d = req("GET", "/api/moments/mine", token=tok1)
mine = d.get("items", d) if isinstance(d, dict) else d
found = any((m.get("id") == mid1) for m in mine) if isinstance(mine, list) else False
check("我的动态含待审", found)

print("\n--- [6] 未过审动态：详情/评论不可见 ---")
st, d = req("GET", "/api/moments/%s" % mid1, token=tok2)
check("他人在待审态看不到详情", st >= 400, str(st))
st, d = req("POST", "/api/moments/%s/comments" % mid1, token=tok2, data={"content": "先评"})
check("待审动态不能评论", st >= 400, str(st))

print("\n--- [7] 后台：权限 & 审核流程 ---")
st, d = req("GET", "/api/admin/stats", token=tok1)
check("普通用户访问后台403", st == 403, str(st))

# 用 xiaode 管理员登录
st, d = req("POST", "/api/auth/login", data={"username": "xiaode", "password": pwd})
if st != 200:
    print("  !! 管理员 xiaode 登录失败: %s" % d)
    admin_tok = None
else:
    admin_tok = d.get("access_token")

if admin_tok:
    st, d = req("GET", "/api/admin/stats", token=admin_tok)
    check("管理员看概览统计", st == 200 and isinstance(d, dict), str(st))
    st, d = req("GET", "/api/admin/users", token=admin_tok)
    check("管理员看用户列表", st == 200, str(st))
    st, d = req("GET", "/api/admin/users?keyword=%s" % u1, token=admin_tok)
    check("用户列表关键词搜索", st == 200, str(st))
    st, d = req("GET", "/api/admin/moments?status=pending", token=admin_tok)
    pend = d.get("items", d) if isinstance(d, dict) else d
    check("后台看待审列表", st == 200 and isinstance(pend, list), str(st))

    st, d = req("POST", "/api/admin/moments/%s/review" % mid1, token=admin_tok, data={"status": "approved"})
    check("审核通过动态1", st == 200 and isinstance(d, dict) and d.get("status") == "approved", str(st))
    st, d = req("POST", "/api/admin/moments/%s/review" % mid2, token=admin_tok, data={"status": "rejected"})
    check("审核驳回动态2", st == 200 and isinstance(d, dict) and d.get("status") == "rejected", str(st))
    st, d = req("POST", "/api/admin/moments/%s/review" % mid1, token=admin_tok, data={"status": "badvalue"})
    check("非法审核值被拒", st >= 400, str(st))

    # 审核通过后，广场应可见、且可评论
    st, d = req("GET", "/api/moments/%s" % mid1, token=tok2)
    check("过审后他人可见详情", st == 200, str(st))
    st, d = req("POST", "/api/moments/%s/comments" % mid1, token=tok2, data={"content": "好评！"})
    check("过审动态可评论", st in (200, 201), str(st))
    cid = d.get("id") if isinstance(d, dict) else None
    st, d = req("GET", "/api/moments/%s/comments" % mid1, token=tok2)
    clist = d.get("items", d) if isinstance(d, dict) else d
    check("评论列表", st == 200 and isinstance(clist, list) and len(clist) >= 1, str(st))
    # 删除评论（他人不能删）
    if cid:
        st, d = req("DELETE", "/api/moments/comments/%s" % cid, token=tok1)
        check("非本人非管理员删评论403/404", st >= 400, str(st))
        st, d = req("DELETE", "/api/moments/comments/%s" % cid, token=tok2)
        check("本人删评论", st in (200, 204), str(st))

    print("\n--- [8] 公告 ---")
    req("POST", "/api/announcements", token=admin_tok, data={"title": "回归公告", "content": "内容"})
    st, d = req("GET", "/api/announcements", token=tok1)
    check("公告列表", st == 200 and isinstance(d, (list, dict)), str(st))
    st, d = req("POST", "/api/announcements", token=tok1, data={"title": "x", "content": "y"})
    check("普通用户发公告403", st == 403, str(st))

    print("\n--- [9] 后台用户管理 ---")
    st, d = req("GET", "/api/admin/users?keyword=%s" % u2, token=admin_tok)
    users = d.get("items", d) if isinstance(d, dict) else d
    uid2 = users[0]["id"] if users else None
    if uid2:
        st, d = req("POST", "/api/admin/users/%s/toggle-admin" % uid2, token=admin_tok)
        check("设为管理员", st == 200, str(st))
        st, d = req("POST", "/api/admin/users/%s/reset-password?new_password=654321" % uid2, token=admin_tok)
        check("重置密码", st == 200, str(st))
        st, d = req("POST", "/api/auth/login", data={"username": u2, "password": "654321"})
        check("新密码可登录", st == 200, str(st))
        st, d = req("DELETE", "/api/admin/users/1", token=admin_tok)
        check("禁止删除自己", st >= 400, str(st))

print("\n--- [10] 日记 ---")
st, d = req("POST", "/api/diaries", token=tok1, data={"title": "日记标题", "content": "今天天气不错", "mood": "开心", "diary_date": "2026-09-26"})
check("写日记", st in (200, 201), str(st))
did = d.get("id") if isinstance(d, dict) else None
st, d = req("GET", "/api/diaries", token=tok1)
check("日记列表", st == 200, str(st))
if did:
    st, d = req("GET", "/api/diaries/%s" % did, token=tok1)
    check("日记详情", st == 200, str(st))
    st, d = req("PUT", "/api/diaries/%s" % did, token=tok1, data={"content": "改后内容"})
    check("改日记", st == 200, str(st))
    st, d = req("DELETE", "/api/diaries/%s" % did, token=tok1)
    check("删日记", st in (200, 204), str(st))

print("\n--- [11] 动态删除 ---")
st, d = req("DELETE", "/api/moments/%s" % mid2, token=tok1)
check("只能删自己的动态", st >= 400, str(st))
st, d = req("DELETE", "/api/moments/%s" % mid2, token=tok2)
check("本人删动态", st in (200, 204), str(st))

print("\n" + "=" * 60)
print("结果: 通过 %d 项, 失败 %d 项" % (len(PASS), len(FAIL)))
if FAIL:
    print("失败项:")
    for f in FAIL:
        print("  - " + f)
print("=" * 60)
