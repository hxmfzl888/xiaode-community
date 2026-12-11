# 小德日历 · 云端 API 服务

给小德日历 App 配套的后端服务：**账号登录 / 朋友圈 / 日记（云端存储）**。

## 技术栈
- Python 3.12 + FastAPI 0.115
- SQLAlchemy 2.0 + SQLite（单文件数据库 `xiaode.db`）
- JWT 鉴权（python-jose, HS256，30 天有效期）
- 密码 bcrypt 加密（passlib）

## 目录结构
```
xiaode-api/
├── requirements.txt
├── start.sh              # 一键启动
├── xiaode.db             # SQLite 数据库（首次启动自动生成）
└── app/
    ├── main.py           # 主入口：建表 / CORS / 挂路由 / 健康检查
    ├── database.py       # 数据库连接与会话
    ├── models.py         # User / Moment / Diary 模型
    ├── schemas.py        # 请求 / 响应模型（Pydantic）
    ├── auth.py           # 密码哈希 + JWT 签发校验
    ├── deps.py           # get_current_user 鉴权依赖
    └── routers/
        ├── auth_router.py       # 注册 / 登录 / 我的信息
        ├── moments_router.py    # 朋友圈
        └── diaries_router.py    # 日记
```

## 安装 & 启动
```bash
cd /root/xiaode-api
pip3 install -r requirements.txt --break-system-packages   # 首次
bash start.sh                                               # 后台启动 8000 端口
# 或前台运行：
python3 -m uvicorn app.main:app --host 0.0.0.0 --port 8000
```
启动后访问交互式文档：**http://127.0.0.1:8000/docs**

## API 一览

### 认证
| 方法 | 路径 | 说明 | 需登录 |
|------|------|------|--------|
| POST | `/api/auth/register` | 注册（返回 token + user） | 否 |
| POST | `/api/auth/login` | 登录（返回 token + user） | 否 |
| GET  | `/api/auth/me` | 获取当前用户 | 是 |

### 朋友圈
| 方法 | 路径 | 说明 | 需登录 |
|------|------|------|--------|
| POST   | `/api/moments` | 发布动态 | 是 |
| GET    | `/api/moments` | 广场（所有人，倒序，支持 limit/offset） | 否 |
| GET    | `/api/moments/mine` | 我发的动态 | 是 |
| DELETE | `/api/moments/{id}` | 删除自己的动态 | 是 |

### 日记
| 方法 | 路径 | 说明 | 需登录 |
|------|------|------|--------|
| POST   | `/api/diaries` | 新建日记 | 是 |
| GET    | `/api/diaries` | 列表（分页 + `keyword` 搜索） | 是 |
| GET    | `/api/diaries/{id}` | 详情 | 是 |
| PUT    | `/api/diaries/{id}` | 修改 | 是 |
| DELETE | `/api/diaries/{id}` | 删除 | 是 |

### 系统
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/` | 服务信息 |
| GET | `/api/health` | 健康检查 |

## 鉴权方式
登录/注册拿到 `access_token` 后，后续请求加请求头：
```
Authorization: Bearer <access_token>
```

## 调用示例
```bash
# 注册
curl -X POST http://127.0.0.1:8000/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"xiaode","password":"123456","nickname":"小德"}'

# 登录拿 token
TOKEN=$(curl -s -X POST http://127.0.0.1:8000/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"xiaode","password":"123456"}' | grep -o '"access_token":"[^"]*"' | cut -d'"' -f4)

# 发朋友圈
curl -X POST http://127.0.0.1:8000/api/moments \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"content":"你好，云端！"}'

# 写日记
curl -X POST http://127.0.0.1:8000/api/diaries \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"title":"第一天","content":"今天开始记录生活","mood":"开心","diary_date":"2026-09-26"}'

# 搜索日记（中文需 URL 编码）
curl -G http://127.0.0.1:8000/api/diaries --data-urlencode 'keyword=记录' \
  -H "Authorization: Bearer $TOKEN"
```

## ⚠️ 上线前必做
1. **改 SECRET_KEY**：在环境变量里设一个随机长字符串，别用默认值。
   `export XIAODE_SECRET_KEY="你的随机密钥"`
2. **关掉 CORS 的 `*`**：改成你的 App / 前端域名白名单。
3. **换数据库**：量大了把 SQLite 换 PostgreSQL，改 `database.py` 一行连接串即可。
4. **清理测试数据**：删掉 `xiaode.db` 里的测试账号（xiaode / xiaode2，密码都是 123456）。
5. **HTTPS**：公网部署用 Nginx 反代 + 证书，别裸 HTTP。

## App 端接入备忘（待办）
App 的朋友圈 / 日记目前仍是本地占位（`showDeveloping`）。要真正联网，需要：
- 新增网络请求层（OkHttp / Retrofit）
- 登录页 + token 本地存储（SharedPreferences）
- 朋友圈页：调 `GET /api/moments`、`POST /api/moments`
- 日记页：调 `/api/diaries` 系列接口，改为读云端
