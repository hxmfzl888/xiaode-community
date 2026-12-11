-- ============================================================
-- 小德日历 API · 正式建表脚本 (SQLite)
-- 生成日期：2026-09-26
-- 说明：全新部署时执行本脚本即可建好全部表；已有库请用 migrate_v2.sql
-- ============================================================

PRAGMA foreign_keys = ON;

-- ---------- 用户表 ----------
CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      VARCHAR(50)  NOT NULL UNIQUE,   -- 登录名
    nickname      VARCHAR(50)  NOT NULL DEFAULT '',-- 昵称（动态显示用）
    password_hash VARCHAR(255) NOT NULL,          -- bcrypt 哈希
    avatar        VARCHAR(255) NOT NULL DEFAULT '',-- 头像 URL，如 /uploads/avatars/xxx.jpg
    is_admin      BOOLEAN      NOT NULL DEFAULT 0, -- 是否管理员
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_users_username ON users (username);

-- ---------- 动态（朋友圈）表 ----------
CREATE TABLE IF NOT EXISTS moments (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id    INTEGER NOT NULL,                  -- 发布者
    content    TEXT    NOT NULL DEFAULT '',        -- 文本内容
    images     TEXT    NOT NULL DEFAULT '',        -- 图片 URL，逗号分隔，最多 3 张
    status     VARCHAR(10) NOT NULL DEFAULT 'pending', -- pending / approved / rejected
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_moments_user_id ON moments (user_id);
CREATE INDEX IF NOT EXISTS ix_moments_status  ON moments (status);
CREATE INDEX IF NOT EXISTS ix_moments_created ON moments (created_at);

-- ---------- 评论表 ----------
CREATE TABLE IF NOT EXISTS comments (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    moment_id  INTEGER NOT NULL,                  -- 所属动态
    user_id    INTEGER NOT NULL,                  -- 评论者
    content    TEXT    NOT NULL DEFAULT '',        -- 评论内容
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (moment_id) REFERENCES moments (id) ON DELETE CASCADE,
    FOREIGN KEY (user_id)   REFERENCES users   (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_comments_moment_id ON comments (moment_id);
CREATE INDEX IF NOT EXISTS ix_comments_user_id   ON comments (user_id);

-- ---------- 日记表 ----------
CREATE TABLE IF NOT EXISTS diaries (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id    INTEGER NOT NULL,                  -- 所属用户
    title      VARCHAR(200) NOT NULL DEFAULT '',
    content    TEXT    NOT NULL DEFAULT '',
    mood       VARCHAR(20)  NULL,                  -- 心情（可空）
    diary_date VARCHAR(10)  NULL,                  -- 归属日期 YYYY-MM-DD（可空）
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_diaries_user_id ON diaries (user_id);
CREATE INDEX IF NOT EXISTS ix_diaries_date    ON diaries (diary_date);

-- ---------- 公告表 ----------
CREATE TABLE IF NOT EXISTS announcements (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    title      VARCHAR(200) NOT NULL DEFAULT '',
    content    TEXT    NOT NULL DEFAULT '',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- 初始数据：把第一个用户设为管理员（按需修改 id）
-- UPDATE users SET is_admin = 1 WHERE id = 1;
-- ============================================================
