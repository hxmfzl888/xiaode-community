-- ============================================================
-- 小德日历 API · 迁移脚本 v1 → v2 (SQLite)
-- 适用：已有 users / moments / diaries 三表的老库
-- 变更内容：
--   users   + avatar, is_admin
--   moments + images, status
--   新增    comments, announcements 两表
-- 执行（推荐用 Python，会自动跳过“列已存在”的报错）：
--   python3 sql/run_migrate.py
-- 或手工：
--   sqlite3 xiaode.db < sql/migrate_v2.sql
-- 注意：ALTER TABLE ADD COLUMN 若该列已存在会报错，属正常，可忽略。
-- ============================================================

PRAGMA foreign_keys = ON;

-- ---------- users 补列 ----------
ALTER TABLE users ADD COLUMN avatar VARCHAR(255) NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN is_admin BOOLEAN NOT NULL DEFAULT 0;

-- ---------- moments 补列 ----------
ALTER TABLE moments ADD COLUMN images TEXT NOT NULL DEFAULT '';
ALTER TABLE moments ADD COLUMN status VARCHAR(10) NOT NULL DEFAULT 'approved';
-- 说明：老动态默认置为 approved，避免历史数据全部消失；新发的走 pending。
CREATE INDEX IF NOT EXISTS ix_moments_status ON moments (status);

-- ---------- 新增 comments ----------
CREATE TABLE IF NOT EXISTS comments (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    moment_id  INTEGER NOT NULL,
    user_id    INTEGER NOT NULL,
    content    TEXT    NOT NULL DEFAULT '',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (moment_id) REFERENCES moments (id) ON DELETE CASCADE,
    FOREIGN KEY (user_id)   REFERENCES users   (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_comments_moment_id ON comments (moment_id);
CREATE INDEX IF NOT EXISTS ix_comments_user_id   ON comments (user_id);

-- ---------- 新增 announcements ----------
CREATE TABLE IF NOT EXISTS announcements (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    title      VARCHAR(120) NOT NULL DEFAULT '',
    content    TEXT    NOT NULL DEFAULT '',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- ---------- 设置首任管理员（可选，按需改 id） ----------
-- UPDATE users SET is_admin = 1 WHERE id = 1;