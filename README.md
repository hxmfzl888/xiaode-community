# 小德社区

[![License](https://img.shields.io/badge/license-MIT-blue.svg)](./LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material3-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.100+-009688?logo=fastapi&logoColor=white)](https://fastapi.tiangolo.com)
[![Python](https://img.shields.io/badge/Python-3.10+-3776AB?logo=python&logoColor=white)](https://www.python.org)

一个轻量的社区型 Android 应用，包含 Android 客户端、FastAPI 后端与网页管理后台。

- **客户端**：Kotlin 1.9 + Jetpack Compose（Material 3）
- **后端**：Python FastAPI + SQLAlchemy + SQLite
- **管理后台**：原生 HTML + JavaScript 单页

> 项目由个人独立开发并持续维护。部分界面与交互思路参考了同类产品，其余为自主设计与实现。

---

## 功能概览

### 客户端
- 社区动态：图文帖、代码文件帖（文件卡片 + 在线预览 / 查看代码 / 下载）
- 应用与资源分享、下载统计
- 私信聊天、完整表情面板
- 等级中心、每日签到、金币体系
- 头像框、个性标签（改后先显示，后台审核）
- 消息通知、举报（帖子 / 评论）
- 个人主页（UID 展示、按 UID 搜索）

### 后端
- 用户注册登录：手机号、邮箱、第三方聚合登录
- 动态 / 评论 / 举报及审核流
- 应用、资源管理
- 金币、等级、签到、红包、兑换码
- 审核台 `static/admin_lite.html`：动态 / 评论 / 标签 / 应用 / 资源
- IP 归属地解析（含港澳台 → 中国香港 / 中国澳门 / 中国台湾）
- 邮件验证码、图形验证码、限流与安全加固

---

## 目录结构

```
.
├── app/                        # Android 客户端
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/xiaode/community/   # Kotlin 源文件
│       ├── res/                          # 布局、图片、主题
│       └── assets/                       # 字体、表情等素材
├── backend/                    # FastAPI 后端
│   ├── app/
│   │   ├── main.py             # 应用入口
│   │   ├── models.py           # 数据模型
│   │   ├── schemas.py          # 请求 / 响应模型
│   │   ├── auth.py             # JWT 鉴权
│   │   ├── database.py         # 数据库连接
│   │   ├── security.py         # 安全工具
│   │   ├── ip_region.py        # IP 归属地
│   │   ├── mailer.py           # 邮件发送
│   │   └── routers/            # 业务路由模块
│   ├── static/                 # 管理后台页面
│   ├── sql/                    # 建表脚本
│   ├── requirements.txt
│   └── .env.example            # 环境变量示例
├── gradle/wrapper/             # Gradle Wrapper
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── BUILD.md                    # 构建说明
├── DISCLAIMER.md               # 免责声明
├── LICENSE                     # MIT
└── README.md
```

---

## 快速开始

### 后端

环境要求：**Python 3.10+**

```bash
cd backend

# 1) 创建虚拟环境
python3 -m venv .venv
source .venv/bin/activate        # Windows: .venv\Scripts\activate

# 2) 安装依赖
pip install -r requirements.txt

# 3) 配置环境变量
cp .env.example .env
#    编辑 .env，必须设置 XIAODE_SECRET_KEY
python3 -c "import secrets; print(secrets.token_urlsafe(48))"

# 4) 启动服务
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

启动后：

- 接口文档：<http://127.0.0.1:8000/docs>
- 管理后台：`http://127.0.0.1:8000/static/admin_lite.html`

> ⚠️ **必须设置 `XIAODE_SECRET_KEY`**，否则服务会直接报错退出（避免使用弱默认密钥）。

### 客户端

环境要求：**JDK 17 + Android SDK 34**（或直接用 Android Studio 打开项目）

```bash
# 1) 修改后端地址
#    编辑 app/src/main/java/com/xiaode/community/data/ApiClient.kt
#    将 BASE_URL / MEDIA_BASE 改成你自己的后端地址

# 2) 签名配置（可选，调试可跳过）
#    将自己的 keystore 放到 app/ 同级或指定 XIAODE_STORE_FILE
#    推荐通过环境变量传入密码，不要写进 gradle.properties

# 3) 编译
./gradlew assembleDebug

# 产物：app/build/outputs/apk/debug/app-debug.apk
```

---

## 环境变量

| 变量 | 必填 | 说明 |
|---|:---:|---|
| `XIAODE_SECRET_KEY` | ✅ | JWT 签名密钥，随机长字符串 |
| `SECRET_KEY` | 可选 | 第三方聚合登录共用密钥 |
| `DATABASE_URL` | 可选 | 默认 `sqlite:///./xiaode.db`；也可用 PostgreSQL |
| `HOST` / `PORT` | 可选 | 监听地址与端口，默认 `0.0.0.0:8000` |
| `XIAODE_SMTP_HOST` | 可选 | 邮件服务器，如 `smtp.qq.com` |
| `XIAODE_SMTP_PORT` | 可选 | 端口，SSL 通常为 465 |
| `XIAODE_SMTP_USER` | 可选 | 发件邮箱账号 |
| `XIAODE_SMTP_PASS` | 可选 | **邮箱授权码**（不是登录密码） |
| `XIAODE_SMTP_FROM` | 可选 | 发件人地址 |

完整示例见 `backend/.env.example`。

---

## 常见问题

**Q：后端启动报 `RuntimeError: 必须设置环境变量 XIAODE_SECRET_KEY`**
A：这是有意的安全检查。请在 `.env` 里设置 `XIAODE_SECRET_KEY`，值为随机长字符串。

**Q：客户端编译报 SDK 找不到**
A：需要 Android SDK 34 与 JDK 17。在 `app/build.gradle.kts` 检查 `compileSdk` / `targetSdk`，并在 `local.properties` 里指定 `sdk.dir`。

**Q：客户端连不上后端**
A：`ApiClient.kt` 里的 `BASE_URL` 默认是占位地址 `https://api.example.com/`，请改成你自己的后端地址。若用 HTTP 明文，需要在 `AndroidManifest.xml` 配置 `usesCleartextTraffic`。

**Q：邮件验证码发不出去**
A：`XIAODE_SMTP_PASS` 必须填**邮箱授权码**（不是登录密码）。QQ 邮箱需在「设置 → 账户 → POP3/SMTP 服务」中开启并生成授权码。

**Q：上传的图片 404**
A：请确认 `static/uploads`（及 `static/avatars` 等）目录存在并有写权限。该目录被 `.gitignore` 排除，需要自行创建。

---

## 更新日志

### v3.5.0
- 代码文件帖：正文留空，改为文件卡片展示，支持在线预览 / 查看代码 / 下载
- 上传文件后编辑框不再填充代码全文，改用「改用粘贴代码」入口
- 举报页 UI 全新改版（网格化布局）
- 评论支持举报入口
- 等级中心与签到页简约化
- 主页个性标签改为渐变胶囊样式，并支持「审核中」状态
- 港澳台 IP 归属地修正为中国香港 / 中国澳门 / 中国台湾
- 个性标签审核流：修改后先显示，后台可审核
- 修复代码文件帖发布失败（content 上限 6000 → 100000）
- 审核台新增标签审核分类，审核端支持查看代码文件

### v3.4.x
- 加载态升级、发帖页布局重构、主页顶栏减负
- 支持邮箱登录、下拉刷新修复、动效增强

---

## 安全提示

- **`.env` 永远不要提交到仓库**（`.gitignore` 已排除）
- **keystore 与数据库文件不要提交**
- 上传目录（`static/uploads`、`static/avatars` 等）已在 `.gitignore` 中排除
- 生产环境请启用 HTTPS、反向代理与请求限流
- 邮箱请使用「授权码」而非账号密码，并定期更换

---

## 许可证

**MIT License** —— 可自由使用、修改、商用、分发，无需署名。

详见 [LICENSE](./LICENSE)。

---

## 免责声明

本项目仅供学习与交流。使用者需自行遵守所在地区法律法规，因使用本项目产生的后果由使用者自行承担。详见 [DISCLAIMER.md](./DISCLAIMER.md)。

---

## 贡献

欢迎提 Issue 与 Pull Request。

---

**作者**：政鑒（[@hxmfzl888](https://github.com/hxmfzl888)）
